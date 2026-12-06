// android/app/src/main/java/com/rolepole/app/ui/WorldScreen.kt
package com.rolepole.app.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rolepole.app.data.ApiConfig
import com.rolepole.app.network.RpClient
import com.rolepole.app.ui.theme.RpColors
import com.rolepole.app.world.*
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.sqrt

@Composable
fun WorldScreen(
    config: ApiConfig,
    playerName: String,
    onExit: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val world = remember { WorldData.createWorld() }
    var floor by remember { mutableStateOf(0) }
    var tick by remember { mutableStateOf(0) }
    var stick by remember { mutableStateOf(Offset.Zero) }
    var hudMsg by remember { mutableStateOf<String?>(null) }
    var dialogNpc by remember { mutableStateOf<Npc?>(null) }
    var nearby by remember { mutableStateOf<Npc?>(null) }
    var playerHp by remember { mutableStateOf(100) }
    var mapOpen by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var pleasureNpc by remember { mutableStateOf<Npc?>(null) }

    val density = LocalDensity.current

    // Этаж игрока должен жить в модели, иначе NPC на других этажах не находятся.
    LaunchedEffect(floor) { world.floor = floor }

    // Физический тик
    LaunchedEffect(Unit) {
        var last = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now

                val walls = WorldData.walls(world.floor)
                val sp = Physics.PLAYER_SPEED * dt
                val len = hypot(stick.x, stick.y)
                if (len > 0.08f) {
                    val nx = stick.x / len
                    val ny = stick.y / len
                    world.facingX = nx
                    world.facingY = ny
                    val (px, py) = Physics.moveWithCollision(
                        world.playerX, world.playerY,
                        nx * sp * len.coerceAtMost(1f),
                        ny * sp * len.coerceAtMost(1f),
                        walls
                    )
                    world.playerX = px
                    world.playerY = py
                }

                Physics.stepNpcs(world, dt, walls)

                // выход на лестнице
                val stairs = WorldData.stairsAt(world.floor)
                if (stairs.contains(world.playerX, world.playerY)) {
                    hudMsg = "Лестница: используй кнопку этажа"
                }

                nearby = Physics.nearest(world)
                tick++
            }
        }
    }

    fun actionHit() {
        val target = nearby ?: return
        if (System.currentTimeMillis() < target.koUntil) return
        world.swingUntil = System.currentTimeMillis() + 220

        // Добивание: лежащего можно добить.
        if (target.hp <= 0) {
            target.dead = true
            target.grabbed = false
            target.memory += "Игрок добил его(её)."
            hudMsg = "${target.name} мёртв(а)."
            return
        }

        target.hp = (target.hp - 18).coerceAtLeast(0)
        target.mood = NpcMood.ANGRY
        target.memory += "Игрок ударил его(её) в школе."
        val (tx, ty) = Physics.push(target.x, target.y, world.playerX, world.playerY, 46f, WorldData.walls(floor))
        target.x = tx; target.y = ty
        hudMsg = if (target.hp <= 0) {
            target.koUntil = System.currentTimeMillis() + 8000
            "${target.name}: 0/100 — лежит. Удар ещё раз добьёт."
        } else {
            "${target.name}: ${target.hp}/100"
        }
        if (target.hp > 0 && kotlin.random.Random.nextFloat() < 0.4f) {
            playerHp = (playerHp - 7).coerceAtLeast(0)
            if (playerHp <= 0) gameOver = true
        }
    }

    fun actionGrab() {
        val target = nearby ?: return
        if (target.dead) { hudMsg = "Это уже труп."; return }
        if (System.currentTimeMillis() < target.koUntil) return
        target.grabbed = !target.grabbed
        target.mood = if (target.grabbed) NpcMood.SCARED else NpcMood.ANNOYED
        target.memory += if (target.grabbed) "Игрок удержал его(её)." else "Игрок отпустил."
        hudMsg = if (target.grabbed) "${target.name} в захвате" else "Отпущено"
    }

    fun actionLift() {
        val target = nearby ?: return
        target.floor = (floor + 1) % 3
        val room = WorldData.rooms(target.floor).first()
        target.x = room.rect.cx
        target.y = room.rect.cy
        hudMsg = "${target.name} ушёл на ${WorldData.floors[target.floor]}"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RpColors.Obsidian)
    ) {
        WorldCanvas(world, floor, tick, playerHp)

        // верхняя панель
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onExit) {
                Icon(Icons.Rounded.Close, "Выйти", tint = RpColors.TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(WorldData.floors[floor], fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Ты: $playerName · ${playerHp} HP",
                    fontSize = 11.sp,
                    color = if (playerHp > 40) RpColors.TextMuted else RpColors.Crimson
                )
            }
            IconButton(onClick = { mapOpen = !mapOpen }) {
                Icon(Icons.Rounded.Map, "Карта", tint = RpColors.Amber)
            }
        }

        // карта
        if (mapOpen) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RpColors.Panel.copy(alpha = 0.96f),
                border = androidx.compose.foundation.BorderStroke(1.dp, RpColors.BorderAmber),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 70.dp, end = 12.dp)
                    .size(220.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text("Карта школы", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    MapCanvas(world, floor, Modifier.fillMaxSize())
                }
            }
        }

        // подсказка
        hudMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = RpColors.Elevated.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 76.dp)
            ) {
                Text(msg, fontSize = 12.sp, color = RpColors.TextSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }

        // бейдж ближайшего
        nearby?.let { npc ->
            val dist = Physics.dist(world.playerX, world.playerY, npc.x, npc.y).toInt()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RpColors.Panel.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, RpColors.BorderSubtle),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 210.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(npc.palette))
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(npc.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${npc.role} · ${npc.hp} HP · $dist", fontSize = 10.5.sp, color = RpColors.TextMuted)
                    }
                }
            }
        }

        // кнопки действий
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            ActionBtn("Говорить", Icons.Rounded.Chat, enabled = nearby != null && nearby?.dead == false) {
                dialogNpc = nearby
            }
            ActionBtn(
                if (nearby?.hp == 0 && nearby?.dead == false) "Добить" else "Ударить",
                Icons.Rounded.SportsMma,
                enabled = nearby != null
            ) { actionHit() }
            ActionBtn(if (nearby?.grabbed == true) "Отпустить" else "Схватить", Icons.Rounded.BackHand, enabled = nearby != null && nearby?.dead == false) { actionGrab() }
            if (nearby?.grabbed == true && nearby?.dead == false) {
                ActionBtn("Близость", Icons.Rounded.Favorite, enabled = true) {
                    pleasureNpc = nearby
                }
            }
            ActionBtn("Этаж +1", Icons.Rounded.Stairs, enabled = true) {
                floor = (floor + 1) % 3
                hudMsg = WorldData.floors[floor]
            }
            ActionBtn("Уйти", Icons.Rounded.ExitToApp, enabled = nearby != null) { actionLift() }
        }

        // джойстик
        Joystick(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 30.dp)
                .size(140.dp)
        ) { vec -> stick = vec }

        if (dialogNpc != null) {
            NpcDialog(
                npc = dialogNpc!!,
                config = config,
                playerName = playerName,
                encounter = if (dialogNpc!!.grabbed) "близость" else "разговор",
                onClose = { dialogNpc = null },
                onFact = { fact -> dialogNpc?.memory?.add(fact) }
            )
        }

        if (pleasureNpc != null) {
            PleasureGame(
                npc = pleasureNpc!!,
                onDone = { score ->
                    val t = pleasureNpc
                    if (t != null) {
                        t.mood = NpcMood.TURNED_ON
                        t.memory += if (score >= 4) "Был близкий контакт, очень горячо." else "Был близкий контакт."
                        dialogNpc = t
                    }
                    pleasureNpc = null
                },
                onCancel = { pleasureNpc = null }
            )
        }

        if (gameOver) {
            Surface(
                color = Color(0xCC0C0D12),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text("Тебя вырубили", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = RpColors.Crimson)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        playerHp = 100
                        gameOver = false
                        world.playerX = 420f
                        world.playerY = 520f
                    }) { Text("Встать") }
                }
            }
        }
    }
}

