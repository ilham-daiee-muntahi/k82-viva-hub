package com.k82.vivahub.data

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.k82.vivahub.model.HighlightSpan
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.VivaQuestion
import java.text.DateFormat
import java.util.Date

data class DigestItemEntry(
    val question: VivaQuestion,
    val bookmarked: Boolean,
    val note: String,
    val highlights: List<HighlightSpan>
)

object DigestExporter {

    fun buildDigestMarkdown(
        title: String,
        entries: List<DigestItemEntry>,
        includeFullAnswers: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append("# ").append(title).append('\n')
        sb.append("_Exported ").append(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()))
            .append(" · ").append(entries.size).append(" item(s)_\n\n")

        val grouped = entries.groupBy { "${it.question.subject.title} — ${it.question.module}" }
        for ((groupTitle, list) in grouped) {
            sb.append("## ").append(groupTitle).append("\n\n")
            for (en in list) {
                val q = en.question
                sb.append("### ").append(q.id)
                if (en.bookmarked) sb.append(" [Bookmarked]")
                sb.append(" — ").append(q.question).append('\n')
                if (q.subtopic.isNotBlank()) {
                    sb.append('_').append(q.subtopic).append("_\n")
                }
                sb.append('\n')
                if (en.note.isNotBlank()) {
                    sb.append("**Note:** ").append(en.note.trim()).append("\n\n")
                }
                if (en.highlights.isNotEmpty()) {
                    sb.append("**Highlights:**\n")
                    for (hl in en.highlights) {
                        if (hl.snippet.isNotBlank()) {
                            sb.append("- [").append(hl.color.label).append("] ").append(hl.snippet.trim()).append('\n')
                        }
                    }
                    sb.append('\n')
                }
                if (includeFullAnswers && q.answerPoints.isNotEmpty()) {
                    sb.append("**Answer Points:**\n")
                    for (pt in q.answerPoints) {
                        sb.append("- ").append(pt).append('\n')
                    }
                    sb.append('\n')
                }
            }
        }
        return sb.toString()
    }

    fun printDigestPdf(
        context: Context,
        title: String,
        entries: List<DigestItemEntry>,
        includeFullAnswers: Boolean
    ) {
        val html = buildPrintHtml(title, entries, includeFullAnswers)
        val printWebView = WebView(context)
        printWebView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = view.createPrintDocumentAdapter(title)
                pm.print(title, adapter, PrintAttributes.Builder().build())
            }
        }
        printWebView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun printSingleQuestionPdf(context: Context, q: VivaQuestion, snapshot: StudyStateSnapshot) {
        val st = snapshot.stateFor(q.id)
        val entry = DigestItemEntry(
            question = q,
            bookmarked = st?.bookmarked == true,
            note = st?.note ?: "",
            highlights = snapshot.highlightsFor(q.id)
        )
        printDigestPdf(context, "${q.id} — ${q.subject.title}", listOf(entry), includeFullAnswers = true)
    }

    fun printBankSnapshotPdf(
        context: Context,
        title: String,
        questions: List<VivaQuestion>,
        snapshot: StudyStateSnapshot
    ) {
        val entries = questions.take(120).map { q ->
            val st = snapshot.stateFor(q.id)
            DigestItemEntry(
                question = q,
                bookmarked = st?.bookmarked == true,
                note = st?.note ?: "",
                highlights = snapshot.highlightsFor(q.id)
            )
        }
        printDigestPdf(context, title, entries, includeFullAnswers = true)
    }

    private fun buildPrintHtml(
        title: String,
        entries: List<DigestItemEntry>,
        includeFullAnswers: Boolean
    ): String {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val body = StringBuilder()
        body.append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
        body.append(
            """
            <style>
              body { font-family: sans-serif; color: #1a1c1e; margin: 18px; line-height: 1.45; font-size: 11pt; }
              h1 { font-size: 16pt; margin: 0 0 4px 0; }
              .meta { color: #5f6368; font-size: 9.5pt; margin-bottom: 14px; }
              h2 { font-size: 12.5pt; border-bottom: 1px solid #d0d7de; padding-bottom: 4px; margin-top: 18px; }
              .item { margin-bottom: 14px; page-break-inside: avoid; }
              .q { font-weight: 700; margin-bottom: 4px; }
              .note { background: #eef5ff; border-left: 3px solid #00658b; padding: 6px 10px; margin: 4px 0; }
              .hl { padding: 2px 6px; border-radius: 4px; display: inline-block; margin: 2px 4px 2px 0; font-size: 10pt; }
              .hl-yellow { background: #fff3b0; }
              .hl-green { background: #d4f8d4; }
              .hl-pink { background: #ffd6e7; }
              .hl-blue { background: #d2e8ff; }
              table { border-collapse: collapse; width: 100%; margin: 6px 0; font-size: 9.5pt; }
              th, td { border: 1px solid #cbd5e1; padding: 4px 6px; text-align: left; }
              th { background: #f1f5f9; }
            </style>
            """.trimIndent()
        )
        body.append("</head><body>")
        body.append("<h1>").append(esc(title)).append("</h1>")
        body.append("<div class='meta'>").append(entries.size).append(" item(s) · ")
            .append(esc(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()))).append("</div>")

        val grouped = entries.groupBy { "${it.question.subject.title} — ${it.question.module}" }
        for ((groupTitle, list) in grouped) {
            body.append("<h2>").append(esc(groupTitle)).append("</h2>")
            for (en in list) {
                val q = en.question
                body.append("<div class='item'>")
                body.append("<div class='q'>").append(esc(q.id)).append(" · ").append(esc(q.question)).append("</div>")
                if (en.note.isNotBlank()) {
                    body.append("<div class='note'><strong>Note:</strong> ").append(esc(en.note)).append("</div>")
                }
                if (en.highlights.isNotEmpty()) {
                    body.append("<div>")
                    for (hl in en.highlights) {
                        if (hl.snippet.isNotBlank()) {
                            body.append("<span class='hl hl-").append(hl.color.id).append("'>")
                                .append(esc(hl.snippet)).append("</span>")
                        }
                    }
                    body.append("</div>")
                }
                if (includeFullAnswers) {
                    if (q.answerHtml.isNotBlank()) {
                        body.append("<div class='ans'>").append(q.answerHtml).append("</div>")
                    } else if (q.answerPoints.isNotEmpty()) {
                        body.append("<ul>")
                        for (pt in q.answerPoints) {
                            body.append("<li>").append(esc(pt)).append("</li>")
                        }
                        body.append("</ul>")
                    }
                }
                body.append("</div>")
            }
        }
        body.append("</body></html>")
        return body.toString()
    }
}
