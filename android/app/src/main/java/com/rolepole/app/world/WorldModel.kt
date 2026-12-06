// android/app/src/main/java/com/rolepole/app/world/WorldModel.kt
package com.rolepole.app.world

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

data class Rect2(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun contains(px: Float, py: Float): Boolean = px in x..(x + w) && py in y..(y + h)
    val cx: Float get() = x + w / 2f
    val cy: Float get() = y + h / 2f
}

data class Room(
    val name: String,
    val rect: Rect2,
    val floor: Int,
    val tint: Long
)

enum class NpcMood { CALM, ANNOYED, SCARED, TURNED_ON, ANGRY }

data class Npc(
    val id: String,
    val name: String,
    val role: String,
    var x: Float,
    var y: Float,
    var floor: Int,
    var hp: Int = 100,
    var mood: NpcMood = NpcMood.CALM,
    var grabbed: Boolean = false,
    var dead: Boolean = false,
    var koUntil: Long = 0L,
    var dirX: Float = 0f,
    var dirY: Float = 0f,
    var wanderTimer: Float = 0f,
    val memory: MutableList<String> = mutableListOf(),
    val dialogue: MutableList<Pair<Boolean, String>> = mutableListOf(),
    val palette: Long = 0xFFE2A857
)

data class WorldState(
    var floor: Int = 0,
    var playerX: Float = 420f,
    var playerY: Float = 520f,
    var facingX: Float = 0f,
    var facingY: Float = 1f,
    var swingUntil: Long = 0L,
    val npcs: MutableList<Npc> = mutableListOf()
)

object WorldData {
    const val FLOOR_W = 1400f
    const val FLOOR_H = 1000f

    val floors = listOf(
        "1 этаж · Гардероб и столовая",
        "2 этаж · Классы",
        "3 этаж · Кружки и крыша"
    )

    fun rooms(floor: Int): List<Room> = when (floor) {
        0 -> listOf(
            Room("Гардероб (гэтабако)", Rect2(80f, 80f, 360f, 200f), 0, 0xFF1E2230),
            Room("Коридор", Rect2(80f, 320f, 1240f, 200f), 0, 0xFF1A1E2A),
            Room("Столовая", Rect2(80f, 560f, 520f, 360f), 0, 0xFF231F1A),
            Room("Спортзал", Rect2(640f, 560f, 680f, 360f), 0, 0xFF1B2420),
            Room("Лестница", Rect2(1150f, 80f, 170f, 200f), 0, 0xFF20222C)
        )
        1 -> listOf(
            Room("Класс 2-А", Rect2(80f, 80f, 380f, 220f), 1, 0xFF1D2130),
            Room("Класс 2-Б", Rect2(500f, 80f, 380f, 220f), 1, 0xFF1D2130),
            Room("Класс 2-В", Rect2(920f, 80f, 400f, 220f), 1, 0xFF1D2130),
            Room("Коридор", Rect2(80f, 340f, 1240f, 180f), 1, 0xFF1A1E2A),
            Room("Библиотека", Rect2(80f, 560f, 560f, 360f), 1, 0xFF221E24),
            Room("Лестница", Rect2(700f, 560f, 180f, 200f), 1, 0xFF20222C),
            Room("Туалеты", Rect2(940f, 560f, 380f, 200f), 1, 0xFF1C2228)
        )
        else -> listOf(
            Room("Кружок рисования", Rect2(80f, 80f, 420f, 260f), 2, 0xFF241E26),
            Room("Кружок фотографии", Rect2(540f, 80f, 420f, 260f), 2, 0xFF1E2426),
            Room("Коридор", Rect2(80f, 380f, 1240f, 180f), 2, 0xFF1A1E2A),
            Room("Выход на крышу", Rect2(80f, 600f, 520f, 320f), 2, 0xFF1E2430),
            Room("Лестница", Rect2(660f, 600f, 180f, 200f), 2, 0xFF20222C),
            Room("Кладовая", Rect2(900f, 600f, 420f, 320f), 2, 0xFF232020)
        )
    }

    fun walls(floor: Int): List<Rect2> {
        val base = mutableListOf(
            Rect2(0f, 0f, FLOOR_W, 60f),
            Rect2(0f, FLOOR_H - 60f, FLOOR_W, 60f),
            Rect2(0f, 0f, 60f, FLOOR_H),
            Rect2(FLOOR_W - 60f, 0f, 60f, FLOOR_H)
        )
        // внутренние перегородки — тонкие, с проходами
        base += Rect2(80f, 280f, 360f, 30f)
        base += Rect2(440f, 80f, 30f, 200f)
        base += Rect2(500f, 280f, 380f, 30f)
        base += Rect2(920f, 280f, 400f, 30f)
        base += Rect2(80f, 540f, 520f, 24f)
        base += Rect2(640f, 540f, 680f, 24f)
        base += Rect2(1150f, 280f, 170f, 24f)
        return base
    }

    fun stairsAt(floor: Int): Rect2 = when (floor) {
        0 -> Rect2(1150f, 80f, 170f, 200f)
        1 -> Rect2(700f, 560f, 180f, 200f)
        else -> Rect2(660f, 600f, 180f, 200f)
    }

