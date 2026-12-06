// android/app/src/main/java/com/rolepole/app/ui/GameSheets.kt
package com.rolepole.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rolepole.app.data.*
import com.rolepole.app.ui.theme.RpColors
import kotlin.random.Random

private fun TimeStamp(ms: Long): String {
    val d = java.util.Date(ms)
    return java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(d)
}

private fun newId(prefix: String): String =
    "$prefix-${System.currentTimeMillis()}-${Random.nextInt(1000, 9999)}"

// ---------------------------------------------------------------- ИНВЕНТАРЬ

@Composable
fun InventorySheet(
    story: RpStory,
    onUpdate: ((RpStory) -> RpStory) -> Unit,
    onClose: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Рюкзак", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${story.items.sumOf { it.qty }} шт.", fontSize = 13.sp, color = RpColors.TextMuted)
        }
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showAdd = !showAdd },
                colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))
            ) { Text(if (showAdd) "Скрыть" else "＋ Предмет") }
            OutlinedButton(onClick = {
                // быстрый старт: типовой набор для сцены
                val bundle = listOf(
                    RpItem(newId("item"), "Ключ-карта", 1, "открывает служебные двери"),
                    RpItem(newId("item"), "Презервативы", 3, "на всякий случай"),
                    RpItem(newId("item"), "Фонарь", 1, "узкий луч"),
                    RpItem(newId("item"), "Пачка наличных", 1, "не помечена")
                )
                onUpdate { st -> st.copy(items = st.items + bundle.filterNot { b -> st.items.any { it.name == b.name } }) }
            }) { Text("Выдать набор") }
        }

        if (showAdd) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qty,
                    onValueChange = { v -> qty = v.filter { it.isDigit() }.take(3) },
                    label = { Text("Кол-во") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(110.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Заметка") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val item = RpItem(newId("item"), name.trim(), qty.toIntOrNull()?.coerceAtLeast(1) ?: 1, note.trim())
                    onUpdate { st -> st.copy(items = st.items + item) }
                    name = ""; note = ""; qty = "1"; showAdd = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Положить в рюкзак") }
        }

        Spacer(Modifier.height(12.dp))
        if (story.items.isEmpty()) {
            Text("Пусто. Добавь предмет или выдай набор — модель начнёт их видеть в сцене.", fontSize = 13.sp, color = RpColors.TextMuted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                story.items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RpColors.Elevated,
                        border = BorderStroke(1.dp, RpColors.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.name}${if (item.qty > 1) " ×${item.qty}" else ""}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                if (item.note.isNotBlank()) Text(item.note, fontSize = 12.sp, color = RpColors.TextMuted)
                            }
                            IconButton(onClick = {
                                onUpdate { st ->
                                    st.copy(items = st.items.mapNotNull { i ->
                                        if (i.id != item.id) i
                                        else if (i.qty > 1) i.copy(qty = i.qty - 1) else null
                                    })
                                }
                            }) { Icon(Icons.Rounded.Remove, "Минус", tint = RpColors.TextSecondary) }
                            IconButton(onClick = {
                                onUpdate { st -> st.copy(items = st.items.map { if (it.id == item.id) it.copy(qty = it.qty + 1) else it }) }
                            }) { Icon(Icons.Rounded.Add, "Плюс", tint = RpColors.Amber) }
                            IconButton(onClick = {
                                onUpdate { st -> st.copy(items = st.items.filterNot { it.id == item.id }) }
                            }) { Icon(Icons.Rounded.Close, "Убрать", tint = RpColors.TextMuted) }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- ТЕЛЕФОН

@Composable
fun PhoneSheet(
    story: RpStory,
    defaultContact: String,
    onUpdate: ((RpStory) -> RpStory) -> Unit,
    onSendToModel: (contact: String, transcript: List<RpPhoneMsg>, done: (String?) -> Unit) -> Unit,
    onClose: () -> Unit
) {
    var activeThreadId by remember { mutableStateOf(story.phoneThreads.firstOrNull()?.id) }
    var draft by remember { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }

    val active = story.phoneThreads.find { it.id == activeThreadId }
    val listState = rememberLazyListState()

    LaunchedEffect(active?.messages?.size) {
        val n = active?.messages?.size ?: 0
        if (n > 0) listState.scrollToItem(n - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Телефон", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                val contact = defaultContact
                if (story.phoneThreads.none { it.contact == contact }) {
                    val thread = RpPhoneThread(newId("thread"), contact)
                    onUpdate { st -> st.copy(phoneThreads = st.phoneThreads + thread) }
                    activeThreadId = thread.id
                }
            }) { Text("Новый чат", color = RpColors.Amber) }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            story.phoneThreads.forEach { t ->
                FilterChip(
                    selected = t.id == activeThreadId,
                    onClick = { activeThreadId = t.id },
                    label = { Text(t.contact, fontSize = 12.5.sp) }
                )
            }
        }

        if (story.phoneThreads.isEmpty()) {
            Text("Нет чатов. Нажми «Новый чат» — и пиши первым.", fontSize = 13.sp, color = RpColors.TextMuted)
            return@Column
        }

        val thread = active ?: return@Column
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = RpColors.Obsidian,
            border = BorderStroke(1.dp, RpColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(min = 220.dp, max = 380.dp)
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(thread.messages, key = { it.id }) { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (m.fromMe) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (m.fromMe) RpColors.Amber.copy(alpha = 0.18f) else RpColors.Elevated,
                            border = BorderStroke(1.dp, if (m.fromMe) RpColors.BorderAmber else RpColors.BorderSubtle),
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                                Text(m.text, fontSize = 13.5.sp)
                                Text(TimeStamp(m.timestampMs), fontSize = 10.sp, color = RpColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Сообщение…") },
                modifier = Modifier.weight(1f),
                maxLines = 4
            )
            IconButton(
                enabled = draft.isNotBlank() && !waiting,
                onClick = {
                    val text = draft.trim()
                    if (text.isEmpty()) return@IconButton
                    draft = ""
                    val mine = RpPhoneMsg(newId("pm"), true, text)
                    onUpdate { st ->
                        st.copy(phoneThreads = st.phoneThreads.map {
                            if (it.id == thread.id) it.copy(messages = it.messages + mine) else it
                        })
                    }
                    waiting = true
                    val transcript = thread.messages + mine
                    onSendToModel(thread.contact, transcript) { reply ->
                        waiting = false
                        if (!reply.isNullOrBlank()) {
                            val theirs = RpPhoneMsg(newId("pm"), false, reply)
                            onUpdate { st ->
                                st.copy(phoneThreads = st.phoneThreads.map {
                                    if (it.id == thread.id) it.copy(messages = it.messages + theirs) else it
                                })
                            }
                        }
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (draft.isNotBlank()) RpColors.Amber else RpColors.Elevated)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, "Отправить", tint = Color(0xFF151008))
            }
        }
        if (waiting) {
            Spacer(Modifier.height(6.dp))
            Text("печатает…", fontSize = 12.sp, color = RpColors.TextMuted, fontFamily = FontFamily.Monospace)
        }
    }
}

// ---------------------------------------------------------------- МИНИ-ИГРЫ

private enum class GameMode { MENU, HACK, BLUFF, RISK }

@Composable
fun GamesSheet(
    story: RpStory,
    onUpdate: ((RpStory) -> RpStory) -> Unit,
    onClose: () -> Unit
) {
    var mode by remember { mutableStateOf(GameMode.MENU) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Мини-игры", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Победа даёт предмет, влияние или накал — и записывается в события мира.",
            fontSize = 12.5.sp,
            color = RpColors.TextMuted
        )
        Spacer(Modifier.height(12.dp))
        StatsBar(story.stats)

        Spacer(Modifier.height(12.dp))
        when (mode) {
            GameMode.MENU -> {
                GameCard("Взлом терминала", "Угадай код из 3 символов за 4 попытки. Награда: +12 влияния.") { mode = GameMode.HACK }
                GameCard("Блеф", "Угадай, старше ли следующая карта. 3 раунда. Награда: +10 накала.") { mode = GameMode.BLUFF }
                GameCard("Риск", "Проверни шанс по влиянию. Победа: предмет. Провал: +15 подозрения.") { mode = GameMode.RISK }
            }
            GameMode.HACK -> HackGame(story, onUpdate) { mode = GameMode.MENU }
            GameMode.BLUFF -> BluffGame(story, onUpdate) { mode = GameMode.MENU }
            GameMode.RISK -> RiskGame(story, onUpdate) { mode = GameMode.MENU }
        }
    }
}

