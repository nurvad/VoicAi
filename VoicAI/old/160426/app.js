(function() {
  'use strict';

  const CONFIG = {
    storageKey: 'voice_tasks_data_v1',
    debugMode: true
  };

  // ---- ОБЩИЕ ФУНКЦИИ ----
  function getTasks() {
    try {
      const data = localStorage.getItem(CONFIG.storageKey);
      return data ? JSON.parse(data) : [];
    } catch (e) {
      console.error('Ошибка чтения данных:', e);
      return [];
    }
  }

  function saveAllTasks(tasks) {
    try {
      localStorage.setItem(CONFIG.storageKey, JSON.stringify(tasks));
      if (CONFIG.debugMode) console.log('✅ Данные сохранены. Всего задач:', tasks.length);
      return true;
    } catch (e) {
      console.error('Ошибка сохранения данных:', e);
      return false;
    }
  }

  function escapeHtml(str) {
    if (!str) return '';
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
  }

  // ---- ВЕРСИОНИРОВАНИЕ ----
  function createVersionFromTask(task) {
    return {
      id: Date.now(),
      timestamp: new Date().toISOString(),
      title: task.title, description: task.description,
      deadline: task.deadline, priority: task.priority,
      assignee: task.assignee, tags: [...task.tags]
    };
  }

  function updateTaskWithVersion(taskId, updatedData) {
    const tasks = getTasks();
    const taskIndex = tasks.findIndex(t => t.id === taskId);
    if (taskIndex === -1) return false;
    const oldTask = tasks[taskIndex];
    const versions = oldTask.versions || [];
    versions.unshift(createVersionFromTask(oldTask));
    tasks[taskIndex] = { ...oldTask, ...updatedData, versions, lastModified: new Date().toISOString() };
    return saveAllTasks(tasks);
  }

  function restoreVersion(taskId, versionId) {
    const tasks = getTasks();
    const task = tasks.find(t => t.id === taskId);
    if (!task) return false;
    const version = (task.versions || []).find(v => v.id === versionId);
    if (!version) return false;
    const versions = [createVersionFromTask(task), ...task.versions];
    Object.assign(task, { title: version.title, description: version.description, deadline: version.deadline, priority: version.priority, assignee: version.assignee, tags: [...version.tags], versions, lastModified: new Date().toISOString() });
    return saveAllTasks(tasks);
  }

  // ---- ЭКСПОРТ/ИМПОРТ ----
  function exportTasksToFile() {
    const allData = localStorage.getItem(CONFIG.storageKey);
    if (!allData) { alert('Нет данных для экспорта.'); return; }
    const blob = new Blob([allData], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `taskvoice_backup_${new Date().toISOString().slice(0,19)}.json`;
    document.body.appendChild(a); a.click(); document.body.removeChild(a);
    URL.revokeObjectURL(url);
    alert('Данные экспортированы!');
  }

  function importTasksFromFile(file) {
    const reader = new FileReader();
    reader.onload = function(e) {
      try {
        const importedData = JSON.parse(e.target.result);
        if (!Array.isArray(importedData) || (importedData.length && (!importedData[0].id || !importedData[0].title))) {
          if (!confirm('Файл повреждён или имеет неверный формат. Импортировать?')) return;
        }
        saveAllTasks(importedData);
        alert(`Импортировано ${importedData.length} задач.`);
        if (typeof renderTasks === 'function') renderTasks();
        else window.location.reload();
      } catch (err) { alert('Ошибка при разборе файла: ' + err.message); }
    };
    reader.onerror = () => alert('Ошибка чтения файла');
    reader.readAsText(file);
  }

  // ---- СТРАНИЦА СОЗДАНИЯ (index.html) ----
  const transcriptionTextarea = document.querySelector('#transcription-text');
  const saveTaskBtn = document.querySelector('#save-task-btn');
  const cancelEditBtn = document.querySelector('#cancel-edit-btn');
  const micBtn = document.querySelector('.voice-area__btn');
  const statusDiv = document.querySelector('.voice-area__status');
  const timerDisplay = document.querySelector('#timer-display');
  const transcriptionMeta = document.querySelector('#transcription-meta');
  const taskTitleElem = document.querySelector('#task-title');
  const taskDeadlineElem = document.querySelector('#task-deadline');
  const taskPriorityBadge = document.querySelector('#task-priority-badge');
  const taskAssigneeElem = document.querySelector('#task-assignee');
  const taskTagsContainer = document.querySelector('#task-tags');

  if (transcriptionTextarea) {
    const parsers = {
      deadline: (t) => t.match(/до\s+(\d{1,2}\s+(?:янв|фев|мар|апр|ма[йя]|июн|июл|авг|сен|окт|ноя|дек)[а-я]*)/i)?.[1].trim() || (t.toLowerCase().includes('завтра') ? 'завтра' : 'Не указан'),
      priority: (t) => /высокий|срочно|важный/i.test(t) ? 'Высокий' : /низкий|не\s*срочно/i.test(t) ? 'Низкий' : 'Средний',
      assignee: (t) => t.match(/исполнител[яеь]\s+([А-Яа-я\s]+?)(?:,|\.|$)/i)?.[1].trim() || 'Я',
      tags: (t) => {
        const h = t.match(/#[\wа-яё]+/gi)?.map(x => x.slice(1)) || [];
        const k = { отчет: 'Отчет', проект: 'Проект', срочно: 'Срочно', важно: 'Важно' };
        const l = t.toLowerCase();
        return [...new Set([...h, ...Object.entries(k).filter(([k]) => l.includes(k)).map(([,v]) => v)])];
      }
    };

    function updateTaskPreview(text) {
      if (!text?.trim()) {
        [taskTitleElem, taskDeadlineElem, taskAssigneeElem].forEach(el => el.textContent = '—');
        taskPriorityBadge.textContent = '—'; taskPriorityBadge.className = 'badge';
        taskTagsContainer.innerHTML = ''; return;
      }
      const title = text.split(/[.!?]/)[0].trim().slice(0, 50);
      taskTitleElem.textContent = title || 'Новая задача';
      taskDeadlineElem.textContent = parsers.deadline(text);
      const p = parsers.priority(text);
      taskPriorityBadge.textContent = p;
      taskPriorityBadge.className = `badge badge--${p === 'Высокий' ? 'high' : p === 'Низкий' ? 'low' : 'medium'}`;
      taskAssigneeElem.textContent = parsers.assignee(text);
      taskTagsContainer.innerHTML = parsers.tags(text).map(tag => `<span class="tag" role="listitem">${escapeHtml(tag)}</span>`).join('');
    }

    // Голосовое распознавание
    let recognition = null; let isRecording = false; let timerInterval = null;
    
    function initSpeech() {
      const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
      if (!SR) { statusDiv.textContent = 'Браузер не поддерживает голосовой ввод'; return null; }
      const r = new SR();
      r.lang = 'ru-RU'; r.continuous = true; r.interimResults = true; r.maxAlternatives = 1;
      r.onresult = (ev) => {
        let f = '', i = '';
        for (let x = ev.resultIndex; x < ev.results.length; x++) {
          const t = ev.results[x][0].transcript;
          if (ev.results[x].isFinal) f += t; else i += t;
        }
        const cur = f || i;
        if (cur && transcriptionTextarea) { transcriptionTextarea.value = cur; updateTaskPreview(cur); }
        if (f) transcriptionMeta.textContent = `✅ Распознано: ${f.length} симв.`;
        else if (i) transcriptionMeta.textContent = `🎤 ... ${i.length} симв.`;
      };
      r.onerror = (ev) => { console.error(ev.error); statusDiv.textContent = `Ошибка: ${ev.error}`; resetMic(); };
      r.onend = resetMic;
      return r;
    }

    function resetMic() {
      if (timerInterval) clearInterval(timerInterval);
      isRecording = false;
      micBtn?.classList.remove('mic-state--recording', 'mic-state--processing');
      micBtn?.classList.add('mic-state--waiting');
      statusDiv.textContent = 'Нажмите для записи';
    }

    function toggleMic() {
      if (!recognition) recognition = initSpeech();
      if (!recognition) return;
      if (isRecording) {
        recognition.stop();
        if (timerInterval) clearInterval(timerInterval);
        micBtn.classList.remove('mic-state--recording'); micBtn.classList.add('mic-state--processing');
        statusDiv.textContent = 'Обработка речи...';
      } else {
        try {
          recognition.start(); isRecording = true;
          let start = Date.now();
          timerInterval = setInterval(() => {
            const e = Math.floor((Date.now() - start) / 1000);
            timerDisplay.textContent = `${String(Math.floor(e/60)).padStart(2,'0')}:${String(e%60).padStart(2,'0')}`;
          }, 1000);
          micBtn.classList.remove('mic-state--waiting', 'mic-state--processing'); micBtn.classList.add('mic-state--recording');
          statusDiv.textContent = 'Запись... нажмите ещё раз для остановки';
          transcriptionMeta.textContent = '🎙️ Слушаю...';
        } catch (e) { console.error(e); statusDiv.textContent = 'Ошибка микрофона'; }
      }
    }

    micBtn?.addEventListener('click', toggleMic);
    transcriptionTextarea?.addEventListener('input', (e) => updateTaskPreview(e.target.value));
    cancelEditBtn?.addEventListener('click', () => {
      if (transcriptionTextarea) { transcriptionTextarea.value = ''; updateTaskPreview(''); }
      resetMic(); timerDisplay.textContent = '00:00'; transcriptionMeta.textContent = 'Готов к записи';
    });

    saveTaskBtn?.addEventListener('click', (e) => {
      e.preventDefault();
      const text = transcriptionTextarea?.value.trim();
      if (!text) { transcriptionTextarea?.focus(); return; }
      const tags = Array.from(taskTagsContainer?.querySelectorAll('.tag') || []).map(t => t.textContent);
      const newTask = {
        id: Date.now(), title: taskTitleElem?.textContent || 'Новая задача', description: text,
        deadline: taskDeadlineElem?.textContent || 'Не указан',
        priority: taskPriorityBadge?.textContent || 'Средний',
        assignee: taskAssigneeElem?.textContent || 'Я', tags: tags.length ? tags : ['Голосовой ввод'],
        versions: [], createdAt: new Date().toISOString(), lastModified: new Date().toISOString()
      };
      if (saveAllTasks([newTask, ...getTasks()])) window.location.href = 'tasks.html';
      else alert('Не удалось сохранить');
    });
  }

  // ---- СТРАНИЦА СПИСКА (tasks.html) ----
  const taskContainer = document.querySelector('#tasks-container');
  const emptyState = document.querySelector('#empty-state');
  let renderTasks = () => {
    const tasks = getTasks();
    taskContainer.innerHTML = '';
    if (tasks.length === 0) { emptyState.hidden = false; return; }
    emptyState.hidden = true;
    const frag = document.createDocumentFragment();
    tasks.forEach(task => {
      const card = document.createElement('article');
      card.className = 'task-card'; card.dataset.id = task.id;
      const pCls = task.priority === 'Высокий' ? 'high' : task.priority === 'Низкий' ? 'low' : 'medium';
      card.innerHTML = `
        <div class="task-card__header"><h3 class="task-card__title">${escapeHtml(task.title)}</h3><span class="badge badge--${pCls}">${escapeHtml(task.priority)}</span></div>
        <p class="task-card__desc">${escapeHtml(task.description)}</p>
        <div class="task-card__meta"><span>📅 ${escapeHtml(task.deadline)}</span><span>👤 ${escapeHtml(task.assignee)}</span></div>
        <div class="task-card__actions"><button type="button" class="btn btn--secondary btn--sm task-card__delete" data-id="${task.id}" aria-label="Удалить">Удалить</button></div>`;
      card.addEventListener('click', (e) => {
        if (e.target.closest('.task-card__delete')) return;
        window.location.href = `task-detail.html?id=${task.id}`;
      });
      frag.appendChild(card);
    });
    taskContainer.appendChild(frag);
  };

  if (taskContainer) {
    taskContainer.addEventListener('click', (e) => {
      const btn = e.target.closest('.task-card__delete');
      if (btn && confirm('Удалить задачу?')) {
        saveAllTasks(getTasks().filter(t => t.id !== Number(btn.dataset.id)));
        renderTasks();
      }
    });
    document.querySelector('#export-data-btn')?.addEventListener('click', exportTasksToFile);
    const importBtn = document.querySelector('#import-data-btn');
    if (importBtn) {
      const input = document.createElement('input'); input.type = 'file'; input.accept = '.json'; input.hidden = true;
      input.addEventListener('change', () => { if (input.files[0] && confirm('Заменить все задачи данными из файла?')) importTasksFromFile(input.files[0]); input.value = ''; });
      importBtn.addEventListener('click', () => input.click());
      document.body.appendChild(input);
    }
    renderTasks();
  }

  // ---- СТРАНИЦА ДЕТАЛЕЙ (task-detail.html) ----
  const urlParams = new URLSearchParams(window.location.search);
  const taskId = urlParams.get('id');
  const detailForm = document.querySelector('#task-form');

  if (detailForm && taskId) {
    let currentTask = null;
    const els = {
      title: document.querySelector('#detail-title'), desc: document.querySelector('#detail-description'),
      deadline: document.querySelector('#detail-deadline'), priority: document.querySelector('#detail-priority'),
      assignee: document.querySelector('#detail-assignee'), tags: document.querySelector('#detail-tags'),
      versions: document.querySelector('#versions-list'), cancel: document.querySelector('#cancel-detail-btn')
    };

    function loadTask() {
      const t = getTasks().find(x => x.id == taskId);
      if (!t) { alert('Задача не найдена'); window.location.href = 'tasks.html'; return; }
      currentTask = t;
      els.title.value = t.title || ''; els.desc.value = t.description || '';
      els.deadline.value = t.deadline || ''; els.priority.value = t.priority || 'Средний';
      els.assignee.value = t.assignee || ''; els.tags.value = (t.tags || []).join(', ');
      renderVersions(t);
    }

    function renderVersions(task) {
      if (!els.versions) return;
      const v = task.versions || [];
      els.versions.innerHTML = v.length ? '' : '<p class="version-empty">Нет сохранённых версий</p>';
      v.forEach(ver => {
        const d = document.createElement('div'); d.className = 'version-item';
        d.innerHTML = `<div class="version-info"><div class="version-date">${escapeHtml(new Date(ver.timestamp).toLocaleString())}</div><div>${escapeHtml(ver.title)}</div></div><button type="button" class="version-restore" data-id="${ver.id}">Восстановить</button>`;
        d.querySelector('.version-restore').addEventListener('click', () => {
          if (confirm('Восстановить версию? Текущее состояние будет сохранено.')) {
            if (restoreVersion(Number(taskId), Number(ver.id))) loadTask(); else alert('Ошибка');
          }
        });
        els.versions.appendChild(d);
      });
    }

    detailForm.addEventListener('submit', (e) => {
      e.preventDefault();
      const updated = {
        title: els.title.value, description: els.desc.value, deadline: els.deadline.value,
        priority: els.priority.value, assignee: els.assignee.value,
        tags: els.tags.value.split(',').map(s => s.trim()).filter(Boolean)
      };
      if (updateTaskWithVersion(Number(taskId), updated)) { alert('Задача сохранена'); loadTask(); }
      else alert('Ошибка сохранения');
    });

    els.cancel?.addEventListener('click', () => window.location.href = 'tasks.html');
    loadTask();
  }
})();