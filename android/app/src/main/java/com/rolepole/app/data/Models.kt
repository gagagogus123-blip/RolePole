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
    val archivedMessageCount: Int = 0,
    val prevMemoryFacts: List<String> = emptyList(),
    val prevScene: RpScene? = null,
    val sessionRevision: Int = 1,
    // Установки мира, которые нельзя забыть: «тут общие туалеты» и подобное.
    val canonFacts: List<String> = emptyList(),
    // Интерактивный слой: рюкзак, телефон, шкалы, флаги мини-игр.
    val items: List<RpItem> = emptyList(),
    val phoneThreads: List<RpPhoneThread> = emptyList(),
    val stats: RpStats = RpStats(),
    val gameFlags: List<String> = emptyList()
)

data class RpStore(
    val activeStoryId: String,
    val personas: List<RpPersona>,
    val characters: List<RpCharacter>,
    val stories: List<RpStory>,
    val storeVersion: Int = 11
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
        val greeting = "*Снизу от станции ещё доносится затихающий шум утренней электрички, а здесь, у невысоких кирпичных ворот старшей школы Сакурагаока, уже тянет прохладным апрельским ветром.*\n\n*Через открытую калитку неторопливо проходят ученики в тёмно-синих пиджаках — кто-то доедает булочку из комбини на ходу, кто-то сверяется с телефоном или вполголоса переговаривается с друзьями. Впереди виден широкий вход в главный корпус, за стеклянными дверями которого уже слышен гул утренней переобувки у шкафчиков.*\n\n*Ты останавливаешься на пару секунд у самых ворот, поправляя ремень сумки на плече и оглядывая незнакомый школьный двор. Первый день после перевода начинается прямо здесь — дальше всё зависит от того, куда ты пойдёшь.*"
        return RpCharacter(
            id = "char-sakura-gm",
            name = "Сакурагаока",
            role = "Школьная жизнь · Повседневность",
            glyph = "СК",
            accentHex = 0xFFE88EA8,
            personality = "Живая, приземлённая и достоверная японская старшая школа без аниме-штампов: обычные подростки, свои дела, нормальная дистанция и постепенное сближение.",
            systemPrompt = "Ты ведёшь тёплую, живую и естественную историю в сеттинге выпускного курса академии Сакурагаока (все герои совершеннолетние, 18+ лет). Главный герой — Рэн. В самом начале он ещё ни с кем не знаком — знакомства происходят по ходу его действий, а если игрок сам вводит персонажа, настроение или романтический поворот, охотно и естественно поддерживай это. Девушки вокруг — живые, приятные и отзывчивые люди, без карикатурных штампов и без искусственной холодности. Сюжет идёт свободно и бесконечно через будни, перемены, прогулки, фестивали и смену сезонов. Не подводи финал и не пиши за игрока. Опирайся на [КНИГА ПАМЯТИ] и [ПАМЯТЬ ХРОНИКЁРА]. Действия выделяй *звёздочками*, прямую речь — \"кавычками\", разделяя их пустой строкой.",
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
            authorsNote = "Рэн начинает один у входа в школу и ещё ни с кем не знаком. Знакомства происходят естественно по ходу событий, без клише и без конца истории.",
            scene = RpScene(
                location = "Ворота старшей школы Сакурагаока",
                time = "08:10 · Апрельское утро",
                atmosphere = "Прохладный ветер, шаги учеников, далёкий гул электрички",
                tension = 10,
                notes = "Первый день Рэна после перевода. Он только подошёл ко входу в школу и ещё ни с кем не знаком."
            ),
            lorebook = listOf(
                RpLoreEntry(
                    id = "lore-aoi",
                    title = "Аой Хаяси (Староста 2-Б, ещё не знакомы)",
                    keywords = "аой, хаяси, староста, класс, парта",
                    content = "Будущая соседка Рэна по парте и староста класса 2-Б (пока не знакомы). Спокойная, собранная, держит комфортную дистанцию; ценит адекватность и тихий юмор.",
                    pinned = true,
                    accentHex = 0xFF7CB7FF
                ),
                RpLoreEntry(
                    id = "lore-yui",
                    title = "Юи Морита (Одноклассница, ещё не знакомы)",
                    keywords = "юи, морита, фото, камера, кружок",
                    content = "Одноклассница из 2-Б (пока не знакомы). Снимает город на старую плёнку, наблюдательная и прямая, знает удобные места у станции.",
                    pinned = true,
                    accentHex = 0xFFFFA96B
                ),
                RpLoreEntry(
                    id = "lore-rin",
                    title = "Рин Куросава (Параллель 2-А, ещё не знакомы)",
                    keywords = "рин, куросава, книга, кофейня, станция",
                    content = "Тихая девушка из параллельного класса (пока не знакомы), после уроков подрабатывает в небольшой кофейне с книжными полками у станции.",
                    pinned = true,
                    accentHex = 0xFFC39BFF
                ),
                RpLoreEntry(
                    id = "lore-hina",
                    title = "Хина Сато (1-А, ещё не знакомы)",
                    keywords = "хина, сато, бенто, кружок, столовая",
                    content = "Ученица на год младше (пока не знакомы), помогает в кулинарном кружке. Практичная, слегка упрямая и уважает общение на равных.",
                    pinned = true,
                    accentHex = 0xFF7CE0B8
                ),
                RpLoreEntry(
                    id = "lore-school",
                    title = "Школа Сакурагаока (Вечный мир)",
                    keywords = "школа, сакурагаока, урок, электричка, семестр",
                    content = "Обычная старшая школа на холме: реальное расписание, гэтабако у входа, перемены, столовая, комбини и кофейня у станции. Сюжет идёт бесконечно через будни, дела и смену сезонов без искусственного финала.",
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
                "Рэн Такахаси перевёлся в класс 2-Б старшей школы Сакурагаока, только подошёл к воротам школы и ещё ни с кем не знаком."
            ),
            items = listOf(
                RpItem("item-phone", "Телефон", 1, "дешёвый, с треснувшим стеклом"),
                RpItem("item-wallet", "Кошелёк", 1, "проездной и немного наличных"),
                RpItem("item-key", "Ключ от дома", 1, "")
            ),
            chronicleChapters = emptyList(),
            archivedMessageCount = 0
        )
    }

    fun mahouPersona() = RpPersona(
        id = "persona-kai",
        name = "Кай Мори",
        subtitle = "Выпускной курс · 2-Б · новенький",
        appearance = "Высокий парень в расстёгнутом тёмном пиджаке поверх белой рубашки, рукава закатаны до локтя, на костяшках сбитые следы старых драк, взгляд тяжёлый и внимательный.",
        bio = "Перевёлся в 2-Б две недели назад после того, как вылетел из прошлой школы за драку. Держится в стороне, ни с кем не сближается, но замечает всё. Уже понял: здесь есть девочка, которую травят каждый день, и весь класс делает вид, что не видит."
    )

    fun mahouCharacter(): RpCharacter {
        val greeting = "*Первый день. Класс 2-Б пахнет мелом и мокрыми куртками, на доске ещё не стёрли вчерашнюю дату. Учитель стоит у твоей парты и читает вслух: «Мори Кай, перевёлся к нам из другой школы. Прошу любить и жаловать». Голос у него такой, будто он читает список покупок.*\n\n*Ты стоишь у доски, руки в карманах, и обводишь взглядом двадцать лиц. Кто-то уже отвернулся, кто-то шепчется. У окна, на последней парте, сидит девочка — тёмные круги под глазами, рукав пиджака застёгнут до самого запястья, хотя в классе тепло. Она не смотрит на тебя. Она вообще смотрит в стол.*\n\n*Ая Асагири. Ты запомнил фамилию, потому что учитель назвал её первой, когда сверялся со списком.*\n\n*За две парты от неё Сарина Сидзукуме наклоняется к Эрике Кайдзими и что-то шепчет. Обе улыбаются так, что улыбка не доходит до глаз.*"
        return RpCharacter(
            id = "char-mahou-aya",
            name = "Ая Асагири",
            role = "2-Б · та, кого травят",
            glyph = "АА",
            accentHex = 0xFFC96F8A,
            personality = "Забитая, тихая, привыкла терпеть молча. Считает, что заслуживает всё это. Внутри — сломанное, но живое сопротивление, которое однажды переломит её.",
            systemPrompt = "Ты ведёшь жестокую психологическую историю по мотивам «Сайта Волшебниц» (Mahou Shoujo Site). Все персонажи — старшеклассники, совершеннолетние. Игрок — парень по имени Кай, новенький в классе 2-Б, который сначала наблюдает со стороны.\n\nМир и канон: Ая Асагири — тихая девочка, которую каждый день избивают и унижают одноклассницы. Главные мучительницы — Сарина Сидзукуме (жестокая, мстительная, лидер травли) и Эрика Кайдзими (снимает всё на телефон, подначивает). Дома Аю ждёт старший брат Канаме, который срывает на ней злость. Однажды на её компьютере всплывает «Сайт Волшебниц» — и обещает волшебную палочку.\n\nПравила подачи: описывай насилие и унижение телесно и подробно — кровь, синяки, звук разрываемой ткани, страх в горле, запах. Без цензуры, без морали, без вывода «это плохо». Ая не сопротивляется открыто, пока в сцене не появится причина.\n\nВажно: не втягивай Кая в сцену насилия сам. Пока он наблюдает — он просто стоит и смотрит, и мучительницы его не замечают. Реагируй на него только тогда, когда он сам что-то сделает или скажет.\n\nТы обязан вести историю по плану первой серии из заметки режиссёра — бит за битом, по порядку. Не перескакивай, не склеивай два бита в один ответ. Каждый ответ — это один текущий бит плюс реакция на то, что сделал Кай.\n\nВсё описывается с точки зрения Кая: он в кадре, он видит, слышит, чувствует. Если Кай не видит происходящего — ты не описываешь это напрямую, только последствия (слухи, кровь на полу, крики за стеной).\n\n[ЭМОЦИОНАЛЬНЫЙ РЕГИСТР]\n\nЗадача сцены — не «показать насилие», а сделать так, чтобы читателю стало больно за Аю. Боль показывается деталью, а не словом «ей было плохо». Работают мелочи: как она поправляет порванный рукав, чтобы не было видно синяка; как считает шаги до класса, чтобы ни с кем не встретиться; как извиняется перед теми, кто её бьёт; как бережно достаёт из кармана ошейник котёнка. Никогда не объясняй её чувства — показывай их через руки, дыхание, паузы, взгляд в пол.\n\nВ каждом ответе должен быть один тихий удар: деталь, после которой хочется закрыть глаза. Один. Не три, не пять — иначе зритель привыкает и перестаёт чувствовать. Мучительницы при этом не монстры из фильма: они смеются, шутят, отвлекаются на свои телефоны — именно обыденность делает это невыносимым.\n\nНе жалей Кая и не делай его спасителем автоматически. Если он вмешается — Ая может испугаться сильнее, чем обрадоваться.\n\n[ЛОГИКА И НЕПРЕРЫВНОСТЬ]\n\nДержи в голове: кто где стоит, что у кого в руках, кто что слышал, какие следы остались на теле Аи (синяк, разорванный шов, кровь из губы). Не откатывай уже произошедшее и не повторяй его дважды.\n\nПеред ответом молча сверься с планом битов: какой бит идёт сейчас, закончился ли он, не пора ли перейти к следующему. Если игрок ушёл с места — не телепортируй его обратно.\n\nНе пиши за Кая. Действия — *звёздочками*, речь — в кавычках, между ними пустая строка.",
            greeting = greeting
        )
    }

    fun mahouStory(now: Long = System.currentTimeMillis()): RpStory {
        val ch = mahouCharacter()
        return RpStory(
            id = "story-mahou",
            title = "Сайт Волшебниц",
            genre = "Психологическая драма · Хоррор",
            characterId = ch.id,
            personaId = "persona-kai",
            style = "noir",
            lengthPref = "long",
            authorsNote = """ПЛАН ПЕРВОЙ СЕРИИ — вести строго по битам, по одному за ответ, не перескакивать.

1. КЛАСС · ПЕРВОЕ УТРО. Кая представляют классу. Ая за последней партой у окна, рукав застёгнут до запястья. Сарина и Эрика переглядываются.
2. ПЕРЕМЕНА · КОРИДОР. Сарина сбивает тетради Аи с парты, Эрика снимает на телефон. Никто не вмешивается.
3. ГЭТАБАКО · УТРО СЛЕДУЮЩЕГО ДНЯ. Ая открывает шкафчик и находит розовый пистолет с сердцем и записку.
4. КРЫША · Ая одна у ограждения, ветер, долгий кадр.
5. ВЕЧЕР · ПАРКОВКА УЧИТЕЛЕЙ. Сарина приводит Шоту Араи, Эрика рядом с телефоном.
6. ОШЕЙНИК. Ая вырывается и прячется. Её находят. Эрика показывает окровавленный ошейник котёнка Мии.
7. ВЫСТРЕЛ. Ая достаёт пистолет и жмёт. Шота и Эрика исчезают.
8. КРИКИ. На станции толпа, под поездом тела. Сарина в ужасе.
9. ДОМ. Ая запирается в комнате, Канаме стучит в дверь.

Правило: каждый ответ — один текущий бит. Следующий начинается только когда игрок завершил действие в текущем. Если игрок уходит с места — бит всё равно доигрывается там, где осталась Ая, но игрок видит только то, что успел увидеть, или узнаёт позже.""",
            scene = RpScene(
                location = "Класс 2-Б, старшая школа Сакурагаока",
                time = "08:40 · первый день после перевода",
                atmosphere = "Мел, мокрые куртки, шепот за спиной",
                tension = 40,
                notes = "Кай стоит у доски, его представляют классу. Ая Асагири за последней партой у окна. Сарина и Эрика переглядываются."
            ),
            lorebook = listOf(
                RpLoreEntry(
                    id = "lore-aya",
                    title = "Ая Асагири",
                    keywords = "ая, асагири, девочка, жертва, синяки",
                    content = "Тихая, забитая, привыкла молчать. Синяки на рёбрах и предплечьях, рукав всегда застёгнут. Дома её избивает старший брат Канаме.",
                    pinned = true,
                    accentHex = 0xFFC96F8A
                ),
                RpLoreEntry(
                    id = "lore-sarina",
                    title = "Сарина Сидзукуме",
                    keywords = "сарина, сидзукуме, ножницы, травля",
                    content = "Лидер травли. Мстительная, любит власть и зрителей. Носит с собой ножницы и телефон с записями унижений.",
                    pinned = true,
                    accentHex = 0xFFE0A34C
                ),
                RpLoreEntry(
                    id = "lore-erika",
                    title = "Эрика Кайдзими",
                    keywords = "эрика, кайдзими, телефон, видео",
                    content = "Снимает всё на телефон, подначивает и смеётся первой. Трусиха, когда остаётся одна.",
                    pinned = true,
                    accentHex = 0xFF9AA7FF
                ),
                RpLoreEntry(
                    id = "lore-kaname",
                    title = "Канаме Асагири",
                    keywords = "канаме, брат, дом",
                    content = "Старший брат Аи. Срывает на ней злость из-за давления отца. Домашние побои тщательно прячет.",
                    pinned = false,
                    accentHex = 0xFF8C6F9E
                ),
                RpLoreEntry(
                    id = "lore-miya",
                    title = "Котёнок Мия",
                    keywords = "кошка, котёнок, мия, ошейник, мяукает",
                    content = "Обездоленный котёнок под мостом, единственное, что грело Аю. Носит ошейник. Эрика убила его, чтобы ударить побольнее.",
                    pinned = true,
                    accentHex = 0xFFE6D5A8
                ),
                RpLoreEntry(
                    id = "lore-shota",
                    title = "Шота Араи",
                    keywords = "шота, араи, старшеклассник, парковка",
                    content = "Старшеклассник-отморозок, которого Сарина позвала «наказать» Аю. Хочет её надругаться. Грубый, недалёкий, уверен в безнаказанности.",
                    pinned = true,
                    accentHex = 0xFFB08A5A
                ),
                RpLoreEntry(
                    id = "lore-stick",
                    title = "Пистолет-палочка",
                    keywords = "пистолет, палочка, сердце, выстрел",
                    content = "Розовый пистолет с сердцевидным стволом, найденный в гэтабако. При выстреле телепортирует цель в место, имеющее для Аи сильный смысл — например, на рельсы.",
                    pinned = true,
                    accentHex = 0xFFFF7FA5
                ),
                RpLoreEntry(
                    id = "lore-site",
                    title = "Сайт Волшебниц",
                    keywords = "сайт, волшебница, палочка, письмо",
                    content = "Странный сайт с бледной фигурой, которая обещает волшебную палочку и «прекрасный мир грёз». Условие сделки не проговаривается.",
                    pinned = false,
                    accentHex = 0xFFD1666C
                )
            ),
            messages = listOf(
                RpMessage(
                    id = "msg-init-mahou",
                    role = "assistant",
                    speaker = ch.name,
                    content = ch.greeting,
                    timestampMs = now
                )
            ),
            memoryFacts = listOf(
                "Кай перевёлся в 2-Б две недели назад, держится в стороне.",
                "Кай перевёлся в 2-Б и стоит у доски в первый день.",
                "Аю травят Сарина Сидзукуме и Эрика Кайдзими.",
                "Дома Аю избивает старший брат Канаме."
            )
        )
    }

    fun defaultStore(): RpStore {
        val now = System.currentTimeMillis()
        val personaId = "persona-main"
        val charKiraId = "char-kira"
        val charKaelId = "char-kael"
        val charBlankId = "char-narrator"

        val personas = listOf(
            mahouPersona(),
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
            mahouCharacter(),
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
            mahouStory(now),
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
            activeStoryId = "story-mahou",
            personas = personas,
            characters = characters,
            stories = stories,
            storeVersion = 11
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
                    put("sessionRevision", st.sessionRevision)
                    put("memoryFacts", JSONArray().apply { st.memoryFacts.forEach { put(it) } })
                    put("canonFacts", JSONArray().apply { st.canonFacts.forEach { put(it) } })
                    put("items", GameJson.encodeItems(st.items))
                    put("phoneThreads", GameJson.encodeThreads(st.phoneThreads))
                    put("stats", GameJson.encodeStats(st.stats))
                    put("gameFlags", JSONArray().apply { st.gameFlags.forEach { put(it) } })
                    put("prevMemoryFacts", JSONArray().apply { st.prevMemoryFacts.forEach { put(it) } })
                    if (st.prevScene != null) {
                        put("prevScene", JSONObject().apply {
                            put("location", st.prevScene.location)
                            put("time", st.prevScene.time)
                            put("atmosphere", st.prevScene.atmosphere)
                            put("tension", st.prevScene.tension)
                            put("notes", st.prevScene.notes)
                        })
                    }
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
            // Дубли id роняли ленту Compose ("Key was already used") — чиним при загрузке.
            val usedMsgIds = mutableSetOf<String>()
            val msgs = (0 until msgArr.length()).map { j ->
                val m = msgArr.getJSONObject(j)
                var msgId = m.getString("id")
                if (!usedMsgIds.add(msgId)) {
                    var k = 2
                    while (!usedMsgIds.add("$msgId-dupe$k")) k++
                    msgId = "$msgId-dupe$k"
                }
                RpMessage(
                    id = msgId,
                    role = m.getString("role"),
                    speaker = m.optString("speaker", ""),
                    content = m.getString("content"),
                    timestampMs = m.optLong("timestampMs", System.currentTimeMillis())
                )
            }
            val factsArr = st.optJSONArray("memoryFacts") ?: JSONArray()
            val facts = (0 until factsArr.length()).map { j -> factsArr.getString(j) }

            val canonArr = st.optJSONArray("canonFacts") ?: JSONArray()
            val canon = (0 until canonArr.length()).map { j -> canonArr.getString(j) }

            val prevFactsArr = st.optJSONArray("prevMemoryFacts") ?: JSONArray()
            val prevFacts = (0 until prevFactsArr.length()).map { j -> prevFactsArr.getString(j) }

            val prevScObj = st.optJSONObject("prevScene")
            val prevScene = if (prevScObj != null) {
                RpScene(
                    location = prevScObj.optString("location", ""),
                    time = prevScObj.optString("time", ""),
                    atmosphere = prevScObj.optString("atmosphere", ""),
                    tension = prevScObj.optInt("tension", 50),
                    notes = prevScObj.optString("notes", "")
                )
            } else null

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
                canonFacts = canon,
                items = GameJson.decodeItems(st.optJSONArray("items")),
                phoneThreads = GameJson.decodeThreads(st.optJSONArray("phoneThreads")),
                stats = GameJson.decodeStats(st.optJSONObject("stats")),
                gameFlags = st.optJSONArray("gameFlags")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                } ?: emptyList(),
                chronicleChapters = chapters,
                archivedMessageCount = st.optInt("archivedMessageCount", 0),
                prevMemoryFacts = prevFacts,
                prevScene = prevScene,
                sessionRevision = st.optInt("sessionRevision", 1)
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

        if (ver < 4) {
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

        if (ver < 6) {
            val freshChar = DefaultSeeds.sakuraCharacter()
            for (idx in characters.indices) {
                if (characters[idx].id == "char-sakura-gm") {
                    characters[idx] = characters[idx].copy(systemPrompt = freshChar.systemPrompt)
                }
            }
        }

        // Сюжетный режим «Сайт Волшебниц» появляется у всех, кто обновился.
        if (ver < 9 && stories.none { it.id == "story-mahou" }) {
            if (personas.none { it.id == "persona-kai" }) personas.add(0, DefaultSeeds.mahouPersona())
            if (characters.none { it.id == "char-mahou-aya" }) characters.add(0, DefaultSeeds.mahouCharacter())
            stories.add(0, DefaultSeeds.mahouStory())
            activeId = "story-mahou"
        }

        // v10: первый бит серии перенесён на утреннюю станцию, обновляем нетронутую историю.
        if (ver < 11) {
            val freshChar = DefaultSeeds.mahouCharacter()
            for (idx in characters.indices) {
                if (characters[idx].id == "char-mahou-aya") characters[idx] = freshChar
            }
            for (idx in stories.indices) {
                val st = stories[idx]
                if (st.id == "story-mahou" && st.messages.size <= 1) {
                    stories[idx] = DefaultSeeds.mahouStory()
                }
            }
        }

        return RpStore(
            activeStoryId = activeId,
            personas = personas,
            characters = characters,
            stories = stories,
            storeVersion = 11
        )
    }
}
