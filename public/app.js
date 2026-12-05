// public/app.js
const state = {
  store: null,
  config: null,
  isGenerating: false,
  editingMsgId: null
};

const PRESETS = {
  'opencode-go': {
    baseUrl: 'https://opencode.ai/zen/go/v1/chat/completions',
    apiFormat: 'openai',
    model: 'kimi-k2'
  },
  'opencode-zen': {
    baseUrl: 'https://opencode.ai/zen/v1/chat/completions',
    apiFormat: 'openai',
    model: 'glm-5'
  },
  custom: null
};

const $ = id => document.getElementById(id);

function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function formatRpProse(raw, isStreaming = false) {
  const tokenRegex = /(\(OOC:[^)]*\)|\(\([^)]*\)\)|\*{1,3}[^*\n]+\*{1,3}|"[^"\n]+"|«[^»\n]+»)/gi;
  const segments = [];
  let cursor = 0;
  let match;
  while ((match = tokenRegex.exec(raw)) !== null) {
    if (match.index > cursor) {
      segments.push({ kind: 'plain', text: raw.slice(cursor, match.index) });
    }
    const token = match[0];
    if (token.startsWith('(')) {
      segments.push({ kind: 'ooc', text: token });
    } else if (token.startsWith('*')) {
      const stripped = token.replace(/^\*+|\*+$/g, '');
      if (stripped) segments.push({ kind: 'action', text: stripped });
    } else {
      segments.push({ kind: 'dialogue', text: token });
    }
    cursor = match.index + token.length;
  }
  if (cursor < raw.length) {
    const tail = raw.slice(cursor);
    const starIdx = tail.indexOf('*');
    if (isStreaming && starIdx >= 0 && !tail.slice(starIdx).includes('\n')) {
      const prefix = tail.slice(0, starIdx);
      if (prefix) segments.push({ kind: 'plain', text: prefix });
      const stripped = tail.slice(starIdx).replace(/^\*+/, '');
      if (stripped) segments.push({ kind: 'action', text: stripped });
    } else {
      segments.push({ kind: 'plain', text: tail });
    }
  }

  const out = [];
  for (let i = 0; i < segments.length; i++) {
    const cur = segments[i];
    if (cur.kind === 'plain' && !cur.text.trim() && i > 0 && i < segments.length - 1) {
      const prev = segments[i - 1].kind;
      const next = segments[i + 1].kind;
      if ((prev === 'dialogue' && next === 'action') || (prev === 'action' && next === 'dialogue')) {
        out.push({ kind: 'plain', text: '\n\n' });
        continue;
      }
    }
    if (i > 0) {
      const prevNonSpace = [...out].reverse().find(s => s.text.trim().length > 0)?.kind;
      const directTransition =
        (prevNonSpace === 'dialogue' && cur.kind === 'action') ||
        (prevNonSpace === 'action' && cur.kind === 'dialogue');
      const last = out[out.length - 1];
      const hasBreak = last && last.kind === 'plain' && last.text.includes('\n');
      if (directTransition && !hasBreak) {
        out.push({ kind: 'plain', text: '\n\n' });
      }
    }
    out.push(cur);
  }

  return out
    .map(seg => {
      const safe = escapeHtml(seg.text);
      if (seg.kind === 'ooc') return `<span class="rp-ooc">${safe}</span>`;
      if (seg.kind === 'action') return `<em class="rp-action">${safe}</em>`;
      if (seg.kind === 'dialogue') return `<span class="rp-dialogue">${safe}</span>`;
      return safe;
    })
    .join('');
}

function showToast(msg) {
  const toast = $('toast');
  toast.textContent = msg;
  toast.classList.add('show');
  clearTimeout(showToast._t);
  showToast._t = setTimeout(() => toast.classList.remove('show'), 2300);
}

function getActiveStory() {
  return state.store.stories.find(s => s.id === state.store.activeStoryId) || state.store.stories[0];
}

function getCharacter(id) {
  return state.store.characters.find(c => c.id === id) || state.store.characters[0];
}

