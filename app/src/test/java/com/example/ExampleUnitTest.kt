package com.example

import com.example.ai.AiCoachService
import com.example.data.model.DefaultCatalog
import com.example.data.model.DifficultyLevel
import com.example.data.model.EvaluationSource
import com.example.data.model.QuestionType
import com.example.data.model.RoleCategory
import com.example.data.model.SessionQuestion
import com.example.data.model.SpeechMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun defaultCatalog_containsAll19RolesAnd10DistinctQuestions() {
        val roles = DefaultCatalog.defaultRoles
        assertTrue(roles.size >= 19)
        assertTrue(roles.any { it.id == "python_dev" && it.category == RoleCategory.TECHNICAL.wire })
        assertTrue(roles.any { it.id == "hr_interview" && it.category == RoleCategory.NON_TECHNICAL.wire })

        val pythonRole = roles.first { it.id == "python_dev" }
        val q10 = DefaultCatalog.getFallbackQuestions(
            role = pythonRole,
            difficulty = DifficultyLevel.INTERMEDIATE,
            count = 10
        )
        assertEquals(10, q10.size)
        assertEquals(10, q10.map { it.promptText }.distinct().size)
    }

    @Test
    fun defaultCatalog_computeContentHashIsDeterministic() {
        val h1 = DefaultCatalog.computeContentHash("python_dev", "intermediate", "Explain GIL in Python.")
        val h2 = DefaultCatalog.computeContentHash("python_dev", "intermediate", "  explain gil in python. ")
        val h3 = DefaultCatalog.computeContentHash("java_dev", "intermediate", "Explain GIL in Python.")
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
        assertTrue(h1.length >= 16)
    }

    @Test
    fun deterministicFallbackEvaluation_scoresConceptCoverage() {
        val service = AiCoachService()
        val question = SessionQuestion(
            id = "q_test",
            roleId = "backend_dev",
            difficulty = DifficultyLevel.INTERMEDIATE,
            questionType = QuestionType.TECHNICAL,
            promptText = "How do you prevent race conditions in distributed payment writes?",
            expectedAnswer = "Use idempotency keys, database unique constraints, and optimistic locking.",
            keyConcepts = listOf("idempotency", "unique constraint", "optimistic locking"),
            sourceLabel = "Test"
        )
        val eval = service.buildDeterministicFallbackEvaluation(
            question = question,
            userAnswer = "We enforce idempotency keys on every retry, apply a unique constraint on transaction IDs, and guard balance updates with optimistic locking.",
            speech = SpeechMetrics(durationSeconds = 40, wordCount = 22, wpm = 130, fillerCount = 0)
        )
        assertEquals(EvaluationSource.FALLBACK_RUBRIC, eval.source)
        assertTrue(eval.score >= 70)
        assertTrue(eval.missingConcepts.isEmpty())
    }
}
