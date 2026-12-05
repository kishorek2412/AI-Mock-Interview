package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiCoachService
import com.example.data.model.CameraPresenceMetrics
import com.example.data.model.DefaultCatalog
import com.example.data.model.DifficultyLevel
import com.example.data.model.EvaluationSource
import com.example.data.model.ExperienceLevel
import com.example.data.model.InterviewRole
import com.example.data.model.InterviewSession
import com.example.data.model.LanguageOption
import com.example.data.model.QuestionAnswerRecord
import com.example.data.model.QuestionEvaluation
import com.example.data.model.SessionQuestion
import com.example.data.model.SpeechMetrics
import com.example.data.repository.CatalogRepository
import com.example.data.repository.InterviewRepository
import com.example.data.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SessionPhase {
    IDLE,
    PREPARING_QUESTIONS,
    ACTIVE_QUESTION,
    EVALUATING_ANSWER,
    FINALIZING_REPORT,
    COMPLETED,
    ERROR
}

data class ActiveSessionUiState(
    val phase: SessionPhase = SessionPhase.IDLE,
    val sessionId: String? = null,
    val role: InterviewRole? = null,
    val difficulty: DifficultyLevel = DifficultyLevel.INTERMEDIATE,
    val companyFocus: String = "",
    val language: LanguageOption = LanguageOption.ENGLISH,
    val saveTranscriptConsent: Boolean = true,
    val useCameraPresence: Boolean = true,
    val questions: List<SessionQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val draftAnswer: String = "",
    val remainingSeconds: Int = 120,
    val totalQuestionSeconds: Int = 120,
    val evaluatedRecords: List<QuestionAnswerRecord> = emptyList(),
    val lastEvaluationFeedback: QuestionEvaluation? = null,
    val aiNotice: String? = null,
    val errorMessage: String? = null
) {
    val currentQuestion: SessionQuestion?
        get() = questions.getOrNull(currentIndex)
}

