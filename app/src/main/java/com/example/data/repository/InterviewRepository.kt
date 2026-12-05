package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.DifficultyLevel
import com.example.data.model.InterviewRole
import com.example.data.model.InterviewSession
import com.example.data.model.LanguageOption
import com.example.data.model.QuestionAnswerRecord
import com.example.data.model.QuestionEvaluation
import com.example.data.model.SessionQuestion
import com.example.data.model.SessionSummaryEvaluation
import com.example.data.model.SpeechMetrics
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await

class InterviewRepository(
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

    fun observeUserInterviews(userId: String): Flow<List<InterviewSession>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val ref = db.collection("users").document(userId).collection("interviews")
        ref.snapshots()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, ref.path)
                }
                throw error
            }
            .collect { snapshot ->
                val sessions = snapshot.toObjects(
                    InterviewSession::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.startedAt ?: Timestamp(0, 0) }
                emit(sessions)
            }
    }

    suspend fun getInterviewWithAnswers(
        userId: String,
        interviewId: String
    ): Result<Pair<InterviewSession, List<QuestionAnswerRecord>>> {
        val path = "users/$userId/interviews/$interviewId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid)
                .collection("interviews").document(interviewId)
            val sessionSnap = docRef.get().await()
            val session = sessionSnap.toObject(
                InterviewSession::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: error("Interview session not found.")

            val answersSnap = docRef.collection("answers").get().await()
            val answers = answersSnap.toObjects(
                QuestionAnswerRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.questionNumber }

            Result.success(session to answers)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createInterviewSession(
        role: InterviewRole,
        difficulty: DifficultyLevel,
        companyFocus: String,
        language: LanguageOption,
        questionCount: Int,
        transcriptSaved: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uid/interviews"
        return try {
            val verifiedUid = requireUserId()
            val docRef = db.collection("users").document(verifiedUid)
                .collection("interviews").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to verifiedUid,
                "roleId" to role.id.take(64),
                "roleTitle" to role.title.take(80),
                "difficulty" to difficulty.wire,
                "category" to role.category,
                "companyFocus" to companyFocus.trim().take(80),
                "language" to language.wire,
                "status" to "in_progress",
                "questionCount" to questionCount.coerceIn(1, 20).toLong(),
                "currentIndex" to 0L,
                "overallScore" to 0L,
                "technicalScore" to 0L,
                "communicationScore" to 0L,
                "relevanceScore" to 0L,
                "completenessScore" to 0L,
                "clarityScore" to 0L,
                "avgWpm" to 0L,
                "totalFillerWords" to 0L,
                "longPauseCount" to 0L,
                "avgEyeContactRatio" to 0.0,
                "faceVisibilityRatio" to 0.0,
                "strengths" to emptyList<String>(),
                "weaknesses" to emptyList<String>(),
                "recommendations" to emptyList<String>(),
                "transcriptSaved" to transcriptSaved,
                "startedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQuestionAnswer(
        interviewId: String,
        questionNumber: Int,
        question: SessionQuestion,
        rawAnswer: String,
        saveTranscriptConsent: Boolean,
        skipped: Boolean,
        evaluation: QuestionEvaluation,
        speech: SpeechMetrics,
        eyeContactRatio: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val answerDocId = "q_${questionNumber}"
        val path = "users/$uid/interviews/$interviewId/answers/$answerDocId"
        return try {
            val verifiedUid = requireUserId()
            val interviewRef = db.collection("users").document(verifiedUid)
                .collection("interviews").document(interviewId)
            val answerRef = interviewRef.collection("answers").document(answerDocId)

            val storedAnswer = when {
                skipped -> ""
                !saveTranscriptConsent -> "[Transcript omitted per privacy preference]"
                else -> rawAnswer.trim().take(6000)
            }

            val payload = mapOf(
                "questionId" to question.id.take(128),
                "questionNumber" to questionNumber.coerceIn(1, 20).toLong(),
                "questionPrompt" to question.promptText.take(1500),
                "questionType" to question.questionType.wire,
                "userAnswer" to storedAnswer,
                "expectedAnswer" to evaluation.expectedAnswer.take(3000),
                "improvedAnswer" to evaluation.improvedAnswer.take(3500),
                "skipped" to skipped,
                "score" to evaluation.score.coerceIn(0, 100).toLong(),
                "relevanceScore" to evaluation.relevanceScore.coerceIn(0, 100).toLong(),
                "technicalScore" to evaluation.technicalScore.coerceIn(0, 100).toLong(),
                "keywordCoverageScore" to evaluation.keywordCoverageScore.coerceIn(0, 100).toLong(),
                "completenessScore" to evaluation.completenessScore.coerceIn(0, 100).toLong(),
                "communicationScore" to evaluation.communicationScore.coerceIn(0, 100).toLong(),
                "clarityScore" to evaluation.clarityScore.coerceIn(0, 100).toLong(),
                "structureScore" to evaluation.structureScore.coerceIn(0, 100).toLong(),
                "speechConfidenceScore" to evaluation.speechConfidenceScore.coerceIn(0, 100).toLong(),
                "strengths" to evaluation.strengths.map { it.take(240) }.take(10),
                "weaknesses" to evaluation.weaknesses.map { it.take(240) }.take(10),
                "missingConcepts" to evaluation.missingConcepts.map { it.take(160) }.take(15),
                "durationSeconds" to speech.durationSeconds.coerceIn(0, 3600).toLong(),
                "wpm" to speech.wpm.coerceIn(0, 400).toLong(),
                "fillerCount" to speech.fillerCount.coerceIn(0, 500).toLong(),
                "pauseCount" to speech.longPauseCount.coerceIn(0, 200).toLong(),
                "eyeContactRatio" to eyeContactRatio.coerceIn(0.0, 1.0),
                "evaluationSource" to evaluation.source.wire,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            answerRef.set(payload).await()
            interviewRef.update(
                mapOf(
                    "currentIndex" to questionNumber.coerceIn(0, 20).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun completeInterviewSession(
        interviewId: String,
        summary: SessionSummaryEvaluation,
        avgWpm: Int,
        totalFillers: Int,
        totalPauses: Int,
        avgEyeContactRatio: Double,
        faceVisibilityRatio: Double,
        answeredCount: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/interviews/$interviewId"
        return try {
            val verifiedUid = requireUserId()
            val docRef = db.collection("users").document(verifiedUid)
                .collection("interviews").document(interviewId)
            docRef.update(
                mapOf(
                    "status" to "completed",
                    "currentIndex" to answeredCount.coerceIn(0, 20).toLong(),
                    "overallScore" to summary.overallScore.coerceIn(0, 100).toLong(),
                    "technicalScore" to summary.technicalScore.coerceIn(0, 100).toLong(),
                    "communicationScore" to summary.communicationScore.coerceIn(0, 100).toLong(),
                    "relevanceScore" to summary.relevanceScore.coerceIn(0, 100).toLong(),
                    "completenessScore" to summary.completenessScore.coerceIn(0, 100).toLong(),
                    "clarityScore" to summary.clarityScore.coerceIn(0, 100).toLong(),
                    "avgWpm" to avgWpm.coerceIn(0, 400).toLong(),
                    "totalFillerWords" to totalFillers.coerceIn(0, 1000).toLong(),
                    "longPauseCount" to totalPauses.coerceIn(0, 500).toLong(),
                    "avgEyeContactRatio" to avgEyeContactRatio.coerceIn(0.0, 1.0),
                    "faceVisibilityRatio" to faceVisibilityRatio.coerceIn(0.0, 1.0),
                    "strengths" to summary.strengths.map { it.take(240) }.take(10),
                    "weaknesses" to summary.weaknesses.map { it.take(240) }.take(10),
                    "recommendations" to summary.recommendations.map { it.take(240) }.take(10),
                    "completedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInterviewSession(interviewId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/interviews/$interviewId"
        return try {
            val verifiedUid = requireUserId()
            val docRef = db.collection("users").document(verifiedUid)
                .collection("interviews").document(interviewId)
            val answers = docRef.collection("answers").get().await()
            if (!answers.isEmpty) {
                val batch = db.batch()
                answers.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun listCompletedSessionsOnce(userId: String): List<InterviewSession> {
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val snaps = db.collection("users").document(uid)
                .collection("interviews")
                .whereEqualTo("status", "completed")
                .get()
                .await()
            snaps.toObjects(InterviewSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
}