@Composable
private fun ActionBtn(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) RpColors.Elevated else RpColors.Elevated.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (enabled) RpColors.BorderSoft else RpColors.BorderSubtle)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Icon(icon, null, tint = if (enabled) RpColors.Amber else RpColors.TextMuted, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, fontSize = 12.5.sp, color = if (enabled) RpColors.TextPrimary else RpColors.TextMuted)
        }
    }
}

@Composable
private fun Joystick(modifier: Modifier = Modifier, onChange: (Offset) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    var sizePx by remember { mutableStateOf(1f) }

    Box(
        modifier = modifier
            .onSizeChanged { sizePx = it.width / 2f }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onChange(Offset.Zero) },
                    onDragEnd = { knob = Offset.Zero; onChange(Offset.Zero) },
                    onDragCancel = { knob = Offset.Zero; onChange(Offset.Zero) },
                    onDrag = { change, drag ->
                        change.consume()
                        var nx = knob.x + drag.x
                        var ny = knob.y + drag.y
                        val len = hypot(nx, ny)
                        val max = sizePx * 0.62f
                        if (len > max) {
                            nx = nx / len * max
                            ny = ny / len * max
                        }
                        knob = Offset(nx, ny)
                        onChange(Offset(nx / max, ny / max))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Color(0x33FFFFFF), radius = r, center = center)
            drawCircle(Color(0x55E2A857), radius = r, center = center, style = Stroke(width = 2f))
            drawCircle(
                Color(0xCCE2A857),
                radius = r * 0.34f,
                center = center + Offset(knob.x, knob.y)
            )
        }
    }
}