@Composable
fun StatsBar(stats: RpStats) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StatRow("Накал", stats.drive, RpColors.Crimson)
        StatRow("Влияние", stats.leverage, RpColors.Amber)
        StatRow("Подозрение", stats.suspicion, Color(0xFF7CB7FF))
    }
}

@Composable
private fun StatRow(label: String, value: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = RpColors.TextSecondary, modifier = Modifier.width(96.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(RpColors.Elevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
        Text("$value", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = RpColors.TextMuted, modifier = Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun GameCard(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = RpColors.Elevated,
        border = BorderStroke(1.dp, RpColors.BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.5.sp, color = RpColors.TextMuted)
        }
    }
}

@Composable
private fun HackGame(story: RpStory, onUpdate: ((RpStory) -> RpStory) -> Unit, onBack: () -> Unit) {
    val code = remember { List(3) { Random.nextInt(0, 4) } }
    var guess by remember { mutableStateOf(listOf(0, 0, 0)) }
    var attempts by remember { mutableStateOf(0) }
    var done by remember { mutableStateOf(false) }
    var won by remember { mutableStateOf(false) }

    fun submit() {
        if (done) return
        attempts++
        if (guess == code) {
            won = true; done = true
            onUpdate { st -> st.copy(stats = st.stats.copy(leverage = (st.stats.leverage + 12).coerceAtMost(100)).clamped()) }
        } else if (attempts >= 4) {
            done = true
            onUpdate { st -> st.copy(stats = st.stats.copy(suspicion = (st.stats.suspicion + 8).coerceAtMost(100)).clamped()) }
        }
    }

    Column {
        Text("Взлом", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Код из трёх цифр 0–3. После попытки видно, сколько цифр на месте.", fontSize = 12.5.sp, color = RpColors.TextMuted)
        Spacer(Modifier.height(10.dp))
        repeat(3) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                repeat(4) { digit ->
                    FilterChip(
                        selected = guess[row] == digit,
                        onClick = {
                            if (!done) {
                                guess = guess.toMutableList().also { it[row] = digit }
                            }
                        },
                        label = { Text("$digit") }
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val exact = if (done) 0 else guess.indices.count { guess[it] == code[it] }
        Text(
            text = if (!done) "Попыток: $attempts/4 · на месте: $exact" else if (won) "Взломано. +12 влияния." else "Провал. +8 подозрения.",
            fontSize = 12.5.sp,
            color = if (done && won) RpColors.Emerald else RpColors.TextSecondary,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(10.dp))
        if (!done) {
            Button(onClick = { submit() }, colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))) {
                Text("Проверить")
            }
        } else {
            TextButton(onClick = onBack) { Text("Назад", color = RpColors.Amber) }
        }
    }
}

@Composable
private fun BluffGame(story: RpStory, onUpdate: ((RpStory) -> RpStory) -> Unit, onBack: () -> Unit) {
    var current by remember { mutableStateOf(Random.nextInt(1, 11)) }
    var round by remember { mutableStateOf(1) }
    var wins by remember { mutableStateOf(0) }
    var done by remember { mutableStateOf(false) }

    fun play(higher: Boolean) {
        val next = Random.nextInt(1, 11)
        val ok = if (higher) next > current else next < current
        if (ok) wins++
        current = next
        if (round >= 3) {
            done = true
            onUpdate { st ->
                val d = if (wins >= 2) 10 else 4
                st.copy(stats = st.stats.copy(drive = (st.stats.drive + d).coerceAtMost(100)).clamped())
            }
        } else {
            round++
        }
    }

    Column {
        Text("Блеф", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Карта: $current. Следующая выше или ниже?", fontSize = 13.sp, color = RpColors.TextSecondary)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !done, onClick = { play(true) }, colors = ButtonDefaults.buttonColors(containerColor = RpColors.Crimson, contentColor = Color.White)) { Text("Выше") }
            Button(enabled = !done, onClick = { play(false) }, colors = ButtonDefaults.buttonColors(containerColor = RpColors.Elevated, contentColor = RpColors.TextPrimary)) { Text("Ниже") }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (done) "Раунд $round/3 · угадано $wins · " + if (wins >= 2) "+10 накала" else "+4 накала"
            else "Раунд $round/3 · угадано $wins",
            fontSize = 12.5.sp, fontFamily = FontFamily.Monospace, color = RpColors.TextSecondary
        )
        if (done) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack) { Text("Назад", color = RpColors.Amber) }
        }
    }
}

@Composable
private fun RiskGame(story: RpStory, onUpdate: ((RpStory) -> RpStory) -> Unit, onBack: () -> Unit) {
    var result by remember { mutableStateOf<String?>(null) }
    val chance = (0.35f + story.stats.leverage / 200f).coerceIn(0.2f, 0.85f)

    fun roll() {
        if (result != null) return
        val ok = Random.nextFloat() < chance
        result = if (ok) {
            onUpdate { st ->
                st.copy(
                    items = st.items + RpItem(newId("item"), "Трофей", 1, "выигран в риске"),
                    stats = st.stats.copy(leverage = (st.stats.leverage + 6).coerceAtMost(100)).clamped()
                )
            }
            "Удача. Трофей в рюкзаке, +6 влияния."
        } else {
            onUpdate { st -> st.copy(stats = st.stats.copy(suspicion = (st.stats.suspicion + 15).coerceAtMost(100)).clamped()) }
            "Провал. +15 подозрения."
        }
    }

    Column {
        Text("Риск", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Шанс успеха: ${(chance * 100).toInt()}% · зависит от влияния.", fontSize = 12.5.sp, color = RpColors.TextMuted)
        Spacer(Modifier.height(10.dp))
        Button(enabled = result == null, onClick = { roll() }, colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))) {
            Text("Рискнуть")
        }
        Spacer(Modifier.height(10.dp))
        Text(result ?: "…", fontSize = 13.sp, color = if (result?.startsWith("Удача") == true) RpColors.Emerald else RpColors.Crimson)
        if (result != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack) { Text("Назад", color = RpColors.Amber) }
        }
    }
}
