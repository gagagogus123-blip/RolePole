// android/app/src/main/java/com/rolepole/app/data/Models.kt
package com.rolepole.app.data

import com.rolepole.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject

data class RpPersona(
    val id: String,
    val name: String,
    val subtitle: String,
    val appearance: String,
    val bio: String
)

data class RpCharacter(
    val id: String,
    val name: String,
    val role: String,
    val glyph: String,
    val accentHex: Long,
    val personality: String,
    val systemPrompt: String,
    val greeting: String
)

data class RpScene(
    val location: String,
    val time: String,
    val atmosphere: String,
    val tension: Int,
    val notes: String
)

data class RpLoreEntry(
    val id: String,
    val title: String,
    val keywords: String,
    val content: String,
    val pinned: Boolean,
    val accentHex: Long = 0L
)

data class RpChronicleChapter(
    val id: String,
    val title: String,
    val summary: String,
    val coveredCount: Int
)

data class RpMessage(
    val id: String,
    val role: String, // "user" | "assistant"
    val speaker: String,
    val content: String,
    val timestampMs: Long
)

data class RpStory(
    val id: String,
    val title: String,
    val genre: String,
    val characterId: String,
    val personaId: String,
    val style: String,
    val lengthPref: String,
    val authorsNote: String,
    val scene: RpScene,
    val lorebook: List<RpLoreEntry>,
    val messages: List<RpMessage>,
    val memoryFacts: List<String> = emptyList(),
    val chronicleChapters: List<RpChronicleChapter> = emptyList(),
    val archivedMessageCount: Int = 0
)

data class RpStore(
    val activeStoryId: String,
    val personas: List<RpPersona>,
    val characters: List<RpCharacter>,
    val stories: List<RpStory>,
    val storeVersion: Int = 3
)

data class ApiConfig(
    val providerPreset: String = "opencode-go",
    val baseUrl: String = "https://opencode.ai/zen/go/v1/chat/completions",
    val apiFormat: String = "openai",
    val apiKey: String = DefaultSeeds.DEFAULT_OPENCODE_KEY,
    val model: String = "deepseek-v4.1-flash",
    val temperature: Float = 0.85f,
    val maxTokens: Int = 2400,
    val contextMessages: Int = 100,
    val archivistEnabled: Boolean = true,
    val archivistModel: String = "deepseek-v4.1-flash",
    val configVersion: Int = 4
) {
    val hasKey: Boolean get() = apiKey.isNotBlank()
}

object DefaultSeeds {
    val DEFAULT_OPENCODE_KEY: String get() = BuildConfig.OPENCODE_API_KEY

    fun defaultConfig() = ApiConfig()

    fun sakuraPersona() = RpPersona(
        id = "persona-student",
        name = "Рэн Такахаси",
        subtitle = "Ученик 2-Б · Новенький",
        appearance = "Аккуратная школьная форма старшей школы Сакурагаока, лёгкая улыбка, чуть растрёпанные тёмные волосы и спокойный внимательный взгляд.",
        bio = "Недавно перевёлся в класс 2-Б весенним семестром. Добродушный, отзывчивый и внимательный к деталям — сам не замечает, как легко располагает к себе девушек вокруг."
    )

