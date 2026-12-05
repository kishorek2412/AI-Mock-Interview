package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BankQuestion
import com.example.data.model.DifficultyLevel
import com.example.data.model.InterviewRole
import com.example.data.model.LanguageOption
import com.example.data.model.QuestionJsonCodec
import com.example.data.model.QuestionType
import com.example.data.model.RoleCategory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.CatalogRepository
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

private const val TAG = "AdminVM"

class AdminViewModel(
    private val currentUserId: String,
    private val catalogRepository: CatalogRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    val allRolesState: StateFlow<UiState<List<InterviewRole>>> =
        catalogRepository.observeAllRolesForAdmin(currentUserId)
            .map<List<InterviewRole>, UiState<List<InterviewRole>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Admin roles error", root)
                emit(UiState.Error(root.message ?: "Failed to load roles"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val questionsState: StateFlow<UiState<List<BankQuestion>>> =
        catalogRepository.observeQuestions(currentUserId)
            .map<List<BankQuestion>, UiState<List<BankQuestion>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Admin questions error", root)
                emit(UiState.Error(root.message ?: "Failed to load questions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    private val _usersState = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Loading)
    val usersState: StateFlow<UiState<List<UserProfile>>> = _usersState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshUsers()
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun setError(message: String) {
        _statusMessage.value = message
    }

    fun refreshUsers() {
        viewModelScope.launch {
            _usersState.value = UiState.Loading
            val res = profileRepository.listAllUsersForAdmin()
            res.onSuccess { _usersState.value = UiState.Success(it) }
                .onFailure { _usersState.value = UiState.Error(it.localizedMessage ?: "Failed to load users") }
        }
    }

    fun toggleUserStatus(user: UserProfile) {
        viewModelScope.launch {
            val next = if (user.accountStatus == "active") "suspended" else "active"
            val res = profileRepository.setAccountStatusByAdmin(user.userId, next)
            _statusMessage.value = if (res.isSuccess) {
                refreshUsers()
                "Updated ${user.displayName} to $next."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update user status."
            }
        }
    }

    fun saveRole(
        existingRoleId: String?,
        title: String,
        category: RoleCategory,
        description: String,
        active: Boolean
    ) {
        viewModelScope.launch {
            val res = catalogRepository.saveRole(
                existingRoleId = existingRoleId,
                title = title,
                category = category,
                description = description,
                active = active
            )
            _statusMessage.value = if (res.isSuccess) {
                "Role saved."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save role."
            }
        }
    }

    fun deleteRole(roleId: String) {
        viewModelScope.launch {
            val res = catalogRepository.deleteRole(roleId)
            _statusMessage.value = if (res.isSuccess) "Role deleted." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveQuestion(
        existingId: String?,
        roleId: String,
        difficulty: DifficultyLevel,
        questionType: QuestionType,
        promptText: String,
        expectedAnswer: String,
        conceptsCsv: String,
        language: LanguageOption
    ) {
        viewModelScope.launch {
            val concepts = conceptsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val res = catalogRepository.saveQuestion(
                existingQuestionId = existingId,
                roleId = roleId,
                difficulty = difficulty,
                questionType = questionType,
                promptText = promptText,
                expectedAnswer = expectedAnswer,
                keyConcepts = concepts,
                language = language
            )
            _statusMessage.value = if (res.isSuccess) {
                "Question saved to cloud bank."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save question."
            }
        }
    }

    fun deleteQuestion(questionId: String) {
        viewModelScope.launch {
            val res = catalogRepository.deleteQuestion(questionId)
            _statusMessage.value = if (res.isSuccess) "Question deleted." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun importQuestionsFromJson(rawJson: String, currentQuestions: List<BankQuestion>) {
        viewModelScope.launch {
            try {
                val drafts = QuestionJsonCodec.parseQuestionsJson(rawJson)
                if (drafts.isEmpty()) {
                    _statusMessage.value = "No valid questions found in JSON file."
                    return@launch
                }
                val existingHashes = currentQuestions.map { it.contentHash }.toSet()
                val res = catalogRepository.importQuestionsBatch(drafts, existingHashes)
                res.onSuccess { (imported, skipped) ->
                    _statusMessage.value = "Imported $imported questions ($skipped duplicates skipped)."
                }.onFailure { e ->
                    _statusMessage.value = e.localizedMessage ?: "Import failed."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = "Invalid JSON format: ${e.localizedMessage}"
            }
        }
    }

    fun exportQuestionsToJson(questions: List<BankQuestion>): String =
        QuestionJsonCodec.exportQuestionsJson(questions)
}
