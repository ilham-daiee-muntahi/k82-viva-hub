package com.k82.vivahub.data

import com.k82.vivahub.model.AnatomyModuleRef
import com.k82.vivahub.model.BoardMeta
import com.k82.vivahub.model.K80Card
import com.k82.vivahub.model.K80OralItem
import com.k82.vivahub.model.K80Practical
import com.k82.vivahub.model.SoeQuestion
import com.k82.vivahub.model.SoeSet
import com.k82.vivahub.model.SoeSubpart
import com.k82.vivahub.model.SourceDetail
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.SubjectSummaryManifest
import com.k82.vivahub.model.VariantItem
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.TextSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class QuestionRepository(private val source: DataFileSource) {

    private val mutex = Mutex()
    private val manifestCache = mutableMapOf<Subject, SubjectSummaryManifest>()
    private val questionsCache = mutableMapOf<Subject, List<VivaQuestion>>()
    private val itemByIdCache = mutableMapOf<String, VivaQuestion>()
    private var k80CardsCache: List<K80Card>? = null
    private val soeSetsCache = mutableMapOf<Subject, List<SoeSet>>()

    suspend fun invalidateCache() = mutex.withLock {
        manifestCache.clear()
        questionsCache.clear()
        itemByIdCache.clear()
        k80CardsCache = null
        soeSetsCache.clear()
    }

    suspend fun getManifest(subject: Subject): SubjectSummaryManifest = withContext(Dispatchers.IO) {
        mutex.withLock {
            manifestCache[subject]?.let { return@withContext it }
            val parsed = parseManifest(subject)
            manifestCache[subject] = parsed
            parsed
        }
    }

    suspend fun getAllManifests(): Map<Subject, SubjectSummaryManifest> {
        val out = mutableMapOf<Subject, SubjectSummaryManifest>()
        for (s in Subject.entries) {
            out[s] = getManifest(s)
        }
        return out
    }

    suspend fun getQuestions(subject: Subject): List<VivaQuestion> = withContext(Dispatchers.IO) {
        mutex.withLock {
            questionsCache[subject]?.let { return@withContext it }
            val manifest = manifestCache[subject] ?: parseManifest(subject).also { manifestCache[subject] = it }
            val list = mutableListOf<VivaQuestion>()
            if (subject == Subject.ANATOMY) {
                for (mod in manifest.anatomyModules) {
                    val raw = source.readText("anatomy/${mod.file}")
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val q = parseQuestion(arr.getJSONObject(i), subject)
                        list.add(q)
                        itemByIdCache[q.id] = q
                    }
                }
            } else {
                val orderedFiles = linkedSetOf<String>()
                for (m in manifest.modules) {
                    manifest.moduleFiles[m]?.let { orderedFiles.add(it) }
                }
                for (f in manifest.moduleFiles.values) {
                    orderedFiles.add(f)
                }
                for (fileName in orderedFiles) {
                    val raw = source.readText("${subject.id}/$fileName")
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val q = parseQuestion(arr.getJSONObject(i), subject)
                        list.add(q)
                        itemByIdCache[q.id] = q
                    }
                }
            }
            questionsCache[subject] = list
            list
        }
    }

    suspend fun ensureAllSubjectsLoaded(): Map<Subject, List<VivaQuestion>> {
        val out = mutableMapOf<Subject, List<VivaQuestion>>()
        for (s in Subject.entries) {
            out[s] = getQuestions(s)
        }
        return out
    }

    fun getLoadedItemById(id: String): VivaQuestion? = itemByIdCache[id]

    suspend fun findItemById(id: String): VivaQuestion? {
        itemByIdCache[id]?.let { return it }
        val inferred = Subject.inferFromItemId(id)
        getQuestions(inferred)
        itemByIdCache[id]?.let { return it }
        for (s in Subject.entries) {
            if (s != inferred) getQuestions(s)
        }
        return itemByIdCache[id]
    }

    suspend fun getK80Cards(): List<K80Card> = withContext(Dispatchers.IO) {
        mutex.withLock {
            k80CardsCache?.let { return@withContext it }
            val manifest = manifestCache[Subject.ANATOMY] ?: parseManifest(Subject.ANATOMY).also {
                manifestCache[Subject.ANATOMY] = it
            }
            val file = manifest.k80File.ifEmpty { "k80_cards.json" }
            val obj = JSONObject(source.readText("anatomy/$file"))
            val out = mutableListOf<K80Card>()
            for (board in listOf("B1", "B2")) {
                val arr = obj.optJSONArray(board) ?: continue
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val oralArr = c.optJSONArray("oral_items") ?: JSONArray()
                    val oralItems = buildList {
                        for (j in 0 until oralArr.length()) {
                            val o = oralArr.getJSONObject(j)
                            add(
                                K80OralItem(
                                    slot = o.optString("slot", ""),
                                    question = TextSanitizer.sanitizePlainText(o.optString("question", "")),
                                    tool = o.optString("tool", ""),
                                    cognitive = o.optString("cognitive", ""),
                                    marks = o.optString("marks", ""),
                                    tags = o.optJSONArray("tags").toStringList(),
                                    itemId = o.optString("item_id", "").ifBlank { null }
                                )
                            )
                        }
                    }
                    val pracObj = c.optJSONObject("practical")
                    val practical = if (pracObj != null) {
                        K80Practical(
                            dissection = pracObj.optString("dissection", ""),
                            drawing = pracObj.optString("drawing", ""),
                            pointing = pracObj.optString("pointing", ""),
                            xray = pracObj.optString("xray", ""),
                            ctMri = pracObj.optString("ct_mri", ""),
                            figure = pracObj.optString("figure", "")
                        )
                    } else {
                        K80Practical()
                    }
                    out.add(
                        K80Card(
                            board = board,
                            cardNo = c.optInt("card_no", 0),
                            oralPage = if (c.has("oral_page") && !c.isNull("oral_page")) c.optInt("oral_page") else null,
                            practicalPage = if (c.has("practical_page") && !c.isNull("practical_page")) c.optInt("practical_page") else null,
                            oralItems = oralItems,
                            practicalItems = c.optJSONArray("practical_items").toStringList(),
                            practical = practical
                        )
                    )
                }
            }
            k80CardsCache = out
            out
        }
    }

    suspend fun getSoeSets(subject: Subject): List<SoeSet> = withContext(Dispatchers.IO) {
        if (!subject.supportsSoeSets) return@withContext emptyList()
        mutex.withLock {
            soeSetsCache[subject]?.let { return@withContext it }
            val manifest = manifestCache[subject] ?: parseManifest(subject).also { manifestCache[subject] = it }
            val file = manifest.soeFile.ifEmpty { "soe_sets.json" }
            if (!source.exists("${subject.id}/$file")) return@withContext emptyList()
            val arr = JSONArray(source.readText("${subject.id}/$file"))
            val out = buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val qArr = s.optJSONArray("questions") ?: JSONArray()
                    val qs = buildList {
                        for (j in 0 until qArr.length()) {
                            val q = qArr.getJSONObject(j)
                            val spArr = q.optJSONArray("subparts") ?: JSONArray()
                            val subparts = buildList {
                                for (k in 0 until spArr.length()) {
                                    val sp = spArr.getJSONObject(k)
                                    add(
                                        SoeSubpart(
                                            label = sp.optString("label", ""),
                                            text = sp.optString("text", ""),
                                            cog = sp.optString("cog", ""),
                                            marks = sp.optString("marks", "")
                                        )
                                    )
                                }
                            }
                            add(
                                SoeQuestion(
                                    qNo = q.optInt("q_no", j + 1),
                                    question = TextSanitizer.sanitizePlainText(q.optString("question", "")),
                                    subparts = subparts,
                                    cognitive = q.optString("cognitive", ""),
                                    marks = q.optString("marks", ""),
                                    linkedId = q.optString("linked_id", "").ifBlank { null },
                                    module = q.optString("module", ""),
                                    subtopic = q.optString("subtopic", ""),
                                    answerHtml = q.optString("answer_html", ""),
                                    answerPoints = q.optJSONArray("answer_points").toSanitizedStringList(),
                                    crossQuestions = q.optJSONArray("cross_questions").toSanitizedStringList(),
                                    refs = q.optJSONArray("refs").toSanitizedStringList()
                                )
                            )
                        }
                    }
                    add(
                        SoeSet(
                            id = s.optString("id", "SET-${i + 1}"),
                            kind = s.optString("kind", "SOE"),
                            paper = s.optString("paper", ""),
                            setNo = s.optInt("set_no", i + 1),
                            title = s.optString("title", "SOE Set ${i + 1}"),
                            totalMarks = s.optInt("total_marks", 50),
                            timeMinutes = s.optInt("time_minutes", 15),
                            questions = qs
                        )
                    )
                }
            }
            soeSetsCache[subject] = out
            out
        }
    }

    private fun parseManifest(subject: Subject): SubjectSummaryManifest {
        val raw = source.readText("${subject.id}/manifest.json")
        val obj = JSONObject(raw)
        if (subject == Subject.ANATOMY) {
            val meta = obj.getJSONObject("meta")
            val boardsObj = meta.optJSONObject("boards") ?: JSONObject()
            val boards = linkedMapOf<String, BoardMeta>()
            val allModules = linkedSetOf<String>()
            val modCounts = linkedMapOf<String, Int>()
            val boardKeys = boardsObj.keys()
            while (boardKeys.hasNext()) {
                val bk = boardKeys.next()
                val b = boardsObj.getJSONObject(bk)
                val bMods = b.optJSONArray("modules").toStringList()
                val bCountsObj = b.optJSONObject("module_counts") ?: JSONObject()
                val bCounts = linkedMapOf<String, Int>()
                for (m in bMods) {
                    val c = bCountsObj.optInt(m, 0)
                    bCounts[m] = c
                    allModules.add(m)
                    modCounts[m] = (modCounts[m] ?: 0) + c
                }
                boards[bk] = BoardMeta(
                    label = b.optString("label", bk),
                    modules = bMods,
                    moduleCounts = bCounts,
                    totalEntries = b.optInt("total_entries", 0)
                )
            }
            val modArr = obj.optJSONArray("modules") ?: JSONArray()
            val anatMods = buildList {
                for (i in 0 until modArr.length()) {
                    val m = modArr.getJSONObject(i)
                    add(
                        AnatomyModuleRef(
                            board = m.optString("board", "B1"),
                            module = m.optString("module", ""),
                            file = m.optString("file", ""),
                            count = m.optInt("count", 0)
                        )
                    )
                }
            }
            return SubjectSummaryManifest(
                subject = subject,
                title = meta.optString("title", "Anatomy Viva Hub"),
                totalEntries = meta.optInt("total_entries", anatMods.sumOf { it.count }),
                modules = allModules.toList(),
                moduleFiles = emptyMap(),
                moduleCounts = modCounts,
                anatomyBoards = boards,
                anatomyModules = anatMods,
                k80File = obj.optString("k80_file", "k80_cards.json")
            )
        } else {
            val mods = obj.optJSONArray("modules").toStringList()
            val mfObj = obj.optJSONObject("module_files") ?: JSONObject()
            val moduleFiles = linkedMapOf<String, String>()
            val mfKeys = mfObj.keys()
            while (mfKeys.hasNext()) {
                val k = mfKeys.next()
                moduleFiles[k] = mfObj.optString(k, "")
            }
            val mcObj = obj.optJSONObject("module_counts") ?: JSONObject()
            val moduleCounts = linkedMapOf<String, Int>()
            for (m in mods) {
                moduleCounts[m] = mcObj.optInt(m, 0)
            }
            return SubjectSummaryManifest(
                subject = subject,
                title = obj.optString("title", subject.title),
                totalEntries = obj.optInt("total_entries", 0),
                modules = mods,
                moduleFiles = moduleFiles,
                moduleCounts = moduleCounts,
                soeFile = obj.optString("soe_file", "soe_sets.json")
            )
        }
    }

    private fun parseQuestion(obj: JSONObject, subject: Subject): VivaQuestion {
        val sdArr = obj.optJSONArray("source_details")
        val sourceDetails = if (sdArr != null) {
            buildList {
                for (i in 0 until sdArr.length()) {
                    val item = sdArr.opt(i)
                    if (item is JSONObject) {
                        add(SourceDetail(item.optString("source", ""), item.optString("ref", "")))
                    }
                }
            }
        } else emptyList()

        val varArr = obj.optJSONArray("variants")
        val variants = if (varArr != null) {
            buildList {
                for (i in 0 until varArr.length()) {
                    when (val v = varArr.opt(i)) {
                        is JSONObject -> add(VariantItem(v.optString("source", ""), TextSanitizer.sanitizePlainText(v.optString("text", ""))))
                        is String -> if (v.isNotBlank()) add(VariantItem("", TextSanitizer.sanitizePlainText(v)))
                    }
                }
            }
        } else emptyList()

        return VivaQuestion(
            id = obj.optString("id", ""),
            subject = subject,
            question = TextSanitizer.sanitizePlainText(obj.optString("question", "")),
            module = obj.optString("module", ""),
            subtopic = obj.optString("subtopic", ""),
            board = obj.optString("board", ""),
            paper = obj.optString("paper", ""),
            regionScope = obj.optString("region_scope", ""),
            examPart = obj.optString("exam_part", ""),
            tags = obj.optJSONArray("tags").toStringList(),
            sources = obj.optJSONArray("sources").toStringList(),
            sourceDetails = sourceDetails,
            examiners = obj.optJSONArray("examiners").toStringList(),
            slideFiles = obj.optJSONArray("slide_files").toStringList(),
            variants = variants,
            crossQuestions = obj.optJSONArray("cross_questions").toSanitizedStringList(),
            answerPoints = obj.optJSONArray("answer_points").toSanitizedStringList(),
            answerHtml = obj.optString("answer_html", ""),
            refs = obj.optJSONArray("refs").toSanitizedStringList(),
            marks = obj.optJSONArray("marks").toStringList(),
            cognitiveLevels = obj.optJSONArray("cognitive_levels").toStringList(),
            tools = obj.optJSONArray("tools").toStringList(),
            cardRefs = obj.optJSONArray("card_refs").toStringList(),
            freqCount = obj.optInt("freq_count", 1),
            distinctSourceCount = obj.optInt("distinct_source_count", 1),
            yieldScore = obj.optInt("yield_score", 0)
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null || length() == 0) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                val s = optString(i, "")
                if (s.isNotBlank()) add(s)
            }
        }
    }

    private fun JSONArray?.toSanitizedStringList(): List<String> {
        if (this == null || length() == 0) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                val s = TextSanitizer.sanitizePlainText(optString(i, ""))
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
