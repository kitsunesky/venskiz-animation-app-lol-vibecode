package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProjectRepository
import com.example.model.AnimationProject
import com.example.model.SampleProjectFactory
import com.example.model.StageAspectRatio
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(val projects: List<AnimationProject>) : GalleryUiState
    data class Error(val message: String) : GalleryUiState
}

class GalleryViewModel(
    private val repository: ProjectRepository,
    private val currentUserId: String,
) : ViewModel() {

    val projectsState: StateFlow<GalleryUiState> = repository.observeProjects(currentUserId)
        .map<List<AnimationProject>, GalleryUiState> { GalleryUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(GalleryUiState.Error(rootError.localizedMessage ?: "Failed to load animation scenes"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GalleryUiState.Loading
        )

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun clearError() {
        _actionError.value = null
    }

    fun createBlankProject(
        title: String,
        fps: Int,
        totalFrames: Int,
        aspectRatio: StageAspectRatio,
        backgroundColorHex: Long,
        onCreated: (AnimationProject) -> Unit,
    ) {
        viewModelScope.launch {
            _busyMessage.value = "Creating scene..."
            val draft = SampleProjectFactory.createBlankProject(
                userId = currentUserId,
                title = title,
                fps = fps,
                totalFrames = totalFrames,
                aspectRatio = aspectRatio,
                backgroundColorHex = backgroundColorHex
            )
            repository.createProject(draft)
                .onSuccess { newId ->
                    _busyMessage.value = null
                    onCreated(draft.copy(id = newId))
                }
                .onFailure { err ->
                    _busyMessage.value = null
                    _actionError.value = err.localizedMessage ?: "Could not create project"
                }
        }
    }

    fun createSampleProject(
        isPrism: Boolean,
        onCreated: (AnimationProject) -> Unit,
    ) {
        viewModelScope.launch {
            _busyMessage.value = "Preparing sample animation..."
            val sample = if (isPrism) {
                SampleProjectFactory.createPrismPulseSample(currentUserId)
            } else {
                SampleProjectFactory.createAlpineSnowballSample(currentUserId)
            }
            repository.createProject(sample)
                .onSuccess { newId ->
                    _busyMessage.value = null
                    onCreated(sample.copy(id = newId))
                }
                .onFailure { err ->
                    _busyMessage.value = null
                    _actionError.value = err.localizedMessage ?: "Could not create sample scene"
                }
        }
    }

    fun duplicateProject(project: AnimationProject) {
        viewModelScope.launch {
            val copy = project.copy(
                id = "",
                title = "${project.title.take(68)} Copy"
            )
            repository.createProject(copy)
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Could not duplicate scene"
                }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Could not delete scene"
                }
        }
    }
}