    fun sakuraCharacter(): RpCharacter {
        val greeting = "*Утренняя перемена в классе 2-Б только началась: классный руководитель коротко представил тебя классу и вышел, оставив за собой обычный гул голосов и скрип стульев. Из приоткрытого окна тянет прохладным апрельским воздухом.*\n\n*За соседней партой девушка с тёмными волосами, собранными в аккуратный хвост, дописывает что-то в тетрадь, затем достаёт из папки два распечатанных листа и спокойно кладёт на край твоего стола.*\n\n\"Держи расписание и схему кабинетов — в первый день тут легко перепутать крылья,\"\n\n*говорит она ровно, без лишнего пафоса, мельком глянув на тебя.* \"Я Аой, староста. Если что-то не разберёшь — я сижу рядом.\"\n\n*Через две парты девушка в наушниках на шее, листавшая что-то в телефоне, на секунду поднимает взгляд и лениво усмехается.*\n\n\"Кстати, в автомате на втором этаже кофе вечно еле тёплый, не бери,\" *добавляет Юи будничным тоном и снова утыкается в экран.* \"Нормальный — только у входа.\""
        return RpCharacter(
            id = "char-sakura-gm",
            name = "Сакурагаока",
            role = "Школьная жизнь · Повседневность",
            glyph = "СК",
            accentHex = 0xFFE88EA8,
            personality = "Живая, приземлённая и достоверная японская старшая школа без аниме-штампов: обычные подростки, свои дела, нормальная дистанция и постепенное сближение.",
            systemPrompt = "Ты ведёшь реалистичную, тёплую и психологически достоверную историю в сеттинге японской старшей школы (повседневность, романтика, без откровенного 18+ контента). Главный герой — Рэн. Девушки вокруг — не карикатурные архетипы, а живые люди со своими делами, границами, настроением и здоровой дистанцией. Никаких тупых аниме-клише, мгновенного обожания, нелепых падений или натянутых приглашений «пошли на крышу». Симпатия и гарем складываются медленно и естественно, через нормальные разговоры, случайные встречи после уроков, общие дела и бытовые мелочи. История БЕЗ финала и БЕЗ конца арки: время течёт плавно через уроки, перемены, дорогу домой, выходные, подработки, экзамены, фестивали и смену сезонов. Никогда не подводи финал и не пиши за игрока. Опирайся на [КНИГА ПАМЯТИ] и [ПАМЯТЬ ХРОНИКЁРА]. Действия выделяй *звёздочками*, прямую речь — \"кавычками\", разделяя их пустой строкой.",
            greeting = greeting
        )
    }

    fun sakuraStory(now: Long = System.currentTimeMillis()): RpStory {
        val ch = sakuraCharacter()
        return RpStory(
            id = "story-sakura",
            title = "Весна в Сакурагаоке",
            genre = "Школа · Повседневность",
            characterId = ch.id,
            personaId = "persona-student",
            style = "balanced",
            lengthPref = "balanced",
            authorsNote = "Держи живой бытовой реализм без аниме-клише и навязчивости. Сближение постепенное, сюжет вечный без конца арки.",
            scene = RpScene(
                location = "Старшая школа Сакурагаока, кабинет 2-Б",
                time = "08:30 · Апрельское утро, перемена",
                atmosphere = "Обычный шум класса, прохлада из окна, запах мела",
                tension = 15,
                notes = "Рэн только что перевёлся в 2-Б. Соседка по парте — Аой Хаяси, чуть дальше — Юи Морита. Позже в школе или по дороге домой можно естественно пересечься с Рин и Хиной."
            ),
            lorebook = listOf(
                RpLoreEntry(
                    id = "lore-aoi",
                    title = "Аой Хаяси (Староста 2-Б)",
                    keywords = "аой, хаяси, староста, класс, парта",
                    content = "Соседка Рэна по парте и староста класса 2-Б. Спокойная, собранная, держит комфортную дистанцию, но без высокомерия. Ценит адекватность и тихий юмор; дома возится с котом и иногда приносит свою выпечку, но не афиширует это.",
                    pinned = true,
                    accentHex = 0xFF7CB7FF
                ),
                RpLoreEntry(
                    id = "lore-yui",
                    title = "Юи Морита (Фото-кружок)",
                    keywords = "юи, морита, фото, камера, кружок",
                    content = "Одноклассница через пару парт. Снимает город и людей на старую плёнку, наблюдательная и прямая. Не навязывается, но легко перебрасывается парой точных замечаний и знает удобные места у станции.",
                    pinned = true,
                    accentHex = 0xFFFFA96B
                ),
                RpLoreEntry(
                    id = "lore-rin",
                    title = "Рин Куросава (Параллель 2-А)",
                    keywords = "рин, куросава, книга, кофейня, станция",
                    content = "Тихая девушка из параллельного класса, после уроков подрабатывает в небольшой кофейне с книжными полками у станции. Не любит пустой болтовни, говорит спокойно и по делу, постепенно открывается тем, кто не давит.",
                    pinned = true,
                    accentHex = 0xFFC39BFF
                ),
                RpLoreEntry(
                    id = "lore-hina",
                    title = "Хина Сато (Младшеклассница, 1-А)",
                    keywords = "хина, сато, бенто, кружок, столовая",
                    content = "Ученица на год младше, помогает в кулинарном кружке. Практичная, слегка упрямая и не любит, когда к ней относятся снисходительно; уважает спокойное общение на равных.",
                    pinned = true,
                    accentHex = 0xFF7CE0B8
                ),
                RpLoreEntry(
                    id = "lore-school",
                    title = "Школа Сакурагаока (Вечный мир)",
                    keywords = "школа, сакурагаока, урок, электричка, семестр",
                    content = "Обычная старшая школа на холме: реальное расписание, перемены, столовая, комбини и кофейня у станции. Сюжет идёт бесконечно через будни, дела и смену сезонов без искусственного финала.",
                    pinned = true,
                    accentHex = 0xFFE88EA8
                )
            ),
            messages = listOf(
                RpMessage(
                    id = "msg-init-sakura",
                    role = "assistant",
                    speaker = ch.name,
                    content = ch.greeting,
                    timestampMs = now
                )
            ),
            memoryFacts = listOf(
                "Рэн Такахаси перевёлся в класс 2-Б старшей школы Сакурагаока.",
                "Аой Хаяси (соседка по парте, староста) — спокойное шапочное знакомство, передала расписание.",
                "Юи Морита (одноклассница) — шапочное знакомство, подсказала про автоматы с кофе."
            ),
            chronicleChapters = emptyList(),
            archivedMessageCount = 0
        )
    }