@Composable
private fun WorldCanvas(world: WorldState, floor: Int, tick: Int, playerHp: Int) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val frame = tick
        val camX = world.playerX
        val camY = world.playerY
        val scale = 1f
        val ox = size.width / 2f - camX * scale
        val oy = size.height / 2f - camY * scale

        // фон-пол
        drawRect(Color(0xFF0E1118))
        for (room in WorldData.rooms(floor)) {
            drawRoundRect(
                color = Color(room.tint),
                topLeft = Offset(room.rect.x * scale + ox, room.rect.y * scale + oy),
                size = Size(room.rect.w * scale, room.rect.h * scale),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = Color(0x22000000),
                topLeft = Offset(room.rect.x * scale + ox, room.rect.y * scale + oy),
                size = Size(room.rect.w * scale, room.rect.h * scale),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f),
                style = Stroke(width = 2f)
            )
        }

        // сетка пола
        var gx = 0f
        while (gx < WorldData.FLOOR_W) {
            drawLine(Color(0x0AFFFFFF), Offset(gx * scale + ox, oy), Offset(gx * scale + ox, WorldData.FLOOR_H * scale + oy), 1f)
            gx += 80f
        }
        var gy = 0f
        while (gy < WorldData.FLOOR_H) {
            drawLine(Color(0x0AFFFFFF), Offset(ox, gy * scale + oy), Offset(WorldData.FLOOR_W * scale + ox, gy * scale + oy), 1f)
            gy += 80f
        }

        // стены
        for (w in WorldData.walls(floor)) {
            drawRoundRect(
                color = Color(0xFF2A2F3E),
                topLeft = Offset(w.x * scale + ox, w.y * scale + oy),
                size = Size(w.w * scale, w.h * scale),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = Color(0xFF3C4356),
                topLeft = Offset(w.x * scale + ox, w.y * scale + oy),
                size = Size(w.w * scale, (w.h * 0.35f) * scale),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
        }

        // лестница
        val st = WorldData.stairsAt(floor)
        drawRoundRect(
            color = Color(0x55E2A857),
            topLeft = Offset(st.x * scale + ox, st.y * scale + oy),
            size = Size(st.w * scale, st.h * scale),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
        )

        // NPC
        for (npc in world.npcs) {
            if (npc.floor != floor) continue
            val px = npc.x * scale + ox
            val py = npc.y * scale + oy
            val ko = System.currentTimeMillis() < npc.koUntil

            drawCircle(Color(0x33000000), radius = 22f, center = Offset(px, py + 8f))
            drawCircle(
                color = Color(npc.palette),
                radius = 17f,
                center = Offset(px, py)
            )
            if (ko) {
                drawCircle(Color(0xCCFFFFFF), radius = 6f, center = Offset(px - 6f, py - 4f))
                drawCircle(Color(0xCCFFFFFF), radius = 6f, center = Offset(px + 6f, py - 4f))
            } else {
                drawCircle(Color(0xCC101218), radius = 3.2f, center = Offset(px - 5f, py - 3f))
                drawCircle(Color(0xCC101218), radius = 3.2f, center = Offset(px + 5f, py - 3f))
            }
            drawCircle(
                color = Color(0x88FFFFFF),
                radius = 17f,
                center = Offset(px, py),
                style = Stroke(width = if (npc.grabbed) 3.5f else 1.5f)
            )
            // полоска HP
            if (npc.hp < 100) {
                drawRoundRect(
                    color = Color(0xCCD1666C),
                    topLeft = Offset(px - 18f, py - 28f),
                    size = Size(36f * (npc.hp / 100f), 4f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                )
            }
        }

        // игрок
        val px = world.playerX * scale + ox
        val py = world.playerY * scale + oy
        val swing = System.currentTimeMillis() < world.swingUntil
        drawCircle(Color(0x33000000), radius = 24f, center = Offset(px, py + 9f))
        drawCircle(
            color = if (swing) Color(0xFFF3B45C) else Color(0xFF8FC7FF),
            radius = 19f + (frame % 40) * 0.03f,
            center = Offset(px, py)
        )
        drawCircle(Color(0xCC0C0D12), radius = 3.5f, center = Offset(px - 6f, py - 3f))
        drawCircle(Color(0xCC0C0D12), radius = 3.5f, center = Offset(px + 6f, py - 3f))
        // направление
        val fx = world.facingX
        val fy = world.facingY
        if (fx != 0f || fy != 0f) {
            drawLine(
                Color(0xCCFFFFFF),
                Offset(px, py),
                Offset(px + fx * 26f, py + fy * 26f),
                3f
            )
        }
        // кольцо при ударе
        if (swing) {
            drawCircle(Color(0x66F3B45C), radius = 40f, center = Offset(px, py), style = Stroke(width = 4f))
        }
    }
}

