package com.k82.vivahub.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.k82.vivahub.model.K80Card
import com.k82.vivahub.model.SoeSet
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.SubjectSummaryManifest
import com.k82.vivahub.model.VivaQuestion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutModal(
    subject: Subject,
    manifest: SubjectSummaryManifest?,
    questions: List<VivaQuestion>,
    k80Cards: List<K80Card>,
    soeSets: List<SoeSet>,
    onOpenEmail: () -> Unit,
    onOpenFacebook: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    val stats = remember(subject, manifest, questions, k80Cards, soeSets) {
        val total = questions.size.takeIf { it > 0 } ?: (manifest?.totalEntries ?: 0)
        when (subject) {
            Subject.BIOCHEMISTRY -> {
                val examinerBank = questions.count { "Examiner Bank" in it.tags }
                val slideBacked = questions.count { "Slide" in it.tags }
                val clinicalLabs = questions.count { "Clinical" in it.tags }
                val cardsCount = manifest?.modules?.size ?: 7
                listOf(
                    "$total" to "Total Questions",
                    "$examinerBank" to "Examiner Bank",
                    "$slideBacked" to "Slide-Backed",
                    "$clinicalLabs" to "Clinical & Labs",
                    "$cardsCount" to "Cards & Practical",
                    "${soeSets.size}" to "Official SOE Sets"
                )
            }
            Subject.PHYSIOLOGY -> {
                val examinerBank = questions.count { "Examiner Bank" in it.tags }
                val slideBacked = questions.count { "Slide" in it.tags }
                val clinical = questions.count { "Clinical" in it.tags }
                val cardsCount = manifest?.modules?.size ?: 8
                listOf(
                    "$total" to "Total Questions",
                    "$examinerBank" to "Examiner Bank",
                    "$slideBacked" to "Slide-Backed",
                    "$clinical" to "Clinical",
                    "$cardsCount" to "Cards & Practical",
                    "${soeSets.size}" to "Official SOE Sets"
                )
            }
            Subject.ANATOMY -> {
                val b1 = questions.count { it.board == "B1" }
                val b2 = questions.count { it.board == "B2" }
                val clinical = questions.count { "Clinical" in it.tags }
                val practical = questions.count { "Practical" in it.tags }
                listOf(
                    "$total" to "Total Questions",
                    "$b1" to "Board I",
                    "$b2" to "Board II",
                    "$clinical" to "Clinical",
                    "$practical" to "Practical & OSPE",
                    "${k80Cards.size}" to "Official K-80 Cards"
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("About ${subject.title} Viva Hub", style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close (Esc)")
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = when (subject) {
                                Subject.BIOCHEMISTRY ->
                                    "Biochemistry Viva Hub is an interactive study & exam-simulation companion built for the First Professional MBBS Biochemistry Viva & Structured Oral Examination (SOE). It unifies 13 Biochemistry viva & SOE sources — official SOE Paper I & II sets, PROF Oral P-01 & P-02, Viva Card Biochemistry, GOU Bank, 1st Prof Viva Questions, Monindro Sir's Prof Viva Note, Nipun K-81, and K-79 / K-80 batch viva threads — together with 50 DMC Biochemistry lecture slide decks, mapped to the official DMC Biochemistry item-card taxonomy."
                                Subject.PHYSIOLOGY ->
                                    "Physiology Viva Hub is an interactive study & exam-simulation companion built for the First Professional MBBS Physiology Viva & Structured Oral Examination (SOE), unifying Viva Hive, Official Cards, Examiner Banks, and high-yield Paper I & II SOE sets with embedded clinical diagrams and reference tables."
                                Subject.ANATOMY ->
                                    "Anatomy Board I & II Unified Viva Hub unifies all Board I (Thorax, Head & Neck, CNS & Eyeball, General Histology, Cell Biology & Genetics, General Anatomy & Embryology) and Board II (Abdomen & Pelvis, Extremities, Systemic Histology & Embryology) questions alongside all 170 Official K-80 Oral & Practical Cards."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface
                        )

                        // Live Stats Grid
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            stats.forEach { (value, label) ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cs.surfaceContainerLow,
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier.widthIn(min = 128.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = cs.primary)
                                        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        AboutSection("1. Official DMC Taxonomy & Split") {
                            when (subject) {
                                Subject.BIOCHEMISTRY -> {
                                    Text("• Paper I: Card 1 (Biophysics & Biomolecules), Card 3 (Digestion, Bioenergetics & Metabolism), Card 6 (Molecular Biology & Genetics).", style = MaterialTheme.typography.bodySmall)
                                    Text("• Paper II: Card 2 (Food, Nutrition & Vitamins), Card 4 (Renal, Body Fluid, Electrolytes & Acid-Base), Card 5 (Clinical Biochemistry & Endocrinology).", style = MaterialTheme.typography.bodySmall)
                                    Text("• Practical & OSPE Hub: OSPE stations, spotters, lab report interpretation (DM, LFT, TFT, RFT, ABG, Electrolytes, Lipid Profile), formulas & reference ranges.", style = MaterialTheme.typography.bodySmall)
                                }
                                Subject.PHYSIOLOGY -> {
                                    Text("• Paper I: Cards 1–3 (Cellular & Blood, Cardiovascular, Respiratory) + Card 4 GIT.", style = MaterialTheme.typography.bodySmall)
                                    Text("• Paper II: Card 4 Renal + Cards 5–7 (Endocrine, Reproduction, Neurophysiology & Special Senses).", style = MaterialTheme.typography.bodySmall)
                                    Text("• Card 8: Physiology Practical, hematology, nerve-muscle, clinical charts & SVG diagrams.", style = MaterialTheme.typography.bodySmall)
                                }
                                Subject.ANATOMY -> {
                                    Text("• Board I: Thorax, Head & Neck, CNS & Eyeball, General Histology, Cell Biology & Genetics, General Anatomy & Embryology, Practical & Viva Hub.", style = MaterialTheme.typography.bodySmall)
                                    Text("• Board II: Abdomen & Pelvis, Superior & Inferior Extremity, Systemic Histology, General Anatomy (B2), Systemic & General Embryology, Practical Hub.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        AboutSection("2. Study Modes") {
                            Text("• Question Bank: Browse by sidebar Card & Subtopic tree, search full text (questions, answers, cross-Qs, slides, card refs & notes), stack multi-filters, and open inline Answer & Details.", style = MaterialTheme.typography.bodySmall)
                            Text("• Mock SOE / Viva Card: Practice official sets (90 Biochem / 40 Physio / 170 K-80 Anatomy cards) or generate balanced randomized 50-mark mock cards with a 15:00 timer.", style = MaterialTheme.typography.bodySmall)
                            Text("• Flashcards: Active recall over your exact filtered Bank & sidebar scope with 4-grade SM-2 SRS (Again re-queues 4 cards later, Hard, Good, Easy).", style = MaterialTheme.typography.bodySmall)
                            if (subject == Subject.ANATOMY) {
                                Text("• Card Finder: Fuzzy typo-tolerant search across all 170 K-80 oral & practical cards with linked bank answers.", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        AboutSection("3. Badges, Tags & Repeat Counts") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("×N Repeat Count", "Slide", "Clinical", "Pathway", "Formula/Values", "Practical/OSPE", "Viva Thread", "Examiner Bank").forEach { lbl ->
                                    Surface(shape = RoundedCornerShape(999.dp), color = cs.secondaryContainer) {
                                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = cs.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }

                        AboutSection("4. Keyboard Shortcuts") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "/ Focus search",
                                    "H Pen mode",
                                    "D Study Digest",
                                    "Space Reveal card",
                                    "J / → Next card",
                                    "K / ← Prev card",
                                    "1–4 Grade SRS",
                                    "Ctrl+Z / Y Undo/Redo hl",
                                    "Esc Close modal/Pen"
                                ).forEach { k ->
                                    Surface(shape = RoundedCornerShape(8.dp), color = cs.surfaceContainerHigh) {
                                        Text(k, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }

                        AboutSection("5. Highlighting, Data Sync & Backup") {
                            Text("• Pen Mode supports Phrase (continuous drag across words & multiple bullet points), Line (1-tap sentence/cell), Eraser, 4 colors, 50-step Undo/Redo, and auto-detected Stylus-Only mode.", style = MaterialTheme.typography.bodySmall)
                            Text("• Pull updated question banks directly from GitHub manually or automatically on your chosen schedule in Settings.", style = MaterialTheme.typography.bodySmall)
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("6. Creator & Credits", style = MaterialTheme.typography.titleMedium, color = cs.primary)
                                Text("Built & curated by Ilham Daiee Muntahi", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text("Roll 16 · Batch K-82 · Dhaka Medical College", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                Text(
                                    "Dedicated to my DMC K-82 batchmates and all First Professional MBBS students preparing for the Prof Viva & SOE — best of luck at the board!",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onOpenEmail) { Text("Email") }
                                    OutlinedButton(onClick = onOpenFacebook) { Text("Facebook") }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