    fun defaultStore(): RpStore {
        val now = System.currentTimeMillis()
        val personaId = "persona-main"
        val charKiraId = "char-kira"
        val charKaelId = "char-kael"
        val charBlankId = "char-narrator"

        val personas = listOf(
            sakuraPersona(),
            RpPersona(
                id = personaId,
                name = "Рэй",
                subtitle = "Частный фиксер / наёмник",
                appearance = "Тёмное промокшее пальто, титановый кибер-протез левого предплечья, внимательный взгляд.",
                bio = "Работает в серой зоне между корпорациями и уличными синдикатами. Всегда держит запасной план."
            )
        )

        val kiraGreeting = "*Дождь барабанит по ржавому козырьку лапшичной, размазывая малиновые огни вывесок по мокрому асфальту. В дальнем углу за запотевшим стеклом сидит Кира — капюшон натянут почти до глаз, а на столе перед ней тихо жужжит раскрытая дека с оборванным шлейфом.*\n\n*Когда дверь со звоном открывается, она даже не поднимает головы, только пальцы замирают над сенсорной панелью.*\n\n\"Ты опоздал на семь минут,\"\n\n*бросает она вполголоса, наконец скользнув по тебе настороженным взглядом.*\n\n\"Если за тобой хвост из «Арасаки» — разворачивайся прямо сейчас. У меня чип горит в слоте, времени на вежливость нет.\""

        val kaelGreeting = "*Ветер с перевала завывает в дымоходе заброшенного постоялого двора, заставляя пламя единственной свечи метаться по треснувшим балкам. Каэль сидит у очага, методично перематывая почерневшие бинты на правой ладони.*\n\n*Услышав шаги на скрипучих половицах, он замирает, не касаясь лежащего рядом серебряного кинжала, и спокойно смотрит на вошедшего.*\n\n\"Перевал закрыт с заката,\"\n\n*ровно произносит он, слегка склонив голову.*\n\n\"Либо ты очень отчаянный путник, либо ищешь того, кого в живых числить уже не принято. Садись к огню, пока буря не выбила ставни.\""

        val blankGreeting = "*Сцена пуста и ждёт первого штриха. Задай место, время, жанр или просто начни действие — мир подхватит твой ритм.*"

        val characters = listOf(
            sakuraCharacter(),
            RpCharacter(
                id = charKiraId,
                name = "Кира Векс",
                role = "Нетраннер-беглянка",
                glyph = "КВ",
                accentHex = 0xFFE2A857,
                personality = "Острая на язык, недоверчивая, но держит слово. Скрывает нервозность за сарказмом. Мыслит схемами сетей и путями отхода.",
                systemPrompt = "Ты играешь за Киру Векс в мрачном киберпанк-сеттинге. Пиши живо, от третьего лица, с вниманием к деталям окружения, звукам дождя и свету неона. Не управляй персонажем игрока. Действия выделяй *звёздочками*, а прямую речь — \"кавычками\", разделяя речь и действия абзацами.",
                greeting = kiraGreeting
            ),
            RpCharacter(
                id = charKaelId,
                name = "Каэль из Пепельной Башни",
                role = "Опальный алхимик",
                glyph = "КП",
                accentHex = 0xFFC95D63,
                personality = "Сдержанный, ироничный, привыкший к одиночеству и цене запретных знаний. Говорит размеренно, но в критический момент действует без колебаний.",
                systemPrompt = "Ты играешь за Каэля в атмосфере тёмного фэнтези. Сохраняй мрачный, тактильный тон: запах озона, старой бумаги, сырого камня и углей. Не пиши за персонажа игрока.",
                greeting = kaelGreeting
            ),
            RpCharacter(
                id = charBlankId,
                name = "Мастер Сцены",
                role = "Гибкий нарратор",
                glyph = "МС",
                accentHex = 0xFF6FA8DC,
                personality = "Адаптивный ведущий мира. Подхватывает любой жанр, сеттинг и тон, реагирует на заявки игрока.",
                systemPrompt = "Ты атмосферный ведущий ролевой игры. Развивай сцену живо, сенсорно и последовательно, оставляя пространство для выбора игрока.",
                greeting = blankGreeting
            )
        )

        val stories = listOf(
            sakuraStory(now),
            RpStory(
                id = "story-neon",
                title = "Пепел и Неон",
                genre = "Киберпанк-нуар",
                characterId = charKiraId,
                personaId = personaId,
                style = "noir",
                lengthPref = "balanced",
                authorsNote = "Держи атмосферу плотной, с акцентом на диалог, напряжение и детали нижнего города.",
                scene = RpScene(
                    location = "Сектор 9, «Красный Карп»",
                    time = "02:14 · Ночной ливень",
                    atmosphere = "Сырой озон, неон, гул вентиляции",
                    tension = 62,
                    notes = "У Киры в деке зашифрованный чип. Корпоративные дроны патрулируют верхний проспект."
                ),
                lorebook = listOf(
                    RpLoreEntry(
                        id = "lore-1",
                        title = "Протокол «Стекло»",
                        keywords = "чип, данные, протокол, арасака, дека",
                        content = "Украденный Кирой чип содержит ключи доступа к старым архивам наблюдения Сектора 9. При подключении к внешней сети оставляет тепловой след.",
                        pinned = true
                    )
                ),
                messages = listOf(
                    RpMessage(
                        id = "msg-init-1",
                        role = "assistant",
                        speaker = "Кира Векс",
                        content = kiraGreeting,
                        timestampMs = now
                    )
                )
            ),
            RpStory(
                id = "story-towers",
                title = "Хроники Серых Башен",
                genre = "Тёмное фэнтези",
                characterId = charKaelId,
                personaId = personaId,
                style = "literary",
                lengthPref = "balanced",
                authorsNote = "Медленный темп, ощущение древнего мира, цена магии.",
                scene = RpScene(
                    location = "Трактир «Сломанный Рог»",
                    time = "Поздний вечер · Буря",
                    atmosphere = "Дым очага, скрип дерева, стужа",
                    tension = 45,
                    notes = "Дорога в долину завалена. На столе у Каэля лежит запечатанный тубус из чёрной кости."
                ),
                lorebook = listOf(
                    RpLoreEntry(
                        id = "lore-3",
                        title = "Пепельная Башня",
                        keywords = "башня, алхимик, печать, орден",
                        content = "Бывшая цитадель алхимиков, сгоревшая тридцать лет назад после неудачного опыта с эфирным пламенем.",
                        pinned = true
                    )
                ),
                messages = listOf(
                    RpMessage(
                        id = "msg-init-2",
                        role = "assistant",
                        speaker = "Каэль из Пепельной Башни",
                        content = kaelGreeting,
                        timestampMs = now
                    )
                )
            ),
            RpStory(
                id = "story-sandbox",
                title = "Чистый лист",
                genre = "Свободный сценарий",
                characterId = charBlankId,
                personaId = personaId,
                style = "balanced",
                lengthPref = "balanced",
                authorsNote = "",
                scene = RpScene(
                    location = "Открытая сцена",
                    time = "Сейчас",
                    atmosphere = "Чистый старт",
                    tension = 20,
                    notes = "Слот для быстрого старта любой новой истории."
                ),
                lorebook = emptyList(),
                messages = listOf(
                    RpMessage(
                        id = "msg-init-3",
                        role = "assistant",
                        speaker = "Мастер Сцены",
                        content = blankGreeting,
                        timestampMs = now
                    )
                )
            )
        )

        return RpStore(
            activeStoryId = "story-sakura",
            personas = personas,
            characters = characters,
            stories = stories,
            storeVersion = 3
        )
    }
}

