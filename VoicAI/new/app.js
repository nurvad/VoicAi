// === ГЛОБАЛЬНОЕ СОСТОЯНИЕ ===
let records = JSON.parse(localStorage.getItem('vp_ai_records') || '[]');
let shoppingList = JSON.parse(localStorage.getItem('vp_ai_shop') || '[]');
let currentRecordId = null;
let currentShopTab = 'active';
let pendingAutoCompleteRecordId = null;
let allTasksFilter = 'active';

// === УТИЛИТЫ ===
function smartParseItems(text) {
    const lower = text.toLowerCase();
    
    const adjectives = new Set([
        'свежий','свежая','свежее','свежие','белый','белая','белое','белые',
        'черный','черная','черное','черные','красный','красная','красное',
        'большой','большая','большое','большие','маленький','маленькая',
        'зубная','зубной','туалетное','туалетная','оливковое','подсолнечное'
    ]);
    
    const serviceWords = new Set([
        'купить','взять','добавить','нужно','необходимо','приобрести','список',
        'продукты','товары','магазин','для','себя','домой','давайте','хочу','надо',
        'можно','нельзя','хотел','бы','еще','ещё','и','а','но','или','также',
        'потом','затем','уже','тоже','ведь','же','ли','разве','вот','это','так',
        'как','что','чтобы','дом','около','рядом','вместо','после','перед',
        'между','через','без','под','над','с','со','к','по','от','до','в','на','из','за'
    ]);
    
    let cleaned = lower;
    serviceWords.forEach(word => {
        const regex = new RegExp(`\\b${word}\\b`, 'gi');
        cleaned = cleaned.replace(regex, ' ');
    });
    
    cleaned = cleaned.replace(/[.,!?;:()"']/g, ' ');
    cleaned = cleaned.replace(/\s+/g, ' ').trim();
    
    if (!cleaned) return [];
    
    const words = cleaned.split(' ').filter(w => w.length > 2);
    if (words.length === 0) return [];
    
    const items = [];
    let i = 0;
    
    while (i < words.length) {
        const word = words[i];
        
        if (/^\d+[\*xх]\d+$/.test(word)) {
            if (items.length > 0 && !items[items.length-1].includes(word)) {
                items[items.length-1] = items[items.length-1] + ' ' + word;
            } else {
                items.push(word);
            }
            i++;
            continue;
        }
        
        if (/^\d+\.?\d*$/.test(word)) {
            if (i + 1 < words.length) {
                items.push(`${word} ${words[i+1]}`);
                i += 2;
            } else {
                i++;
            }
            continue;
        }
        
        if (adjectives.has(word)) {
            if (i + 1 < words.length) {
                items.push(`${word} ${words[i+1]}`);
                i += 2;
            } else {
                items.push(word);
                i++;
            }
            continue;
        }
        
        items.push(word);
        i++;
    }
    
    return [...new Set(items.filter(item => {
        const trimmed = item.trim();
        return trimmed.length > 2 && !serviceWords.has(trimmed) && !/^\d+$/.test(trimmed);
    }))];
}

function generateAIResponse(input) {
    const lower = input.toLowerCase();
    let type = 'Задача';
    let plan = [];
    let materials = [];
    let chatHistory = [];

    if (lower.includes('купить') || lower.includes('список') || lower.includes('продукт') || 
        lower.includes('товар') || lower.includes('магазин') || lower.includes('молоко') || 
        lower.includes('хлеб') || lower.includes('вода') || lower.includes('сахар')) {
        type = 'Покупки';
    }
    else if (lower.includes('проект') || lower.includes('построить') || lower.includes('ремонт') || 
             lower.includes('создать') || lower.includes('разработать') || lower.includes('запустить')) {
        type = 'Проект';
    }
    else if (lower.includes('идея') || lower.includes('придумать') || lower.includes('мысль') || 
             lower.includes('предложение') || lower.includes('вариант')) {
        type = 'Идея';
    }
    else {
        type = 'Задача';
    }

    if (type === 'Покупки') {
        materials = smartParseItems(input);
        if (materials.length === 0) materials = ['Проверить список'];
        
        const itemsText = materials.length > 0 ? materials.join(', ') : input.substring(0, 30);
        plan = [
            { id: 1, text: "Проверить наличие дома", done: false },
            { id: 2, text: `Купить: ${itemsText}`, done: false }
        ];
        chatHistory = [
            { role: 'user', text: input },
            { role: 'ai', text: `Добавил в список покупок. Я выделил товары: ${materials.join(', ')}.` }
        ];
    } else if (type === 'Проект') {
        plan = [
            { id: 1, text: "Составить план проекта", done: false },
            { id: 2, text: "Подготовить ресурсы", done: false },
            { id: 3, text: "Начать работу", done: false },
            { id: 4, text: "Завершить проект", done: false }
        ];
        materials = ['Инструменты', 'Материалы'];
        chatHistory = [
            { role: 'user', text: input },
            { role: 'ai', text: "Проект создан. Я разбил его на этапы." }
        ];
    } else if (type === 'Идея') {
        plan = [
            { id: 1, text: "Развить идею", done: false },
            { id: 2, text: "Оценить реализуемость", done: false }
        ];
        materials = [];
        chatHistory = [
            { role: 'user', text: input },
            { role: 'ai', text: `Идея зафиксирована: "${input}"` }
        ];
    } else {
        plan = [
            { id: 1, text: "Изучить детали", done: false },
            { id: 2, text: "Выполнить задачу", done: false }
        ];
        materials = [];
        chatHistory = [
            { role: 'user', text: input },
            { role: 'ai', text: `Задача "${input}" зафиксирована.` }
        ];
    }

    return {
        id: Date.now().toString(),
        title: input.substring(0, 30) + (input.length > 30 ? '...' : ''),
        originalInput: input,
        type,
        plan,
        materials,
        chatHistory,
        changeHistory: [{
            time: new Date().toISOString(),
            action: 'Создана задача',
            details: input
        }],
        date: new Date().toISOString(),
        createdAt: new Date().toISOString(),
        progress: 0
    };
}

function isTaskCompleted(record) {
    return record.plan.length > 0 && record.plan.every(step => step.done);
}

function formatDate(dateString) {
    const date = new Date(dateString);
    return date.toLocaleString('ru-RU', { 
        day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' 
    });
}

function saveData() {
    localStorage.setItem('vp_ai_records', JSON.stringify(records));
    localStorage.setItem('vp_ai_shop', JSON.stringify(shoppingList));
}

// === РОУТЕР ===
const router = {
    go(viewId) {
        document.querySelectorAll('.view').forEach(el => el.classList.remove('active'));
        document.getElementById(`view-${viewId}`).classList.add('active');
        
        if(viewId === 'main') renderMain();
        if(viewId === 'all-tasks') { allTasksFilter = 'active'; renderAllTasks(); }
        if(viewId === 'tasks') renderCategory('Задача', 'list-tasks');
        if(viewId === 'projects') renderCategory('Проект', 'list-projects');
        if(viewId === 'ideas') renderCategory('Идея', 'list-ideas');
        if(viewId === 'shopping') renderCategory('Покупки', 'list-shopping');
        if(viewId === 'shopping-list') { 
            currentShopTab = 'active'; 
            updateShopTabs(); 
            renderShopping(); 
        }
    }
};

// === ОБРАБОТЧИКИ ВВОДА ===
function handleInput() {
    const input = document.getElementById('text-input').value.trim();
    if(!input) return;
    processThought(input);
    document.getElementById('text-input').value = '';
}

function processThought(text) {
    const overlay = document.getElementById('processing-overlay');
    const status = document.getElementById('proc-status');
    overlay.style.display = 'flex';
    setTimeout(() => { status.innerText = "Классифицирую..."; }, 500);
    setTimeout(() => { status.innerText = "Генерирую план..."; }, 1200);
    setTimeout(() => {
        const newRec = generateAIResponse(text);
        records.unshift(newRec);
        saveData();
        overlay.style.display = 'none';
        openDetails(newRec.id);
    }, 2000);
}

// === РЕНДЕРИНГ ===
function renderMain() {
    const totalSteps = records.reduce((acc, r) => acc + r.plan.length, 0);
    const doneSteps = records.reduce((acc, r) => acc + r.plan.filter(s=>s.done).length, 0);
    const progress = totalSteps ? Math.round((doneSteps/totalSteps)*100) : 0;
    document.getElementById('progress-text').innerText = progress + '%';
    document.getElementById('progress-fill').style.width = progress + '%';

    document.getElementById('count-tasks').innerText = records.filter(r=>r.type==='Задача').length;
    document.getElementById('count-projects').innerText = records.filter(r=>r.type==='Проект').length;
    document.getElementById('count-ideas').innerText = records.filter(r=>r.type==='Идея').length;
    document.getElementById('count-shopping').innerText = records.filter(r=>r.type==='Покупки').length;

    const activeCount = shoppingList.filter(i => !i.bought).length;
    const banner = document.getElementById('shopping-banner');
    document.getElementById('shop-count').innerText = activeCount + ' к покупке';
    banner.style.display = activeCount > 0 ? 'flex' : 'none';

    const activeRecords = records.filter(r => !isTaskCompleted(r));
    const list = document.getElementById('recent-list');
    list.innerHTML = activeRecords.slice(0, 10).map(r => {
        const typeIcons = { 'Задача': '✅', 'Проект': '🏗️', 'Идея': '💡', 'Покупки': '🛒' };
        const typeClasses = { 'Задача': 'tasks', 'Проект': 'projects', 'Идея': 'ideas', 'Покупки': 'shopping' };
        return `
            <li class="task-item" onclick="openDetails('${r.id}')">
                <div class="task-icon">${typeIcons[r.type] || '📋'}</div>
                <div class="task-info">
                    <div class="task-title">${r.title} <span class="category-badge ${typeClasses[r.type]}">${r.type}</span></div>
                    <div class="task-meta">${r.plan.filter(s=>s.done).length}/${r.plan.length} шагов</div>
                    <div class="task-time">Создано: ${formatDate(r.createdAt)}</div>
                </div>
            </li>
        `;
    }).join('') || '<li style="text-align:center;padding:20px;color:var(--text-muted);">Нет активных задач</li>';
}

function setAllTasksFilter(filter) {
    allTasksFilter = filter;
    document.querySelectorAll('.view-tab').forEach((tab, idx) => {
        const filters = ['active', 'completed', 'all'];
        tab.classList.toggle('active', filters[idx] === filter);
    });
    renderAllTasks();
}

function renderAllTasks() {
    let filtered = [...records];
    
    if (allTasksFilter === 'active') {
        filtered = filtered.filter(r => !isTaskCompleted(r));
    } else if (allTasksFilter === 'completed') {
        filtered = filtered.filter(r => isTaskCompleted(r));
    }
    
    const list = document.getElementById('list-all-tasks');
    
    if (filtered.length === 0) {
        const messages = {
            'active': 'Нет активных задач',
            'completed': 'Нет завершенных задач',
            'all': 'Нет задач'
        };
        list.innerHTML = `<li style="text-align:center;padding:40px;color:var(--text-muted);">${messages[allTasksFilter]}</li>`;
        return;
    }
    
    const typeIcons = { 'Задача': '✅', 'Проект': '🏗️', 'Идея': '💡', 'Покупки': '🛒' };
    const typeClasses = { 'Задача': 'tasks', 'Проект': 'projects', 'Идея': 'ideas', 'Покупки': 'shopping' };
    
    list.innerHTML = filtered.map(r => {
        const completed = isTaskCompleted(r);
        return `
            <li class="task-item ${completed ? 'completed' : ''}" onclick="openDetails('${r.id}')">
                <div class="task-icon">${typeIcons[r.type] || '📋'}</div>
                <div class="task-info">
                    <div class="task-title">${r.title} <span class="category-badge ${typeClasses[r.type]}">${r.type}</span></div>
                    <div class="task-meta">${r.plan.filter(s=>s.done).length}/${r.plan.length} шагов ${completed ? '✓ Завершено' : ''}</div>
                    <div class="task-time">${formatDate(r.createdAt)}</div>
                </div>
            </li>
        `;
    }).join('');
}

function renderCategory(type, listId) {
    const filtered = records.filter(r => r.type === type);
    const list = document.getElementById(listId);
    
    if (filtered.length === 0) {
        list.innerHTML = `<li style="text-align:center;padding:40px;color:var(--text-muted);">Нет ${type.toLowerCase()}</li>`;
        return;
    }
    
    const typeIcons = { 'Задача': '✅', 'Проект': '🏗️', 'Идея': '💡', 'Покупки': '🛒' };
    list.innerHTML = filtered.map(r => `
        <li class="task-item" onclick="openDetails('${r.id}')">
            <div class="task-icon">${typeIcons[r.type] || '📋'}</div>
            <div class="task-info">
                <div class="task-title">${r.title}</div>
                <div class="task-meta">${r.plan.filter(s=>s.done).length}/${r.plan.length} шагов</div>
                <div class="task-time">${formatDate(r.createdAt)}</div>
            </div>
        </li>
    `).join('');
}

function openDetails(id) {
    currentRecordId = id;
    const r = records.find(x => x.id === id);
    if(!r) return;
    document.getElementById('det-title').innerText = r.type + ': ' + r.title;
    
    document.getElementById('edit-original-input').value = r.originalInput;
    
    const chatBox = document.getElementById('det-chat');
    chatBox.innerHTML = r.chatHistory.map(m => `<div class="chat-msg ${m.role}">${m.text}</div>`).join('');
    
    const historyBox = document.getElementById('change-history');
    if (r.changeHistory && r.changeHistory.length > 0) {
        historyBox.innerHTML = r.changeHistory.map(h => `
            <div class="history-item">
                <div class="history-time">${formatDate(h.time)}</div>
                <div>${h.action}: ${h.details}</div>
            </div>
        `).join('');
    } else {
        historyBox.innerHTML = '<div style="color:var(--text-muted);font-size:13px;">История пуста</div>';
    }
    
    document.getElementById('history-content').classList.remove('open');
    document.getElementById('history-toggle').classList.remove('open');
    
    const planBox = document.getElementById('det-plan');
    planBox.innerHTML = r.plan.map((step, idx) => `
        <div class="plan-step">
            <div class="checkbox ${step.done ? 'checked' : ''}" onclick="toggleStep('${r.id}', ${idx})">${step.done ? '✓' : ''}</div>
            <div class="step-text">${step.text}</div>
        </div>
    `).join('');
    const matBox = document.getElementById('det-materials');
    matBox.innerHTML = r.materials.map(mat => {
        const inShop = shoppingList.find(s => s.name === mat && s.recordId === r.id);
        return `<div class="material-item"><span>${mat}</span><button class="buy-btn ${inShop ? 'added' : ''}" onclick="toggleMaterial('${r.id}', '${mat}')">${inShop ? 'В списке ✓' : '+ В покупки'}</button></div>`;
    }).join('');
    router.go('details');
}

function toggleHistory() {
    const content = document.getElementById('history-content');
    const toggle = document.getElementById('history-toggle');
    content.classList.toggle('open');
    toggle.classList.toggle('open');
}

function saveEditedInput() {
    const r = records.find(x => x.id === currentRecordId);
    if (!r) return;
    
    const newInput = document.getElementById('edit-original-input').value.trim();
    if (!newInput || newInput === r.originalInput) return;
    
    const oldInput = r.originalInput;
    r.originalInput = newInput;
    r.title = newInput.substring(0, 30) + (newInput.length > 30 ? '...' : '');
    
    if (!r.changeHistory) r.changeHistory = [];
    r.changeHistory.push({
        time: new Date().toISOString(),
        action: 'Изменен исходный запрос',
        details: `Было: "${oldInput.substring(0, 50)}..." → Стало: "${newInput.substring(0, 50)}..."`
    });
    
    const newResponse = generateAIResponse(newInput);
    r.plan = newResponse.plan;
    r.materials = newResponse.materials;
    r.type = newResponse.type;
    
    r.chatHistory.push({
        role: 'system',
        text: `📝 Запрос изменен. План обновлен автоматически.`
    });
    
    saveData();
    openDetails(currentRecordId);
    alert('✅ Изменения сохранены! План пересоздан.');
}

function forceCloseTask() {
    const r = records.find(x => x.id === currentRecordId);
    if (!r) return;
    
    if (confirm('Закрыть задачу принудительно? Все шаги будут отмечены как выполненные.')) {
        r.plan.forEach(step => step.done = true);
        
        if (!r.changeHistory) r.changeHistory = [];
        r.changeHistory.push({
            time: new Date().toISOString(),
            action: 'Задача закрыта принудительно',
            details: 'Все шаги отмечены как выполненные'
        });
        
        r.chatHistory.push({
            role: 'system',
            text: `✅ Задача закрыта принудительно пользователем.`
        });
        
        saveData();
        openDetails(currentRecordId);
    }
}

function toggleStep(recId, stepIdx) {
    const r = records.find(x => x.id === recId);
    const wasDone = r.plan[stepIdx].done;
    r.plan[stepIdx].done = !wasDone;
    
    if (!r.changeHistory) r.changeHistory = [];
    r.changeHistory.push({
        time: new Date().toISOString(),
        action: wasDone ? 'Шаг возвращен' : 'Шаг выполнен',
        details: r.plan[stepIdx].text
    });
    
    saveData();
    
    const currentView = document.querySelector('.view.active').id;
    if (currentView === 'view-all-tasks') renderAllTasks();
    else if (currentView === 'view-main') renderMain();
    else openDetails(recId);
}

function toggleMaterial(recId, matName) {
    const idx = shoppingList.findIndex(s => s.name === matName && s.recordId === recId);
    if (idx > -1) shoppingList.splice(idx, 1);
    else shoppingList.push({ name: matName, recordId: recId, bought: false, addedAt: Date.now() });
    saveData();
    openDetails(recId);
}

function setShopTab(tab) { currentShopTab = tab; updateShopTabs(); renderShopping(); }

function updateShopTabs() {
    const activeCount = shoppingList.filter(i => !i.bought).length;
    const boughtCount = shoppingList.filter(i => i.bought).length;
    document.getElementById('tab-active-count').textContent = activeCount;
    document.getElementById('tab-bought-count').textContent = boughtCount;
    document.querySelectorAll('.shop-tab').forEach((tab, idx) => {
        tab.classList.toggle('active', (idx === 0 && currentShopTab === 'active') || (idx === 1 && currentShopTab === 'bought'));
    });
    document.getElementById('clear-bought-btn').style.display = boughtCount > 0 ? 'flex' : 'none';
}

function checkAndAutoComplete(recordId) {
    const recordItems = shoppingList.filter(item => item.recordId === recordId);
    if (recordItems.length === 0) return;
    
    const allBought = recordItems.every(item => item.bought);
    
    if (allBought) {
        const record = records.find(r => r.id === recordId);
        if (record && !isTaskCompleted(record)) {
            pendingAutoCompleteRecordId = recordId;
            document.getElementById('modal-text').textContent = `Все товары из задачи "${record.title}" куплены. Закрыть задачу автоматически?`;
            document.getElementById('autocomplete-modal').classList.add('active');
        }
    }
}

function closeModal() {
    document.getElementById('autocomplete-modal').classList.remove('active');
    pendingAutoCompleteRecordId = null;
}

function confirmAutoComplete() {
    if (pendingAutoCompleteRecordId) {
        const record = records.find(r => r.id === pendingAutoCompleteRecordId);
        if (record) {
            record.plan.forEach(step => step.done = true);
            
            if (!record.changeHistory) record.changeHistory = [];
            record.changeHistory.push({
                time: new Date().toISOString(),
                action: 'Задача закрыта автоматически',
                details: 'Все покупки выполнены'
            });
            
            record.chatHistory.push({
                role: 'ai',
                text: `✅ Задача закрыта автоматически после выполнения всех покупок. Все товары куплены!`
            });
            saveData();
            
            const currentView = document.querySelector('.view.active').id;
            if (currentView === 'view-all-tasks') renderAllTasks();
            else if (currentView === 'view-main') renderMain();
        }
    }
    closeModal();
}

function renderShopping() {
    const list = document.getElementById('shop-list');
    const filtered = currentShopTab === 'active' ? shoppingList.filter(i => !i.bought) : shoppingList.filter(i => i.bought);
    if(!filtered.length) { 
        list.innerHTML = `<p style="text-align:center;color:var(--text-muted);padding:40px 0;">${currentShopTab === 'active' ? 'Список покупок пуст' : 'Нет купленных товаров'}</p>`; 
        return; 
    }
    list.innerHTML = filtered.map((item, idx) => {
        const originalIdx = shoppingList.findIndex(s => s === item);
        return `<div class="shop-item ${item.bought ? 'shop-bought' : ''}">
            <div class="shop-check ${item.bought ? 'done' : ''}" onclick="toggleShopItem(${originalIdx})">${item.bought ? '✓' : ''}</div>
            <div class="shop-info"><div class="shop-name">${item.name}</div></div>
            ${item.bought ? `<button class="shop-back-btn" onclick="toggleShopItem(${originalIdx})">Вернуть</button>` : ''}
        </div>`;
    }).join('');
}

function toggleShopItem(idx) {
    if (shoppingList[idx]) {
        const wasBought = shoppingList[idx].bought;
        shoppingList[idx].bought = !shoppingList[idx].bought;
        shoppingList[idx].boughtAt = shoppingList[idx].bought ? Date.now() : null;
        
        const recordId = shoppingList[idx].recordId;
        saveData();
        updateShopTabs();
        renderShopping();
        
        if (!wasBought && shoppingList[idx].bought && recordId) {
            setTimeout(() => checkAndAutoComplete(recordId), 300);
        }
    }
}

function clearBought() {
    if(confirm('Удалить все купленные товары из истории?')) {
        shoppingList = shoppingList.filter(i => !i.bought);
        saveData();
        updateShopTabs();
        renderShopping();
    }
}

function deleteCurrentRecord() {
    if(confirm('Удалить запись?')) {
        records = records.filter(r => r.id !== currentRecordId);
        shoppingList = shoppingList.filter(s => s.recordId !== currentRecordId);
        saveData();
        router.go('main');
    }
}

// === ИНИЦИАЛИЗАЦИЯ ===
document.addEventListener('DOMContentLoaded', () => {
    // Voice Recognition
    const pttBtn = document.getElementById('ptt-btn');
    let recognition;
    if ('webkitSpeechRecognition' in window) {
        recognition = new webkitSpeechRecognition();
        recognition.lang = 'ru-RU';
        recognition.continuous = false;
        recognition.interimResults = false;
        recognition.onstart = () => pttBtn.classList.add('recording');
        recognition.onend = () => pttBtn.classList.remove('recording');
        recognition.onresult = (event) => {
            const text = event.results[0][0].transcript;
            document.getElementById('text-input').value = text;
            processThought(text);
        };
        pttBtn.onclick = () => recognition.start();
    } else {
        pttBtn.onclick = () => alert('Голосовой ввод не поддерживается. Используйте текст.');
    }

    // Первый рендер
    renderMain();
});