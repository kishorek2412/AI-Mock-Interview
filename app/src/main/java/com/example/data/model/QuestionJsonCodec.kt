package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

data class ImportedQuestionDraft(
    val roleId: String,
    val difficulty: DifficultyLevel,
    val questionType: QuestionType,
    val promptText: String,
    val expectedAnswer: String,
    val keyConcepts: List<String>,
    val language: LanguageOption,
    val contentHash: String
)

object QuestionJsonCodec {

    fun parseQuestionsJson(rawJson: String): List<ImportedQuestionDraft> {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val obj = JSONObject(trimmed)
            obj.getJSONArray("questions")
        }

        val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")
        val drafts = mutableListOf<ImportedQuestionDraft>()
        val maxEntries = minOf(array.length(), 10_000)
        for (i in 0 until maxEntries) {
            val item = array.getJSONObject(i)
            val roleId = item.optString("roleId", "").trim()
            val promptText = item.optString("promptText", "").trim()
            val expectedAnswer = item.optString("expectedAnswer", "").trim()
            if (roleId.isBlank() || roleId.length > 64 || !validIdRegex.matches(roleId) ||
                promptText.length < 10 || expectedAnswer.length < 10
            ) {
                continue
            }
            val difficulty = DifficultyLevel.fromWire(item.optString("difficulty", "intermediate"))
            val questionType = QuestionType.fromWire(item.optString("questionType", "technical"))
            val language = LanguageOption.fromWire(item.optString("language", "en-US"))
            val conceptsJson = item.optJSONArray("keyConcepts")
            val concepts = mutableListOf<String>()
            if (conceptsJson != null) {
                for (j in 0 until minOf(conceptsJson.length(), 15)) {
                    val c = conceptsJson.optString(j, "").trim()
                    if (c.isNotBlank()) concepts.add(c.take(100))
                }
            }
            val contentHash = DefaultCatalog.computeContentHash(roleId, difficulty.wire, promptText)
            drafts.add(
                ImportedQuestionDraft(
                    roleId = roleId.take(64),
                    difficulty = difficulty,
                    questionType = questionType,
                    promptText = promptText.take(1500),
                    expectedAnswer = expectedAnswer.take(3000),
                    keyConcepts = concepts,
                    language = language,
                    contentHash = contentHash
                )
            )
        }
        return drafts.distinctBy { it.contentHash }
    }

    fun exportQuestionsJson(questions: List<BankQuestion>): String {
        val arr = JSONArray()
        questions.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("roleId", q.roleId)
                    put("difficulty", q.difficulty)
                    put("questionType", q.questionType)
                    put("promptText", q.promptText)
                    put("expectedAnswer", q.expectedAnswer)
                    put("keyConcepts", JSONArray(q.keyConcepts))
                    put("language", q.language)
                    put("contentHash", q.contentHash)
                }
            )
        }
        return JSONObject().apply {
            put("version", 1)
            put("count", questions.size)
            put("questions", arr)
        }.toString(2)
    }
}