object JsonCodec {
    fun encodeConfig(c: ApiConfig): String = JSONObject().apply {
        put("providerPreset", c.providerPreset)
        put("baseUrl", c.baseUrl)
        put("apiFormat", c.apiFormat)
        put("apiKey", c.apiKey)
        put("model", c.model)
        put("temperature", c.temperature.toDouble())
        put("maxTokens", c.maxTokens)
        put("contextMessages", c.contextMessages)
        put("archivistEnabled", c.archivistEnabled)
        put("archivistModel", c.archivistModel)
        put("configVersion", c.configVersion)
    }.toString(2)

    fun decodeConfig(raw: String): ApiConfig {
        val o = JSONObject(raw)
        val ver = o.optInt("configVersion", 1)
        val rawKey = o.optString("apiKey", "")
        val rawModel = o.optString("model", "deepseek-v4.1-flash")
        val rawCtx = o.optInt("contextMessages", 100)
        val rawMaxTokens = o.optInt("maxTokens", 2400)
        val migratedKey = when {
            ver < 4 && rawKey.isBlank() -> DefaultSeeds.DEFAULT_OPENCODE_KEY
            else -> rawKey
        }
        return ApiConfig(
            providerPreset = o.optString("providerPreset", "opencode-go"),
            baseUrl = o.optString("baseUrl", "https://opencode.ai/zen/go/v1/chat/completions"),
            apiFormat = o.optString("apiFormat", "openai"),
            apiKey = migratedKey,
            model = if (ver < 2 && rawModel == "kimi-k2") "deepseek-v4.1-flash" else rawModel,
            temperature = o.optDouble("temperature", 0.85).toFloat(),
            maxTokens = if (ver < 4 && rawMaxTokens < 2400) 2400 else rawMaxTokens,
            contextMessages = if (ver < 4 && rawCtx <= 24) 100 else rawCtx,
            archivistEnabled = if (ver < 4) true else o.optBoolean("archivistEnabled", true),
            archivistModel = o.optString("archivistModel", "deepseek-v4.1-flash").ifBlank { "deepseek-v4.1-flash" },
            configVersion = 4
        )
    }

