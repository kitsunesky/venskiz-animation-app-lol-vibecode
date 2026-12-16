package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.ProjectRepository
import com.example.model.AnimationProject
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ProjectsGalleryScreen
import com.example.ui.screens.StudioEditorScreen
import com.example.ui.theme.VenskizTheme
import com.example.viewmodel.GalleryViewModel
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VenskizTheme {
                VenskizAppRoot()
            }
        }
    }
}

@Composable
fun VenskizAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedStudioFlow(
                currentUserId = uid,
                userEmail = user.email,
                onSignedOut = { currentUser = Firebase.auth.currentUser }
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioFlow(
    currentUserId: String,
    userEmail: String?,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val galleryViewModel: GalleryViewModel = viewModel(
        key = "gallery_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                GalleryViewModel(ProjectRepository(db), currentUserId)
            }
        }
    )

    var openedProject by remember(currentUserId) { mutableStateOf<AnimationProject?>(null) }

    val activeProject = openedProject
    if (activeProject == null) {
        val uiState by galleryViewModel.projectsState.collectAsStateWithLifecycle()
        val busyMessage by galleryViewModel.busyMessage.collectAsStateWithLifecycle()
        val actionError by galleryViewModel.actionError.collectAsStateWithLifecycle()

        ProjectsGalleryScreen(
            uiState = uiState,
            userEmail = userEmail,
            busyMessage = busyMessage,
            actionError = actionError,
            onDismissError = galleryViewModel::clearError,
            onOpenProject = { proj -> openedProject = proj },
            onCreateBlank = { title, fps, frames, ratio, bgHex ->
                galleryViewModel.createBlankProject(title, fps, frames, ratio, bgHex) { created ->
                    openedProject = created
                }
            },
            onCreateSample = { isPrism ->
                galleryViewModel.createSampleProject(isPrism) { created ->
                    openedProject = created
                }
            },
            onDuplicateProject = galleryViewModel::duplicateProject,
            onDeleteProject = galleryViewModel::deleteProject,
            onSignOut = {
                signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
            }
        )
    } else {
        val studioViewModel: StudioViewModel = viewModel(
            key = "studio_${currentUserId}_${activeProject.id}",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    StudioViewModel(ProjectRepository(db), activeProject)
                }
            }
        )
        StudioEditorScreen(
            viewModel = studioViewModel,
            onNavigateBack = { openedProject = null }
        )
    }
}