function getPersona(id) {
  return state.store.personas.find(p => p.id === id) || state.store.personas[0];
}

let saveTimer = null;
function scheduleSaveStore() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(async () => {
    await fetch('/api/state', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(state.store)
    });
  }, 250);
}

async function persistStoreNow() {
  clearTimeout(saveTimer);
  await fetch('/api/state', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(state.store)
  });
}

function formatTime(iso) {
  try {
    return new Date(iso).toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' });
  } catch {
    return '';
  }
}

function renderSidebarLeft() {
  const story = getActiveStory();
  $('storiesCount').textContent = state.store.stories.length;

  $('storyList').innerHTML = state.store.stories
    .map(s => {
      const lastMsg = s.messages[s.messages.length - 1]?.content?.replace(/\*/g, '') || 'Пустая сцена';
      return `
        <button class="story-item ${s.id === story.id ? 'active' : ''}" data-story-id="${escapeHtml(s.id)}">
          <div class="story-item-top">
            <span class="story-item-title">${escapeHtml(s.title)}</span>
            <span class="story-item-genre">${escapeHtml(s.genre)}</span>
          </div>
          <div class="story-item-preview">${escapeHtml(lastMsg)}</div>
        </button>
      `;
    })
    .join('');

  document.querySelectorAll('.story-item').forEach(btn => {
    btn.addEventListener('click', () => {
      state.store.activeStoryId = btn.dataset.storyId;
      state.editingMsgId = null;
      renderAll();
      scheduleSaveStore();
    });
  });

  const char = getCharacter(story.characterId);
  $('activeCharCard').innerHTML = `
    <div class="cast-head">
      <div class="avatar-badge" style="background: ${escapeHtml(char.accent)}22; color: ${escapeHtml(char.accent)}; border-color: ${escapeHtml(char.accent)}55;">
        ${escapeHtml(char.glyph || char.name.slice(0, 2).toUpperCase())}
      </div>
      <div>
        <div class="cast-name">${escapeHtml(char.name)}</div>
        <div class="cast-role">${escapeHtml(char.role)}</div>
      </div>
    </div>
    <div class="cast-desc">${escapeHtml(char.personality)}</div>
  `;

  $('charSwitcher').innerHTML = state.store.characters
    .map(c => `<button class="char-pill ${c.id === char.id ? 'active' : ''}" data-char-id="${escapeHtml(c.id)}">${escapeHtml(c.name)}</button>`)
    .join('');

  document.querySelectorAll('.char-pill').forEach(btn => {
    btn.addEventListener('click', () => {
      story.characterId = btn.dataset.charId;
      renderSidebarLeft();
      scheduleSaveStore();
      showToast('Персонаж сцены обновлён');
    });
  });

  const persona = getPersona(story.personaId);
  $('activePersonaCard').innerHTML = `
    <div class="cast-name">${escapeHtml(persona.name)}</div>
    <div class="cast-role">${escapeHtml(persona.subtitle)}</div>
    <div class="cast-desc">${escapeHtml(persona.appearance)}</div>
  `;
}

function renderStageHeader() {
  const story = getActiveStory();
  $('storyTitle').textContent = story.title;
  $('storyGenre').textContent = story.genre;
  $('metaLocation').textContent = story.scene?.location || 'Локация не указана';
  $('metaTime').textContent = story.scene?.time || 'Время не указано';
  $('metaAtmosphere').textContent = story.scene?.atmosphere || 'Нейтрально';

  const hasKey = state.config?.hasKey;
  $('apiStatusDot').classList.toggle('live', Boolean(hasKey));
  $('apiStatusText').textContent = hasKey ? `${state.config.model || 'Live'}` : 'Demo Engine';

  const msgCount = Math.min(story.messages.length, state.config?.contextMessages || 24);
  $('contextCounter').textContent = `${msgCount} сообщ. в контексте`;
}