class InterviewSessionViewModel(
    private val currentUserId: String,
    private val catalogRepository: CatalogRepository,
    private val interviewRepository: InterviewRepository,
    private val profileRepository: ProfileRepository,
    private val aiCoachService: AiCoachService = AiCoachService()
) : ViewModel() {

    private val _state = MutableStateFlow(ActiveSessionUiState())
    val state: StateFlow<ActiveSessionUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private val recentSessionIds = mutableSetOf<String>()

    fun resetSession() {
        timerJob?.cancel()
        _state.value = ActiveSessionUiState()
    }

    fun updateDraftAnswer(text: String) {
        _state.value = _state.value.copy(draftAnswer = text)
    }

    fun dismissNotice() {
        _state.value = _state.value.copy(aiNotice = null)
    }

    fun startSession(
        role: InterviewRole,
        difficulty: DifficultyLevel,
        experienceLevel: ExperienceLevel,
        companyFocus: String,
        language: LanguageOption,
        useAiGeneration: Boolean,
        saveTranscriptConsent: Boolean,
        useCameraPresence: Boolean,
        timerSeconds: Int,
        priorSessions: List<InterviewSession>
    ) {
        timerJob?.cancel()
        val effectiveTimer = timerSeconds.coerceIn(60, 300)
        _state.value = ActiveSessionUiState(
            phase = SessionPhase.PREPARING_QUESTIONS,
            role = role,
            difficulty = difficulty,
            companyFocus = companyFocus.trim(),
            language = language,
            saveTranscriptConsent = saveTranscriptConsent,
            useCameraPresence = useCameraPresence,
            remainingSeconds = effectiveTimer,
            totalQuestionSeconds = effectiveTimer
        )

        viewModelScope.launch {
            try {
                val remoteBank = catalogRepository.fetchQuestionsForRoleAndDifficulty(role.id, difficulty)
                val remoteSessionQuestions = remoteBank.filterNot { it.id in recentSessionIds }.map { bq ->
                    SessionQuestion(
                        id = bq.id,
                        roleId = bq.roleId,
                        difficulty = difficulty,
                        questionType = com.example.data.model.QuestionType.fromWire(bq.questionType),
                        promptText = bq.promptText,
                        expectedAnswer = bq.expectedAnswer,
                        keyConcepts = bq.keyConcepts,
                        sourceLabel = "Question Bank"
                    )
                }

                val recentWeakAreas = priorSessions
                    .filter { it.status == "completed" }
                    .take(3)
                    .flatMap { it.weaknesses }
                    .distinct()

                var notice: String? = null
                val chosenQuestions = mutableListOf<SessionQuestion>()

                if (useAiGeneration) {
                    val aiResult = aiCoachService.generateSessionQuestions(
                        role = role,
                        difficulty = difficulty,
                        experienceLevel = experienceLevel,
                        companyFocus = companyFocus,
                        language = language,
                        recentWeakAreas = recentWeakAreas,
                        excludedPrompts = remoteSessionQuestions.take(5).map { it.promptText },
                        count = 10
                    )
                    aiResult.onSuccess { list ->
                        chosenQuestions.addAll(list)
                    }.onFailure { err ->
                        notice = "AI question generation unavailable (${err.localizedMessage ?: "network/App Check"}). Loaded curated question bank fallback."
                    }
                }

                // Fill up to 10 distinct questions without duplicates using remote bank + starter bank
                val seenPrompts = chosenQuestions.map { it.promptText.lowercase() }.toMutableSet()
                remoteSessionQuestions.forEach { q ->
                    if (chosenQuestions.size < 10 && seenPrompts.add(q.promptText.lowercase())) {
                        chosenQuestions.add(q)
                    }
                }
                if (chosenQuestions.size < 10) {
                    val fallback = DefaultCatalog.getFallbackQuestions(
                        role = role,
                        difficulty = difficulty,
                        count = 10,
                        excludeIds = recentSessionIds
                    )
                    fallback.forEach { q ->
                        if (chosenQuestions.size < 10 && seenPrompts.add(q.promptText.lowercase())) {
                            chosenQuestions.add(q)
                        }
                    }
                }

                val finalQuestions = chosenQuestions.take(10)
                finalQuestions.forEach { recentSessionIds.add(it.id) }

                val createRes = interviewRepository.createInterviewSession(
                    role = role,
                    difficulty = difficulty,
                    companyFocus = companyFocus,
                    language = language,
                    questionCount = finalQuestions.size,
                    transcriptSaved = saveTranscriptConsent
                )

                createRes.onSuccess { sessionId ->
                    _state.value = _state.value.copy(
                        phase = SessionPhase.ACTIVE_QUESTION,
                        sessionId = sessionId,
                        questions = finalQuestions,
                        currentIndex = 0,
                        draftAnswer = "",
                        remainingSeconds = effectiveTimer,
                        aiNotice = notice
                    )
                    startCountdownTimer()
                }.onFailure { err ->
                    _state.value = _state.value.copy(
                        phase = SessionPhase.ERROR,
                        errorMessage = err.localizedMessage ?: "Failed to create interview session."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    phase = SessionPhase.ERROR,
                    errorMessage = e.localizedMessage ?: "Unable to prepare interview."
                )
            }
        }
    }

    private fun startCountdownTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_state.value.phase == SessionPhase.ACTIVE_QUESTION && _state.value.remainingSeconds > 0) {
                delay(1000L)
                if (_state.value.phase == SessionPhase.ACTIVE_QUESTION) {
                    val next = (_state.value.remainingSeconds - 1).coerceAtLeast(0)
                    _state.value = _state.value.copy(remainingSeconds = next)
                }
            }
        }
    }

    fun submitAnswer(
        answerText: String,
        speech: SpeechMetrics,
        camera: CameraPresenceMetrics,
        skipped: Boolean,
        finishImmediatelyAfter: Boolean = false
    ) {
        val current = _state.value
        val question = current.currentQuestion ?: return
        val sessionId = current.sessionId ?: return
        val role = current.role ?: return

        timerJob?.cancel()
        _state.value = current.copy(phase = SessionPhase.EVALUATING_ANSWER)

        viewModelScope.launch {
            try {
                val cleanAnswer = answerText.trim()
                val isEffectivelySkipped = skipped || cleanAnswer.isBlank()
                var notice = current.aiNotice

                val evaluation: QuestionEvaluation = if (isEffectivelySkipped) {
                    QuestionEvaluation(
                        score = 0,
                        relevanceScore = 0,
                        technicalScore = 0,
                        keywordCoverageScore = 0,
                        completenessScore = 0,
                        communicationScore = 0,
                        clarityScore = 0,
                        structureScore = 0,
                        speechConfidenceScore = 0,
                        expectedAnswer = question.expectedAnswer,
                        improvedAnswer = question.expectedAnswer,
                        strengths = emptyList(),
                        weaknesses = listOf("Question was skipped."),
                        missingConcepts = question.keyConcepts,
                        source = EvaluationSource.SKIPPED
                    )
                } else {
                    val aiRes = aiCoachService.evaluateAnswer(
                        roleTitle = role.title,
                        difficulty = current.difficulty,
                        question = question,
                        userAnswer = cleanAnswer,
                        speech = speech,
                        eyeContactRatio = camera.eyeContactRatio
                    )
                    aiRes.getOrElse { err ->
                        notice = "Gemini evaluation unavailable (${err.localizedMessage ?: "offline"}). Used clearly labeled fallback rubric for Q${current.currentIndex + 1}."
                        aiCoachService.buildDeterministicFallbackEvaluation(question, cleanAnswer, speech)
                    }
                }

                val qNumber = current.currentIndex + 1
                val saveRes = interviewRepository.saveQuestionAnswer(
                    interviewId = sessionId,
                    questionNumber = qNumber,
                    question = question,
                    rawAnswer = cleanAnswer,
                    saveTranscriptConsent = current.saveTranscriptConsent,
                    skipped = isEffectivelySkipped,
                    evaluation = evaluation,
                    speech = speech,
                    eyeContactRatio = camera.eyeContactRatio
                )

                if (saveRes.isFailure) {
                    _state.value = current.copy(
                        phase = SessionPhase.ACTIVE_QUESTION,
                        aiNotice = "Failed to save answer: ${saveRes.exceptionOrNull()?.localizedMessage}"
                    )
                    startCountdownTimer()
                    return@launch
                }

                val newRecord = QuestionAnswerRecord(
                    id = "q_$qNumber",
                    questionId = question.id,
                    questionNumber = qNumber.toLong(),
                    questionPrompt = question.promptText,
                    questionType = question.questionType.wire,
                    userAnswer = if (isEffectivelySkipped) "" else if (current.saveTranscriptConsent) cleanAnswer else "[Transcript omitted]",
                    expectedAnswer = evaluation.expectedAnswer,
                    improvedAnswer = evaluation.improvedAnswer,
                    skipped = isEffectivelySkipped,
                    score = evaluation.score.toLong(),
                    relevanceScore = evaluation.relevanceScore.toLong(),
                    technicalScore = evaluation.technicalScore.toLong(),
                    keywordCoverageScore = evaluation.keywordCoverageScore.toLong(),
                    completenessScore = evaluation.completenessScore.toLong(),
                    communicationScore = evaluation.communicationScore.toLong(),
                    clarityScore = evaluation.clarityScore.toLong(),
                    structureScore = evaluation.structureScore.toLong(),
                    speechConfidenceScore = evaluation.speechConfidenceScore.toLong(),
                    strengths = evaluation.strengths,
                    weaknesses = evaluation.weaknesses,
                    missingConcepts = evaluation.missingConcepts,
                    durationSeconds = speech.durationSeconds.toLong(),
                    wpm = speech.wpm.toLong(),
                    fillerCount = speech.fillerCount.toLong(),
                    pauseCount = speech.longPauseCount.toLong(),
                    eyeContactRatio = camera.eyeContactRatio,
                    evaluationSource = evaluation.source.wire
                )

                val updatedRecords = current.evaluatedRecords + newRecord
                val nextIndex = current.currentIndex + 1

                if (finishImmediatelyAfter || nextIndex >= current.questions.size) {
                    finalizeSession(
                        sessionId = sessionId,
                        role = role,
                        difficulty = current.difficulty,
                        records = updatedRecords,
                        camera = camera,
                        notice = notice
                    )
                } else {
                    _state.value = _state.value.copy(
                        phase = SessionPhase.ACTIVE_QUESTION,
                        currentIndex = nextIndex,
                        draftAnswer = "",
                        remainingSeconds = current.totalQuestionSeconds,
                        evaluatedRecords = updatedRecords,
                        lastEvaluationFeedback = evaluation,
                        aiNotice = notice
                    )
                    startCountdownTimer()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = current.copy(
                    phase = SessionPhase.ACTIVE_QUESTION,
                    aiNotice = e.localizedMessage ?: "Error evaluating answer."
                )
                startCountdownTimer()
            }
        }
    }

    private suspend fun finalizeSession(
        sessionId: String,
        role: InterviewRole,
        difficulty: DifficultyLevel,
        records: List<QuestionAnswerRecord>,
        camera: CameraPresenceMetrics,
        notice: String?
    ) {
        _state.value = _state.value.copy(
            phase = SessionPhase.FINALIZING_REPORT,
            evaluatedRecords = records,
            aiNotice = notice
        )

        val summary = aiCoachService.generateSessionSummary(
            roleTitle = role.title,
            difficulty = difficulty,
            answers = records
        )

        val spoken = records.filter { it.wpm > 0 }
        val avgWpm = if (spoken.isEmpty()) 0 else spoken.map { it.wpm.toInt() }.average().toInt()
        val totalFillers = records.sumOf { it.fillerCount.toInt() }
        val totalPauses = records.sumOf { it.pauseCount.toInt() }
        val avgEye = if (records.isEmpty()) camera.eyeContactRatio else records.map { it.eyeContactRatio }.average()

        interviewRepository.completeInterviewSession(
            interviewId = sessionId,
            summary = summary,
            avgWpm = avgWpm,
            totalFillers = totalFillers,
            totalPauses = totalPauses,
            avgEyeContactRatio = avgEye,
            faceVisibilityRatio = camera.faceVisibilityRatio,
            answeredCount = records.size
        )

        _state.value = _state.value.copy(
            phase = SessionPhase.COMPLETED,
            evaluatedRecords = records
        )
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
