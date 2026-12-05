package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ExperienceLevel(val wire: String, val label: String) {
    FRESHER("fresher", "Fresher"),
    STUDENT("student", "College Student"),
    EXPERIENCED("experienced", "Experienced Pro");

    companion object {
        fun fromWire(raw: String?): ExperienceLevel =
            entries.firstOrNull { it.wire == raw } ?: FRESHER
    }
}

enum class RoleCategory(val wire: String, val label: String) {
    TECHNICAL("technical", "Technical"),
    NON_TECHNICAL("non_technical", "Non-Technical");

    companion object {
        fun fromWire(raw: String?): RoleCategory =
            entries.firstOrNull { it.wire == raw } ?: TECHNICAL
    }
}

enum class DifficultyLevel(val wire: String, val label: String, val defaultTimerSec: Int) {
    BEGINNER("beginner", "Beginner", 90),
    INTERMEDIATE("intermediate", "Intermediate", 120),
    ADVANCED("advanced", "Advanced", 150);

    companion object {
        fun fromWire(raw: String?): DifficultyLevel =
            entries.firstOrNull { it.wire == raw } ?: INTERMEDIATE
    }
}

enum class QuestionType(val wire: String, val label: String) {
    TECHNICAL("technical", "Technical"),
    CODING("coding", "Coding"),
    SCENARIO("scenario", "Scenario"),
    PROBLEM_SOLVING("problem_solving", "Problem Solving"),
    HR("hr", "HR & Behavioral");

    companion object {
        fun fromWire(raw: String?): QuestionType =
            entries.firstOrNull { it.wire == raw } ?: TECHNICAL
    }
}

enum class LanguageOption(val wire: String, val label: String) {
    ENGLISH("en-US", "English (US/Global)"),
    TAMIL("ta-IN", "Tamil (India)");

    companion object {
        fun fromWire(raw: String?): LanguageOption =
            entries.firstOrNull { it.wire == raw } ?: ENGLISH
    }
}

enum class EvaluationSource(val wire: String, val label: String) {
    AI_GEMINI("ai_gemini", "Gemini AI Coach"),
    FALLBACK_RUBRIC("fallback_rubric", "Offline Fallback Rubric"),
    SKIPPED("skipped", "Skipped");

    companion object {
        fun fromWire(raw: String?): EvaluationSource =
            entries.firstOrNull { it.wire == raw } ?: FALLBACK_RUBRIC
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val experienceLevel: String = ExperienceLevel.FRESHER.wire,
    val targetRoleId: String = "software_engineer",
    val preferredLanguage: String = LanguageOption.ENGLISH.wire,
    val consentSaveTranscripts: Boolean = true,
    val enableCameraPresence: Boolean = true,
    val accountStatus: String = "active",
    val totalInterviews: Long = 0L,
    val averageScore: Double = 0.0,
    val technicalAverage: Double = 0.0,
    val communicationAverage: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InterviewRole(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = RoleCategory.TECHNICAL.wire,
    val description: String = "",
    val iconKey: String = "code",
    val active: Boolean = true,
    val questionCount: Long = 0L,
    val createdBy: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BankQuestion(
    @DocumentId val id: String = "",
    val roleId: String = "",
    val difficulty: String = DifficultyLevel.INTERMEDIATE.wire,
    val questionType: String = QuestionType.TECHNICAL.wire,
    val promptText: String = "",
    val expectedAnswer: String = "",
    val keyConcepts: List<String> = emptyList(),
    val language: String = LanguageOption.ENGLISH.wire,
    val contentHash: String = "",
    val active: Boolean = true,
    val createdBy: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InterviewSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roleId: String = "",
    val roleTitle: String = "",
    val difficulty: String = DifficultyLevel.INTERMEDIATE.wire,
    val category: String = RoleCategory.TECHNICAL.wire,
    val companyFocus: String = "",
    val language: String = LanguageOption.ENGLISH.wire,
    val status: String = "in_progress",
    val questionCount: Long = 10L,
    val currentIndex: Long = 0L,
    val overallScore: Long = 0L,
    val technicalScore: Long = 0L,
    val communicationScore: Long = 0L,
    val relevanceScore: Long = 0L,
    val completenessScore: Long = 0L,
    val clarityScore: Long = 0L,
    val avgWpm: Long = 0L,
    val totalFillerWords: Long = 0L,
    val longPauseCount: Long = 0L,
    val avgEyeContactRatio: Double = 0.0,
    val faceVisibilityRatio: Double = 0.0,
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val recommendations: List<String> = emptyList(),
    val transcriptSaved: Boolean = true,
    @ServerTimestamp val startedAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuestionAnswerRecord(
    @DocumentId val id: String = "",
    val questionId: String = "",
    val questionNumber: Long = 1L,
    val questionPrompt: String = "",
    val questionType: String = QuestionType.TECHNICAL.wire,
    val userAnswer: String = "",
    val expectedAnswer: String = "",
    val improvedAnswer: String = "",
    val skipped: Boolean = false,
    val score: Long = 0L,
    val relevanceScore: Long = 0L,
    val technicalScore: Long = 0L,
    val keywordCoverageScore: Long = 0L,
    val completenessScore: Long = 0L,
    val communicationScore: Long = 0L,
    val clarityScore: Long = 0L,
    val structureScore: Long = 0L,
    val speechConfidenceScore: Long = 0L,
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val missingConcepts: List<String> = emptyList(),
    val durationSeconds: Long = 0L,
    val wpm: Long = 0L,
    val fillerCount: Long = 0L,
    val pauseCount: Long = 0L,
    val eyeContactRatio: Double = 0.0,
    val evaluationSource: String = EvaluationSource.AI_GEMINI.wire,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SessionQuestion(
    val id: String,
    val roleId: String,
    val difficulty: DifficultyLevel,
    val questionType: QuestionType,
    val promptText: String,
    val expectedAnswer: String,
    val keyConcepts: List<String>,
    val sourceLabel: String
)

data class SpeechMetrics(
    val durationSeconds: Int = 0,
    val wordCount: Int = 0,
    val wpm: Int = 0,
    val fillerCount: Int = 0,
    val detectedFillers: List<String> = emptyList(),
    val longPauseCount: Int = 0,
    val clarityLabel: String = "Ready"
)

data class CameraPresenceMetrics(
    val active: Boolean = false,
    val faceDetected: Boolean = false,
    val faceVisibilityRatio: Double = 0.0,
    val eyeContactRatio: Double = 0.0,
    val headStabilityLabel: String = "Camera off"
)

data class QuestionEvaluation(
    val score: Int,
    val relevanceScore: Int,
    val technicalScore: Int,
    val keywordCoverageScore: Int,
    val completenessScore: Int,
    val communicationScore: Int,
    val clarityScore: Int,
    val structureScore: Int,
    val speechConfidenceScore: Int,
    val expectedAnswer: String,
    val improvedAnswer: String,
    val strengths: List<String>,
    val weaknesses: List<String>,
    val missingConcepts: List<String>,
    val source: EvaluationSource
)

data class SessionSummaryEvaluation(
    val overallScore: Int,
    val technicalScore: Int,
    val communicationScore: Int,
    val relevanceScore: Int,
    val completenessScore: Int,
    val clarityScore: Int,
    val strengths: List<String>,
    val weaknesses: List<String>,
    val recommendations: List<String>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
