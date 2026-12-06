// android/app/src/main/java/com/rolepole/app/ui/RolePoleApp.kt
package com.rolepole.app.ui


import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rolepole.app.BuildConfig
import com.rolepole.app.data.*
import com.rolepole.app.network.AppUpdater
import com.rolepole.app.network.ReleaseInfo
import com.rolepole.app.network.RpClient
import com.rolepole.app.ui.theme.RpColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private enum class InspectorTab { SCENE, BOOK, LORE, API }

// Раньше id был "msg-<миллисекунды>": два сообщения в одну миллисекунду
// получали одинаковый ключ и валили LazyColumn в Compose.
private val rpIdSeq = java.util.concurrent.atomic.AtomicLong(0)
private fun newRpMessageId(): String = "msg-${System.currentTimeMillis()}-${rpIdSeq.incrementAndGet()}"

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RolePoleApp(repo: Repository) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val listState = rememberLazyListState()

    var store by remember { mutableStateOf(repo.loadStore()) }
    var config by remember { mutableStateOf(repo.loadConfig()) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val isGenerating = activeJob?.isActive == true
    var archivistJob by remember { mutableStateOf<Job?>(null) }
    var isArchivistBusy by remember { mutableStateOf(false) }

    var composerText by remember { mutableStateOf("") }
    var editingMsgId by remember { mutableStateOf<String?>(null) }
    var editingMsgDraft by remember { mutableStateOf("") }

    var autoFollow by remember { mutableStateOf(true) }
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    autoFollow = false
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .collect { (scrolling, canGoDown) ->
                if (!scrolling && !canGoDown) {
                    autoFollow = true
                }
            }
    }

    var showInspectorSheet by remember { mutableStateOf(false) }
    var activeInspectorTab by remember { mutableStateOf(InspectorTab.SCENE) }
    var showBagSheet by remember { mutableStateOf(false) }
    var showPhoneSheet by remember { mutableStateOf(false) }
    var showGamesSheet by remember { mutableStateOf(false) }
    var showWorld by remember { mutableStateOf(false) }

    var showNewStoryDialog by remember { mutableStateOf(false) }
    var showEditCharDialog by remember { mutableStateOf(false) }
    var showEditPersonaDialog by remember { mutableStateOf(false) }
    var showAddLoreDialog by remember { mutableStateOf(false) }

    var pendingRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        AppUpdater.checkLatestRelease().onSuccess { rel ->
            if (rel != null) pendingRelease = rel
        }
    }

    val activeStory = remember(store) {
        store.stories.find { it.id == store.activeStoryId } ?: store.stories.first()
    }
    val activeCharacter = remember(store, activeStory) {
        store.characters.find { it.id == activeStory.characterId } ?: store.characters.first()
    }
    val activePersona = remember(store, activeStory) {
        store.personas.find { it.id == activeStory.personaId } ?: store.personas.first()
    }
    val characterHighlights = remember(activeStory.lorebook, activeCharacter, activePersona) {
        buildCharacterHighlights(activeStory, activeCharacter, activePersona)
    }

    if (showWorld) {
        WorldScreen(
            config = config,
            playerName = activePersona.name,
            onExit = { showWorld = false }
        )
        return
    }

    fun updateStoryById(storyId: String, persist: Boolean = true, transform: (RpStory) -> RpStory) {
        val updatedStories = store.stories.map { if (it.id == storyId) transform(it) else it }
        store = store.copy(stories = updatedStories)
        if (persist) repo.saveStore(store)
    }

    fun updateActiveStory(persist: Boolean = true, transform: (RpStory) -> RpStory) {
        updateStoryById(activeStory.id, persist, transform)
    }

    fun toast(text: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text)
        }
    }

    LaunchedEffect(activeStory.id) {
        autoFollow = true
        if (activeStory.messages.isNotEmpty()) {
            listState.scrollToItem(activeStory.messages.lastIndex, scrollOffset = 100_000)
        }
    }

    LaunchedEffect(activeStory.messages.size, activeStory.messages.lastOrNull()?.content?.length, autoFollow) {
        if (autoFollow && !listState.isScrollInProgress && activeStory.messages.isNotEmpty()) {
            listState.scrollToItem(activeStory.messages.lastIndex, scrollOffset = 100_000)
        }
    }

    fun stopGeneration() {
        activeJob?.cancel()
        activeJob = null
    }

    fun triggerArchivist(storyId: String, forceCompress: Boolean = false, rebuildFromScratch: Boolean = false) {
        if (!config.hasKey || (!config.archivistEnabled && !forceCompress)) return
        archivistJob?.cancel()
        archivistJob = scope.launch {
            isArchivistBusy = true
            try {
                val target = store.stories.find { it.id == storyId } ?: return@launch
                if (config.archivistEnabled) {
                    val analysis = RpClient.analyzeTurnWithArchivist(target, config, rebuildFromScratch = rebuildFromScratch)
                    if (analysis != null) {
                        updateStoryById(storyId, persist = true) { st ->
                            st.copy(
                                prevMemoryFacts = if (rebuildFromScratch) st.prevMemoryFacts else st.memoryFacts,
                                prevScene = if (rebuildFromScratch) st.prevScene else st.scene,
                                memoryFacts = analysis.facts,
                                canonFacts = analysis.canon,
                                scene = st.scene.copy(
                                    location = analysis.location ?: st.scene.location,
                                    time = analysis.time ?: st.scene.time,
                                    atmosphere = analysis.atmosphere ?: st.scene.atmosphere
                                )
                            )
                        }
                    }
                }

                val updatedTarget = store.stories.find { it.id == storyId } ?: return@launch
                val unarchived = updatedTarget.messages.size - updatedTarget.archivedMessageCount
                val shouldCompress = (unarchived > config.contextMessages + 10) || (forceCompress && unarchived >= 6)
                if (shouldCompress) {
                    val chunkSize = if (forceCompress) (unarchived - 4).coerceAtMost(20) else 20
                    if (chunkSize > 0) {
                        val slice = updatedTarget.messages.subList(
                            updatedTarget.archivedMessageCount,
                            updatedTarget.archivedMessageCount + chunkSize
                        )
                        val chapter = RpClient.compressMessagesIntoChapter(
                            story = updatedTarget,
                            slice = slice,
                            chapterNumber = updatedTarget.chronicleChapters.size + 1,
                            config = config
                        )
                        if (chapter != null) {
                            updateStoryById(storyId, persist = true) { st ->
                                st.copy(
                                    chronicleChapters = st.chronicleChapters + chapter,
                                    archivedMessageCount = st.archivedMessageCount + chunkSize
                                )
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Cancelled because user edited, trimmed, or regenerated
            } finally {
                isArchivistBusy = false
            }
        }
    }

    fun runAiTurn(action: String) {
        if (isGenerating) return
        autoFollow = true
        val targetStoryId = store.activeStoryId
        val storySnapshot = store.stories.find { it.id == targetStoryId } ?: activeStory
        val targetChar = store.characters.find { it.id == storySnapshot.characterId } ?: activeCharacter
        val targetPersona = store.personas.find { it.id == storySnapshot.personaId } ?: activePersona
        val aiMsgId = newRpMessageId()
        val placeholder = RpMessage(
            id = aiMsgId,
            role = "assistant",
            speaker = targetChar.name,
            content = "",
            timestampMs = System.currentTimeMillis()
        )
        updateStoryById(targetStoryId, persist = true) { it.copy(messages = it.messages + placeholder) }

        activeJob = scope.launch {
            var completedOk = false
            try {
                RpClient.streamReply(
                    story = storySnapshot,
                    character = targetChar,
                    persona = targetPersona,
                    config = config,
                    action = action
                ) { delta ->
                    updateStoryById(targetStoryId, persist = false) { st ->
                        st.copy(
                            messages = st.messages.map { m ->
                                if (m.id == aiMsgId) m.copy(content = m.content + delta) else m
                            }
                        )
                    }
                }
                completedOk = true
            } catch (_: CancellationException) {
                // Stopped by user
            } catch (e: Exception) {
                updateStoryById(targetStoryId, persist = false) { st ->
                    st.copy(
                        messages = st.messages.map { m ->
                            if (m.id == aiMsgId) m.copy(content = m.content + "\n[Ошибка: ${e.message}]") else m
                        }
                    )
                }
            } finally {
                activeJob = null
                repo.saveStore(store)
                if (completedOk) {
                    triggerArchivist(targetStoryId)
                }
            }
        }
    }

    fun sendUserTurn() {
        val trimmed = composerText.trim()
        if (trimmed.isEmpty() || isGenerating) return
        autoFollow = true
        val current = store.stories.find { it.id == store.activeStoryId } ?: activeStory
        val currentPersona = store.personas.find { it.id == current.personaId } ?: activePersona
        val userMsg = RpMessage(
            id = newRpMessageId(),
            role = "user",
            speaker = currentPersona.name,
            content = trimmed,
            timestampMs = System.currentTimeMillis()
        )
        composerText = ""
        updateStoryById(current.id, persist = true) { it.copy(messages = it.messages + userMsg) }
        // Установки мира из реплики игрока фиксируем сразу — до Хроникёра и до любых перегенераций.
        val freshCanon = RpClient.extractCanonFacts(trimmed)
        if (freshCanon.isNotEmpty()) {
            updateStoryById(current.id, persist = true) { st ->
                st.copy(canonFacts = RpClient.mergeCanonFacts(st.canonFacts, freshCanon))
            }
        }
        runAiTurn("send")
    }

    fun regenerateLast() {
        val current = store.stories.find { it.id == store.activeStoryId } ?: return
        if (isGenerating || current.messages.isEmpty()) return
        archivistJob?.cancel()
        val last = current.messages.last()
        if (last.role == "assistant") {
            updateStoryById(current.id, persist = true) { st ->
                st.copy(
                    messages = st.messages.dropLast(1),
                    memoryFacts = if (st.prevMemoryFacts.isNotEmpty()) st.prevMemoryFacts else st.memoryFacts,
                    scene = st.prevScene ?: st.scene,
                    prevScene = null,
                    sessionRevision = st.sessionRevision + 1
                )
            }
        }
        runAiTurn("regenerate")
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = RpColors.Panel,
                drawerContentColor = RpColors.TextPrimary,
                modifier = Modifier.width(304.dp)
            ) {
                DrawerContent(
                    store = store,
                    activeStory = activeStory,
                    activeCharacter = activeCharacter,
                    activePersona = activePersona,
                    onSelectStory = { id ->
                        if (isGenerating) stopGeneration()
                        store = store.copy(activeStoryId = id)
                        repo.saveStore(store)
                        editingMsgId = null
                        scope.launch { drawerState.close() }
                    },
                    onDeleteStory = { id ->
                        if (store.stories.size <= 1) return@DrawerContent
                        val remaining = store.stories.filterNot { it.id == id }
                        val nextActive = if (store.activeStoryId == id) remaining.first().id else store.activeStoryId
                        store = store.copy(stories = remaining, activeStoryId = nextActive)
                        repo.saveStore(store)
                        toast("Хроника удалена")
                    },
                    onNewStory = { showNewStoryDialog = true },
                    onSelectCharacter = { charId ->
                        updateActiveStory(persist = true) { it.copy(characterId = charId) }
                        toast("Персонаж сцены обновлён")
                    },
                    onEditChar = { showEditCharDialog = true },
                    onEditPersona = { showEditPersonaDialog = true }
                )
            }
        }
    ) {
        Scaffold(
            containerColor = RpColors.Obsidian,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                MinimalTopBar(
                    story = activeStory,
                    character = activeCharacter,
                    config = config,
                    isArchivistBusy = isArchivistBusy,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onOpenDirector = {
                        activeInspectorTab = InspectorTab.SCENE
                        showInspectorSheet = true
                    },
                    onOpenBag = { showBagSheet = true },
                    onOpenPhone = { showPhoneSheet = true },
                    onOpenGames = {},
                    onOpenWorld = {}
                )
            },
            bottomBar = {
                Box(modifier = Modifier.imePadding()) {
                MinimalComposerDock(
                    text = composerText,
                    onTextChange = { composerText = it },
                    isGenerating = isGenerating,
                    onWrap = { prefix, suffix ->
                        composerText = "$composerText$prefix$suffix"
                    },
                    onContinue = { runAiTurn("continue") },
                    onRegenerate = { regenerateLast() },
                    onOpenApi = {
                        activeInspectorTab = InspectorTab.API
                        showInspectorSheet = true
                    },
                    onStop = { stopGeneration() },
                    onSend = { sendUserTurn() }
                )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(RpColors.Obsidian)
                    .nestedScroll(nestedScrollConnection)
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.foundation.LocalOverscrollConfiguration provides null
                ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 18.dp, bottom = 34.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(activeStory.messages, key = { _, item -> item.id }) { idx, msg ->
                        androidx.compose.foundation.layout.Box(modifier = Modifier.animateItem()) {
                        MessageItem(
                            msg = msg,
                            character = activeCharacter,
                            persona = activePersona,
                            characterHighlights = characterHighlights,
                            isLastAssistant = msg.role == "assistant" && idx == activeStory.messages.lastIndex,
                            isStreaming = isGenerating && idx == activeStory.messages.lastIndex,
                            canTrim = activeStory.messages.size > 1 && !isGenerating,
                            isEditing = editingMsgId == msg.id,
                            editDraft = editingMsgDraft,
                            onEditDraftChange = { editingMsgDraft = it },
                            onStartEdit = {
                                editingMsgId = msg.id
                                editingMsgDraft = msg.content
                            },
                            onCancelEdit = { editingMsgId = null },
                            onSaveEdit = {
                                archivistJob?.cancel()
                                val storyId = activeStory.id
                                updateStoryById(storyId, persist = true) { st ->
                                    st.copy(
                                        messages = st.messages.map { m ->
                                            if (m.id == msg.id) m.copy(content = editingMsgDraft.trim()) else m
                                        },
                                        memoryFacts = emptyList(),
                                        prevMemoryFacts = emptyList(),
                                        prevScene = null,
                                        sessionRevision = st.sessionRevision + 1
                                    )
                                }
                                editingMsgId = null
                                triggerArchivist(storyId, rebuildFromScratch = true)
                                toast("Обновлено, память пересчитана")
                            },
                            onSaveEditAndRegen = {
                                archivistJob?.cancel()
                                val storyId = activeStory.id
                                updateStoryById(storyId, persist = true) { st ->
                                    st.copy(
                                        messages = st.messages.take(idx + 1).map { m ->
                                            if (m.id == msg.id) m.copy(content = editingMsgDraft.trim()) else m
                                        },
                                        memoryFacts = emptyList(),
                                        prevMemoryFacts = emptyList(),
                                        prevScene = null,
                                        sessionRevision = st.sessionRevision + 1
                                    )
                                }
                                editingMsgId = null
                                runAiTurn("regenerate")
                            },
                            onCopy = {
                                clipboard.setText(AnnotatedString(msg.content))
                                toast("Скопировано")
                            },
                            onRegenerate = { regenerateLast() },
                            onTrimFromHere = {
                                archivistJob?.cancel()
                                val storyId = activeStory.id
                                updateStoryById(storyId, persist = true) { st ->
                                    st.copy(
                                        messages = st.messages.take(idx),
                                        memoryFacts = emptyList(),
                                        prevMemoryFacts = emptyList(),
                                        prevScene = null,
                                        sessionRevision = st.sessionRevision + 1
                                    )
                                }
                                triggerArchivist(storyId, rebuildFromScratch = true)
                                toast("Удалено, память очищена")
                            }
                        )
                        }
                    }
                }

                }
                // мягкие края вместо чёрной пульсации при прокрутке
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(26.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(RpColors.Obsidian, Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color.Transparent, RpColors.Obsidian)
                            )
                        )
                )

                val showScrollBtn by remember {
                    derivedStateOf { listState.canScrollForward }
                }
                AnimatedVisibility(
                    visible = showScrollBtn,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 14.dp)
                ) {
                    Surface(
                        onClick = {
                            autoFollow = true
                            scope.launch {
                                if (activeStory.messages.isNotEmpty()) {
                                    listState.animateScrollToItem(activeStory.messages.lastIndex, scrollOffset = 100_000)
                                }
                            }
                        },
                        shape = CircleShape,
                        color = RpColors.Elevated.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, RpColors.BorderSoft),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Вниз",
                                tint = RpColors.Amber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInspectorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInspectorSheet = false },
            sheetState = sheetState,
            containerColor = RpColors.Panel,
            contentColor = RpColors.TextPrimary
        ) {
            DirectorSheetContent(
                activeTab = activeInspectorTab,
                onTabChange = { activeInspectorTab = it },
                story = activeStory,
                config = config,
                isArchivistBusy = isArchivistBusy,
                onUpdateStory = { fn -> updateActiveStory(persist = true, transform = fn) },
                onOpenAddLore = { showAddLoreDialog = true },
                onRunArchivist = { forceCompress ->
                    triggerArchivist(activeStory.id, forceCompress = forceCompress)
                    toast(if (forceCompress) "Сжимаю старые события в главу…" else "Хроникёр обновляет факты…")
                },
                onReleaseFound = { rel ->
                    showInspectorSheet = false
                    pendingRelease = rel
                },
                onSaveConfig = { newCfg ->
                    config = newCfg
                    repo.saveConfig(newCfg)
                    toast(if (newCfg.hasKey) "Настройки сохранены" else "Demo Engine")
                }
            )
        }
    }

    if (showBagSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBagSheet = false },
            containerColor = RpColors.Panel,
            contentColor = RpColors.TextPrimary
        ) {
            InventorySheet(
                story = activeStory,
                onUpdate = { fn -> updateActiveStory(persist = true, transform = fn) },
                onClose = { showBagSheet = false }
            )
        }
    }

    if (showPhoneSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPhoneSheet = false },
            containerColor = RpColors.Panel,
            contentColor = RpColors.TextPrimary
        ) {
            PhoneSheet(
                story = activeStory,
                defaultContact = activeCharacter.name,
                onUpdate = { fn -> updateActiveStory(persist = true, transform = fn) },
                onSendToModel = { contact, transcript, done ->
                    scope.launch {
                        val reply = try {
                            RpClient.generatePhoneReply(activeStory, contact, transcript, config)
                        } catch (_: Exception) {
                            null
                        }
                        done(reply)
                    }
                },
                onClose = { showPhoneSheet = false }
            )
        }
    }

    if (showGamesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGamesSheet = false },
            containerColor = RpColors.Panel,
            contentColor = RpColors.TextPrimary
        ) {
            GamesSheet(
                story = activeStory,
                onUpdate = { fn -> updateActiveStory(persist = true, transform = fn) },
                onClose = { showGamesSheet = false }
            )
        }
    }

    if (showNewStoryDialog) {
        NewStoryDialog(
            characters = store.characters,
            defaultPersonaId = store.personas.first().id,
            onDismiss = { showNewStoryDialog = false },
            onCreate = { newStory ->
                store = store.copy(
                    activeStoryId = newStory.id,
                    stories = listOf(newStory) + store.stories
                )
                repo.saveStore(store)
                showNewStoryDialog = false
                scope.launch { drawerState.close() }
                toast("Сцена создана")
            }
        )
    }

    if (showEditCharDialog) {
        EditCharacterDialog(
            character = activeCharacter,
            onDismiss = { showEditCharDialog = false },
            onSave = { updated ->
                store = store.copy(
                    characters = store.characters.map { if (it.id == updated.id) updated else it }
                )
                repo.saveStore(store)
                showEditCharDialog = false
                toast("Персонаж сохранён")
            },
            onCreateNew = { created ->
                store = store.copy(characters = store.characters + created)
                updateActiveStory(persist = true) { it.copy(characterId = created.id) }
                showEditCharDialog = false
                toast("Создан новый персонаж")
            }
        )
    }

    if (showEditPersonaDialog) {
        EditPersonaDialog(
            persona = activePersona,
            onDismiss = { showEditPersonaDialog = false },
            onSave = { updated ->
                store = store.copy(
                    personas = store.personas.map { if (it.id == updated.id) updated else it }
                )
                repo.saveStore(store)
                showEditPersonaDialog = false
                toast("Персона обновлена")
            }
        )
    }

    if (showAddLoreDialog) {
        AddLoreDialog(
            onDismiss = { showAddLoreDialog = false },
            onAdd = { entry ->
                updateActiveStory(persist = true) { it.copy(lorebook = it.lorebook + entry) }
                showAddLoreDialog = false
                toast("Добавлено в лорбук")
            }
        )
    }

    pendingRelease?.let { rel ->
        AlertDialog(
            onDismissRequest = { if (!updateDownloading) pendingRelease = null },
            containerColor = RpColors.Panel,
            title = { Text("Доступно обновление v${rel.versionName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (rel.notes.isNotBlank()) {
                        Text(rel.notes, fontSize = 13.sp, color = RpColors.TextSecondary)
                    } else {
                        Text("Новая версия RolePole готова к установке с GitHub.", fontSize = 13.sp, color = RpColors.TextSecondary)
                    }
                    if (updateDownloading) {
                        LinearProgressIndicator(
                            progress = { updateProgress },
                            color = RpColors.Amber,
                            trackColor = RpColors.Elevated,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Загрузка: ${(updateProgress * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = RpColors.TextMuted
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !updateDownloading,
                    onClick = {
                        updateDownloading = true
                        updateProgress = 0f
                        scope.launch {
                            try {
                                val apkFile = AppUpdater.downloadApk(context, rel.apkUrl) { p ->
                                    updateProgress = p
                                }
                                val launched = AppUpdater.installApk(context, apkFile)
                                if (!launched) {
                                    toast("Разреши установку из этого источника и нажми «Обновить» снова")
                                } else {
                                    pendingRelease = null
                                }
                            } catch (e: Exception) {
                                toast("Ошибка загрузки: ${e.message}")
                            } finally {
                                updateDownloading = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))
                ) {
                    Text(if (updateDownloading) "Загрузка…" else "Обновить")
                }
            },
            dismissButton = {
                if (!updateDownloading) {
                    TextButton(onClick = { pendingRelease = null }) {
                        Text("Позже", color = RpColors.TextSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun MinimalTopBar(
    story: RpStory,
    character: RpCharacter,
    config: ApiConfig,
    isArchivistBusy: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenDirector: () -> Unit,
    onOpenBag: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenWorld: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFF12151D), RpColors.HeaderBg)
                )
            )
            .statusBarsPadding()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Меню", tint = RpColors.TextPrimary)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = story.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.5.sp,
                        color = RpColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isArchivistBusy) "Хроникёр обновляет книгу…" else character.name,
                        fontSize = 12.sp,
                        color = if (isArchivistBusy) RpColors.Amber else RpColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Мир и мини-игры отключены: сейчас идёт сюжетный режим.
                IconButton(onClick = onOpenPhone) {
                    Box {
                        Icon(Icons.Rounded.Phone, contentDescription = "Телефон", tint = RpColors.TextPrimary)
                        val unread = story.phoneThreads.sumOf { it.unread }
                        if (unread > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(RpColors.Crimson)
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenBag) {
                    Icon(Icons.Rounded.Backpack, contentDescription = "Рюкзак", tint = RpColors.TextPrimary)
                }

                IconButton(onClick = onOpenDirector) {
                    Box {
                        Icon(Icons.Rounded.Tune, contentDescription = "Настройки", tint = RpColors.TextPrimary)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (config.hasKey) RpColors.Emerald else RpColors.Amber)
                        )
                    }
                }
            }
            HorizontalDivider(color = RpColors.BorderSubtle)
        }
    }
}

@Composable
private fun MessageItem(
    msg: RpMessage,
    character: RpCharacter,
    persona: RpPersona,
    characterHighlights: List<CharacterHighlight>,
    isLastAssistant: Boolean,
    isStreaming: Boolean,
    canTrim: Boolean,
    isEditing: Boolean,
    editDraft: String,
    onEditDraftChange: (String) -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onSaveEditAndRegen: () -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onTrimFromHere: () -> Unit
) {
    val isUser = msg.role == "user"
    var menuExpanded by remember { mutableStateOf(false) }
    val timeText = remember(msg.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestampMs))
    }

    if (isUser) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 40.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = RpColors.CardUser,
                border = BorderStroke(1.dp, RpColors.BorderAmber)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = msg.speaker.ifBlank { persona.name },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RpColors.Amber
                        )
                        Text(
                            text = timeText,
                            fontSize = 11.sp,
                            color = RpColors.TextMuted
                        )
                        Spacer(Modifier.weight(1f, fill = false))
                        Box {
                            Icon(
                                Icons.Rounded.MoreHoriz,
                                contentDescription = "Действия",
                                tint = RpColors.TextMuted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { menuExpanded = true }
                            )
                            MessageActionMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                showRegen = false,
                                canTrim = canTrim,
                                onEdit = onStartEdit,
                                onRegen = onRegenerate,
                                onCopy = onCopy,
                                onTrim = onTrimFromHere
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    if (isEditing) {
                        InlineEditBox(
                            draft = editDraft,
                            onDraftChange = onEditDraftChange,
                            onCancel = onCancelEdit,
                            onSave = onSaveEdit,
                            onSaveAndRegen = onSaveEditAndRegen
                        )
                    } else {
                        val userFormatted = remember(msg.content, characterHighlights) {
                            formatRpProse(
                                raw = msg.content,
                                defaultDialogueColor = RpColors.Amber,
                                characterHighlights = characterHighlights
                            )
                        }
                        Text(
                            text = userFormatted,
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp,
                            color = RpColors.TextPrimary
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = msg.speaker.ifBlank { character.name },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(character.accentHex)
                    )
                    Text(
                        text = timeText,
                        fontSize = 11.sp,
                        color = RpColors.TextMuted
                    )
                    if (isStreaming) {
                        TypingDots(if (msg.content.isEmpty()) "думает" else "пишет")
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Rounded.MoreHoriz,
                            contentDescription = "Действия",
                            tint = RpColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    MessageActionMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        showRegen = isLastAssistant && !isStreaming,
                        canTrim = canTrim,
                        onEdit = onStartEdit,
                        onRegen = onRegenerate,
                        onCopy = onCopy,
                        onTrim = onTrimFromHere
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            if (isEditing) {
                InlineEditBox(
                    draft = editDraft,
                    onDraftChange = onEditDraftChange,
                    onCancel = onCancelEdit,
                    onSave = onSaveEdit,
                    onSaveAndRegen = null
                )
            } else if (isStreaming && msg.content.isEmpty()) {
                Text(
                    text = "Подбирает слова…",
                    fontSize = 15.sp,
                    color = RpColors.TextMuted
                )
            } else {
                val baseFormatted = remember(msg.content, isStreaming, characterHighlights, character.accentHex) {
                    formatRpProse(
                        raw = msg.content.ifEmpty { "…" },
                        isStreaming = isStreaming,
                        defaultDialogueColor = Color(character.accentHex),
                        characterHighlights = characterHighlights
                    )
                }
                val displayText = if (isStreaming) {
                    buildAnnotatedString {
                        append(baseFormatted)
                        val idx = length
                        append(" ▍")
                        addStyle(SpanStyle(color = RpColors.Amber), idx, length)
                    }
                } else {
                    baseFormatted
                }
                Text(
                    text = displayText,
                    fontSize = 15.5.sp,
                    lineHeight = 23.5.sp,
                    color = RpColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun MessageActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    showRegen: Boolean,
    canTrim: Boolean,
    onEdit: () -> Unit,
    onRegen: () -> Unit,
    onCopy: () -> Unit,
    onTrim: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = RpColors.Elevated
    ) {
        DropdownMenuItem(
            text = { Text("Править", color = RpColors.TextPrimary) },
            onClick = { onDismiss(); onEdit() }
        )
        if (showRegen) {
            DropdownMenuItem(
                text = { Text("Переиграть", color = RpColors.Amber) },
                onClick = { onDismiss(); onRegen() }
            )
        }
        DropdownMenuItem(
            text = { Text("Копировать", color = RpColors.TextPrimary) },
            onClick = { onDismiss(); onCopy() }
        )
        if (canTrim) {
            DropdownMenuItem(
                text = { Text("Удалить отсюда", color = RpColors.Crimson) },
                onClick = { onDismiss(); onTrim() }
            )
        }
    }
}

@Composable
private fun InlineEditBox(
    draft: String,
    onDraftChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onSaveAndRegen: (() -> Unit)?
) {
    OutlinedTextField(
        value = draft,
        onValueChange = onDraftChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = LocalTextStyle.current.copy(
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = RpColors.TextPrimary
        )
    )
    Spacer(Modifier.height(8.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth()
    ) {
        TextButton(onClick = onCancel) {
            Text("Отмена", color = RpColors.TextSecondary)
        }
        OutlinedButton(onClick = onSave) {
            Text("Сохранить", color = RpColors.TextPrimary)
        }
        if (onSaveAndRegen != null) {
            Button(
                onClick = onSaveAndRegen,
                colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF141008))
            ) {
                Text("Переиграть")
            }
        }
    }
}

@Composable
private fun MinimalComposerDock(
    text: String,
    onTextChange: (String) -> Unit,
    isGenerating: Boolean,
    onWrap: (String, String) -> Unit,
    onContinue: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenApi: () -> Unit,
    onStop: () -> Unit,
    onSend: () -> Unit
) {
    var toolsOpen by remember { mutableStateOf(false) }

    Surface(
        color = RpColors.HeaderBg,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column {
            HorizontalDivider(color = RpColors.BorderSubtle)
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Box {
                    IconButton(
                        onClick = { toolsOpen = true },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Инструменты",
                            tint = RpColors.TextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = toolsOpen,
                        onDismissRequest = { toolsOpen = false },
                        containerColor = RpColors.Elevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Действие (*...*)", color = RpColors.TextPrimary) },
                            onClick = { toolsOpen = false; onWrap("*", "*") }
                        )
                        DropdownMenuItem(
                            text = { Text("Речь (\"...\")", color = RpColors.TextPrimary) },
                            onClick = { toolsOpen = false; onWrap("\"", "\"") }
                        )
                        DropdownMenuItem(
                            text = { Text("Заметка (OOC)", color = RpColors.TextPrimary) },
                            onClick = { toolsOpen = false; onWrap("(OOC: ", ")") }
                        )
                        HorizontalDivider(color = RpColors.BorderSubtle)
                        DropdownMenuItem(
                            text = { Text("Продолжить сцену", color = RpColors.Amber) },
                            enabled = !isGenerating,
                            onClick = { toolsOpen = false; onContinue() }
                        )
                        DropdownMenuItem(
                            text = { Text("Переиграть ответ", color = RpColors.Amber) },
                            enabled = !isGenerating,
                            onClick = { toolsOpen = false; onRegenerate() }
                        )
                        DropdownMenuItem(
                            text = { Text("Модель / OpenCode Go", color = RpColors.TextSecondary) },
                            onClick = { toolsOpen = false; onOpenApi() }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(RpColors.Panel)
                        .border(1.dp, RpColors.BorderSoft, RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = onTextChange,
                        placeholder = {
                            Text(
                                "Сообщение…",
                                fontSize = 15.sp,
                                color = RpColors.TextMuted
                            )
                        },
                        maxLines = 5,
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = RpColors.TextPrimary
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = RpColors.TextPrimary,
                            unfocusedTextColor = RpColors.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (isGenerating) {
                    FilledIconButton(
                        onClick = onStop,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = RpColors.Crimson.copy(alpha = 0.22f),
                            contentColor = RpColors.Crimson
                        ),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Стоп")
                    }
                } else {
                    FilledIconButton(
                        onClick = onSend,
                        enabled = text.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = RpColors.Amber,
                            contentColor = Color(0xFF151008),
                            disabledContainerColor = RpColors.Elevated,
                            disabledContentColor = RpColors.TextMuted
                        ),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Отправить",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = RpColors.Elevated,
        border = BorderStroke(1.dp, RpColors.BorderSubtle)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = RpColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DrawerContent(
    store: RpStore,
    activeStory: RpStory,
    activeCharacter: RpCharacter,
    activePersona: RpPersona,
    onSelectStory: (String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onNewStory: () -> Unit,
    onSelectCharacter: (String) -> Unit,
    onEditChar: () -> Unit,
    onEditPersona: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("RolePole", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = RpColors.Amber)
            FilledTonalIconButton(
                onClick = onNewStory,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = RpColors.Elevated)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Новая история", tint = RpColors.Amber)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ХРОНИКИ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RpColors.TextMuted)
            store.stories.forEach { st ->
                val isSelected = st.id == activeStory.id
                Surface(
                    onClick = { onSelectStory(st.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) Color(0xFF1D1A15) else RpColors.Elevated,
                    border = BorderStroke(1.dp, if (isSelected) RpColors.BorderAmber else RpColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                st.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp,
                                color = if (isSelected) RpColors.Amber else RpColors.TextPrimary
                            )
                            Text(
                                st.genre,
                                fontSize = 12.sp,
                                color = RpColors.TextMuted
                            )
                        }
                        if (store.stories.size > 1) {
                            IconButton(
                                onClick = { onDeleteStory(st.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Удалить",
                                    tint = RpColors.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("ПЕРСОНАЖ ИИ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RpColors.TextMuted)
                Text(
                    "Настроить",
                    fontSize = 12.5.sp,
                    color = RpColors.Amber,
                    modifier = Modifier.clickable { onEditChar() }
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RpColors.Elevated,
                border = BorderStroke(1.dp, RpColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(activeCharacter.name, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                    Text(activeCharacter.role, fontSize = 12.sp, color = RpColors.TextSecondary)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                store.characters.forEach { ch ->
                    FilterChip(
                        selected = ch.id == activeCharacter.id,
                        onClick = { onSelectCharacter(ch.id) },
                        label = { Text(ch.name, fontSize = 12.5.sp) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("ТВОЯ ПЕРСОНА", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RpColors.TextMuted)
                Text(
                    "Изменить",
                    fontSize = 12.5.sp,
                    color = RpColors.Amber,
                    modifier = Modifier.clickable { onEditPersona() }
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RpColors.Elevated,
                border = BorderStroke(1.dp, RpColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(activePersona.name, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                    Text(activePersona.subtitle, fontSize = 12.sp, color = RpColors.Amber)
                }
            }
        }
    }
}

@Composable
private fun DirectorSheetContent(
    activeTab: InspectorTab,
    onTabChange: (InspectorTab) -> Unit,
    story: RpStory,
    config: ApiConfig,
    isArchivistBusy: Boolean,
    onUpdateStory: ((RpStory) -> RpStory) -> Unit,
    onOpenAddLore: () -> Unit,
    onRunArchivist: (Boolean) -> Unit,
    onReleaseFound: (ReleaseInfo) -> Unit,
    onSaveConfig: (ApiConfig) -> Unit
) {
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 18.dp)
    ) {
        TabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = RpColors.Panel,
            contentColor = RpColors.Amber
        ) {
            Tab(selected = activeTab == InspectorTab.SCENE, onClick = { onTabChange(InspectorTab.SCENE) }, text = { Text("Сцена", maxLines = 1) })
            Tab(selected = activeTab == InspectorTab.BOOK, onClick = { onTabChange(InspectorTab.BOOK) }, text = { Text("Книга", maxLines = 1) })
            Tab(selected = activeTab == InspectorTab.LORE, onClick = { onTabChange(InspectorTab.LORE) }, text = { Text("Лорбук", maxLines = 1) })
            Tab(selected = activeTab == InspectorTab.API, onClick = { onTabChange(InspectorTab.API) }, text = { Text("Модель", maxLines = 1) })
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                InspectorTab.SCENE -> {
                    LabeledInput("Локация", story.scene.location) { v ->
                        onUpdateStory { it.copy(scene = it.scene.copy(location = v)) }
                    }
                    LabeledInput("Время и погода", story.scene.time) { v ->
                        onUpdateStory { it.copy(scene = it.scene.copy(time = v)) }
                    }
                    LabeledInput("Атмосфера", story.scene.atmosphere) { v ->
                        onUpdateStory { it.copy(scene = it.scene.copy(atmosphere = v)) }
                    }
                    Column {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Напряжение сцены", fontSize = 13.sp, color = RpColors.TextSecondary)
                            Text("${story.scene.tension}%", fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = RpColors.Amber)
                        }
                        Slider(
                            value = story.scene.tension.toFloat(),
                            onValueChange = { v -> onUpdateStory { it.copy(scene = it.scene.copy(tension = v.toInt())) } },
                            valueRange = 0f..100f
                        )
                    }
                    LabeledInput("Заметки сцены", story.scene.notes, minLines = 2) { v ->
                        onUpdateStory { it.copy(scene = it.scene.copy(notes = v)) }
                    }
                    LabeledInput("Заметка режиссёра", story.authorsNote, minLines = 2) { v ->
                        onUpdateStory { it.copy(authorsNote = v) }
                    }

                    Text("Стиль прозы", fontSize = 13.sp, color = RpColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("noir" to "Нуар", "literary" to "Литература", "balanced" to "Баланс", "concise" to "Динамика").forEach { (k, lbl) ->
                            FilterChip(
                                selected = story.style == k,
                                onClick = { onUpdateStory { it.copy(style = k) } },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Text("Объём ответа", fontSize = 13.sp, color = RpColors.TextSecondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf("short" to "Коротко", "balanced" to "Середина", "long" to "Книжный червь").forEach { (k, lbl) ->
                            FilterChip(
                                selected = story.lengthPref == k,
                                onClick = { onUpdateStory { it.copy(lengthPref = k) } },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }

                InspectorTab.BOOK -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RpColors.Elevated,
                        border = BorderStroke(1.dp, RpColors.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Хроникёр (DeepSeek #2)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        if (isArchivistBusy) "Анализирует события…" else "Помнит факты и сжимает главы",
                                        fontSize = 12.sp,
                                        color = if (isArchivistBusy) RpColors.Amber else RpColors.TextMuted
                                    )
                                }
                                Switch(
                                    checked = config.archivistEnabled,
                                    onCheckedChange = { enabled -> onSaveConfig(config.copy(archivistEnabled = enabled)) }
                                )
                            }

                            val unarchived = (story.messages.size - story.archivedMessageCount).coerceAtLeast(0)
                            Text(
                                "В активном окне: $unarchived / ${config.contextMessages} сообщ. · В книге: ${story.chronicleChapters.size} гл.",
                                fontSize = 11.5.sp,
                                color = RpColors.TextSecondary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    enabled = !isArchivistBusy && config.hasKey,
                                    onClick = { onRunArchivist(false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Обновить факты", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    enabled = !isArchivistBusy && config.hasKey && unarchived >= 6,
                                    onClick = { onRunArchivist(true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Сжать в главу", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    Text("КАНОН МИРА — НЕ ЗАБЫВАЕТСЯ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RpColors.Amber)
                    if (story.canonFacts.isEmpty()) {
                        Text(
                            "Установок пока нет. Фразы вроде «у нас общие туалеты» попадают сюда автоматически и всегда идут в промпт.",
                            fontSize = 13.sp,
                            color = RpColors.TextMuted
                        )
                    } else {
                        story.canonFacts.forEachIndexed { index, fact ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x1AE2A857),
                                border = BorderStroke(1.dp, RpColors.BorderAmber),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        "◆ $fact",
                                        fontSize = 13.sp,
                                        color = RpColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            onUpdateStory { st ->
                                                st.copy(canonFacts = st.canonFacts.filterIndexed { i, _ -> i != index })
                                            }
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Удалить", tint = RpColors.TextMuted, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    Text("ФАКТЫ И ОТНОШЕНИЯ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RpColors.TextMuted)
                    if (story.memoryFacts.isEmpty()) {
                        Text("Фактов пока нет — они появятся автоматически после реплик.", fontSize = 13.sp, color = RpColors.TextMuted)
                    } else {
                        story.memoryFacts.forEachIndexed { index, fact ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RpColors.Elevated,
                                border = BorderStroke(1.dp, RpColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        "• $fact",
                                        fontSize = 13.sp,
                                        color = RpColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            onUpdateStory { st ->
                                                st.copy(memoryFacts = st.memoryFacts.filterIndexed { i, _ -> i != index })
                                            }
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Удалить", tint = RpColors.TextMuted, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    Text("ГЛАВЫ КНИГИ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RpColors.TextMuted)
                    if (story.chronicleChapters.isEmpty()) {
                        Text("Старые сообщения автоматически сожмутся сюда, когда окно контекста заполнится.", fontSize = 13.sp, color = RpColors.TextMuted)
                    } else {
                        story.chronicleChapters.forEachIndexed { idx, ch ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RpColors.Elevated,
                                border = BorderStroke(1.dp, RpColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Глава ${idx + 1}: ${ch.title}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = RpColors.Amber)
                                    Text(ch.summary, fontSize = 13.sp, color = RpColors.TextSecondary)
                                }
                            }
                        }
                    }
                }

                InspectorTab.LORE -> {
                    Button(
                        onClick = onOpenAddLore,
                        colors = ButtonDefaults.buttonColors(containerColor = RpColors.Elevated, contentColor = RpColors.Amber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Добавить факт мира")
                    }

                    if (story.lorebook.isEmpty()) {
                        Text("Записей пока нет.", fontSize = 13.5.sp, color = RpColors.TextMuted)
                    } else {
                        story.lorebook.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RpColors.Elevated,
                                border = BorderStroke(1.dp, RpColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (entry.accentHex != 0L) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(entry.accentHex))
                                                )
                                            }
                                            Text(entry.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }
                                        Text(
                                            if (entry.pinned) "Закреплено" else "По словам",
                                            fontSize = 11.5.sp,
                                            color = if (entry.pinned) RpColors.Amber else RpColors.TextMuted
                                        )
                                    }
                                    if (entry.keywords.isNotBlank()) {
                                        Text("Ключи: ${entry.keywords}", fontSize = 11.5.sp, color = RpColors.TextMuted)
                                    }
                                    Text(entry.content, fontSize = 13.sp, color = RpColors.TextSecondary)
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        TextButton(onClick = {
                                            onUpdateStory { st ->
                                                st.copy(lorebook = st.lorebook.map { l ->
                                                    if (l.id == entry.id) l.copy(pinned = !l.pinned) else l
                                                })
                                            }
                                        }) {
                                            Text(if (entry.pinned) "Открепить" else "Закрепить", color = RpColors.Amber)
                                        }
                                        TextButton(onClick = {
                                            onUpdateStory { st ->
                                                st.copy(lorebook = st.lorebook.filterNot { it.id == entry.id })
                                            }
                                        }) {
                                            Text("Удалить", color = RpColors.Crimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                InspectorTab.API -> {
                    var draft by remember(config) { mutableStateOf(config) }
                    var showKey by remember { mutableStateOf(false) }
                    var testMsg by remember { mutableStateOf("") }
                    var testing by remember { mutableStateOf(false) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (draft.hasKey) Color(0x164ADE80) else Color(0x18E2A857),
                        border = BorderStroke(1.dp, if (draft.hasKey) RpColors.Emerald.copy(0.4f) else RpColors.Amber.copy(0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                if (draft.hasKey) "Подключено: ${draft.model}" else "Demo Engine (без ключа)",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (draft.hasKey) RpColors.Emerald else RpColors.Amber
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = draft.providerPreset == "opencode-go",
                            onClick = {
                                draft = draft.copy(
                                    providerPreset = "opencode-go",
                                    baseUrl = "https://opencode.ai/zen/go/v1/chat/completions",
                                    apiFormat = "openai",
                                    model = "deepseek-v4.1-flash"
                                )
                            },
                            label = { Text("OpenCode Go") }
                        )
                        FilterChip(
                            selected = draft.providerPreset == "opencode-zen",
                            onClick = {
                                draft = draft.copy(
                                    providerPreset = "opencode-zen",
                                    baseUrl = "https://opencode.ai/zen/v1/chat/completions",
                                    apiFormat = "openai",
                                    model = "glm-5.3"
                                )
                            },
                            label = { Text("OpenCode Zen") }
                        )
                    }

                    LabeledInput("Endpoint URL", draft.baseUrl) { draft = draft.copy(baseUrl = it) }

                    OutlinedTextField(
                        value = draft.apiKey,
                        onValueChange = { draft = draft.copy(apiKey = it) },
                        label = { Text("API Ключ OpenCode Go") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Показать"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    LabeledInput("Модель (DeepSeek #1 — РП)", draft.model) { draft = draft.copy(model = it) }
                    LabeledInput("Модель Хроникёра (DeepSeek #2)", draft.archivistModel) { draft = draft.copy(archivistModel = it) }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("deepseek-v4.1-flash", "deepseek-v4-pro", "glm-5.3-flash", "glm-5.3", "kimi-k3").forEach { m ->
                            QuickChip(m) { draft = draft.copy(model = m) }
                        }
                    }

                    Column {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Температура", fontSize = 13.sp, color = RpColors.TextSecondary)
                            Text(String.format(Locale.US, "%.2f", draft.temperature), fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = RpColors.Amber)
                        }
                        Slider(
                            value = draft.temperature,
                            onValueChange = { draft = draft.copy(temperature = it) },
                            valueRange = 0f..1.4f
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = draft.maxTokens.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(maxTokens = it.coerceIn(100, 8192)) } },
                            label = { Text("Max Tokens") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.contextMessages.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(contextMessages = it.coerceIn(4, 500)) } },
                            label = { Text("Память (до 500)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onSaveConfig(draft) },
                            colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Сохранить")
                        }
                        OutlinedButton(
                            enabled = !testing,
                            onClick = {
                                testing = true
                                testMsg = "Проверка..."
                                scope.launch {
                                    val res = RpClient.testConnection(draft)
                                    testMsg = res.fold(
                                        onSuccess = { it },
                                        onFailure = { "Ошибка: ${it.message}" }
                                    )
                                    testing = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Тест связи")
                        }
                    }

                    if (testMsg.isNotEmpty()) {
                        Text(
                            testMsg,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (testMsg.startsWith("OK")) RpColors.Emerald else RpColors.Crimson
                        )
                    }

                    HorizontalDivider(color = RpColors.BorderSubtle)

                    var updateStatus by remember { mutableStateOf("") }
                    var checkingUpdate by remember { mutableStateOf(false) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RpColors.Elevated,
                        border = BorderStroke(1.dp, RpColors.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text("Обновления (GitHub)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                    Text("Версия v${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = RpColors.TextMuted)
                                }
                                OutlinedButton(
                                    enabled = !checkingUpdate,
                                    onClick = {
                                        checkingUpdate = true
                                        updateStatus = "Проверка…"
                                        scope.launch {
                                            AppUpdater.checkLatestRelease().fold(
                                                onSuccess = { rel ->
                                                    if (rel != null) {
                                                        updateStatus = "Найдена v${rel.versionName}"
                                                        onReleaseFound(rel)
                                                    } else {
                                                        updateStatus = "Установлена последняя версия"
                                                    }
                                                },
                                                onFailure = { e ->
                                                    updateStatus = "Ошибка: ${e.message}"
                                                }
                                            )
                                            checkingUpdate = false
                                        }
                                    }
                                ) {
                                    Text("Проверить", fontSize = 12.sp)
                                }
                            }
                            if (updateStatus.isNotEmpty()) {
                                Text(updateStatus, fontSize = 12.sp, color = RpColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledInput(label: String, value: String, minLines: Int = 1, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        minLines = minLines,
        maxLines = if (minLines == 1) 1 else 4,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun NewStoryDialog(
    characters: List<RpCharacter>,
    defaultPersonaId: String,
    onDismiss: () -> Unit,
    onCreate: (RpStory) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedCharId by remember { mutableStateOf(characters.first().id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RpColors.Panel,
        title = { Text("Новая история") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledInput("Название", title) { title = it }
                LabeledInput("Жанр", genre) { genre = it }
                LabeledInput("Локация", location) { location = it }
                Text("Персонаж ИИ", fontSize = 12.sp, color = RpColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    characters.forEach { ch ->
                        FilterChip(
                            selected = ch.id == selectedCharId,
                            onClick = { selectedCharId = ch.id },
                            label = { Text(ch.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ch = characters.first { it.id == selectedCharId }
                    onCreate(
                        RpStory(
                            id = "story-${System.currentTimeMillis()}",
                            title = title.trim().ifBlank { "Новая хроника" },
                            genre = genre.trim().ifBlank { "Свободный RP" },
                            characterId = ch.id,
                            personaId = defaultPersonaId,
                            style = "balanced",
                            lengthPref = "balanced",
                            authorsNote = "",
                            scene = RpScene(
                                location = location.trim().ifBlank { "Открытая сцена" },
                                time = "Начало",
                                atmosphere = "Неопределено",
                                tension = 35,
                                notes = ""
                            ),
                            lorebook = emptyList(),
                            messages = listOf(
                                RpMessage(
                                    id = "msg-${System.currentTimeMillis()}",
                                    role = "assistant",
                                    speaker = ch.name,
                                    content = ch.greeting.ifBlank { "*Сцена начинается.*" },
                                    timestampMs = System.currentTimeMillis()
                                )
                            )
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))
            ) { Text("Создать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun EditCharacterDialog(
    character: RpCharacter,
    onDismiss: () -> Unit,
    onSave: (RpCharacter) -> Unit,
    onCreateNew: (RpCharacter) -> Unit
) {
    var name by remember { mutableStateOf(character.name) }
    var role by remember { mutableStateOf(character.role) }
    var personality by remember { mutableStateOf(character.personality) }
    var prompt by remember { mutableStateOf(character.systemPrompt) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RpColors.Panel,
        title = { Text("Персонаж ИИ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                LabeledInput("Имя", name) { name = it }
                LabeledInput("Роль", role) { role = it }
                LabeledInput("Характер", personality, minLines = 2) { personality = it }
                LabeledInput("Системный промпт", prompt, minLines = 3) { prompt = it }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    onCreateNew(
                        character.copy(
                            id = "char-${System.currentTimeMillis()}",
                            name = name.trim().ifBlank { "Новый персонаж" },
                            role = role.trim(),
                            glyph = name.trim().take(2).uppercase().ifBlank { "НП" },
                            personality = personality.trim(),
                            systemPrompt = prompt.trim()
                        )
                    )
                }) { Text("Как нового", color = RpColors.TextSecondary) }

                Button(
                    onClick = {
                        onSave(
                            character.copy(
                                name = name.trim().ifBlank { character.name },
                                role = role.trim(),
                                personality = personality.trim(),
                                systemPrompt = prompt.trim()
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))
                ) { Text("Сохранить") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun EditPersonaDialog(
    persona: RpPersona,
    onDismiss: () -> Unit,
    onSave: (RpPersona) -> Unit
) {
    var name by remember { mutableStateOf(persona.name) }
    var sub by remember { mutableStateOf(persona.subtitle) }
    var app by remember { mutableStateOf(persona.appearance) }
    var bio by remember { mutableStateOf(persona.bio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RpColors.Panel,
        title = { Text("Твоя Персона") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                LabeledInput("Имя", name) { name = it }
                LabeledInput("Роль / Титул", sub) { sub = it }
                LabeledInput("Внешность", app, minLines = 2) { app = it }
                LabeledInput("Предыстория", bio, minLines = 2) { bio = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(persona.copy(name = name.trim().ifBlank { "Игрок" }, subtitle = sub.trim(), appearance = app.trim(), bio = bio.trim()))
                },
                colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun AddLoreDialog(
    onDismiss: () -> Unit,
    onAdd: (RpLoreEntry) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var keys by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RpColors.Panel,
        title = { Text("Новая запись лорбука") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledInput("Заголовок", title) { title = it }
                LabeledInput("Ключевые слова (через запятую)", keys) { keys = it }
                LabeledInput("Факт / описание", content, minLines = 3) { content = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text("Закрепить в контексте всегда", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        RpLoreEntry(
                            id = "lore-${System.currentTimeMillis()}",
                            title = title.trim().ifBlank { "Факт мира" },
                            keywords = keys.trim(),
                            content = content.trim(),
                            pinned = pinned
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = RpColors.Amber, contentColor = Color(0xFF151008))
            ) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun TypingDots(label: String) {
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontSize = 11.sp, color = RpColors.Amber)
        repeat(3) { i ->
            val t = (phase - i * 0.25f).coerceIn(0f, 1f)
            val alpha = 0.25f + 0.75f * (1f - kotlin.math.abs(0.5f - t) * 2f)
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(RpColors.Amber.copy(alpha = alpha))
            )
        }
    }
}