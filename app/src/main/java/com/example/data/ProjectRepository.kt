package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AnimationLayer
import com.example.model.AnimationProject
import com.example.model.EasingType
import com.example.model.KeyframeData
import com.example.model.ShapeKind
import com.example.model.StageAspectRatio
import com.example.model.VecPoint
import com.example.model.VectorFilterType
import com.example.model.VectorShape
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProjects(userId: String): Flow<List<AnimationProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for project observation." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc -> doc.toAnimationProject() }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getProject(userId: String, projectId: String): Result<AnimationProject?> {
        val docPath = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch for project fetch." }
            require(projectId.isNotBlank()) { "Project ID must not be blank" }
            val snapshot = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .get()
                .await()
            Result.success(snapshot.toAnimationProject())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createProject(project: AnimationProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path
            val payload = toCreatePayload(project, uid)
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: AnimationProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "Project ID must not be blank for update" }
            val docRef = db.collection("users").document(uid).collection("projects").document(project.id)
            docPath = docRef.path
            val payload = toUpdatePayload(project)
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank for delete" }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun toCreatePayload(project: AnimationProject, uid: String): Map<String, Any> {
        val safeLayers = (if (project.layers.isEmpty()) listOf(AnimationLayer()) else project.layers)
            .take(16)
            .map { layerToMap(it) }
        return mapOf(
            "userId" to uid,
            "title" to project.title.trim().ifEmpty { "Untitled Scene" }.take(80),
            "fps" to project.fps.coerceIn(1, 60).toLong(),
            "totalFrames" to project.totalFrames.coerceIn(1, 240).toLong(),
            "aspectRatio" to project.aspectRatio.label,
            "backgroundColorHex" to project.backgroundColorHex,
            "stageFilterType" to project.stageFilterType.name,
            "stageFilterIntensity" to project.stageFilterIntensity.coerceIn(0f, 1f).toDouble(),
            "dropShadowEnabled" to project.dropShadowEnabled,
            "onionSkinEnabled" to project.onionSkinEnabled,
            "layers" to safeLayers,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun toUpdatePayload(project: AnimationProject): Map<String, Any> {
        val safeLayers = (if (project.layers.isEmpty()) listOf(AnimationLayer()) else project.layers)
            .take(16)
            .map { layerToMap(it) }
        return mapOf(
            "title" to project.title.trim().ifEmpty { "Untitled Scene" }.take(80),
            "fps" to project.fps.coerceIn(1, 60).toLong(),
            "totalFrames" to project.totalFrames.coerceIn(1, 240).toLong(),
            "aspectRatio" to project.aspectRatio.label,
            "backgroundColorHex" to project.backgroundColorHex,
            "stageFilterType" to project.stageFilterType.name,
            "stageFilterIntensity" to project.stageFilterIntensity.coerceIn(0f, 1f).toDouble(),
            "dropShadowEnabled" to project.dropShadowEnabled,
            "onionSkinEnabled" to project.onionSkinEnabled,
            "layers" to safeLayers,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun layerToMap(layer: AnimationLayer): Map<String, Any> = mapOf(
        "id" to layer.id,
        "name" to layer.name.take(40),
        "visible" to layer.visible,
        "locked" to layer.locked,
        "filterType" to layer.filterType.name,
        "filterIntensity" to layer.filterIntensity.coerceIn(0f, 1f).toDouble(),
        "keyframes" to layer.keyframes.sortedBy { it.frameIndex }.map { kf ->
            mapOf(
                "frameIndex" to kf.frameIndex.toLong(),
                "tweenEnabled" to kf.tweenEnabled,
                "easing" to kf.easing.name,
                "shapes" to kf.shapes.map { s ->
                    mapOf(
                        "id" to s.id,
                        "kind" to s.kind.name,
                        "points" to s.points.map { p ->
                            mapOf("x" to p.x.toDouble(), "y" to p.y.toDouble())
                        },
                        "fillColor" to s.fillColor,
                        "strokeColor" to s.strokeColor,
                        "strokeWidth" to s.strokeWidth.toDouble(),
                        "tx" to s.tx.toDouble(),
                        "ty" to s.ty.toDouble(),
                        "rotationDeg" to s.rotationDeg.toDouble(),
                        "scaleX" to s.scaleX.toDouble(),
                        "scaleY" to s.scaleY.toDouble(),
                        "alpha" to s.alpha.toDouble(),
                        "filled" to s.filled,
                    )
                }
            )
        }
    )

    private fun DocumentSnapshot.toAnimationProject(): AnimationProject? {
        if (!exists()) return null
        val data = data ?: return null
        val createdTs = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedTs = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        val rawLayers = (data["layers"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
        val parsedLayers = rawLayers.mapIndexed { index, layerMap ->
            parseLayer(layerMap, index)
        }.ifEmpty { listOf(AnimationLayer()) }

        return AnimationProject(
            id = id,
            userId = data["userId"] as? String ?: "",
            title = data["title"] as? String ?: "Untitled Scene",
            fps = ((data["fps"] as? Number)?.toInt() ?: 24).coerceIn(1, 60),
            totalFrames = ((data["totalFrames"] as? Number)?.toInt() ?: 48).coerceIn(1, 240),
            aspectRatio = StageAspectRatio.fromLabel(data["aspectRatio"] as? String),
            backgroundColorHex = (data["backgroundColorHex"] as? Number)?.toLong() ?: 0xFF0E1A2BL,
            stageFilterType = VectorFilterType.fromName(data["stageFilterType"] as? String),
            stageFilterIntensity = ((data["stageFilterIntensity"] as? Number)?.toFloat() ?: 0.45f).coerceIn(0f, 1f),
            dropShadowEnabled = data["dropShadowEnabled"] as? Boolean ?: false,
            onionSkinEnabled = data["onionSkinEnabled"] as? Boolean ?: true,
            layers = parsedLayers,
            createdAtMillis = (createdTs ?: Timestamp.now()).toDate().time,
            updatedAtMillis = (updatedTs ?: createdTs ?: Timestamp.now()).toDate().time,
        )
    }

    private fun parseLayer(map: Map<*, *>, index: Int): AnimationLayer {
        val rawKfs = (map["keyframes"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
        val kfs = rawKfs.map { kfMap ->
            val rawShapes = (kfMap["shapes"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            KeyframeData(
                frameIndex = (kfMap["frameIndex"] as? Number)?.toInt() ?: 0,
                tweenEnabled = kfMap["tweenEnabled"] as? Boolean ?: false,
                easing = EasingType.fromName(kfMap["easing"] as? String),
                shapes = rawShapes.map { sMap ->
                    val rawPts = (sMap["points"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                    VectorShape(
                        id = sMap["id"] as? String ?: "shape_${index}",
                        kind = ShapeKind.fromName(sMap["kind"] as? String),
                        points = rawPts.map { pMap ->
                            VecPoint(
                                x = (pMap["x"] as? Number)?.toFloat() ?: 0f,
                                y = (pMap["y"] as? Number)?.toFloat() ?: 0f,
                            )
                        },
                        fillColor = (sMap["fillColor"] as? Number)?.toLong() ?: 0xFF38BDF8L,
                        strokeColor = (sMap["strokeColor"] as? Number)?.toLong() ?: 0xFFFFFFFFL,
                        strokeWidth = (sMap["strokeWidth"] as? Number)?.toFloat() ?: 5f,
                        tx = (sMap["tx"] as? Number)?.toFloat() ?: 0f,
                        ty = (sMap["ty"] as? Number)?.toFloat() ?: 0f,
                        rotationDeg = (sMap["rotationDeg"] as? Number)?.toFloat() ?: 0f,
                        scaleX = (sMap["scaleX"] as? Number)?.toFloat() ?: 1f,
                        scaleY = (sMap["scaleY"] as? Number)?.toFloat() ?: 1f,
                        alpha = ((sMap["alpha"] as? Number)?.toFloat() ?: 1f).coerceIn(0f, 1f),
                        filled = sMap["filled"] as? Boolean ?: true,
                    )
                }
            )
        }.ifEmpty { listOf(KeyframeData(0)) }

        return AnimationLayer(
            id = map["id"] as? String ?: "layer_$index",
            name = map["name"] as? String ?: "Layer ${index + 1}",
            visible = map["visible"] as? Boolean ?: true,
            locked = map["locked"] as? Boolean ?: false,
            filterType = VectorFilterType.fromName(map["filterType"] as? String),
            filterIntensity = ((map["filterIntensity"] as? Number)?.toFloat() ?: 0.5f).coerceIn(0f, 1f),
            keyframes = kfs.sortedBy { it.frameIndex }
        )
    }
}