function renderNarrativeFeed(scrollToBottom = false) {
  const story = getActiveStory();
  const feed = $('narrativeFeed');

  feed.innerHTML = story.messages
    .map((msg, idx) => {
      const isUser = msg.role === 'user';
      const isEditing = state.editingMsgId === msg.id;

      const bodyHtml = isEditing
        ? `<textarea class="msg-edit-area" id="editArea-${escapeHtml(msg.id)}" rows="5">${escapeHtml(msg.content)}</textarea>
           <div class="msg-edit-controls">
             <button class="secondary-btn" data-action="cancel-edit">Отмена</button>
             <button class="primary-btn" data-action="save-edit" data-msg-id="${escapeHtml(msg.id)}">Сохранить</button>
           </div>`
        : `<div class="msg-body">${formatRpProse(msg.content, Boolean(msg.streaming))}${msg.streaming ? '<span class="streaming-cursor"></span>' : ''}</div>`;

      return `
        <article class="msg-card ${isUser ? 'user' : 'assistant'}" data-msg-id="${escapeHtml(msg.id)}">
          <div class="msg-header">
            <div class="msg-author">
              <span class="msg-speaker">${escapeHtml(msg.speaker || (isUser ? 'Ты' : 'Персонаж'))}</span>
              <span class="msg-time">${formatTime(msg.timestamp)}</span>
            </div>
            <div class="msg-actions">
              <button class="msg-act-btn" data-action="edit" data-msg-id="${escapeHtml(msg.id)}">Править</button>
              ${!isUser && idx === story.messages.length - 1 ? `<button class="msg-act-btn" data-action="regen">↻</button>` : ''}
              <button class="msg-act-btn" data-action="copy" data-msg-id="${escapeHtml(msg.id)}">Копия</button>
              ${story.messages.length > 1 ? `<button class="msg-act-btn" data-action="trim" data-msg-id="${escapeHtml(msg.id)}" title="Удалить это и следующие сообщения">✕</button>` : ''}
            </div>
          </div>
          ${bodyHtml}
        </article>
      `;
    })
    .join('');

  feed.querySelectorAll('[data-action]').forEach(btn => {
    btn.addEventListener('click', () => handleMessageAction(btn.dataset.action, btn.dataset.msgId));
  });

  if (scrollToBottom) {
    const scroller = $('narrativeScroll');
    const nearBottom = scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight < 120;
    if (nearBottom || !state.isGenerating) {
      scroller.scrollTop = scroller.scrollHeight;
    }
  }
}

async function handleMessageAction(action, msgId) {
  const story = getActiveStory();
  const idx = story.messages.findIndex(m => m.id === msgId);

  if (action === 'edit') {
    state.editingMsgId = msgId;
    renderNarrativeFeed();
    return;
  }
  if (action === 'cancel-edit') {
    state.editingMsgId = null;
    renderNarrativeFeed();
    return;
  }
  if (action === 'save-edit' && idx !== -1) {
    const area = document.getElementById(`editArea-${msgId}`);
    if (area) {
      story.messages[idx].content = area.value.trim();
      state.editingMsgId = null;
      renderNarrativeFeed();
      scheduleSaveStore();
      showToast('Реплика обновлена');
    }
    return;
  }
  if (action === 'copy' && idx !== -1) {
    await navigator.clipboard.writeText(story.messages[idx].content);
    showToast('Скопировано');
    return;
  }
  if (action === 'trim' && idx !== -1) {
    story.messages = story.messages.slice(0, idx);
    renderNarrativeFeed();
    renderStageHeader();
    scheduleSaveStore();
    return;
  }
  if (action === 'regen') {
    await regenerateLast();
  }
}

function renderInspector() {
  const story = getActiveStory();
  $('inputSceneLocation').value = story.scene?.location || '';
  $('inputSceneTime').value = story.scene?.time || '';
  $('inputSceneAtmosphere').value = story.scene?.atmosphere || '';
  $('inputSceneTension').value = story.scene?.tension ?? 50;
  $('tensionVal').textContent = `${story.scene?.tension ?? 50}%`;
  $('inputSceneNotes').value = story.scene?.notes || '';
  $('inputAuthorsNote').value = story.authorsNote || '';
  $('selectStyle').value = story.style || 'balanced';
  $('selectLength').value = story.lengthPref || 'balanced';

  renderLorebook();
  renderApiPanel();
}

