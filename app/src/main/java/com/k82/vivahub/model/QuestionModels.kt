package com.k82.vivahub.model

data class VariantItem(
    val source: String = "",
    val text: String = ""
)

data class SourceDetail(
    val source: String = "",
    val ref: String = ""
)

data class VivaQuestion(
    val id: String,
    val subject: Subject,
    val question: String,
    val module: String,
    val subtopic: String,
    val board: String = "",
    val paper: String = "",
    val regionScope: String = "",
    val examPart: String = "",
    val tags: List<String> = emptyList(),
    val sources: List<String> = emptyList(),
    val sourceDetails: List<SourceDetail> = emptyList(),
    val examiners: List<String> = emptyList(),
    val slideFiles: List<String> = emptyList(),
    val variants: List<VariantItem> = emptyList(),
    val crossQuestions: List<String> = emptyList(),
    val answerPoints: List<String> = emptyList(),
    val answerHtml: String = "",
    val refs: List<String> = emptyList(),
    val marks: List<String> = emptyList(),
    val cognitiveLevels: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val cardRefs: List<String> = emptyList(),
    val freqCount: Int = 1,
    val distinctSourceCount: Int = 1,
    val yieldScore: Int = 0
) {
    val searchBlob: String by lazy(LazyThreadSafetyMode.NONE) {
        buildString {
            append(id.lowercase()).append(' ')
            append(question.lowercase()).append(' ')
            append(module.lowercase()).append(' ')
            append(subtopic.lowercase()).append(' ')
            for (v in variants) append(v.text.lowercase()).append(' ')
            for (c in crossQuestions) append(c.lowercase()).append(' ')
            for (a in answerPoints) append(a.lowercase()).append(' ')
            if (answerHtml.isNotBlank()) {
                append(answerHtml.replace(Regex("<[^>]+>"), " ").lowercase()).append(' ')
            }
            for (sf in slideFiles) append(sf.lowercase()).append(' ')
            for (cr in cardRefs) append(cr.lowercase()).append(' ')
            for (sr in sources) append(sr.lowercase()).append(' ')
            for (ex in examiners) append(ex.lowercase()).append(' ')
            for (r in refs) append(r.lowercase()).append(' ')
        }
    }

    val hasVivaAnswer: Boolean
        get() = answerHtml.isNotBlank() || answerPoints.isNotEmpty()

    val maxMarkNumeric: Int by lazy(LazyThreadSafetyMode.NONE) {
        var best = 0
        for (m in marks) {
            Regex("\\d+").findAll(m).forEach { match ->
                val v = match.value.toIntOrNull() ?: 0
                if (v in 1..100 && v > best) best = v
            }
        }
        best
    }

    val divisionLabel: String
        get() = when {
            board == "B1" -> "Board I"
            board == "B2" -> "Board II"
            paper.isNotBlank() -> paper
            else -> ""
        }
}

data class AnatomyModuleRef(
    val board: String,
    val module: String,
    val file: String,
    val count: Int
)

data class BoardMeta(
    val label: String,
    val modules: List<String>,
    val moduleCounts: Map<String, Int>,
    val totalEntries: Int
)

data class SubjectSummaryManifest(
    val subject: Subject,
    val title: String,
    val totalEntries: Int,
    val modules: List<String>,
    val moduleFiles: Map<String, String>,
    val moduleCounts: Map<String, Int>,
    val anatomyBoards: Map<String, BoardMeta> = emptyMap(),
    val anatomyModules: List<AnatomyModuleRef> = emptyList(),
    val k80File: String = "",
    val soeFile: String = ""
)

data class K80OralItem(
    val slot: String = "",
    val question: String = "",
    val tool: String = "",
    val cognitive: String = "",
    val marks: String = "",
    val tags: List<String> = emptyList(),
    val itemId: String? = null
)

data class K80Practical(
    val dissection: String = "",
    val drawing: String = "",
    val pointing: String = "",
    val xray: String = "",
    val ctMri: String = "",
    val figure: String = ""
)

data class K80Card(
    val board: String,
    val cardNo: Int,
    val oralPage: Int? = null,
    val practicalPage: Int? = null,
    val oralItems: List<K80OralItem> = emptyList(),
    val practicalItems: List<String> = emptyList(),
    val practical: K80Practical = K80Practical()
) {
    val key: String get() = "$board-C$cardNo"

    val searchBlob: String by lazy(LazyThreadSafetyMode.NONE) {
        buildString {
            append(key.lowercase()).append(' ')
            append("card ").append(cardNo).append(' ')
            for (o in oralItems) {
                append(o.question.lowercase()).append(' ')
                append(o.slot.lowercase()).append(' ')
                append(o.tool.lowercase()).append(' ')
            }
            for (p in practicalItems) append(p.lowercase()).append(' ')
            append(practical.dissection.lowercase()).append(' ')
            append(practical.drawing.lowercase()).append(' ')
            append(practical.pointing.lowercase()).append(' ')
            append(practical.xray.lowercase()).append(' ')
            append(practical.ctMri.lowercase()).append(' ')
            append(practical.figure.lowercase())
        }
    }
}

data class SoeSubpart(
    val label: String = "",
    val text: String = "",
    val cog: String = "",
    val marks: String = ""
)

data class SoeQuestion(
    val qNo: Int,
    val question: String,
    val subparts: List<SoeSubpart> = emptyList(),
    val cognitive: String = "",
    val marks: String = "",
    val linkedId: String? = null,
    val module: String = "",
    val subtopic: String = "",
    val answerHtml: String = "",
    val answerPoints: List<String> = emptyList(),
    val crossQuestions: List<String> = emptyList(),
    val refs: List<String> = emptyList()
)

data class SoeSet(
    val id: String,
    val kind: String,
    val paper: String,
    val setNo: Int,
    val title: String,
    val totalMarks: Int,
    val timeMinutes: Int,
    val questions: List<SoeQuestion>
)
