package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.BankQuestion
import com.example.data.model.DefaultCatalog
import com.example.data.model.DifficultyLevel
import com.example.data.model.ImportedQuestionDraft
import com.example.data.model.InterviewRole
import com.example.data.model.LanguageOption
import com.example.data.model.QuestionType
import com.example.data.model.RoleCategory
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeRoles(currentUserId: String): Flow<List<InterviewRole>> =
        db.collection("roles")
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(
                    InterviewRole::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val byId = DefaultCatalog.defaultRoles.associateBy { it.id }.toMutableMap()
                remote.forEach { role ->
                    if (role.id.isNotBlank()) byId[role.id] = role
                }
                byId.values.filter { it.active }.sortedWith(
                    compareBy<InterviewRole> { it.category != RoleCategory.TECHNICAL.wire }
                        .thenBy { it.title }
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "roles")
                }
                throw error
            }

    fun observeAllRolesForAdmin(currentUserId: String): Flow<List<InterviewRole>> =
        db.collection("roles")
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(
                    InterviewRole::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val byId = DefaultCatalog.defaultRoles.associateBy { it.id }.toMutableMap()
                remote.forEach { role ->
                    if (role.id.isNotBlank()) byId[role.id] = role
                }
                byId.values.sortedBy { it.title }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "roles")
                }
                throw error
            }

    fun observeQuestions(currentUserId: String): Flow<List<BankQuestion>> =
        db.collection("questions")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BankQuestion::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "questions")
                }
                throw error
            }

    suspend fun fetchQuestionsForRoleAndDifficulty(
        roleId: String,
        difficulty: DifficultyLevel
    ): List<BankQuestion> {
        return try {
            requireUserId()
            val snaps = db.collection("questions")
                .whereEqualTo("roleId", roleId)
                .whereEqualTo("difficulty", difficulty.wire)
                .get()
                .await()
            snaps.toObjects(BankQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.active }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "questions")
            emptyList()
        }
    }

    suspend fun saveRole(
        existingRoleId: String?,
        title: String,
        category: RoleCategory,
        description: String,
        iconKey: String = "code",
        active: Boolean = true
    ): Result<String> {
        val roleId = existingRoleId?.takeIf { it.isNotBlank() }
            ?: title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(48)
                .ifBlank { "role_${UUID.randomUUID().toString().take(8)}" }
        val path = "roles/$roleId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.length >= 2) { "Role title must be at least 2 characters." }
            val cleanDesc = description.trim().take(400)
            val docRef = db.collection("roles").document(roleId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to category.wire,
                        "description" to cleanDesc,
                        "iconKey" to iconKey.take(40).ifBlank { "code" },
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to category.wire,
                        "description" to cleanDesc,
                        "iconKey" to iconKey.take(40).ifBlank { "code" },
                        "active" to active,
                        "questionCount" to 0L,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(roleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRole(roleId: String): Result<Unit> {
        val path = "roles/$roleId"
        return try {
            requireUserId()
            db.collection("roles").document(roleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQuestion(
        existingQuestionId: String?,
        roleId: String,
        difficulty: DifficultyLevel,
        questionType: QuestionType,
        promptText: String,
        expectedAnswer: String,
        keyConcepts: List<String>,
        language: LanguageOption = LanguageOption.ENGLISH,
        active: Boolean = true
    ): Result<String> {
        val cleanPrompt = promptText.trim().take(1500)
        val cleanExpected = expectedAnswer.trim().take(3000)
        require(cleanPrompt.length >= 10) { "Question prompt must be at least 10 characters." }
        require(cleanExpected.length >= 10) { "Expected answer must be at least 10 characters." }

        val contentHash = DefaultCatalog.computeContentHash(roleId, difficulty.wire, cleanPrompt)
        val docId = existingQuestionId?.takeIf { it.isNotBlank() } ?: "q_$contentHash"
        val path = "questions/$docId"
        return try {
            val uid = requireUserId()
            val concepts = keyConcepts.map { it.trim().take(100) }.filter { it.isNotBlank() }.take(15)
            val docRef = db.collection("questions").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "roleId" to roleId.trim().take(64),
                        "difficulty" to difficulty.wire,
                        "questionType" to questionType.wire,
                        "promptText" to cleanPrompt,
                        "expectedAnswer" to cleanExpected,
                        "keyConcepts" to concepts,
                        "language" to language.wire,
                        "contentHash" to contentHash,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "roleId" to roleId.trim().take(64),
                        "difficulty" to difficulty.wire,
                        "questionType" to questionType.wire,
                        "promptText" to cleanPrompt,
                        "expectedAnswer" to cleanExpected,
                        "keyConcepts" to concepts,
                        "language" to language.wire,
                        "contentHash" to contentHash,
                        "active" to active,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(questionId: String): Result<Unit> {
        val path = "questions/$questionId"
        return try {
            requireUserId()
            db.collection("questions").document(questionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importQuestionsBatch(
        drafts: List<ImportedQuestionDraft>,
        existingHashes: Set<String>
    ): Result<Pair<Int, Int>> {
        return try {
            val uid = requireUserId()
            var importedCount = 0
            var skippedDuplicates = 0
            val uniqueNew = drafts.filter { draft ->
                if (draft.contentHash in existingHashes) {
                    skippedDuplicates++
                    false
                } else {
                    true
                }
            }

            uniqueNew.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { draft ->
                    val docId = "q_${draft.contentHash}"
                    val ref = db.collection("questions").document(docId)
                    batch.set(
                        ref,
                        mapOf(
                            "roleId" to draft.roleId,
                            "difficulty" to draft.difficulty.wire,
                            "questionType" to draft.questionType.wire,
                            "promptText" to draft.promptText,
                            "expectedAnswer" to draft.expectedAnswer,
                            "keyConcepts" to draft.keyConcepts.take(15),
                            "language" to draft.language.wire,
                            "contentHash" to draft.contentHash,
                            "active" to true,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    importedCount++
                }
                batch.commit().await()
            }
            Result.success(importedCount to skippedDuplicates)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "questions")
            Result.failure(e)
        }
    }
}