function renderLorebook() {
  const story = getActiveStory();
  const list = $('loreList');
  if (!story.lorebook || story.lorebook.length === 0) {
    list.innerHTML = `<div class="cast-desc" style="text-align:center; padding:12px;">Пока нет записей. Добавь ключевые факты мира или персонажей.</div>`;
    return;
  }

  list.innerHTML = story.lorebook
    .map(item => `
      <div class="lore-item">
        <div class="lore-item-head">
          <span class="lore-item-title">${escapeHtml(item.title)}</span>
          <span class="lore-pin ${item.pinned ? 'pinned' : ''}">${item.pinned ? 'Закреплено' : 'По словам'}</span>
        </div>
        ${item.keywords ? `<div class="lore-keys">Ключи: ${escapeHtml(item.keywords)}</div>` : ''}
        <div class="lore-content">${escapeHtml(item.content)}</div>
        <div class="lore-actions">
          <button class="text-btn" data-lore-toggle="${escapeHtml(item.id)}">${item.pinned ? 'Открепить' : 'Закрепить'}</button>
          <button class="text-btn" data-lore-del="${escapeHtml(item.id)}" style="color: var(--accent-crimson);">Удалить</button>
        </div>
      </div>
    `)
    .join('');

  list.querySelectorAll('[data-lore-toggle]').forEach(btn => {
    btn.addEventListener('click', () => {
      const entry = story.lorebook.find(l => l.id === btn.dataset.loreToggle);
      if (entry) {
        entry.pinned = !entry.pinned;
        renderLorebook();
        scheduleSaveStore();
      }
    });
  });

  list.querySelectorAll('[data-lore-del]').forEach(btn => {
    btn.addEventListener('click', () => {
      story.lorebook = story.lorebook.filter(l => l.id !== btn.dataset.loreDel);
      renderLorebook();
      scheduleSaveStore();
    });
  });
}

function renderApiPanel() {
  const cfg = state.config || {};
  $('selectProviderPreset').value = cfg.providerPreset || 'opencode-go';
  $('inputBaseUrl').value = cfg.baseUrl || '';
  $('selectApiFormat').value = cfg.apiFormat || 'openai';
  $('inputApiKey').value = cfg.hasKey ? cfg.maskedKey : '';
  $('inputModel').value = cfg.model || 'kimi-k2';
  $('inputTemp').value = cfg.temperature ?? 0.85;
  $('tempVal').textContent = Number(cfg.temperature ?? 0.85).toFixed(2);
  $('inputMaxTokens').value = cfg.maxTokens ?? 900;
  $('inputContextMessages').value = cfg.contextMessages ?? 24;

  const banner = $('apiBanner');
  banner.classList.toggle('live', Boolean(cfg.hasKey));
  banner.innerHTML = cfg.hasKey
    ? `<div class="api-banner-title">Подключено: ${escapeHtml(cfg.model)}</div>
       <div class="api-banner-desc">Ключ сохранён локально (${escapeHtml(cfg.maskedKey)}). Запросы идут через локальный сервер.</div>`
    : `<div class="api-banner-title">Режим прототипа (Demo Engine)</div>
       <div class="api-banner-desc">Работает локально без ключа. Вставь ключ OpenCode Go ниже, когда будешь готов.</div>`;
}

function renderAll(scrollToBottom = true) {
  renderSidebarLeft();
  renderStageHeader();
  renderNarrativeFeed(scrollToBottom);
  renderInspector();
}