@Composable
private fun MapCanvas(world: WorldState, floor: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / WorldData.FLOOR_W
        val sy = size.height / WorldData.FLOOR_H
        for (room in WorldData.rooms(floor)) {
            drawRoundRect(
                color = Color(room.tint),
                topLeft = Offset(room.rect.x * sx, room.rect.y * sy),
                size = Size(room.rect.w * sx, room.rect.h * sy),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = Color(0x66FFFFFF),
                topLeft = Offset(room.rect.x * sx, room.rect.y * sy),
                size = Size(room.rect.w * sx, room.rect.h * sy),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
                style = Stroke(width = 1f)
            )
        }
        for (npc in world.npcs) {
            if (npc.floor != floor) continue
            drawCircle(Color(npc.palette), radius = 2.6f, center = Offset(npc.x * sx, npc.y * sy))
        }
        drawCircle(Color(0xFFFFFFFF), radius = 3.4f, center = Offset(world.playerX * sx, world.playerY * sy))
    }
}

// ---------------------------------------------------------------- ДИАЛОГ

@Composable
private fun NpcDialog(
    npc: Npc,
    config: ApiConfig,
    playerName: String,
    encounter: String,
    onClose: () -> Unit,
    onFact: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val lines = remember { mutableStateListOf<Pair<Boolean, String>>() }
    LaunchedEffect(npc.id) {
        if (lines.isEmpty()) {
            if (npc.memory.isEmpty()) {
                lines += false to "*${npc.name} замечает тебя и чуть поворачивается.*"
            } else {
                lines += false to "*${npc.name} смотрит на тебя, помня прошлое.*"
            }
        }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .imePadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            color = RpColors.Panel,
            border = androidx.compose.foundation.BorderStroke(1.dp, RpColors.BorderAmber),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(npc.palette))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(npc.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            "${npc.role} · ${npc.hp} HP · ${encounter}",
                            fontSize = 11.sp,
                            color = RpColors.TextMuted
                        )
                    }
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Закрыть", tint = RpColors.TextSecondary) }
                }
                Spacer(Modifier.height(8.dp))

                if (npc.memory.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RpColors.Elevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Память: " + npc.memory.takeLast(3).joinToString(" · "),
                            fontSize = 11.sp,
                            color = RpColors.TextMuted,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(lines.size) { idx ->
                        val (mine, text) = lines[idx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (mine) RpColors.Amber.copy(alpha = 0.15f) else RpColors.Elevated,
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Text(
                                    text,
                                    fontSize = 13.sp,
                                    color = RpColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text(if (encounter == "близость") "Что ты делаешь…" else "Скажи что-нибудь…") },
                        modifier = Modifier.weight(1f),
                        maxLines = 3
                    )
                    IconButton(
                        enabled = draft.isNotBlank() && !busy,
                        onClick = {
                            val text = draft.trim()
                            if (text.isEmpty()) return@IconButton
                            draft = ""
                            lines += true to "$playerName: $text"
                            busy = true
                            scope.launch {
                                val reply = RpClient.generateNpcReply(
                                    npcName = npc.name,
                                    npcRole = npc.role,
                                    memory = npc.memory.toList(),
                                    history = lines.takeLast(8).map { it.second },
                                    playerText = text,
                                    encounter = encounter,
                                    config = config
                                )
                                busy = false
                                if (reply.isNullOrBlank()) {
                                    lines += false to "*${npc.name} молчит.*"
                                } else {
                                    lines += false to reply
                                    onFact("Был разговор: «${text.take(60)}»")
                                }
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (draft.isNotBlank()) RpColors.Amber else RpColors.Elevated)
                    ) {
                        Icon(Icons.Rounded.Send, "Отправить", tint = Color(0xFF151008))
                    }
                }
                if (busy) {
                    Text("печатает…", fontSize = 11.sp, color = RpColors.TextMuted, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}








// ---------------------------------------------------------------- СЕКС-МИНИ-ИГРА

private class Drop(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var r: Float
)

@Composable
private fun PleasureGame(npc: Npc, onDone: (Int) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    val vib = remember { ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator }

    fun buzz(ms: Long, amp: Int = 150) {
        val v = vib ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, amp.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    val slotY = 0.40f
    var shaftY by remember { mutableStateOf(0.86f) }
    var level by remember { mutableStateOf(0f) }
    var cycles by remember { mutableStateOf(0) }
    var inside by remember { mutableStateOf(false) }
    var insertedOnce by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var pulse by remember { mutableStateOf(0f) }
    var lastBuzz by remember { mutableStateOf(0L) }
    var emitUntil by remember { mutableStateOf(0L) }
    var pulseCount by remember { mutableStateOf(0) }
    val drops = remember { mutableStateListOf<Drop>() }
    var canvasH by remember { mutableStateOf(1f) }
    var canvasW by remember { mutableStateOf(1f) }

    LaunchedEffect(Unit) {
        var last = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                pulse = (pulse - dt * 2.2f).coerceAtLeast(0f)
                if (!finished) level = (level - dt * 0.012f).coerceAtLeast(0f)

                // физика капель
                if (drops.isNotEmpty()) {
                    val it = drops.iterator()
                    while (it.hasNext()) {
                        val d = it.next()
                        d.vy += 1150f * dt
                        d.x += d.vx * dt
                        d.y += d.vy * dt
                        d.life -= dt
                        if (d.life <= 0f || d.y > canvasH + 40f) it.remove()
                    }
                }

                // эмиссия струи
                val nowMs = System.currentTimeMillis()
                if (finished && nowMs < emitUntil) {
                    if (nowMs - lastBuzz > 55L) {
                        lastBuzz = nowMs
                        pulseCount++
                        val headX = canvasW / 2f
                        val headY = canvasH * slotY + 6f
                        repeat(9) {
                            val spread = (-0.55f + kotlin.random.Random.nextFloat() * 1.1f)
                            val power = 420f + kotlin.random.Random.nextFloat() * 260f
                            drops += Drop(
                                x = headX + spread * 14f,
                                y = headY,
                                vx = spread * power * 0.8f,
                                vy = -power,
                                life = 0.9f + kotlin.random.Random.nextFloat() * 0.6f,
                                r = 3f + kotlin.random.Random.nextFloat() * 4f
                            )
                        }
                        buzz(30, 200)
                    }
                }
            }
        }
    }

    fun onMove(newY: Float, moved: Float) {
        val headIn = newY <= slotY + 0.10f
        if (headIn) {
            insertedOnce = true
            inside = true
            if (!finished) {
                val gain = (moved * 0.75f).coerceAtMost(0.03f)
                if (gain > 0.0003f) {
                    level = (level + gain).coerceAtMost(1f)
                    pulse = 1f
                }
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastBuzz > 120) {
                    lastBuzz = nowMs
                    buzz(20, (100 + level * 110).toInt())
                }
            }
        } else if (newY >= slotY + 0.20f) {
            if (inside) {
                inside = false
                if (!finished) {
                    cycles++
                    level = (level + 0.02f).coerceAtMost(1f)
                    buzz(30, 170)
                }
            }
        }
        if (level >= 1f && !finished) {
            finished = true
            emitUntil = System.currentTimeMillis() + 1500L
            pulseCount = 0
            buzz(900, 255)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6000000)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = RpColors.Panel,
            border = androidx.compose.foundation.BorderStroke(1.dp, RpColors.BorderAmber),
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(npc.palette))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Близость · " + npc.name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    when {
                        finished -> "Финал. Член свободен — можно двигать дальше."
                        !insertedOnce -> "Тяни вверх — войди."
                        else -> "Вводи и выводи: каждый проход внутри наполняет шкалу."
                    },
                    fontSize = 11.5.sp,
                    color = RpColors.TextMuted
                )
                Spacer(Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 340.dp, max = 480.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1A1E2B), Color(0xFF0A0D13))
                            )
                        )
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val delta = drag.y / size.height.toFloat() * 0.8f
                                val ny = (shaftY + delta).coerceIn(0.08f, 0.96f)
                                shaftY = ny
                                onMove(ny, kotlin.math.abs(delta))
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        canvasW = size.width
                        canvasH = size.height
                        val w = size.width
                        val h = size.height
                        val cx = w * 0.5f
                        val cy = h * slotY

                        // ——— тело
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(npc.palette).copy(alpha = 0.20f),
                                    Color(0x00000000)
                                ),
                                center = Offset(cx, h * 0.45f),
                                radius = w * 0.55f
                            ),
                            topLeft = Offset(cx - w * 0.40f, h * 0.02f),
                            size = Size(w * 0.80f, h * 0.96f)
                        )
                        drawOval(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF2C2432), Color(0xFF191420))
                            ),
                            topLeft = Offset(cx - w * 0.30f, h * 0.08f),
                            size = Size(w * 0.60f, h * 0.78f)
                        )

                        // ——— вульва
                        val outerRx = 108f
                        val outerRy = 136f

                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFE3ADB2), Color(0xFFA0606A), Color(0xFF6E3A45)),
                                center = Offset(cx, cy - outerRy * 0.30f),
                                radius = outerRy * 1.5f
                            ),
                            topLeft = Offset(cx - outerRx, cy - outerRy),
                            size = Size(outerRx * 2f, outerRy * 2f)
                        )
                        // тени у краёв губ
                        drawOval(
                            color = Color(0x66703540),
                            topLeft = Offset(cx - outerRx * 0.95f, cy - outerRy * 0.95f),
                            size = Size(outerRx * 1.9f, outerRy * 1.9f),
                            style = Stroke(width = 10f)
                        )
                        // малые губы
                        drawOval(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFF8CBD0), Color(0xFFD68C96), Color(0xFFB26A76))
                            ),
                            topLeft = Offset(cx - 60f, cy - 92f),
                            size = Size(120f, 184f)
                        )
                        // складки малых губ
                        drawArc(
                            color = Color(0x55A85763),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - 44f, cy - 62f),
                            size = Size(88f, 130f),
                            style = Stroke(width = 3f)
                        )
                        drawArc(
                            color = Color(0x448A4550),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - 32f, cy - 48f),
                            size = Size(64f, 104f),
                            style = Stroke(width = 2f)
                        )
                        // клитор с капюшоном
                        drawOval(
                            color = Color(0xFFC9828C),
                            topLeft = Offset(cx - 22f, cy - 112f),
                            size = Size(44f, 34f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFFFD8DE), Color(0xFFE08C98)),
                                center = Offset(cx - 2f, cy - 98f),
                                radius = 18f
                            ),
                            radius = 13f,
                            center = Offset(cx, cy - 98f)
                        )
                        // лобковые волоски
                        for (i in 0 until 26) {
                            val px = cx - 62f + (i * 5f)
                            val py = cy - 132f + (i % 3) * 4f
                            drawLine(
                                color = Color(0x552B1A22),
                                start = Offset(px, py),
                                end = Offset(px + 2f, py - 7f),
                                strokeWidth = 2f
                            )
                        }

                        // ——— вход
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF120508), Color(0xFF3A111C), Color(0xFF5E2231)),
                                center = Offset(cx, cy + 2f),
                                radius = 48f
                            ),
                            topLeft = Offset(cx - 30f, cy - 34f),
                            size = Size(60f, 96f)
                        )
                        // влага
                        drawOval(
                            color = Color(0x99FFEAF1),
                            topLeft = Offset(cx - 24f, cy + 34f),
                            size = Size(18f, 26f)
                        )
                        drawOval(
                            color = Color(0x66FFEAF1),
                            topLeft = Offset(cx + 6f, cy + 20f),
                            size = Size(11f, 17f)
                        )

                        // ——— стержень
                        val sy = h * shaftY
                        val shaftW = 54f
                        val headH = 78f
                        val shaftTop = sy - headH - 12f
                        val shaftBottom = sy + 124f

                        fun drawShaft() {
                            // мошонка
                            drawOval(
                                color = Color(0xFFC48E7C),
                                topLeft = Offset(cx - 40f, shaftBottom - 30f),
                                size = Size(80f, 62f)
                            )
                            drawOval(
                                color = Color(0x44A87060),
                                topLeft = Offset(cx - 40f, shaftBottom - 30f),
                                size = Size(80f, 62f),
                                style = Stroke(width = 2f)
                            )
                            // ствол
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFFCBA98C), Color(0xFFF0DFCC), Color(0xFFC09B7C))
                                ),
                                topLeft = Offset(cx - shaftW / 2f, shaftTop + 44f),
                                size = Size(shaftW, shaftBottom - shaftTop - 44f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(shaftW / 2f, shaftW / 2f)
                            )
                            // венчик
                            drawOval(
                                color = Color(0x33B26F63),
                                topLeft = Offset(cx - shaftW / 2f - 2f, shaftTop + 52f),
                                size = Size(shaftW + 4f, 18f)
                            )
                            // головка
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFF7B2B4), Color(0xFFD27A80), Color(0xFFA4545C)),
                                    center = Offset(cx - 10f, shaftTop + 26f),
                                    radius = 52f
                                ),
                                topLeft = Offset(cx - shaftW / 2f - 5f, shaftTop),
                                size = Size(shaftW + 10f, headH)
                            )
                            drawOval(
                                color = Color(0x77FFE2E5),
                                topLeft = Offset(cx - shaftW / 2f + 4f, shaftTop + 8f),
                                size = Size(shaftW * 0.5f, 26f)
                            )
                            drawOval(
                                color = Color(0xFF7A3540),
                                topLeft = Offset(cx - 5f, shaftTop + 14f),
                                size = Size(10f, 18f)
                            )
                            // вены
                            drawLine(Color(0x44A9705F), Offset(cx - 13f, shaftTop + 92f), Offset(cx - 8f, shaftBottom - 26f), 3f)
                            drawLine(Color(0x33A9705F), Offset(cx + 14f, shaftTop + 104f), Offset(cx + 9f, shaftBottom - 34f), 2.5f)
                        }

                        if (!inside) {
                            drawShaft()
                        } else {
                            clipRect(left = 0f, top = cy - 8f, right = w, bottom = h) {
                                drawShaft()
                            }
                            // обхват поверх
                            drawOval(
                                color = Color(0xCCB76C77),
                                topLeft = Offset(cx - 42f, cy - 48f),
                                size = Size(84f, 56f)
                            )
                            drawOval(
                                color = Color(0xFF2A0D16),
                                topLeft = Offset(cx - 23f, cy - 27f),
                                size = Size(46f, 42f)
                            )
                            drawOval(
                                color = Color(0x77FFD9E2),
                                topLeft = Offset(cx - 32f, cy - 32f),
                                size = Size(64f, 64f),
                                style = Stroke(width = 3f)
                            )
                            drawCircle(
                                color = Color(0x55FFD9E2),
                                radius = 48f + pulse * 10f + level * 18f,
                                center = Offset(cx, cy + 4f),
                                style = Stroke(width = 2f)
                            )
                        }

                        // ——— капли
                        for (d in drops) {
                            drawCircle(
                                color = Color(0xFFF7EEDD).copy(alpha = d.life.coerceIn(0f, 1f)),
                                radius = d.r,
                                center = Offset(d.x, d.y)
                            )
                        }

                        // ——— шкала
                        val barX = w - 22f
                        drawRoundRect(
                            color = Color(0xFF1C202D),
                            topLeft = Offset(barX, h * 0.06f),
                            size = Size(12f, h * 0.88f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                        )
                        val fillH = h * 0.88f * level
                        drawRoundRect(
                            color = if (level > 0.85f) RpColors.Crimson else RpColors.Amber,
                            topLeft = Offset(barX, h * 0.06f + (h * 0.88f - fillH)),
                            size = Size(12f, fillH),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("ходы $cycles", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = RpColors.TextSecondary)
                    Text("шкала ${(level * 100).toInt()}%", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = RpColors.Amber)
                    Text(if (inside) "внутри" else "снаружи", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = RpColors.Crimson)
                }

                Spacer(Modifier.height(10.dp))
                if (!finished) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (!insertedOnce) "Веди головку вверх, к щели" else "Вводи и выводи",
                            fontSize = 11.5.sp,
                            color = RpColors.TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onCancel) { Text("Стоп") }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                level = 0f
                                cycles = 0
                                finished = false
                                emitUntil = 0L
                                drops.clear()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Ещё раз") }
                        Button(
                            onClick = { onDone(5) },
                            colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008)),
                            modifier = Modifier.weight(1f)
                        ) { Text("Дальше — сцена") }
                    }
                }
            }
        }
    }
}
