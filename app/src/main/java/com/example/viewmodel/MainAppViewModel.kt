package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocalUiSettings
import com.example.core.PreferencesStore
import com.example.data.model.ExperienceLevel
import com.example.data.model.InterviewRole
import com.example.data.model.InterviewSession
import com.example.data.model.LanguageOption
import com.example.data.model.QuestionAnswerRecord
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.CatalogRepository
import com.example.data.repository.InterviewRepository
import com.example.data.repository.ProfileRepository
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

private const val TAG = "MainAppVM"
private const val STOP_TIMEOUT_MS = 5_000L

data class DashboardKpis(
    val completedCount: Int = 0,
    val averageScore: Int = 0,
    val technicalScore: Int = 0,
    val communicationScore: Int = 0,
    val improvementDelta: Int = 0,
    val recentTrendScores: List<Pair<String, Int>> = emptyList(),
    val recommendedRoleId: String = "software_engineer",
    val recommendedReason: String = "Start with a Software Engineer baseline session."
)

class MainAppViewModel(
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val interviewRepository: InterviewRepository,
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = profileRepository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val rolesState: StateFlow<UiState<List<InterviewRole>>> = catalogRepository.observeRoles(currentUserId)
        .map<List<InterviewRole>, UiState<List<InterviewRole>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing roles", root)
            emit(UiState.Error(root.message ?: "Failed to load interview roles"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val interviewsState: StateFlow<UiState<List<InterviewSession>>> =
        interviewRepository.observeUserInterviews(currentUserId)
            .map<List<InterviewSession>, UiState<List<InterviewSession>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing interviews", root)
                emit(UiState.Error(root.message ?: "Failed to load interview history"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val localSettings: StateFlow<LocalUiSettings> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalUiSettings())

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _reportState =
        MutableStateFlow<UiState<Pair<InterviewSession, List<QuestionAnswerRecord>>?>>(UiState.Success(null))
    val reportState: StateFlow<UiState<Pair<InterviewSession, List<QuestionAnswerRecord>>?>> =
        _reportState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepository.ensureUserProfileExists(
                userId = currentUserId,
                displayName = userDisplayName,
                email = userEmail
            )
            _isAdmin.value = profileRepository.isCurrentUserAdmin()
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun computeDashboardKpis(
        sessions: List<InterviewSession>,
        profile: UserProfile?
    ): DashboardKpis {
        val completed = sessions.filter { it.status == "completed" }
        if (completed.isEmpty()) {
            val targetId = profile?.targetRoleId?.ifBlank { "software_engineer" } ?: "software_engineer"
            return DashboardKpis(
                recommendedRoleId = targetId,
                recommendedReason = "Take your first 10-question mock interview to unlock score trends."
            )
        }
        val avgOverall = completed.map { it.overallScore.toInt() }.average().toInt()
        val avgTech = completed.map { it.technicalScore.toInt() }.average().toInt()
        val avgComm = completed.map { it.communicationScore.toInt() }.average().toInt()

        val chronological = completed.reversed()
        val improvementDelta = if (chronological.size >= 2) {
            val split = (chronological.size / 2).coerceAtLeast(1)
            val olderAvg = chronological.take(split).map { it.overallScore }.average()
            val newerAvg = chronological.drop(split).map { it.overallScore }.average()
            (newerAvg - olderAvg).toInt()
        } else 0

        val trend = chronological.takeLast(7).mapIndexed { idx, s ->
            val label = s.roleTitle.split(" ").firstOrNull()?.take(6) ?: "S${idx + 1}"
            label to s.overallScore.toInt()
        }

        val lowestRole = completed.minByOrNull { it.overallScore }
        val recRoleId = when {
            avgComm + 8 < avgTech -> "hr_interview"
            lowestRole != null && lowestRole.overallScore < 75 -> lowestRole.roleId
            else -> profile?.targetRoleId?.ifBlank { "software_engineer" } ?: "software_engineer"
        }
        val recReason = when {
            avgComm + 8 < avgTech -> "Boost clarity & STAR storytelling with an HR Behavioral session."
            lowestRole != null && lowestRole.overallScore < 75 ->
                "Re-practice ${lowestRole.roleTitle} (last score: ${lowestRole.overallScore}/100)."
            else -> "Level up to Advanced difficulty to challenge your ${avgOverall}/100 streak."
        }

        return DashboardKpis(
            completedCount = completed.size,
            averageScore = avgOverall,
            technicalScore = avgTech,
            communicationScore = avgComm,
            improvementDelta = improvementDelta,
            recentTrendScores = trend,
            recommendedRoleId = recRoleId,
            recommendedReason = recReason
        )
    }

    fun updateProfileAndPrivacy(
        displayName: String,
        experienceLevel: ExperienceLevel,
        targetRoleId: String,
        preferredLanguage: LanguageOption,
        consentSaveTranscripts: Boolean,
        enableCameraPresence: Boolean
    ) {
        viewModelScope.launch {
            val result = profileRepository.updateProfilePreferences(
                userId = currentUserId,
                displayName = displayName,
                experienceLevel = experienceLevel,
                targetRoleId = targetRoleId,
                preferredLanguage = preferredLanguage,
                consentSaveTranscripts = consentSaveTranscripts,
                enableCameraPresence = enableCameraPresence
            )
            _bannerMessage.value = if (result.isSuccess) {
                "Profile & privacy preferences saved."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to save preferences."
            }
        }
    }

    fun updateAutoRead(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAutoReadQuestions(enabled)
        }
    }

    fun updateTimerSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesStore.setQuestionTimerSeconds(seconds)
        }
    }

    fun loadInterviewReport(interviewId: String) {
        viewModelScope.launch {
            _reportState.value = UiState.Loading
            val res = interviewRepository.getInterviewWithAnswers(currentUserId, interviewId)
            res.onSuccess { pair ->
                _reportState.value = UiState.Success(pair)
            }.onFailure { e ->
                _reportState.value = UiState.Error(e.localizedMessage ?: "Failed to load report")
            }
        }
    }

    fun deleteInterview(interviewId: String, remainingCompleted: List<InterviewSession>) {
        viewModelScope.launch {
            val res = interviewRepository.deleteInterviewSession(interviewId)
            if (res.isSuccess) {
                val filtered = remainingCompleted.filter { it.id != interviewId && it.status == "completed" }
                val avg = if (filtered.isEmpty()) 0.0 else filtered.map { it.overallScore }.average()
                val tech = if (filtered.isEmpty()) 0.0 else filtered.map { it.technicalScore }.average()
                val comm = if (filtered.isEmpty()) 0.0 else filtered.map { it.communicationScore }.average()
                profileRepository.updateAggregateStats(currentUserId, filtered.size, avg, tech, comm)
                _bannerMessage.value = "Interview deleted from history."
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Delete failed."
            }
        }
    }

    fun refreshProfileStats() {
        viewModelScope.launch {
            val completed = interviewRepository.listCompletedSessionsOnce(currentUserId)
            val avg = if (completed.isEmpty()) 0.0 else completed.map { it.overallScore }.average()
            val tech = if (completed.isEmpty()) 0.0 else completed.map { it.technicalScore }.average()
            val comm = if (completed.isEmpty()) 0.0 else completed.map { it.communicationScore }.average()
            profileRepository.updateAggregateStats(currentUserId, completed.size, avg, tech, comm)
        }
    }
}