async function streamAssistantTurn(action) {
  if (state.isGenerating) return;
  const story = getActiveStory();
  const char = getCharacter(story.characterId);

  state.isGenerating = true;
  $('btnSend').disabled = true;
  $('btnContinue').disabled = true;

  const aiMsg = {
    id: `msg-${Date.now()}`,
    role: 'assistant',
    speaker: char.name,
    content: '',
    timestamp: new Date().toISOString(),
    streaming: true
  };
  story.messages.push(aiMsg);
  renderNarrativeFeed(true);
  renderStageHeader();

  try {
    await persistStoreNow();
    const res = await fetch('/api/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        storyId: story.id,
        action,
        messagesOverride: story.messages.slice(0, -1)
      })
    });

    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';

    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const blocks = buffer.split('\n\n');
      buffer = blocks.pop() || '';

      for (const block of blocks) {
        const lines = block.split('\n');
        let evName = 'message';
        let dataLine = '';
        for (const l of lines) {
          if (l.startsWith('event:')) evName = l.slice(6).trim();
          if (l.startsWith('data:')) dataLine += l.slice(5).trim();
        }
        if (!dataLine) continue;
        const payload = JSON.parse(dataLine);
        if (evName === 'delta' && payload.text) {
          aiMsg.content += payload.text;
          renderNarrativeFeed(true);
        } else if (evName === 'error') {
          aiMsg.content += `\n\n[Ошибка API: ${payload.message}]`;
          renderNarrativeFeed(true);
        }
      }
    }
  } catch (err) {
    aiMsg.content = `[Сбой генерации: ${err.message}]`;
  } finally {
    delete aiMsg.streaming;
    state.isGenerating = false;
    $('btnSend').disabled = false;
    $('btnContinue').disabled = false;
    renderNarrativeFeed(true);
    renderSidebarLeft();
    renderStageHeader();
    await persistStoreNow();
  }
}

async function sendUserMessage() {
  const input = $('composerInput');
  const text = input.value.trim();
  if (!text || state.isGenerating) return;

  const story = getActiveStory();
  const persona = getPersona(story.personaId);

  story.messages.push({
    id: `msg-${Date.now()}`,
    role: 'user',
    speaker: persona.name,
    content: text,
    timestamp: new Date().toISOString()
  });

  input.value = '';
  input.style.height = 'auto';
  renderNarrativeFeed(true);
  await streamAssistantTurn('send');
}

async function regenerateLast() {
  if (state.isGenerating) return;
  const story = getActiveStory();
  if (story.messages.length === 0) return;

  const last = story.messages[story.messages.length - 1];
  if (last.role === 'assistant') {
    story.messages.pop();
  }
  await streamAssistantTurn('regenerate');
}

function openModal(title, htmlContent, onMount) {
  $('modalTitle').textContent = title;
  $('modalBody').innerHTML = htmlContent;
  $('modalBackdrop').classList.remove('hidden');
  onMount?.();
}

function closeModal() {
  $('modalBackdrop').classList.add('hidden');
}

function openCharacterModal() {
  const story = getActiveStory();
  const char = getCharacter(story.characterId);
  openModal(
    `Персонаж: ${char.name}`,
    `
      <div class="field-group"><label>Имя</label><input type="text" id="mCharName" value="${escapeHtml(char.name)}" /></div>
      <div class="field-group"><label>Роль / Архетип</label><input type="text" id="mCharRole" value="${escapeHtml(char.role)}" /></div>
      <div class="split-2">
        <div class="field-group"><label>Монограмма</label><input type="text" id="mCharGlyph" maxlength="3" value="${escapeHtml(char.glyph || '')}" /></div>
        <div class="field-group"><label>Акцентный цвет (hex)</label><input type="text" id="mCharAccent" value="${escapeHtml(char.accent || '#e2a857')}" /></div>
      </div>
      <div class="field-group"><label>Характер и манера речи</label><textarea id="mCharPersonality" rows="3">${escapeHtml(char.personality)}</textarea></div>
      <div class="field-group"><label>Системный промпт</label><textarea id="mCharPrompt" rows="4">${escapeHtml(char.systemPrompt)}</textarea></div>
      <div class="modal-footer">
        <button class="secondary-btn" id="mCharNew">Создать нового</button>
        <button class="primary-btn" id="mCharSave">Сохранить</button>
      </div>
    `,
    () => {
      $('mCharSave').onclick = () => {
        char.name = $('mCharName').value.trim() || char.name;
        char.role = $('mCharRole').value.trim();
        char.glyph = $('mCharGlyph').value.trim().toUpperCase();
        char.accent = $('mCharAccent').value.trim() || '#e2a857';
        char.personality = $('mCharPersonality').value.trim();
        char.systemPrompt = $('mCharPrompt').value.trim();
        closeModal();
        renderAll(false);
        scheduleSaveStore();
        showToast('Персонаж сохранён');
      };

      $('mCharNew').onclick = () => {
        const newChar = {
          id: `char-${Date.now()}`,
          name: $('mCharName').value.trim() || 'Новый персонаж',
          role: $('mCharRole').value.trim() || 'Спутник',
          glyph: ($('mCharGlyph').value.trim() || 'НП').toUpperCase(),
          accent: $('mCharAccent').value.trim() || '#e2a857',
          personality: $('mCharPersonality').value.trim(),
          systemPrompt: $('mCharPrompt').value.trim(),
          greeting: '*Персонаж появляется в сцене.*'
        };
        state.store.characters.push(newChar);
        story.characterId = newChar.id;
        closeModal();
        renderAll(false);
        scheduleSaveStore();
        showToast('Создан новый персонаж');
      };
    }
  );
}