    fun encodeStore(s: RpStore): String = JSONObject().apply {
        put("activeStoryId", s.activeStoryId)
        put("storeVersion", s.storeVersion)
        put("personas", JSONArray().apply {
            s.personas.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("subtitle", p.subtitle)
                    put("appearance", p.appearance)
                    put("bio", p.bio)
                })
            }
        })
        put("characters", JSONArray().apply {
            s.characters.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("role", c.role)
                    put("glyph", c.glyph)
                    put("accentHex", c.accentHex)
                    put("personality", c.personality)
                    put("systemPrompt", c.systemPrompt)
                    put("greeting", c.greeting)
                })
            }
        })
        put("stories", JSONArray().apply {
            s.stories.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id)
                    put("title", st.title)
                    put("genre", st.genre)
                    put("characterId", st.characterId)
                    put("personaId", st.personaId)
                    put("style", st.style)
                    put("lengthPref", st.lengthPref)
                    put("authorsNote", st.authorsNote)
                    put("archivedMessageCount", st.archivedMessageCount)
                    put("memoryFacts", JSONArray().apply { st.memoryFacts.forEach { put(it) } })
                    put("chronicleChapters", JSONArray().apply {
                        st.chronicleChapters.forEach { ch ->
                            put(JSONObject().apply {
                                put("id", ch.id)
                                put("title", ch.title)
                                put("summary", ch.summary)
                                put("coveredCount", ch.coveredCount)
                            })
                        }
                    })
                    put("scene", JSONObject().apply {
                        put("location", st.scene.location)
                        put("time", st.scene.time)
                        put("atmosphere", st.scene.atmosphere)
                        put("tension", st.scene.tension)
                        put("notes", st.scene.notes)
                    })
                    put("lorebook", JSONArray().apply {
                        st.lorebook.forEach { l ->
                            put(JSONObject().apply {
                                put("id", l.id)
                                put("title", l.title)
                                put("keywords", l.keywords)
                                put("content", l.content)
                                put("pinned", l.pinned)
                                put("accentHex", l.accentHex)
                            })
                        }
                    })
                    put("messages", JSONArray().apply {
                        st.messages.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("role", m.role)
                                put("speaker", m.speaker)
                                put("content", m.content)
                                put("timestampMs", m.timestampMs)
                            })
                        }
                    })
                })
            }
        })
    }.toString(2)

    fun decodeStore(raw: String): RpStore {
        val o = JSONObject(raw)
        val ver = o.optInt("storeVersion", 1)
        val personasArr = o.getJSONArray("personas")
        val personas = (0 until personasArr.length()).map { i ->
            val p = personasArr.getJSONObject(i)
            RpPersona(
                id = p.getString("id"),
                name = p.getString("name"),
                subtitle = p.optString("subtitle", ""),
                appearance = p.optString("appearance", ""),
                bio = p.optString("bio", "")
            )
        }.toMutableList()

        val charsArr = o.getJSONArray("characters")
        val characters = (0 until charsArr.length()).map { i ->
            val c = charsArr.getJSONObject(i)
            RpCharacter(
                id = c.getString("id"),
                name = c.getString("name"),
                role = c.optString("role", ""),
                glyph = c.optString("glyph", "RP"),
                accentHex = c.optLong("accentHex", 0xFFE2A857),
                personality = c.optString("personality", ""),
                systemPrompt = c.optString("systemPrompt", ""),
                greeting = c.optString("greeting", "")
            )
        }.toMutableList()

        val storiesArr = o.getJSONArray("stories")
        val stories = (0 until storiesArr.length()).map { i ->
            val st = storiesArr.getJSONObject(i)
            val sc = st.getJSONObject("scene")
            val loreArr = st.optJSONArray("lorebook") ?: JSONArray()
            val lore = (0 until loreArr.length()).map { j ->
                val l = loreArr.getJSONObject(j)
                val lid = l.getString("id")
                val rawHex = l.optLong("accentHex", 0L)
                val migratedHex = if (rawHex != 0L) rawHex else when (lid) {
                    "lore-aoi" -> 0xFF7CB7FF
                    "lore-yui" -> 0xFFFFA96B
                    "lore-rin" -> 0xFFC39BFF
                    "lore-hina" -> 0xFF7CE0B8
                    "lore-school" -> 0xFFE88EA8
                    else -> 0L
                }
                RpLoreEntry(
                    id = lid,
                    title = l.getString("title"),
                    keywords = l.optString("keywords", ""),
                    content = l.optString("content", ""),
                    pinned = l.optBoolean("pinned", false),
                    accentHex = migratedHex
                )
            }
            val msgArr = st.optJSONArray("messages") ?: JSONArray()
            val msgs = (0 until msgArr.length()).map { j ->
                val m = msgArr.getJSONObject(j)
                RpMessage(
                    id = m.getString("id"),
                    role = m.getString("role"),
                    speaker = m.optString("speaker", ""),
                    content = m.getString("content"),
                    timestampMs = m.optLong("timestampMs", System.currentTimeMillis())
                )
            }
            val factsArr = st.optJSONArray("memoryFacts") ?: JSONArray()
            val facts = (0 until factsArr.length()).map { j -> factsArr.getString(j) }

            val chapArr = st.optJSONArray("chronicleChapters") ?: JSONArray()
            val chapters = (0 until chapArr.length()).map { j ->
                val ch = chapArr.getJSONObject(j)
                RpChronicleChapter(
                    id = ch.getString("id"),
                    title = ch.getString("title"),
                    summary = ch.getString("summary"),
                    coveredCount = ch.optInt("coveredCount", 0)
                )
            }

            RpStory(
                id = st.getString("id"),
                title = st.getString("title"),
                genre = st.optString("genre", "RP"),
                characterId = st.getString("characterId"),
                personaId = st.getString("personaId"),
                style = st.optString("style", "balanced"),
                lengthPref = st.optString("lengthPref", "balanced"),
                authorsNote = st.optString("authorsNote", ""),
                scene = RpScene(
                    location = sc.optString("location", ""),
                    time = sc.optString("time", ""),
                    atmosphere = sc.optString("atmosphere", ""),
                    tension = sc.optInt("tension", 50),
                    notes = sc.optString("notes", "")
                ),
                lorebook = lore,
                messages = msgs,
                memoryFacts = facts,
                chronicleChapters = chapters,
                archivedMessageCount = st.optInt("archivedMessageCount", 0)
            )
        }.toMutableList()

        var activeId = o.optString("activeStoryId", stories.firstOrNull()?.id ?: "")
        if (ver < 2 && stories.none { it.id == "story-sakura" }) {
            if (personas.none { it.id == "persona-student" }) {
                personas.add(0, DefaultSeeds.sakuraPersona())
            }
            if (characters.none { it.id == "char-sakura-gm" }) {
                characters.add(0, DefaultSeeds.sakuraCharacter())
            }
            stories.add(0, DefaultSeeds.sakuraStory())
            activeId = "story-sakura"
        }

        if (ver < 3) {
            val freshChar = DefaultSeeds.sakuraCharacter()
            val freshStory = DefaultSeeds.sakuraStory()
            for (idx in characters.indices) {
                if (characters[idx].id == "char-sakura-gm") {
                    characters[idx] = freshChar
                }
            }
            for (idx in stories.indices) {
                val st = stories[idx]
                if (st.id == "story-sakura") {
                    stories[idx] = st.copy(
                        genre = freshStory.genre,
                        authorsNote = freshStory.authorsNote,
                        lorebook = freshStory.lorebook,
                        scene = if (st.messages.size <= 1) freshStory.scene else st.scene,
                        messages = if (st.messages.size <= 1) freshStory.messages else st.messages,
                        memoryFacts = if (st.messages.size <= 1) freshStory.memoryFacts else st.memoryFacts
                    )
                }
            }
        }

        return RpStore(
            activeStoryId = activeId,
            personas = personas,
            characters = characters,
            stories = stories,
            storeVersion = 3
        )
    }
}
