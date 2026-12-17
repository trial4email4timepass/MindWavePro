@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.audio.Presets
import com.mindwave.pro.training.SleepStats
import com.mindwave.pro.ui.theme.Bad
import com.mindwave.pro.ui.theme.Good
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.ui.theme.Warn
import com.mindwave.pro.viewmodel.MindWaveViewModel
import java.time.LocalDate

private val routineItems = listOf(
    "Dim the lights and screens 60 minutes before bed",
    "No caffeine after early afternoon",
    "Write down tomorrow's to-do list to clear your mind",
    "Keep the room cool, dark and quiet",
    "5 minutes of slow breathing or a relaxation script",
    "Go to bed at about the same time as usual"
)

@Composable
fun SleepScreen(vm: MindWaveViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val entries by vm.sleepEntries.collectAsStateWithLifecycle()
    val engineState by vm.engine.state.collectAsStateWithLifecycle()
    var soundId by remember { mutableStateOf("delta_sleep") }
    var minutes by remember { mutableIntStateOf(30) }
    val checked = remember { mutableStateListOf<Int>() }

    var bed by remember { mutableStateOf("23:00") }
    var wake by remember { mutableStateOf("07:00") }
    var quality by remember { mutableIntStateOf(3) }
    var notes by remember { mutableStateOf("") }

    val last7 = entries.take(7)
    val spread = SleepStats.bedtimeSpreadMinutes(last7.map { it.bedtime })
    val avgQ = if (last7.isEmpty()) null else last7.map { it.quality }.average()
    val avgHours = last7.mapNotNull { SleepStats.durationHours(it.bedtime, it.wakeTime) }.let { if (it.isEmpty()) null else it.average() }

    ScreenScaffold("Sleep & Recovery", onBack, "Sleep supports memory consolidation, attention and executive function") {
        SectionTitle("This week")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("Avg quality", avgQ?.let { "%.1f/5".format(it) } ?: "–", Modifier.weight(1f))
            StatBox("Avg sleep", avgHours?.let { "%.1f h".format(it) } ?: "–", Modifier.weight(1f))
            StatBox("Bedtime spread", spread?.let { "±${it.toInt()} min" } ?: "–", Modifier.weight(1f))
        }
        if (spread != null) {
            Text(
                if (spread <= 30) "Your bedtime is consistent. Regular timing supports good sleep."
                else "Your bedtime varies by about ${spread.toInt()} minutes. A steadier schedule is one of the simplest sleep improvements.",
                color = if (spread <= 30) Good else Warn, fontSize = 13.sp
            )
        }

        SectionTitle("Sleep timer")
        InfoCard {
            Text("Relaxation sound that fades out and stops by itself", color = TextDim)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("delta_sleep", "delta_descent", "delta_ocean", "rain", "ocean", "brown").forEach { id ->
                    val p = Presets.byId(id)
                    if (p != null) ChipButton(p.name, soundId == id, { soundId = id })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60).forEach { m -> ChipButton("$m min", minutes == m, { minutes = m }) }
            }
            if (engineState.playing) {
                BigButton("Stop sound", { vm.stopSound() }, Modifier.fillMaxWidth(), color = Bad)
            } else {
                BigButton("Start sleep timer", {
                    Presets.byId(soundId)?.let { vm.play(it.config.copy(durationMinutes = minutes, fadeSeconds = 60), "Sleep: ${it.name}") }
                }, Modifier.fillMaxWidth())
            }
            BigButton("Sleep-preparation script", { go("guided/sleep_prep") }, Modifier.fillMaxWidth(), color = Purple)
            BigButton("4-7-8 breathing", { go("breathing") }, Modifier.fillMaxWidth(), color = Purple)
        }

        SectionTitle("Bedtime routine")
        InfoCard {
            routineItems.forEachIndexed { i, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = i in checked, onCheckedChange = { if (it) checked.add(i) else checked.remove(i) },
                        modifier = Modifier.focusRing())
                    Text(item, color = TextMain)
                }
            }
            Text("${checked.size}/${routineItems.size} done tonight", color = TextDim)
        }

        SectionTitle("Sleep diary")
        InfoCard {
            Text("Log last night (${LocalDate.now()})", color = TextDim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = bed, onValueChange = { bed = it }, label = { Text("Bedtime (HH:MM)") },
                    singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = wake, onValueChange = { wake = it }, label = { Text("Woke (HH:MM)") },
                    singleLine = true, modifier = Modifier.weight(1f))
            }
            Text("Sleep quality (self-assessment)", color = TextDim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("1 Poor", "2", "3 OK", "4", "5 Great").forEachIndexed { i, l -> ChipButton(l, quality == i + 1, { quality = i + 1 }) }
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth())
            val valid = SleepStats.parseMinutes(bed) != null && SleepStats.parseMinutes(wake) != null
            if (!valid) Text("Use 24-hour time, e.g. 23:30", color = Bad, fontSize = 12.sp)
            BigButton("Save entry", {
                vm.saveSleep(LocalDate.now().toString(), bed.trim(), wake.trim(), quality, notes.trim())
                notes = ""
            }, Modifier.fillMaxWidth(), enabled = valid)
        }
        entries.take(14).forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${e.date}  ${e.bedtime}–${e.wakeTime}  quality ${e.quality}/5" +
                    (SleepStats.durationHours(e.bedtime, e.wakeTime)?.let { "  (%.1f h)".format(it) } ?: ""),
                    color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.deleteSleep(e) }, modifier = Modifier.focusRing()) { Text("Delete", color = Bad) }
            }
        }
        Disclaimer("This diary is for self-reflection and does not diagnose sleep disorders. If you regularly sleep badly, " +
            "snore heavily or feel very sleepy during the day, talk to a doctor.")
    }
}