function openPersonaModal() {
  const story = getActiveStory();
  const persona = getPersona(story.personaId);
  openModal(
    'Твоя Персона',
    `
      <div class="field-group"><label>Имя персонажа</label><input type="text" id="mPerName" value="${escapeHtml(persona.name)}" /></div>
      <div class="field-group"><label>Роль / Титул</label><input type="text" id="mPerSub" value="${escapeHtml(persona.subtitle)}" /></div>
      <div class="field-group"><label>Внешность</label><textarea id="mPerApp" rows="3">${escapeHtml(persona.appearance)}</textarea></div>
      <div class="field-group"><label>Предыстория и повадки</label><textarea id="mPerBio" rows="3">${escapeHtml(persona.bio)}</textarea></div>
      <div class="modal-footer">
        <button class="primary-btn" id="mPerSave">Сохранить</button>
      </div>
    `,
    () => {
      $('mPerSave').onclick = () => {
        persona.name = $('mPerName').value.trim() || 'Игрок';
        persona.subtitle = $('mPerSub').value.trim();
        persona.appearance = $('mPerApp').value.trim();
        persona.bio = $('mPerBio').value.trim();
        closeModal();
        renderAll(false);
        scheduleSaveStore();
        showToast('Персона обновлена');
      };
    }
  );
}

