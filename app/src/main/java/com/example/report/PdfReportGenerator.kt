package com.example.report

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.InterviewSession
import com.example.data.model.QuestionAnswerRecord
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun generateAndShareReport(
        context: Context,
        candidateName: String,
        session: InterviewSession,
        answers: List<QuestionAnswerRecord>
    ): Result<Intent> {
        return try {
            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            val contentWidth = pageWidth - margin * 2

            val titlePaint = Paint().apply {
                color = Color.parseColor("#1E1B4B")
                textSize = 20f
                isFakeBoldText = true
            }
            val headingPaint = Paint().apply {
                color = Color.parseColor("#4F46E5")
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#475569")
                textSize = 9.5f
            }
            val accentBarPaint = Paint().apply {
                color = Color.parseColor("#4F46E5")
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = 48f

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawWrapped(text: String, paint: Paint, indent: Float = 0f, lineSpacing: Float = 14f) {
                val words = text.split(Regex("\\s+"))
                val maxW = contentWidth - indent
                val line = StringBuilder()
                for (w in words) {
                    val candidate = if (line.isEmpty()) w else "${line} $w"
                    if (paint.measureText(candidate) > maxW) {
                        ensureSpace(lineSpacing + 4f)
                        canvas.drawText(line.toString(), margin + indent, y, paint)
                        y += lineSpacing
                        line.clear()
                        line.append(w)
                    } else {
                        if (line.isNotEmpty()) line.append(' ')
                        line.append(w)
                    }
                }
                if (line.isNotEmpty()) {
                    ensureSpace(lineSpacing + 4f)
                    canvas.drawText(line.toString(), margin + indent, y, paint)
                    y += lineSpacing
                }
            }

            // Header
            canvas.drawRect(margin, y - 16f, margin + 6f, y + 26f, accentBarPaint)
            canvas.drawText("PrepPulse AI — Interview Performance Report", margin + 14f, y, titlePaint)
            y += 18f
            val dateStr = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US)
                .format(session.completedAt?.toDate() ?: Date())
            canvas.drawText("Candidate: $candidateName | Role: ${session.roleTitle} (${session.difficulty}) | $dateStr", margin + 14f, y, mutedPaint)
            y += 28f

            // Overall KPIs
            canvas.drawText("OVERALL PERFORMANCE SUMMARY", margin, y, headingPaint)
            y += 18f
            drawWrapped(
                "Overall Score: ${session.overallScore}/100  |  Technical: ${session.technicalScore}/100  |  Communication: ${session.communicationScore}/100  |  Relevance: ${session.relevanceScore}/100  |  Completeness: ${session.completenessScore}/100",
                bodyPaint
            )
            y += 6f
            drawWrapped(
                "Speech Telemetry: Avg ${session.avgWpm} WPM • ${session.totalFillerWords} filler words • ${session.longPauseCount} long pauses (>2.5s)",
                mutedPaint
            )
            drawWrapped(
                "Visual Presence Indicators (approximate framing & gaze angle, NOT psychological assessment): Face visibility ${(session.faceVisibilityRatio * 100).toInt()}% • Eye-contact framing ${(session.avgEyeContactRatio * 100).toInt()}%",
                mutedPaint
            )
            y += 12f

            if (session.strengths.isNotEmpty()) {
                ensureSpace(32f)
                canvas.drawText("KEY STRENGTHS", margin, y, headingPaint)
                y += 16f
                session.strengths.forEach { drawWrapped("• $it", bodyPaint, indent = 8f) }
                y += 8f
            }

            if (session.weaknesses.isNotEmpty()) {
                ensureSpace(32f)
                canvas.drawText("AREAS FOR IMPROVEMENT", margin, y, headingPaint)
                y += 16f
                session.weaknesses.forEach { drawWrapped("• $it", bodyPaint, indent = 8f) }
                y += 8f
            }

            if (session.recommendations.isNotEmpty()) {
                ensureSpace(32f)
                canvas.drawText("ACTIONABLE RECOMMENDATIONS", margin, y, headingPaint)
                y += 16f
                session.recommendations.forEach { drawWrapped("• $it", bodyPaint, indent = 8f) }
                y += 12f
            }

            // Question Breakdown
            ensureSpace(36f)
            canvas.drawText("QUESTION-BY-QUESTION ANALYSIS (${answers.size} Questions)", margin, y, headingPaint)
            y += 18f

            answers.forEach { ans ->
                ensureSpace(70f)
                val statusTag = if (ans.skipped) "SKIPPED" else "Score: ${ans.score}/100 (${ans.evaluationSource})"
                drawWrapped("Q${ans.questionNumber}. ${ans.questionPrompt}", bodyPaint)
                drawWrapped("$statusTag • Tech ${ans.technicalScore} • Comm ${ans.communicationScore} • WPM ${ans.wpm}", mutedPaint, indent = 8f)
                if (ans.userAnswer.isNotBlank()) {
                    drawWrapped("Your Answer: ${ans.userAnswer}", bodyPaint, indent = 8f)
                }
                drawWrapped("Expected Benchmark: ${ans.expectedAnswer}", mutedPaint, indent = 8f)
                if (ans.missingConcepts.isNotEmpty()) {
                    drawWrapped("Missing Concepts: ${ans.missingConcepts.joinToString(", ")}", mutedPaint, indent = 8f)
                }
                drawWrapped("Suggested Improved Answer: ${ans.improvedAnswer}", bodyPaint, indent = 8f)
                y += 10f
            }

            ensureSpace(26f)
            y += 6f
            canvas.drawText("PrepPulse AI • Created by Kishore & Team", margin, y, mutedPaint)

            pdf.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            reportsDir.listFiles()?.forEach { oldFile ->
                if (oldFile.isFile && oldFile.name.endsWith(".pdf")) {
                    oldFile.delete()
                }
            }
            val safeRole = session.roleId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "session" }
            val safeSessionId = session.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(12).ifBlank { "report" }
            val file = File(reportsDir, "PrepPulse_${safeRole}_${safeSessionId}.pdf")
            check(file.canonicalPath.startsWith(reportsDir.canonicalPath + File.separator)) {
                "Invalid report output path."
            }
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "PrepPulse AI Interview Report — ${session.roleTitle}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(Intent.createChooser(shareIntent, "Share or Save Interview PDF Report"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
