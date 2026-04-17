// Моковые данные (заменятся на запрос к API в следующих шагах)
let records = [
    { id: 1, title: "Купить продукты", type: "shopping", status: "active", date: "2026-04-16 10:30" },
    { id: 2, title: "Подготовить презентацию", type: "tasks", status: "active", date: "2026-04-16 09:15" },
    { id: 3, title: "Написать пост в блог", type: "posts", status: "completed", date: "2026-04-15 18:00" },
    { id: 4, title: "Созвон с командой", type: "projects", status: "active", date: "2026-04-15 14:20" },
    { id: 5, title: "Забронировать билеты", type: "other", status: "completed", date: "2026-04-14 11:00" }
];

const typeIcons = { tasks: "📝", posts: "📰", shopping: "🛒", projects: "📁", other: "📎" };
let currentTab = "all";
let touchStartX = 0;
let activeItem = null;

function init() {
    renderStats();
    renderRecords();
    setupTabs();
    setupSwipe();
}

function renderStats() {
    const now = new Date();
    const last24h = records.filter(r => new Date(r.date) >= new Date(now - 24*60*60*1000));
    const counts = {
        "total-24h": last24h.length,
        "tasks": records.filter(r => r.type === "tasks").length,
        "posts": records.filter(r => r.type === "posts").length,
        "shopping": records.filter(r => r.type === "shopping").length,
        "projects": records.filter(r => r.type === "projects").length,
        "other": records.filter(r => r.type === "other").length
    };
    document.querySelectorAll(".stat-card span").forEach(span => {
        span.textContent = counts[span.parentElement.dataset.type] ?? 0;
    });
}

function renderRecords() {
    const list = document.getElementById("records-list");
    list.innerHTML = "";
    const filtered = currentTab === "completed"
        ? records.filter(r => r.status === "completed")
        : records; // "Все" показывает всё, как в ТЗ

    filtered.slice(0, 5).forEach(rec => {
        const li = document.createElement("li");
        li.className = "record-item";
        li.dataset.id = rec.id;
        li.innerHTML = `
            <div class="record-actions-left">Удалить</div>
            <div class="record-actions-right">Выполнить</div>
            <div class="record-content">
                <div class="record-icon">${typeIcons[rec.type] || "📎"}</div>
                <div class="record-info">
                    <div class="record-title">${rec.title}</div>
                    <div class="record-meta">
                        <span>${new Date(rec.date).toLocaleString('ru-RU', {day:'numeric', month:'short', hour:'2-digit', minute:'2-digit'})}</span>
                        <span class="record-status ${rec.status}">${rec.status === "completed" ? "Выполнено" : "Активно"}</span>
                    </div>
                </div>
            </div>
        `;
        li.querySelector(".record-content").addEventListener("click", () => {
            if (!li.classList.contains("swiped-left") && !li.classList.contains("swiped-right")) {
                console.log(`Открытие детализации: ${rec.title}`);
                // TODO: Навигация на экран детализации
            }
        });
        list.appendChild(li);
    });
}

function setupTabs() {
    document.querySelectorAll(".tab").forEach(tab => {
        tab.addEventListener("click", () => {
            document.querySelectorAll(".tab").forEach(t => t.classList.remove("active"));
            tab.classList.add("active");
            currentTab = tab.dataset.tab;
            renderRecords();
        });
    });
}

function setupSwipe() {
    document.addEventListener("touchstart", e => {
        if (!e.target.closest(".record-item")) return;
        touchStartX = e.touches[0].clientX;
        activeItem = e.target.closest(".record-item");
        activeItem.style.transition = "none";
    }, { passive: true });

    document.addEventListener("touchmove", e => {
        if (!activeItem) return;
        const diff = e.touches[0].clientX - touchStartX;
        if (Math.abs(diff) > 15) {
            const content = activeItem.querySelector(".record-content");
            content.style.transform = `translateX(${diff * 0.5}px)`; // Плавное сопротивление
        }
    }, { passive: true });

    document.addEventListener("touchend", () => {
        if (!activeItem) return;
        const content = activeItem.querySelector(".record-content");
        const currentX = parseFloat(getComputedStyle(content).transform.split(",")[4]) || 0;

        if (currentX < -50) {
            activeItem.classList.add("swiped-left");
            setTimeout(() => {
                if (confirm("Удалить запись?")) deleteRecord(activeItem.dataset.id);
                else resetSwipe(activeItem);
            }, 150);
        } else if (currentX > 50) {
            activeItem.classList.add("swiped-right");
            completeRecord(activeItem.dataset.id);
            setTimeout(() => resetSwipe(activeItem), 400);
        } else {
            resetSwipe(activeItem);
        }
        activeItem.style.transition = "";
        activeItem = null;
    });
}

function resetSwipe(item) {
    item.classList.remove("swiped-left", "swiped-right");
    const content = item.querySelector(".record-content");
    content.style.transform = "translateX(0)";
}

function deleteRecord(id) {
    records = records.filter(r => r.id != id);
    renderStats(); renderRecords();
}

function completeRecord(id) {
    const rec = records.find(r => r.id == id);
    if (rec) rec.status = "completed";
    renderStats(); renderRecords();
}

window.addEventListener("DOMContentLoaded", init);