function openNewStoryModal() {
  const charOptions = state.store.characters
    .map(c => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.name)} — ${escapeHtml(c.role)}</option>`)
    .join('');

  openModal(
    'Новая история',
    `
      <div class="field-group"><label>Название</label><input type="text" id="mStoryTitle" placeholder="Например: Долгая дорога на север" /></div>
      <div class="field-group"><label>Жанр</label><input type="text" id="mStoryGenre" placeholder="Тёмное фэнтези / Sci-Fi / Детектив" /></div>
      <div class="field-group"><label>Стартовый персонаж ИИ</label><select id="mStoryChar">${charOptions}</select></div>
      <div class="field-group"><label>Начальная локация</label><input type="text" id="mStoryLoc" placeholder="Орбитальная станция «Кеплер-4»" /></div>
      <div class="field-group"><label>Стартовый абзац (опционально)</label><textarea id="mStoryGreeting" rows="4" placeholder="Оставь пустым, чтобы взять стартовую сцену персонажа..."></textarea></div>
      <div class="modal-footer">
        <button class="primary-btn" id="mStoryCreate">Создать сцену</button>
      </div>
    `,
    () => {
      $('mStoryCreate').onclick = () => {
        const charId = $('mStoryChar').value;
        const char = getCharacter(charId);
        const greeting = $('mStoryGreeting').value.trim() || char.greeting || '*Сцена начинается.*';
        const newStory = {
          id: `story-${Date.now()}`,
          title: $('mStoryTitle').value.trim() || 'Новая хроника',
          genre: $('mStoryGenre').value.trim() || 'Свободный RP',
          characterId: charId,
          personaId: state.store.personas[0].id,
          style: 'balanced',
          lengthPref: 'balanced',
          authorsNote: '',
          scene: {
            location: $('mStoryLoc').value.trim() || 'Неизвестная локация',
            time: 'Начало сцены',
            atmosphere: 'Напряжённое ожидание',
            tension: 35,
            notes: ''
          },
          lorebook: [],
          messages: [
            {
              id: `msg-${Date.now()}`,
              role: 'assistant',
              speaker: char.name,
              content: greeting,
              timestamp: new Date().toISOString()
            }
          ]
        };
        state.store.stories.unshift(newStory);
        state.store.activeStoryId = newStory.id;
        closeModal();
        renderAll(true);
        scheduleSaveStore();
        showToast('Новая сцена создана');
      };
    }
  );
}

function openAddLoreModal() {
  openModal(
    'Новая запись лорбука',
    `
      <div class="field-group"><label>Заголовок</label><input type="text" id="mLoreTitle" placeholder="Орден Пепла" /></div>
      <div class="field-group"><label>Ключевые слова (через запятую)</label><input type="text" id="mLoreKeys" placeholder="орден, пепел, клинок" /></div>
      <div class="field-group"><label>Описание факта</label><textarea id="mLoreContent" rows="4" placeholder="Краткая справка, которую ИИ должен помнить..."></textarea></div>
      <label style="display:flex; align-items:center; gap:8px; font-size:12.5px; color:var(--text-secondary);">
        <input type="checkbox" id="mLorePinned" checked /> Закрепить в контексте всегда
      </label>
      <div class="modal-footer">
        <button class="primary-btn" id="mLoreSave">Добавить</button>
      </div>
    `,
    () => {
      $('mLoreSave').onclick = () => {
        const story = getActiveStory();
        story.lorebook.push({
          id: `lore-${Date.now()}`,
          title: $('mLoreTitle').value.trim() || 'Факт мира',
          keywords: $('mLoreKeys').value.trim(),
          content: $('mLoreContent').value.trim(),
          pinned: $('mLorePinned').checked
        });
        closeModal();
        renderLorebook();
        scheduleSaveStore();
        showToast('Добавлено в лорбук');
      };
    }
  );
}

function bindEvents() {
  // Inspector tabs
  document.querySelectorAll('.tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.inspector-panel').forEach(p => p.classList.remove('active'));
      btn.classList.add('active');
      $(`tab-${btn.dataset.tab}`).classList.add('active');
    });
  });

  $('btnFocusApi').addEventListener('click', () => {
    document.querySelector('[data-tab="api"]').click();
    $('sidebarRight').classList.add('open');
  });

  $('btnToggleLeft').addEventListener('click', () => $('sidebarLeft').classList.toggle('open'));
  $('btnToggleRight').addEventListener('click', () => $('sidebarRight').classList.toggle('open'));

  // Scene live bindings
  const bindSceneField = (id, fn) => {
    $(id).addEventListener('input', e => {
      const story = getActiveStory();
      fn(story, e.target.value);
      renderStageHeader();
      scheduleSaveStore();
    });
  };
  bindSceneField('inputSceneLocation', (s, v) => (s.scene.location = v));
  bindSceneField('inputSceneTime', (s, v) => (s.scene.time = v));
  bindSceneField('inputSceneAtmosphere', (s, v) => (s.scene.atmosphere = v));
  bindSceneField('inputSceneNotes', (s, v) => (s.scene.notes = v));
  bindSceneField('inputAuthorsNote', (s, v) => (s.authorsNote = v));
  bindSceneField('inputSceneTension', (s, v) => {
    s.scene.tension = Number(v);
    $('tensionVal').textContent = `${v}%`;
  });
  $('selectStyle').addEventListener('change', e => {
    getActiveStory().style = e.target.value;
    scheduleSaveStore();
  });
  $('selectLength').addEventListener('change', e => {
    getActiveStory().lengthPref = e.target.value;
    scheduleSaveStore();
  });

  // Composer & chips
  const input = $('composerInput');
  input.addEventListener('input', () => {
    input.style.height = 'auto';
    input.style.height = `${Math.min(input.scrollHeight, 180)}px`;
  });
  input.addEventListener('keydown', e => {
    if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) {
      e.preventDefault();
      sendUserMessage();
    }
  });
  $('btnSend').addEventListener('click', sendUserMessage);
  $('btnContinue').addEventListener('click', () => streamAssistantTurn('continue'));
  $('btnRegenLast').addEventListener('click', regenerateLast);

  document.querySelectorAll('[data-wrap]').forEach(btn => {
    btn.addEventListener('click', () => {
      const [prefix, suffix] = btn.dataset.wrap.split('|');
      const start = input.selectionStart;
      const end = input.selectionEnd;
      const selected = input.value.slice(start, end);
      input.setRangeText(`${prefix}${selected}${suffix}`, start, end, 'select');
      input.focus();
      const cursorPos = selected ? start + prefix.length + selected.length + suffix.length : start + prefix.length;
      input.setSelectionRange(cursorPos, cursorPos);
    });
  });

  // Modals
  $('btnCloseModal').addEventListener('click', closeModal);
  $('modalBackdrop').addEventListener('click', e => {
    if (e.target === $('modalBackdrop')) closeModal();
  });
  $('btnEditChar').addEventListener('click', openCharacterModal);
  $('btnEditPersona').addEventListener('click', openPersonaModal);
  $('btnNewStory').addEventListener('click', openNewStoryModal);
  $('btnAddLore').addEventListener('click', openAddLoreModal);

  // API controls
  $('selectProviderPreset').addEventListener('change', e => {
    const preset = PRESETS[e.target.value];
    if (preset) {
      $('inputBaseUrl').value = preset.baseUrl;
      $('selectApiFormat').value = preset.apiFormat;
      $('inputModel').value = preset.model;
    }
  });
  $('inputTemp').addEventListener('input', e => {
    $('tempVal').textContent = Number(e.target.value).toFixed(2);
  });

  $('btnClearKey').addEventListener('click', async () => {
    const res = await fetch('/api/config', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ clearKey: true })
    });
    const data = await res.json();
    state.config = data.config;
    renderApiPanel();
    renderStageHeader();
    showToast('Ключ удалён — активен Demo Engine');
  });

  $('btnSaveApi').addEventListener('click', async () => {
    const res = await fetch('/api/config', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        providerPreset: $('selectProviderPreset').value,
        baseUrl: $('inputBaseUrl').value,
        apiFormat: $('selectApiFormat').value,
        apiKey: $('inputApiKey').value,
        model: $('inputModel').value,
        temperature: Number($('inputTemp').value),
        maxTokens: Number($('inputMaxTokens').value),
        contextMessages: Number($('inputContextMessages').value)
      })
    });
    const data = await res.json();
    state.config = data.config;
    renderApiPanel();
    renderStageHeader();
    showToast('Настройки API сохранены');
  });

  $('btnTestApi').addEventListener('click', async () => {
    const out = $('testResult');
    out.className = 'test-result';
    out.textContent = 'Проверка соединения...';
    const res = await fetch('/api/test-connection', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        baseUrl: $('inputBaseUrl').value,
        apiFormat: $('selectApiFormat').value,
        apiKey: $('inputApiKey').value,
        model: $('inputModel').value
      })
    });
    const data = await res.json();
    if (data.ok) {
      out.className = 'test-result ok';
      out.textContent = `OK (${data.status}) · ${data.latencyMs} ms · ${data.model}`;
    } else {
      out.className = 'test-result err';
      out.textContent = `Ошибка: ${data.error || data.status}`;
    }
  });
}

async function init() {
  bindEvents();
  const res = await fetch('/api/state');
  const data = await res.json();
  state.store = data.store;
  state.config = data.config;
  renderAll(true);
}

init();