    val npcSeeds = listOf(
        Triple("Аой Хаяси", "староста 2-Б", 0xFF7CB7FF),
        Triple("Юи Морита", "фотограф", 0xFFFFA96B),
        Triple("Рин Куросава", "тихая, из кофейни", 0xFFC39BFF),
        Triple("Хина Сато", "кулинарный кружок", 0xFF7CE0B8),
        Triple("Кэн Ито", "спортсмен", 0xFFF48FB1),
        Triple("Саю Накано", "староста 2-А", 0xFFFFD57E),
        Triple("Такэши Мори", "прогульщик", 0xFF9AA7FF),
        Triple("Мэй Фудзи", "библиотекарша-стажёр", 0xFF8FE3C4)
    )

    fun createWorld(random: Random = Random.Default): WorldState {
        val state = WorldState()
        npcSeeds.forEachIndexed { idx, (name, role, color) ->
            val floor = if (idx < 4) 1 else idx % 3
            val room = rooms(floor).random(random)
            state.npcs += Npc(
                id = "npc-$idx",
                name = name,
                role = role,
                x = room.rect.x + 40f + random.nextFloat() * (room.rect.w - 80f).coerceAtLeast(40f),
                y = room.rect.y + 40f + random.nextFloat() * (room.rect.h - 80f).coerceAtLeast(40f),
                floor = floor,
                palette = color
            )
        }
        return state
    }
}

object Physics {
    const val PLAYER_SPEED = 260f
    const val NPC_SPEED = 70f
    const val RADIUS = 18f
    const val INTERACT_DIST = 240f

    fun moveWithCollision(
        x: Float,
        y: Float,
        dx: Float,
        dy: Float,
        walls: List<Rect2>
    ): Pair<Float, Float> {
        var nx = x + dx
        var ny = y
        for (w in walls) {
            if (nx + RADIUS > w.x && nx - RADIUS < w.x + w.w && ny + RADIUS > w.y && ny - RADIUS < w.y + w.h) {
                nx = if (dx > 0) w.x - RADIUS - 0.5f else w.x + w.w + RADIUS + 0.5f
            }
        }
        ny += dy
        for (w in walls) {
            if (nx + RADIUS > w.x && nx - RADIUS < w.x + w.w && ny + RADIUS > w.y && ny - RADIUS < w.y + w.h) {
                ny = if (dy > 0) w.y - RADIUS - 0.5f else w.y + w.h + RADIUS + 0.5f
            }
        }
        return (nx.coerceIn(60f + RADIUS, WorldData.FLOOR_W - 60f - RADIUS)) to
            (ny.coerceIn(60f + RADIUS, WorldData.FLOOR_H - 60f - RADIUS))
    }

    fun dist(ax: Float, ay: Float, bx: Float, by: Float): Float = hypot(ax - bx, ay - by)

    fun nearest(state: WorldState): Npc? = state.npcs
        .filter { it.floor == state.floor }
        .minByOrNull { dist(state.playerX, state.playerY, it.x, it.y) }
        ?.takeIf { dist(state.playerX, state.playerY, it.x, it.y) <= INTERACT_DIST }

    fun stepNpcs(state: WorldState, dt: Float, walls: List<Rect2>, random: Random = Random.Default) {
        for (npc in state.npcs) {
            if (npc.floor != state.floor) continue
            if (System.currentTimeMillis() < npc.koUntil) continue
            // рядом с игроком персонаж останавливается и смотрит
            if (!npc.grabbed && dist(state.playerX, state.playerY, npc.x, npc.y) < 260f) continue
            if (npc.grabbed) {
                // держим рядом с игроком
                val ang = kotlin.math.atan2(state.playerY - npc.y, state.playerX - npc.x)
                npc.x = state.playerX - kotlin.math.cos(ang) * 46f
                npc.y = state.playerY - kotlin.math.sin(ang) * 46f
                continue
            }
            npc.wanderTimer -= dt
            if (npc.wanderTimer <= 0f) {
                npc.wanderTimer = 1.5f + random.nextFloat() * 2.5f
                val a = random.nextFloat() * Math.PI.toFloat() * 2f
                npc.dirX = kotlin.math.cos(a)
                npc.dirY = kotlin.math.sin(a)
                if (random.nextFloat() < 0.35f) { npc.dirX = 0f; npc.dirY = 0f }
            }
            val (nx, ny) = moveWithCollision(
                npc.x, npc.y,
                npc.dirX * NPC_SPEED * dt,
                npc.dirY * NPC_SPEED * dt,
                walls
            )
            if (abs(nx - npc.x) < 0.5f) npc.dirX = -npc.dirX
            if (abs(ny - npc.y) < 0.5f) npc.dirY = -npc.dirY
            npc.x = nx
            npc.y = ny
        }
    }

    fun push(x: Float, y: Float, fromX: Float, fromY: Float, force: Float, walls: List<Rect2>): Pair<Float, Float> {
        val dx = x - fromX
        val dy = y - fromY
        val len = hypot(dx, dy).coerceAtLeast(0.01f)
        return moveWithCollision(x, y, dx / len * force, dy / len * force, walls)
    }
}
