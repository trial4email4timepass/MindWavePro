@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.training.BrainCoach
import com.mindwave.pro.training.Domain
import com.mindwave.pro.training.Experiments
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Good
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.SurfaceHigh
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.ui.theme.Warn
import com.mindwave.pro.viewmodel.MindWaveViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun AnalyticsScreen(vm: MindWaveViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val results by vm.results.collectAsStateWithLifecycle()
    val lite by vm.resultsLite.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val checkIns by vm.checkIns.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(Domain.ATTENTION) }
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val day = 86_400_000L

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportCsv().toByteArray()) }
                Toast.makeText(context, "Report saved", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Could not save the report", Toast.LENGTH_LONG).show()
            }
        }
    }

    ScreenScaffold("Performance", onBack, "Your own measured trends – practice scores, not IQ") {
        // ---------------- Summary
        val totalMin = sessions.sumOf { it.durationSec } / 60
        val days = (results.map { it.timestamp } + sessions.map { it.startedAt })
            .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSet()
        var streak = 0
        var d = LocalDate.now()
        while (d in days) { streak++; d = d.minusDays(1) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("Minutes", "$totalMin", Modifier.weight(1f))
            StatBox("Exercises", "${results.size}", Modifier.weight(1f))
            StatBox("Day streak", "$streak", Modifier.weight(1f))
        }

        // ---------------- Activity last 7 days
        SectionTitle("Activity – last 7 days (minutes)")
        val labels = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
        BarChart(labels.map { date ->
            sessions.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() == date }.sumOf { it.durationSec } / 60f
        }, labels.map { it.dayOfWeek.name.take(2) })

        // ---------------- Domain table
        SectionTitle("Cognitive domains (baseline → recent)")
        val stats = BrainCoach.stats(lite)
        InfoCard {
            stats.forEach { s ->
                val change = s.changeFromBaseline
                Row {
                    Text(s.domain.title, color = TextMain, modifier = Modifier.weight(1.4f), fontSize = 14.sp)
                    Text(s.baseline?.toString() ?: "–", color = TextDim, modifier = Modifier.weight(0.5f), fontSize = 14.sp)
                    Text(s.recentAverage?.toInt()?.toString() ?: "–", color = TextMain, modifier = Modifier.weight(0.5f), fontSize = 14.sp)
                    Text(change?.let { "%+d".format(it.toInt()) } ?: "", modifier = Modifier.weight(0.5f), fontSize = 14.sp,
                        color = if ((change ?: 0.0) >= 0) Good else Warn)
                }
            }
            Disclaimer("Baseline = your first score. Recent = average of your last 3. Some improvement is normal practice effect.")
        }

        // ---------------- Graph
        SectionTitle("Score history")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Domain.values().forEach { dm -> ChipButton(dm.title.substringBefore(' '), dm == selected, { selected = dm }) }
        }
        val series = lite.filter { it.domain == selected.name }.sortedBy { it.timestamp }
        if (series.isEmpty()) Text("No results for ${selected.title} yet.", color = TextDim)
        else LineChart(series.map { it.score.toFloat() })

        // ---------------- Monthly report
        SectionTitle("Monthly report")
        val thisMonth = BrainCoach.periodAverages(lite, now - 30 * day, now + 1)
        val lastMonth = BrainCoach.periodAverages(lite, now - 60 * day, now - 30 * day)
        InfoCard {
            if (thisMonth.isEmpty()) Text("Train for a few days to see your monthly report.", color = TextDim)
            thisMonth.forEach { (dm, avg) ->
                val prev = lastMonth[dm]
                Text("${dm.title}: ${avg.toInt()}" + (prev?.let { "  (previous 30 days ${it.toInt()}, %+d)".format((avg - it).toInt()) } ?: ""),
                    color = TextMain, fontSize = 14.sp)
            }
            val due = BrainCoach.dueThisWeek(lite, now)
            if (due.isNotEmpty()) Text("Weekly assessment – not yet done this week: " + due.joinToString { it.title },
                color = Warn, fontSize = 13.sp)
        }

        // ---------------- Sound vs silence
        SectionTitle("Sound vs silence (observational)")
        val cmp = BrainCoach.soundVsSilence(lite)
        InfoCard {
            Text("With sound: " + (cmp.withSoundAvg?.let { "${(it * 100).toInt()}% accuracy" } ?: "–") + " (n=${cmp.withSoundN})", color = TextMain)
            Text("Silence: " + (cmp.silenceAvg?.let { "${(it * 100).toInt()}% accuracy" } ?: "–") + " (n=${cmp.silenceN})", color = TextMain)
            Text(if (!cmp.enoughData) "Need at least 5 runs in each condition."
                else "This compares everyday runs and can be confounded by time of day or which exercises you chose. " +
                "For a fairer answer, use the Sound Experiment, which alternates conditions.", color = TextDim, fontSize = 12.sp)
            BigButton("Open personal experiments", { go("experiment") }, Modifier.fillMaxWidth(), color = Purple)
        }

        // ---------------- Mood / stress map
        SectionTitle("Stress & performance map")
        val byStress = results.mapNotNull { r ->
            val c = checkIns.firstOrNull { it.timestamp <= r.timestamp && r.timestamp - it.timestamp < day } ?: return@mapNotNull null
            val dm = Domain.values().firstOrNull { it.name == r.domain }
            if (dm == null || dm.selfReported) null else (when { c.stress <= 3 -> "Low stress (0–3)"; c.stress <= 6 -> "Medium (4–6)"; else -> "High (7–10)" }) to r.accuracy
        }.groupBy({ it.first }, { it.second })
        InfoCard {
            if (byStress.isEmpty()) Text("Do a readiness check before training to build this map.", color = TextDim)
            listOf("Low stress (0–3)", "Medium (4–6)", "High (7–10)").forEach { k ->
                byStress[k]?.let { Text("$k: ${(it.average() * 100).toInt()}% accuracy (n=${it.size})", color = TextMain) }
            }
            val ready = checkIns.take(14)
            if (ready.isNotEmpty()) {
                Text("Readiness, last ${ready.size} check-ins", color = TextDim, fontSize = 13.sp)
                LineChart(ready.reversed().map { it.readiness.toFloat() }, color = Purple)
            }
        }

        // ---------------- Time of day
        SectionTitle("Best time of day for you")
        val byTime = results.filter { r -> Domain.values().firstOrNull { it.name == r.domain }?.selfReported == false }
            .groupBy { Experiments.timeOfDayBucket(Instant.ofEpochMilli(it.timestamp).atZone(zone).hour) }
        InfoCard {
            if (byTime.isEmpty()) Text("Train at different times of day to find your peak.", color = TextDim)
            listOf("Morning", "Afternoon", "Evening", "Night").forEach { b ->
                byTime[b]?.let { list -> Text("$b: ${(list.map { it.accuracy }.average() * 100).toInt()}% accuracy (n=${list.size})", color = TextMain) }
            }
        }

        // ---------------- Metacognition
        SectionTitle("Knowing what you know")
        val cal = results.filter { it.calibration >= 0 }.sortedBy { it.timestamp }
        InfoCard {
            if (cal.isEmpty()) Text("Reasoning and Verbal exercises ask how sure you are. Your calibration appears here.", color = TextDim)
            else {
                Text("Latest calibration ${(cal.last().calibration * 100).toInt()}/100", color = Cyan, fontWeight = FontWeight.SemiBold)
                LineChart(cal.map { (it.calibration * 100).toFloat() }, color = Cyan)
            }
        }

        // ---------------- Sessions
        SectionTitle("Recent sessions")
        sessions.take(10).forEach { s ->
            Text("${Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate()} · ${s.type} · ${s.name} · ${s.durationSec / 60} min" +
                if (s.rating > 0) " · rated ${s.rating}/5" else "", color = TextDim, fontSize = 13.sp)
        }

        // ---------------- Export
        SectionTitle("Export your data")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Save CSV report", { saver.launch("mindwave_report_${LocalDate.now()}.csv") }, Modifier.weight(1f))
            BigButton("Share", {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "MindWave Pro report")
                    putExtra(Intent.EXTRA_TEXT, vm.exportCsv())
                }
                try { context.startActivity(Intent.createChooser(send, "Share report")) } catch (_: Exception) {}
            }, Modifier.weight(1f), color = SurfaceHigh)
        }
        Disclaimer("All data is stored only on this device. Scores are practice metrics, not validated psychological or IQ tests, " +
            "and correlations shown here do not prove cause and effect.")
    }
}
