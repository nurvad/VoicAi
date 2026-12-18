# run/review.md — вердикты ревьюера

## Проход #1 (2026-12-10) — verification-baseline, фаза 1

**Вердикт: BLOCK.** Прототип нарушает §3 (сторонняя модель распознавания подписана как рабочая), §5.2 п.5/6 (подтверждение не проверяет открытые пункты списка, у пунктов нет источника), сценарий дня закрыт не полностью.

### Блокеры
1. `voiceplan-prototype.html:~1067` — в оверлее распознавания подпись `GigaAM · 14 с → текст` без пометки «макет». По PROJECT §3 сторонний движок заблокирован. **Зависит от Q1** — без решения человека не правим. Вариант фикса: «Локальное распознавание (макет)» / «Текстовый захват».
2. `voiceplan-prototype.html:~1223` — `confirmText` проверяет только открытые Proposal, но не открытые ListItem. §5.2 п.5 требует «нет открытых Proposal **и** ListItem». Список можно подтвердить, хотя его пункты не приняты.
3. `voiceplan-prototype.html:~1001` — у пунктов списка источник подменяется на «текст» даже для живой неподтверждённой записи. Нарушает §5/§5.2 п.6 и правило «нет источника — нет пункта».
4. `voiceplan-prototype.html:~1467` — свайп-удаление записи не проверяет наличие аудио; удаляет неподтверждённую запись. Нарушает §2 «не терять» и §10.2.

### Дефекты (не блокеры, выборка)
- `~664` метрики недели и счётчик «висит» в инбоксе считаются по-разному (несогласованное состояние).
- `~1013` полоса «Подтверждено» не ограничена 100 %; «0» рисуется как 6 %.
- `~1015` неделя подписана «24–30 ноября», не связана с текущей датой.
- `~1091` `hasTime` срабатывает на «вчера в 10» (ложный срочный маркер); время будильника берётся от текущего, а не из текста.
- `~1144` `acceptProposal` создаёт ListItem без ссылки на фрагмент записи.
- `~1355` нет свайпа смены метки типа («метка одного свайпа» не реализована).
- `~1059` обещание «говорите, пока не нажмёте ещё раз» не реализовано (нет обработчика повторного нажатия).

### Что в порядке
Захват с «пишу на диск», инбокс с 4 метками и уверенностью, срочный будильник-макет, батч-разбор, экран подтверждения с замком, списки покупок/дел, недельный экран, переключатель онлайн/офлайн, отсутствие CDN и внешних импортов.

### Вопрос супервизору
Нейтрализовать подпись «GigaAM» до ответа на Q1 нельзя без вашего решения — сам Q1 не решается агентом.

---

## Проход #2 (15.12.2026) — задача #3, первое ревью

**Вердикт: BLOCK.** Блокеры #2 и #3 закрыты, блокер #4 — нет.

### Блокеры
1. `voiceplan-prototype.html:~1156` — `deleteRec` проверяет только `openLinks`, но не `!r.confirmed`/`r.audio`: свайп удаляет неподтверждённую запись с аудио (r5) и подтверждённый текст без ссылок. §2 «не терять», §10.2: удаление Recording — только через §5.2.
2. `~1505` — анимация «улетающей» карточки запускается до гварда; нужна проверка до анимации.

### Дефекты (не блокеры)
- `openRecItems` считает ручные пункты (`manual:true`) открытыми ссылками на запись — семантика неточна.
- `acceptProposal` создаёт ListItem без собственной ссылки на фрагмент (источник берётся из списка) — долг прототипа.
- В `compact`-режиме деталей записи подпись источника не показана (только во вкладке «Списки»).

### В порядке
Гвард подтверждения (Proposal + ListItem), честный источник пункта («запись <short>» → «текст», ручной без подписи), отсутствие регрессий, кодировка/синтаксис, §3 не нарушен.
---

## Проход #3 (15.12.2026) — задача #3, повторное ревью

**Вердикт: OK.** Оба блокера прохода #2 устранены по факту файла, регрессий нет. deleteBlockReason() срабатывает до анимации и удаления в deleteRec и endSwipe; запись остаётся, показывается тост. Гвард подтверждения (Proposal + открытый ListItem) и честный источник пункта на месте; подпись «GigaAM» не тронута (Q1 открыт).

### Дефекты (не блокеры)
- ~1157 deleteBlockReason(null) возвращает null (fail-open) — при устаревшем data-id возможно «улетание» карточки.
- ~1162 падеж «для 1 ссылка».
- ~1160 формулировка для confirmed && audio вводит в заблуждение.
- ~1177 подтверждённую запись без списков (r4) можно удалить свайпом — вопрос супервизору (вне #3).
- ~674/680 счётчики waiting/hanging расходятся.
- ~1026 compact-режим не показывает подпись источника пункта.
- ~1041/1043 полоса >100 %, дата «24–30 ноября».
- ~1136/1195/1091 время будильника не из текста; пункты без привязки к фрагменту; «нажмите ещё раз» не реализовано; свайпа смены метки нет.

---

## Проход #5 (15.12.2026) — задача #4, ревью

**Вердикт: OK.** Все 7 дефектов фактически закрыты, регрессий нет, §3/§5.2 и «GigaAM» не тронуты.

### Дефекты (не блокеры)
- `~1149` `reminderFromText`: время «в HH:MM» без дня всегда даёт «сегодня» — если время уже прошло, будильник ставится в прошлое (вне 7 пунктов).
- `~1205` `deleteRec` при неизвестном id выходит молча, без тоста (fail-closed соблюдён).
- `~1026` параметр `compact` в `itemHtml` стал мёртвым.
- `~1196` ветка `confirmed && audio` в демо недостижима (`confirmText` сбрасывает audio) — проверено чтением.
- `~1191` r4 по-прежнему удаляется свайпом — вне задачи #4 (решение: оставить).

### Вопрос супервизору
нет

---

## Проходы #7–#9 (15.12.2026) — задача #5 (5 дефектов прототипа)

- Проход #7: **CHANGES** (блокеров нет). 5 пунктов реализованы, но найдены дефекты захвата: отмена на фазе asr создаёт призрачную запись; «сегодня в HH:MM» в прошлом ставит будильник; «нажмите ещё раз» недостижимо при pointerup; pointerup любого указателя останавливает запись.
- Проход #8: **CHANGES** (блокеров нет). Первые 4 исправления внесены, но отмена из фазы text оставляет активную запись; capture-text не гасит запись; «ввести текстом» недостижима одним пальцем; граница «сейчас» спорная.
- Проход #9: **OK**. Все 5 правок прохода #8 внесены, регрессий нет, гварды §5.2 и «GigaAM» не тронуты. Остались мелкие дефекты: несогласованная граница `<=`/`<` в reminderFromText; `recTimer` не обнуляется после clearInterval; `pointermove` свайпа карточки не проверяет pointerId; нет :focus-visible у кнопки захвата.

**Открыто по Q1:** подпись `GigaAM · 14 с → текст` (`voiceplan-prototype.html:1110`) остаётся — по указанию не трогать до решения человека.

---

## Проходы #10–#11 (15.12.2026) — задача #6 (text-first v1 по Q1)

- Проход #10: **CHANGES** (блокеров нет). Концепт и plan.md переведены на text-first корректно (В-30…В-32, запись в Приложении Б), но прототип в основном сценарии объявлял аудио: `addRec` ставил `audio:true`, показывался плеер, тексты «Аудио будет удалено», удаление блокировалось по `audio`.
- Проход #11: **OK**. Блокер закрыт: `addRec` и демо-записи `audio:false`, плеер не рендерится, тексты подтверждения/удаления про запись/оригинал, гвард `!r.confirmed` сохранён. «Ввести текстом» — основная кнопка, голос — вторичная макетная ссылка. Метрика «захвачено», `PROJECT.md §3`, пометки «снято В-30/В-31», заголовок Приложения В, Приложение Г, plan.md — в порядке. GigaAM/sherpa/Vosk в обоих файлах только как снято/будущий трек/история.
- Остались мелкие дефекты (не блокеры): мёртвый CSS плеера и обработчик `play`; всегда-истинная ветка тернарника в подписи подтверждённой записи; клик по макетной ссылке «Голос» всё ещё добавляет запись из pool (лучше показать поясняющий лист); в Приложении Б/В без пометки «снято» исторические пункты про GigaAM.

---

## Проход #13 (15.12.2026) — задача #7 (скелет Android + CI), ревью

**Вердикт: OK.** Каркас и CI в объёме задачи #7, ограничения PROJECT.md §3 не нарушены.
- Все файлы на месте: settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml, wrapper properties, app/build.gradle.kts, proguard, AndroidManifest.xml, strings.xml (русские строки), MainActivity.kt (Compose: «VoicePlan», «Офлайн-ядро. Захват текстом.»), .github/workflows/android.yml, .gitignore.
- Версии согласованы: AGP 8.7.3 ↔ Gradle 8.9 ↔ JDK 17 ↔ compileSdk/targetSdk 35; Kotlin 2.0.21 ↔ Compose plugin 2.0.21 ↔ KSP 2.0.21-1.0.28; Compose BOM 2024.12.01, Hilt 2.52, Room 2.6.1, minSdk 26.
- AndroidManifest: нет ни одного `<uses-permission>` (в т.ч. INTERNET), только MainActivity launcher; сторонних ASR/облачных SDK нет.
- Workflow: push main + workflow_dispatch, checkout@v4, setup-java temurin 17, setup-gradle 8.9, assembleDebug, upload-artifact app-debug.apk; секретов нет.
- Токена в репозитории нет; существующие PROJECT.md, концепт, прототип, run/* на месте; scope creep нет.

### Дефекты (не блокеры)
- wrapper только properties без gradlew/gradle-wrapper.jar (CI ставит Gradle 8.9 через setup-gradle); allowBackup=true по умолчанию; тема `@android:style` вместо своей; proguard пуст; в .gitignore android-папки записи про токен избыточны; в run/log.md артефакт назван app-debug.apk вместо app-debug-apk.

---

## Проход #14 (15.12.2026) — задача #8 (доменная модель + правила меток + тесты), ревью

**Вердикт: OK.** ThoughtType/ThoughtState/LabelSource/LabelProposal соответствуют §5; `classify()` воспроизводит прототип (trim+lowercase, префикс `^(идея|мысль)` → IDEA, вхождение `молоко|хлеб|продукт|список` → LIST, иначе TASK, confidence = 76 + (len*7)%17, пустая строка → TASK/76, FACT правилами не ставится). 9 юнит-тестов покрывают IDEA/LIST/TASK, точные confidence, пустую/пробельную строку, диапазон 0..100. JUnit только `testImplementation`; workflow: Run unit tests + upload-artifact test-results + permissions/timeout; манифест без сетевых разрешений; scope creep нет.

### Дефекты (не блокеры)
- `LabelingRules.kt:15` пустая строка возвращает TASK/76 (в прототипе пустая запись не сохраняется) — осознанное отклонение по ТЗ.
- `LabelProposal.kt:5` `confidence` не валидируется в data class (сейчас безопасно, правила дают 76..92).

---

## Проход #15 (15.12.2026) — задача #9 (текстовый захват → инбокс), ревью

**Вердикт: OK.** Recording без аудио-полей; InboxRepository/InMemory (новые сверху); InboxViewModel — чистая JVM (trim, пустой/пробельный ввод не сохраняется, classify → метка/уверенность, source=RULES); InboxScreen — поле ввода, «Сохранить локально», карточки с русской меткой, NN%, «сохранено локально», пустое состояние; MainActivity использует InboxScreen; все строки в strings.xml; 8 тестов InboxViewModelTest (пустой/пробельный, LIST/85, TASK/81, IDEA/89 — значения пересчитаны и верны, RULES, свежие сверху, рост количества); манифест без разрешений; новых зависимостей нет; scope creep нет.

### Дефекты (не блокеры)
- `InboxScreen.kt:53` `LazyColumn` без `Modifier.weight(1f)` — длинный список может обрезаться.
- `MainActivity.kt:15` in-memory ViewModel теряет список при пересоздании Activity — закрыть задачей персистентности (Room) до DoD «не терять».
- `strings.xml:4-5` main_title/main_subtitle стали неиспользуемыми.
- Hilt/Room/ksp подключены в сборке, но не используются (наследие скелета #7).

---

## Проход #16 (15.12.2026) — задача #10 (Room-персистентность инбокса), ревью

**Вердикт: OK.** Retention {UNTIL_CONFIRMED, RETAINED} и значение по умолчанию UNTIL_CONFIRMED; RecordingEntity (7 колонок, id PK), InboxDao (insert + getAll ORDER BY createdAt DESC), AppDatabase v1 exportSchema=false, чистые маппинги; RoomInboxRepository на Dispatchers.IO без allowMainThreadQueries; InMemoryInboxRepository сохранён; VoicePlanApp с синглтоном AppDatabase + android:name; MainActivity берёт репозиторий из Application; InboxViewModel с инжектируемым скоупом и асинхронной загрузкой; LazyColumn weight(1f); тесты: 23 (LabelingRulesTest 9 + InboxViewModelTest 10 + RecordingMapperTest 4); манифест без разрешений; новой зависимости только kotlinx-coroutines-test (test scope); scope creep нет.

### Дефекты (не блокеры)
- `InboxViewModel.kt:46` поле ввода очищается до фактической записи в репозиторий — при сбое БД текст теряется (нужно чистить после успешного add / обрабатывать ошибку).
- `InboxDao.kt:13` ORDER BY createdAt DESC без вторичного ключа (id DESC) — недетерминизм при совпадении миллисекунд.
- `MainActivity.kt:15-17` ViewModel вручную и не переживает поворот (черновик ввода теряется; записи из Room восстанавливаются).
- `InboxViewModel.kt:28` загрузка repository.all() без обработки ошибки; `RecordingMapper.kt:23-28` valueOf без защитного разбора.
- В Recording пока нет часового пояса и флага «отправлялось в облако» — при расширении модели понадобится миграция БД.

---

## Проходы #17–#19 (15.12.2026) — задача #11 (жизненный цикл §5.2), ревью

- **#17: CHANGES** (блокеров нет). Жизненный цикл в UI не доведён: удалить подтверждённую запись через интерфейс невозможно (кнопка «Удалить» была только в диалоге неподтверждённой); русские строки и «§5.2» зашиты в домен; «1 предложение ссылаются»; диалог обещает удаление, а confirm только ставит флаг; openLinks вне try/catch; CancellationException перехватывается; reload после add помечается SAVE_FAILED; гвард по кэшу вместо getById; onInputChange сбрасывает LOAD_FAILED; дефолтный CoroutineScope.
- **#18: CHANGES**. Правки #17 внесены, но обнаружено: диалог удаления переиспользовал confirm-текст; confirm не менял retention на RETAINED; после мутации при сбое reload список устаревал; отрицательный openLinks в confirmBlockReason давал fail-open; нет тестов на идемпотентный confirm и retention.
  Дополнительно тест выявил ошибку пуша: правки #18 были залиты в ошибочный путь `android/app/...` (мёртвая папка, не модуль Gradle) — исправлено коммитом 330a786 (перенос в корень `app/...`, удаление дублей android/), CI run 49574267510 success.
- **#19: OK** (проход #18). Диалоги разделены («Подтвердить текст?» / «Удалить запись?» + «Запись будет удалена, текст останется первичным источником.»), все строки в strings.xml; confirm переводит retention в RETAINED (DAO SQL, InMemory/Room/VM/маппер согласованы); локальное обновление records до reload, ошибка reload — LOAD_FAILED; openLinks > 0 унифицировано; 55 тестов (28 ViewModel + 11 Lifecycle + 7 Mapper + 9 LabelingRules).

### Дефекты (не блокеры)
- Текст диалога подтверждения «Запись не удаляется» формально расходится с концептом §5.2/§10/DoD («запись будет удалена» на экране подтверждения); в text-first v1 подтверждение закрепляет текст (RETAINED), удаление — отдельным действием. Завести задачу на согласование концепта.
- `InboxScreen.kt:172` fontSize 32.sp захардкожен, эмодзи замка без семантической подписи; ветка NotConfirmed в deleteBlockText недостижима (мёртвая строка); миграция v1→v2 не выставляет confirmed=1 для RETAINED-строк (в v1 их быть не могло); requestConfirm сбрасывает LOAD_FAILED; тест идемпотентности не проверяет state.records.

---

## Проходы #20–#22 (16.12.2026) — задача #12 (согласование концепта с text-first v1), ревью

- **#20: CHANGES** (блокеров нет). §5.2/§10 переписаны под семантику #11 (подтверждение → retained, запись не удаляется; удаление — отдельным действием с гвардом), В-33 добавлена; но остались остаточные формулировки: §3 «запись живёт до подтверждения», §16/Прил. Б, §10.1 «отдельный экран» вместо диалога, §9, §10; исторические пункты GigaAM в Прил. Б без пометки «снято В-30».
- **#21: CHANGES**. Правки внесены; остались §9 и DoD «аудио — только для неподтверждённых записей» и числовая нелогичность §16 (0,7 ГБ текста vs 0,7 ГБ аудио).
- **#22: OK.** §9/DoD/§16 исправлены, В-33 дополнена; утверждений «подтверждение удаляет запись» в живых разделах нет (только исторические В-17/В-18 с пометкой «изменено В-33»); структура/нумерация целы; изменён только концепт.
- Остались косметические замечания (не блокеры): заголовок исторической ревизии v2.1→v2.2 без пометки «изменено В-33»; формулировка §0 строка 21; синтаксис §9 строка 189.

---

## Проход #23 (16.12.2026) — задача #13 (списки и задачи), ревью

**Вердикт: BLOCK.** Ручное создание List (кнопка «Новый список», `addList` с `source=MANUAL`) прямо нарушает концепт §5 (стр. 115): «Мысль типа „список“ — единственный способ породить List; List не создаётся вручную вне мысли». §10 разрешает ручное добавление **пункта** в существующий список, но не создание контейнера. Нужно решение человека (Q3 в run/strategy.md): A — разрешить ручное создание и поправить §5 через Приложение Б/В (рекомендуется); B — убрать «Новый список» и создавать список из записи инбокса.

### Дефекты (не блокеры)
- `ListViewModel.kt:82-85` пустое состояние «Покупок» считается по пустым группам, а не по отсутствию списков: список без пунктов показывает «Пока нет списков».
- `ListViewModel.kt:52-80` все MANUAL-списки схлопываются в одну группу «Добавлено вручную» без имени списка.
- `ListViewModel.kt:133-145` `ACTION_FAILED` сбрасывается только при следующем успешном reload; при сбое itemsOf часть данных есть, но LOAD_FAILED.
- `ListMapper.kt:20-44` неизвестные enum молча фолбэчатся в TASKS/MANUAL/OPEN.

### Что проверено и в порядке
Домен (ListKind/ListItemState/ListSource, VoicePlanList/ListItem, лимит 2 уровней через addSubItem), Room v3 + MIGRATION_2_3 без destructive fallback, FK CASCADE, DAO с ORDER BY position ASC, id ASC, ListRepository (InMemory + Room на Dispatchers.IO), UI с вкладками «Покупки»/«Дела» и русскими строками, нижняя панель Инбокс/Списки, тесты 23 новых (ListRepositoryTest 11, ListViewModelTest 12), старые 55 не сломаны, манифест без разрешений, без ASR/сети/новых зависимостей.

---

## Проходы #24–#25 (17.12.2026) — задача #14 (концепт под Q3 = A) + повторное ревью #13

- **#24: #14 CHANGES, #13 OK.** §5/§10/§13/Приложения Б/В и В-34 сделаны верно, остаточных «List не создаётся вручную» нет; но §2 «Не выдумывать» всё ещё требовал ссылку на запись для «каждого списка» (исключение — только ручные пункты), в шапке не было В-34, §5.2 п.3 читался только про батч. Блокер #13 снят (Q3=A закреплён в §5/§10, код соответствует) → **#13 OK**; не-блокеры #23 остаются в бэклоге.
- **#25: #14 OK.** §2 (исключение для ручных списков и пунктов MANUAL), шапка (В-34), §5.2 п.3 («порождённые разбором»), В-34 дополнена. Остались косметические неточности: §2 «не ссылаются на запись» (точнее «ни на запись, ни на подтверждённый текст»), §15 «всегда достижимы» без оговорки «порождённые разбором», §3 про пункты батча.
- Коммиты: 63ae02b, 213f1a8e; CI run 49994225635 success (изменён только VoicePlan-concept-v3.0.md).

---

## Проход #26 (17.12.2026) — задача #15 (бэклог #13: дефекты списков + Room-тест миграции), ревью

**Вердикт: OK.** «Покупки» группируются по списку (key=list:<id>, title=list.name, источник/прогресс по списку, 0/0 для пустого), MANUAL_GROUP_KEY и lists_group_manual удалены; пустое состояние по groceryLists/taskLists; ACTION_FAILED сбрасывается при действии и успешном reload, при сбое reload приоритет LOAD_FAILED; ListMapper — документированные parseListKind/parseListSource/parseListItemState с fallback TASKS/MANUAL/OPEN без исключений; AppDatabaseMigrationTest на Robolectric 4.14.1 (@Config sdk=34) с реальным Room.databaseBuilder и MIGRATION_1_2+MIGRATION_2_3: чтение v2-записи, таблицы, индексы, FK CASCADE, порядок position/id; ListMapperTest 5, ListViewModelTest 16, всего 89 тестов; только testImplementation robolectric; манифест без разрешений; scope creep нет.

### Дефекты (не блокеры)
- `ListViewModel.kt:121-134` при уже установленном LOAD_FAILED неудачное действие перезаписывает ошибку на ACTION_FAILED (теряется признак сбоя загрузки).
- `ListsScreen.kt:147-188` источник списка (MANUAL/RECORDING) не отображается в карточке покупок; подпункты в «Покупках» показаны плоско.
- `ListsScreen.kt:82-104` при LOAD_FAILED и пустых списках одновременно видны ошибка и пустое состояние.
- `ListMapperTest.kt:72-82` round-trip не проверяет строковые значения enum в toEntity().
- `AppDatabaseMigrationTest.kt:110-133` v2-схема воспроизводится вручную (exportSchema=false), при будущих миграциях тест может разойтись.
- `ListViewModel.kt:59-67` нет fallback-заголовка для списка без имени.

---

## Проходы #27–#28 (17.12.2026) — задача #16 (напоминания без AlarmManager), ревью

- **#27: CHANGES.** Блокер: `ReminderScreen` очищал поле ввода безусловно после «Добавить» — при PAST_DUE/SAVE_FAILED текст пользователя терялся (нарушение «не терять»). Не-блокеры: default time 23:xx → сегодня 00:xx (прошлое); validationError/error не сбрасывались в начале операций; часы не инжектируются; runAction молчал при null/недопустимом переходе; scheduler вне try/catch; InMemoryReminderRepository не потокобезопасен и add не заменял по id; имя миграционного теста; не хватало тестов.
- **#28: OK.** Поле ввода очищается только после успешного создания (`createdCount` + LaunchedEffect + rememberSaveable), при ошибках сохраняется; defaultDue = LocalDateTime.now().plusHours(1) целиком; ошибки сбрасываются в начале create/complete/cancel (clearErrors до проверки прошлого); инжектируемые часы `now`; runAction → ACTION_FAILED при null/недопустимом переходе; scheduler.schedule/cancel в try/catch с rollback; InMemoryReminderRepository на Mutex + REPLACE-семантика; тест «миграция v2 в v4»; 7 новых тестов (итого 115). Манифест без разрешений; AlarmManager/PendingIntent/BroadcastReceiver/NotificationManager в коде нет (только комментарии про будущий шов).

### Дефекты (не блокеры)
- NoopAlarmScheduler в графе приложения: напоминания реально не срабатывают по таймеру — осознанный шов под будущий AlarmManager; **отдельная задача #17 + Q4 (разрешения)**.
- `ReminderViewModel.kt:138-172` rollback при сбое scheduler.cancel — best-effort (при повторной ошибке возможное рассогласование БД/state).
- `ReminderScreen.kt:57-59` defaultDue через ZoneOffset.UTC, а dueAtMillisZoned через системную зону (практически корректно, но разнобой).
- Журнал «поставлен/сработал/расхождение» хранится только через state+updatedAt (долг к AlarmManager).

---

## Проход #29 (17.12.2026) — задача #17 (локальный разбор записи в Proposal), ревью

**Вердикт: OK.** Домен Proposal/ProposalType/ProposalStatus без русских строк, поля acceptedListId/acceptedItemIds для revert; RuleProposalGenerator — офлайн, детерминированный (LIST при classify==LIST и ≥2 непустых частях по `,` `;` `\n` и «и», пустые отброшены, name из шапки до «:» или дефолт, kind GROCERIES/TASKS; иначе TASK; пустая запись → []); ProposalRepository (InMemory на Mutex + Room на Dispatchers.IO), Room v5 + MIGRATION_4_5 (proposals + index recordingId), миграция зарегистрирована; ProposalViewModel — suggest идемпотентен, accept LIST/TASK создают List/ListItem с source=RECORDING и recordingId, reject, revert только при recording.confirmed==false с удалением созданных пунктов/списка, rollback при сбое accept, ошибки SAVE/LOAD/ACTION_FAILED; RecordingLinkCounterImpl (открытые ListItem с recordingId + PENDING Proposal) подключён в VoicePlanApp вместо NoOpenLinksCounter и передан в InboxViewModel — гварды §5.2 работают; UI: кнопка «Предложить разбор», панель «предложение · правила v1», «Принять»/«Отклонить»/«Откатить», русские строки в strings.xml; тесты: RuleProposalGeneratorTest 9, ProposalViewModelTest 12, ProposalMapperTest 3, AppDatabaseMigrationTest 4, всего 140; манифест без разрешений; без ASR/сети/новых зависимостей; концепт не правился.

### Дефекты (не блокеры)
- `RecordingLinkCounterImpl.kt:11-13` считает и DONE-пункты (консервативно), N+1 запросов; **нет юнит-теста на сам счётчик**.
- `ProposalViewModel.kt:56-60` `suggest` не защищён от гонки при двойном тапе (два launch могут создать дубли).
- `ProposalViewModel.kt:168-186` `revert` неатомарен: при сбое посреди цикла часть пунктов/список удалены, Proposal остаётся ACCEPTED.
- `TASK_LIST_NAME = "Дела"` дублирует `defaultListName()` в генераторе.
- `ProposalGenerator.kt:14` разделитель `\s+и\s+` регистрозависим («И» не разделит).
- `ProposalViewModel.kt:77-94` accept не проверяет явно recording.confirmed == false (прикрыто гвардом).
- Вопрос супервизору: считать ли DONE-пункты открытой ссылкой — оставлено консервативное поведение (блокирует), §5.2 не нарушен.

---

## Проходы #30–#31 (17.12.2026) — задача #18 (бэклог #17), ревью

- **#30: CHANGES.** Почти весь бэклог закрыт (KDoc+тест RecordingLinkCounterImpl 6 кейсов, Mutex в suggest, компенсация revert, ProposalDefaults, проверка confirmed в accept, «и»), но блокер: `RegexOption.IGNORE_CASE` не делает кириллицу регистронезависимой на JVM/Android (нужен UNICODE_CASE) — «Купить хлеб И молоко» не делилось. Не-блокеры: revert/accept при отмене корутины (компенсация не в NonCancellable), компенсация не атомарна, TASK-имя константой, частичный сбой suggest не откатывался, нет KDoc об ограничении compensate (новые id, OPEN).
- **#31: OK.** Блокер закрыт: разделитель `\s+[иИ]\s+` (явно оба регистра, без IGNORE_CASE); тесты «Купить хлеб И молоко» → LIST из 2 пунктов и «Индия» не делится — passed в CI (RuleProposalGeneratorTest 11/11). revert/accept: компенсация и rollback в `withContext(NonCancellable)`, CancellationException пробрасывается после компенсации; accept берёт имя через `ProposalDefaults.defaultListName(ListKind.TASKS)`; suggest откатывает добавленные в этом вызове предложения через `delete` (ProposalRepository/DAO/Room/InMemory) и повторный suggest дополняет; KDoc на compensate. Тесты 157/157. Схема Room v5 без изменений (только DELETE-запрос), манифест без разрешений, UI/strings.xml/концепт не тронуты.

### Дефекты (не блокеры)
- `ProposalViewModel.kt:240-259` compensate удаляет список без проверки чужих пунктов (если в список добавили ручной пункт — он потеряется при сбойном revert); KDoc упоминает только потерю DONE-отметок.
- no-op дефолты `delete(id)`/`deleteItem`/`deleteList` в интерфейсах — забытая реализация молча не выполнит откат (обе реализации переопределяют).
- Повторный suggest при непустом частичном наборе не делает top-up (строгая идемпотентность; откат при сбое теперь атомарен).
- `ProposalGenerator.kt:14` явный перечень `[иИ]` — комментарий о выборе формы не добавлен.

---

## Проход #32 (17.12.2026) — задача #19 (бэклог #18: откат предложений), ревью

**Вердикт: OK.** (а) `compensate` удаляет только `acceptedItemIds`; если в списке остались чужие (MANUAL) пункты — список не удаляется и не пересоздаётся, переиспользуется (свои пункты возвращаются в него же, `acceptedListId` = id существующего), удаление+пересоздание только для пустого/отсутствующего; Proposal → ACCEPTED с актуальными `acceptedListId`/`acceptedItemIds`; KDoc дополнен. (б) дефолты `ListRepository.deleteList/deleteItem` и `ProposalRepository.delete` → `: Unit = throw UnsupportedOperationException()`; реальные реализации и все тестовые фейки переопределяют; rollback/compensate не сломаны. (в) `suggest` — контентный top-up по `(type, name, items)`: полный набор без изменений, частичный/несовпадающий добавляет только недостающее без дублей; откат при сбое `add` — только добавленные в этом вызове, в `NonCancellable`. Комментарий про `[иИ]` вместо `IGNORE_CASE` добавлен. Тесты 160 (157 + 3: revert с чужим ручным пунктом, top-up частичного и несовпадающего набора). Схема Room v5 без изменений, манифест без разрешений, UI/strings.xml/концепт не тронуты, AlarmManager/облака нет.

### Дефекты (не блокеры)
- `ProposalViewModel.kt:289-297` при переиспользовании списка свои пункты получают position с 0 — возможна коллизия позиций с чужими (порядок решит id); лучше `max(position)+1`.
- `ProposalViewModel.kt:251-258` если `deleteItem` своего пункта в compensate снова падает, компенсация всё равно добавляет копию — дубль-сирота.
- `ProposalViewModel.kt:264-273` при сбое `itemsOf`/`deleteList` создаётся новый список — старый может остаться (дубль списка).
- `ProposalViewModel.kt:67-69` top-up учитывает предложения любых статусов (REJECTED не вернётся повторным suggest) — осознанно.
- `ListRepository.kt:28` `getList` остался no-op дефолтом `= null`.
- `ProposalViewModel.kt:74-86` ошибки `delete` в откате suggest глушатся (best-effort, KDoc не упоминает).

---

## Проход #33 (17.12.2026) — задача #20 (бэклог #19), ревью

**Вердикт: OK.** compensate при переиспользовании списка даёт восстановленным пунктам позиции `max(position)+1, +2, …` по порядку `proposal.items`; при пересоздании — с 0; выбор ветки не изменён. Повторный сбой `deleteItem`: уцелевший свой пункт определяется по `recordingId` + тексту, копия не добавляется (дубля-сироты нет). Сбой `getList`/`itemsOf`/`deleteList`: новый список не создаётся, ошибка → SAVE_FAILED, Proposal остаётся ACCEPTED. `ListRepository.getList` дефолт → `: VoicePlanList? = throw UnsupportedOperationException()`; переопределён в InMemory/Room и всех тестовых фейках. KDoc `suggest`: best-effort откат (ошибки delete глушатся) и осознанный учёт REJECTED в top-up; KDoc compensate обновлён. Тесты 164 (160 + 4: позиции max+1.., позиции с 0, нет дубля при повторном сбое deleteItem, нет нового списка при сбое itemsOf/deleteList). Схема Room v5, манифест, UI/strings.xml, концепт не тронуты.

### Дефекты (не блокеры)
- `ProposalViewModel.kt:305-314` уцелевший свой пункт сохраняет старую позицию, восстановленный получает max+1 — если уцелел не первый пункт, порядок своих пунктов может развернуться (тест переживает первый пункт).
- `ProposalViewModel.kt:295` при несовпадении recordingId у существующего acceptedListId создаётся новый список, старый остаётся (крайний случай).
- `ProposalViewModelTest.kt:736` два сценария (itemsOf и deleteList) в одном @Test.
- При сбое itemsOf/deleteList откат не доводится до конца: Proposal ACCEPTED, acceptedItemIds могут ссылаться на удалённые пункты (задокументировано в KDoc до транзакционного API).

---

## Проход #34 (17.12.2026) — задача #21 (бэклог #20), ревью

**Вердикт: OK.** compensate переставляет/расставляет свои пункты строго в порядке `proposal.items` (TASK — `listOf(name)`): позиция `basePosition + index`, где `basePosition = max(позиций чужих)+1` при переиспользовании (0, если чужих нет) и 0 при пересоздании; уцелевшие переставляются через новый `ListRepository.updateItemPosition` (дефолт `: Unit = throw UnsupportedOperationException()`, реализован в InMemory и Room через `ListDao @Query("UPDATE list_items SET position = :position WHERE id = :id")` — схема Room v5 не менялась), переопределён во всех фейках; `acceptedItemIds` в порядке `proposal.items`; коллизий с чужими нет. Несовпадение `recordingId` у `acceptedListId`: новый список не создаётся, чужой не трогается, исключение → revert SAVE_FAILED, Proposal ACCEPTED; в KDoc. `@Test` itemsOf/deleteList разнесены. Сбой deleteList: существующий список переиспользуется, свои пункты восстановлены с 0.., Proposal обновлён; при сбое восстановления — SAVE_FAILED/ACCEPTED. Для сбоя getList/itemsOf — прежнее поведение, явно в KDoc. Тесты 169 (164 + 5: порядок при уцелевшем «хлебе», несовпадение recordingId, сбой deleteList, updateItemPosition InMemory + дефолт-исключение). Room v5, манифест, UI/strings.xml/концепт не тронуты.

### Дефекты (не блокеры)
- `ProposalViewModel.kt:278-299` удаление acceptedItemIds идёт ДО проверки несовпадения recordingId у acceptedListId (и в revert `:212-218` удаление до проверки recordingId) — формально при несовпадении id могли бы указать на пункты чужого списка; на практике id-UUID не пересекаются.
- `ProposalViewModelTest.kt:774-801` тест несовпадения recordingId использует acceptedItemIds=emptyList() — не покрыт случай непустых.
- `ProposalViewModel.kt:301-330` свой уцелевший пункт, не сматченный ни с одним элементом proposal.items, сохраняет старую позицию (недостижимо в нормальном потоке).

---

## Проход #35 (17.12.2026) — задача #22 (бэклог #21), ревью

**Вердикт: OK.** В revert и compensate проверка `recordingId` у `acceptedListId` теперь выполняется ДО удаления `acceptedItemIds`: при несовпадении ни один пункт не удаляется, чужой список не трогается, новый не создаётся; revert → SAVE_FAILED, Proposal остаётся ACCEPTED (в compensate — IllegalStateException до delete-цикла). Логика surviving/foreign через `itemsOf`, `basePosition`/`updateItemPosition` не изменена. Добавлены 2 теста: несовпадение recordingId с НЕПУСТЫМИ acceptedItemIds (чужой пункт цел, список 1 шт., ссылки не сброшены) и уцелевший свой пункт без текста в proposal.items (позиция 5 сохранена, без дубля, не в acceptedItemIds, список тот же). KDoc дополнен. Всего 171 тест (169 + 2), ProposalViewModelTest 33. Схема Room v5, манифест, UI/strings.xml/концепт не тронуты.

### Дефекты (не блокеры)
- `ProposalViewModel.kt:213-216, 284-288` проверка несовпадения recordingId дублируется: revert бросает исключение → catch → compensate → снова бросок → внешний catch; поведение верное, лишний бросок/перехват.
- `ProposalViewModelTest.kt:787` в старом тесте несовпадения (emptyList) остался неиспользуемый `proposals.failUpdate = true`.
- `ProposalViewModel.kt:202-210` проверка confirmed/ACCEPTED идёт раньше проверки acceptedListId (правильно, но в KDoc не отражено).

---

## Проход #36 (17.12.2026) — задача #23 (бэклог #26, «Списки»), ревью

**Вердикт: OK.** `ListViewModel.runAction`: в начале действия снимается только ACTION_FAILED; в catch ACTION_FAILED ставится только если ошибка не LOAD_FAILED — уже установленный LOAD_FAILED не затирается; сброс LOAD_FAILED — только в loadData() (load/retry/reload). `ListsScreen`: блок ошибки + «Повторить» показывается всегда; пустое состояние и «Новый список» — только при isEmpty && error != LOAD_FAILED; при непустых списках — обычная ветка. Карточка «Покупок» показывает источник по `group.source`: MANUAL → lists_source_manual «Добавлено вручную», RECORDING → lists_source_recording «Из записи» (обе строки в strings.xml); «Дела» и подпункты не тронуты. Новый тест «при LOAD_FAILED неудачное действие не затирает ошибку» + утверждение source в groceryGroups для MANUAL и RECORDING; всего 172 теста (171 + 1), ListViewModelTest 17. Схема Room v5, манифест, концепт не тронуты; scope creep нет.

### Дефекты (не блокеры)
- `ListsScreen.kt:164-171` `when (group.source)` без else — исчерпывающий сейчас, но при добавлении значения ListSource сломает компиляцию (это скорее хорошо).
- UI-ветка «пустое состояние при LOAD_FAILED» юнит-тестами не покрыта (Compose-экраны в проекте не тестируются).
- `ListViewModel.kt:121-135` успешное действие с последующим reload→loadData сбрасывает LOAD_FAILED, даже если lists() в этот раз вернёт данные — осознанно.

---

## Проход #37 (17.12.2026) — задача #24 (хвосты и мелкий бэклог A–H), ревью

**Вердикт: OK.** A) revert при несовпадении recordingId у acceptedListId сам ставит SAVE_FAILED и возвращается без compensate (нет двойного броска/перехвата); проверка до удаления acceptedItemIds; защитная проверка в compensate сохранена. B) `proposals.failUpdate = true` в старом тесте убран. C) KDoc revert/compensate — recordingId проверяется до удаления acceptedItemIds; защитная проверка compensate первая. D) `lists_unnamed` = «Без названия» в strings.xml, fallback по isBlank() в GroceriesTab и TaskListCard; VM.title не изменён. E) «Покупки»: top-level parentId==null, дети с отступом 24dp, сворачивание через collapsedItemIds/toggleCollapse/«Свернуть»/«Развернуть»; домен/VM не тронуты. F) ReminderViewModel: scheduler.cancel(id) ДО repository.update; сбой cancel → ACTION_FAILED и БД не тронута; сбой update после cancel → rescheduleQuietly в NonCancellable + SAVE_FAILED; rollbackUpdate удалён; тесты на оба сбоя. G) ReminderScreen: единая зона TimeZone.getDefault().toZoneId(), defaultDue = now(zone).plusHours(1), дата для DatePicker через atStartOfDay(ZoneOffset.UTC) с комментарием; dueAtMillis в той же zone. H) ListMapperTest: строковые значения enum в toEntity() («TASKS»/«MANUAL», «DONE»/«RECORDING») + обратный toDomain. Тесты 173 (172 + 1; ReminderViewModelTest 18, ProposalViewModelTest 33, ListMapperTest 5). Схема Room v5, манифест, зависимости, концепт не тронуты.

### Дефекты (не блокеры)
- `ProposalViewModel.kt:199-203` KDoc revert перечисляет проверки, но фактический код проверяет `status != ACCEPTED` раньше `recording == null || confirmed` (оба до мутаций; формулировка в KDoc не строго соответствует порядку).
- `ProposalViewModelTest.kt:780` старый тест несовпадения использует FailingUpdateProposalRepository без active failUpdate (косметика).
- `ReminderScreen.kt:55` TimeZone берётся через remember{} на композицию — при смене системной зоны во время открытого экрана дата в старой зоне до пересоздания.
- `ReminderViewModel.kt:169-170` rescheduleQuietly в NonCancellable пробрасывает CancellationException из scheduler.schedule (крайне маловероятно, ветка несимметрична rollbackAdd).
- UI-ветки GroceriesTab (иерархия/сворачивание) и fallback lists_unnamed юнит-тестами не покрыты (Compose-экраны в проекте не тестируются) — принятая граница покрытия.

---

## Проход #38 (17.12.2026) — задача #25 (реальный AlarmManager), ревью

**Вердикт: BLOCK.** В `ReminderFireHandler.kt:27` журнал перезаписывался: `journal = ReminderJournal.onFired(...)` вместо дописывания — событие «поставлено» (`scheduled`) терялось после срабатывания; тест `ReminderReceiverTest` фиксировал это как норму. Тесты 199/199, CI 50072447709 success; коммиты fcbd5672/3ffae1fa. Прочие замечания (не блокеры): try/catch в корутине AlarmReceiver, per-item try в ReminderResumer, data=package: и ActivityNotFoundException при открытии ACTION_REQUEST_SCHEDULE_EXACT_ALARM, тест EXTRA_TEXT с отличным текстом, проверки intent у operation/showIntent, тест resume(), hashCode-коллизия id.

---

## Проход #39 (17.12.2026) — задача #25 (реальный AlarmManager), повторное ревью

**Вердикт: OK.** `a7e23b73`, CI run 50074377212 success, 208/208 тестов. Блокер закрыт: `ReminderFireHandler.kt:27` — `journal = reminder.journal + ReminderJournal.onFired(...)`; тесты: `[scheduled]` → `[scheduled, fired]`, при задержке 61 с → `[scheduled, fired, discrepancy]`, повторный fire для FIRED — без изменений и без уведомления, неизвестный id — без записи. Закрыты: try/catch корутины AlarmReceiver (CancellationException пробрасывается, finally finish), per-item try в ReminderResumer, Intent с data package: и ActivityNotFoundException + строка reminders_exact_settings_error, EXTRA_TITLE/EXTRA_TEXT раздельно, проверки operation/showIntent/cancel CRITICAL, resume() успех/ошибка, reload() не затирает ACTION_FAILED. Замечания (не блокеры): runCatching в ReminderResumer глотает CancellationException; проглоченное исключение в AlarmReceiver без Log.w; hashCode id (приемлемо для v1). Границы: без сторонних ASR/сети/USE_EXACT_ALARM, интерфейс AlarmScheduler не изменён. Тест на устройстве — отдельный этап.
---

## Проход #42 (17.12.2026) — задача #25 (AlarmManager), исправление дефектов прогона на устройстве, ревью

**Вердикт: OK.** `20c8819d` + `b8af25f7`, CI run 50112639532 success, 219/219 тестов (213 + 6). Дефект 1 закрыт: `AlarmManagerScheduler` для CRITICAL при `!canScheduleExactAlarms()` (API 31+) не вызывает `setAlarmClock` (SecurityException исключён), а ставит `setAndAllowWhileIdle` с тем же PendingIntent; при разрешении и на API 26–30 — `setAlarmClock` как раньше; ROUTINE/cancel/reschedule не изменены; в UI строка `reminders_critical_inexact_hint` при `!canScheduleExact`. Дефект 2 закрыт: `ReminderResumer` при `dueAt <= now` переводит SET → FIRED через `ReminderFireHandler` (журнал fired + discrepancy > 60 с, уведомление), будущие SET ставятся; идемпотентно; DI передаёт `reminderFireHandler` из VoicePlanApp; фильтра в списке по прошедшим SET нет (карточка пропадала из-за LOAD_FAILED — исправлено ранее). Замечания (не блокеры): KDoc `AlarmPlanner` устарел; в `ReminderViewModel.resume()` no-op notifier и дефолтный `now`; `runCatching` глотает CancellationException; счётчик `scheduledCount` = число попыток; теоретическая гонка resumer/ACTION_FIRE безвредна (идемпотентность fire, тот же id уведомления).
---

## Проход #43 (17.12.2026) — задача #26 (доработки напоминаний: звук, переход, редактирование), ревью

**Вердикт: OK.** `89dc2f1f` + `a3514710` + `6bb0069c`, CI run 50119244453 success, 230/230 (219 + 11). `ReminderNotifier`: каналы `reminders_v2`/`reminders_critical_v2` (CRITICAL HIGH, DEFAULT_ALARM_ALERT_URI/USAGE_ALARM, вибро [0,500,300,500]; ROUTINE DEFAULT, DEFAULT_NOTIFICATION_URI), старые `reminders`/`reminders_critical` удаляются; `VISIBILITY_PRIVATE` и `contentIntent` с EXTRA_REMINDER_ID сохранены. `MainActivity`: `launchMode=singleTop`, `applyFocusIntent` в onCreate/onNewIntent (setIntent) → screen=2 + focusReminderId, передача в `ReminderScreen(focusReminderId, onFocusConsumed)`; `ReminderScreen`: scrollToItem по индексу, подсветка primaryContainer 1500 мс, без падений при пустом списке/отсутствии id, без бесконечного цикла. `ReminderViewModel.edit`: guard'ы (null/state не SET|FIRED → ACTION_FAILED, пустой текст → return, pastDenial → PAST_DUE), новый Reminder state=SET, journal +scheduled(now), cancel→update→schedule, сбой cancel → ACTION_FAILED (БД не тронута), сбой update → компенсация schedule(current) в NonCancellable + SAVE_FAILED, сбой schedule после update → SAVE_FAILED (БД новое SET без будильника, задокументировано), успех → state.reminders, editedCount+1, reload(); UI: кнопка «Изменить» (SET/FIRED), диалог с предзаполнением, расчёт dueAt как в create, закрытие по editedCount, при ошибке остаётся открытым; строки reminders_edit/reminders_edit_title/reminders_edit_save. Тесты: ReminderNotifierTest 3, ReminderViewModelTest +8; 230 = 219 + 11. Дефект LOW (не блокер): тест удаления старых каналов вакуумный (каналы не создаются до ensureChannels). Замечания (не блокеры): reload() при сбое schedule после update; тест не проверяет отсутствие schedule(updated) при сбое update; ветка сбоя schedule после update без юнит-теста; screen сбрасывается на Инбокс при повороте (fields Activity); повторный тап по тому же уведомлению не перезапускает подсветку; editingReminder в remember. Границы: схема Room/домен/разрешения/зависимости/AlarmManagerScheduler не тронуты; scope creep нет.
---

## Проход #44 (18.12.2026) — задача #27-A (вкладка «Неделя», метрики §12), ревью

**Вердикт: OK.** `bb776a77` + `10618fa8`, CI run 50257884178 success, 243/243 (230 + 13). `domain/WeeklyMetrics.kt`: чистый JVM; captured/confirmed/hanging/doneInApp (DONE-пункты + DONE-напоминания)/olderThan7Days (строго < now−7 сут, только неподтверждённые)/confirmedWithoutReschedule=confirmed (допущение В-33 в KDoc); percent: captured==0→0, round, clamp 0..100; weekRange (пн–вс, переход через месяц/год, учёт зоны). `weekly/WeeklyViewModel.kt`: инжектируемые now/zone, refresh читает inbox.all(), lists()+itemsOf, reminders.all(); CancellationException пробрасывается, прочие → LOAD_FAILED; retry(). `weekly/WeekScreen.kt`: заголовок, диапазон (week_range_same_month/cross_month, week_months родительный падеж), 5 строк с LinearProgressIndicator, сплит двух цифр, week_note, LOAD_FAILED+Повторить, LaunchedEffect refresh; нет зашитых строк, нет падений при null/error. `MainActivity`: 4 вкладки (0 Инбокс, 1 Списки, 2 Неделя, 3 Напоминания), applyFocusIntent → screen=3 (переход по уведомлению из #26 не сломан). Тесты: WeeklyMetricsTest 9, WeeklyViewModelTest 4; 243 = 230 + 13. Замечания (не блокеры): WeekScreen без verticalScroll; гонка повторных refresh; ветка сбоя itemsOf не покрыта; captured==0 при непустых doneInApp даёт 0%; концепт §12 «подтверждение старше 7 дней» — уточнить отдельной ревизией; год не выводится при переходе через год (как в прототипе); 4 вкладки с weight(1f) — косметика. Границы: Room/манифест/зависимости/существующие экраны не тронуты; scope creep нет.
---

## Проход #45 (18.12.2026) — задача #27-B (авто-предложение, блок «Разбор», мета карточки), ревью

**Вердикт: OK.** `b6c8b19a`, CI run 50262588685 success, 263/263 (243 + 20). `InboxViewModel`: `onRecorded: (Recording) -> Unit = {}` (дефолт), вызов только после успешного add, ошибки колбэка глотаются (CancellationException пробрасывается), пустой ввод/сбой add — не вызывается. `ProposalViewModel`: общий topUp/rollbackAdded, семантика suggest сохранена; `suggestMissing()` под suggestMutex: неподтверждённые без единого Proposal, top-up, откат addedIds в NonCancellable при сбое + reload + SAVE_FAILED, пустой список — успех. `InboxScreen`: блок «Разбор / Всё разобрано» + плюрал «N записей ждёт разбора» / «новых записей для разбора нет» + кнопка «Разобрать сейчас» (enabled waiting>0); карточка: время (RecordTime: HH:mm в тот же день по зоне, иначе dd.MM HH:mm), бейдж «N предложений» (PENDING), строка «ждёт разбора» (!confirmed без Proposal). Чистые хелперы InboxMeta/RecordTime. MainActivity: onRecorded = { proposalsViewModel.suggest(it.id) }; applyFocusIntent→screen=3 не задет. Тесты: InboxViewModelTest +4, ProposalViewModelTest +6, AutoProposalIntegrationTest +3, InboxMetaTest +4, RecordTimeTest +3; 263 = 243 + 20. Замечания (не блокеры): тест отката suggestMissing не проверяет сохранение предсуществующих Proposal; now/zone на каждую композицию без remember; сбой чтения в suggestMissing маппится в SAVE_FAILED; фликер «Всё разобрано» до загрузки; suggestMissing не перепроверяет confirmed перед topUp при гонке; полное имя Alignment; O(n²) фильтрация предложений по карточкам. Границы: Room/манифест/разрешения/зависимости/домен/гварды не тронуты; #27-C..F не добавлены.
---

## Проход #46 (18.12.2026) — задача #27-C (фильтры инбокса по типу и смена метки свайпом), ревью

**Вердикт: OK.** `3818aa5b`, CI run 50264762684 success, 278/278 (263 + 15). `inbox/InboxFilter.kt`: InboxFilter { ALL, TASK, IDEA, FACT, LIST }, matchesFilter/filterRecords (порядок сохраняется). `InboxViewModel`: UiState.filter + visibleRecords getter, setFilter; фильтр не сбрасывается load/reloadRecords/capture/confirm/delete/retry; cycleLabel: getById null → reloadRecords, исключение → ACTION_FAILED+reloadRecords, newLabel = copy(type=nextThoughtType), confidence/source не меняются, updateLabel try/catch (CancellationException пробрасывается, прочее → ACTION_FAILED), успех → локальная замена + reloadRecords, при активном фильтре запись уходит из visibleRecords. `InboxMeta.nextThoughtType` по ThoughtType.entries по кругу. `InboxRepository.updateLabel` (дефолт-исключение), InMemory — замена label, Room — UPDATE recordings SET type/confidence/source WHERE id (схема v6 не изменена), InboxDao. InboxScreen: 5 FilterChip в horizontalScroll, подсказка inbox_label_hint, список по visibleRecords, блок «Разбор»/waitingCount по всем records/proposals, пустые состояния inbox_empty/inbox_filter_empty, свайп метки — pointerInput(record.id)+detectHorizontalDragGestures только на тексте метки, consume, порог 24.dp, onDragStart/onDragCancel сброс, onCycleLabel проброшен, clickable на чипе нет. strings.xml: inbox_filter_all/task/idea/fact/list, inbox_filter_empty, inbox_label_hint. Тесты: InboxFilterTest 6, InboxViewModelTest +9; 278 = 263 + 15. Дефект LOW (не блокер): cycleLabel без Mutex — при очень быстрой серии свайпов с Room два свайпа могут прочитать одну метку (теряется шаг, данные валидны); исправить при следующем касании. Замечания (не блокеры): Room UPDATE не покрыт Room-тестом; подсказка всегда видна; now/zone без remember; полное имя Alignment; недостижимая ветка index<0; успех cycleLabel обнуляет error; смена метки у подтверждённой разрешена осознанно. Границы: Room/миграции/гварды §5.2/RecordingLinkCounterImpl/LabelingRules/RecordingLifecycle/блок «Разбор»/мета карточки не тронуты; новых разрешений/зависимостей/LabelSource/облака нет; #27-D/E/F не добавлены.
---

## Проход #47 (18.12.2026) — задача #27-D (экран деталей записи), ревью

**Вердикт: OK.** `91b47839`, CI run 50266435913 success, 296/296 (278 + 18). `InboxViewModel`: UiState.detailId, openDetail (только если id в records, иначе no-op), closeDetail, delete сбрасывает detailId при совпадении, confirm/setFilter/capture/reload его не трогают. `RecordDetail.kt`: shortTitle (явный [иИ], без IGNORE_CASE; >54 → take(52).trim()+«…»). `RecordDetailViewModel`: load фильтрует lists() по recordingId, itemsOf по каждому; успех error=null; исключение → пустые+LOAD_FAILED; toggleItem (no-op без recordingId; CancellationException пробрасывается; ACTION_FAILED сохраняется при успешном reload; сбой reload → LOAD_FAILED); retry. `RecordDetailScreen`: BackHandler, шапка Назад+время+статус, заголовок shortTitle, LabelChip (общий internal, свайп 24dp/consume/без clickable), «Исходный текст» + заметка-замок, «Предложения разбора» (подпись, ProposalsPanel с предпросмотром пунктов LIST, Принять/Отклонить/Откатить; подтверждённая — только история без кнопок и без «Предложить разбор»; неподтверждённая без предложений — detail_no_proposals + «Предложить разбор»), «Списки и пункты» (только списки recordingId == record.id, имя/lists_unnamed, прогресс, Checkbox верхнего уровня и подпунктов 24.dp, toggleItem), низ: «Подтвердить текст»→requestConfirm (диалог с цитатой текста; гвард/замок/В-33 не изменены), подтверждённая — detail_confirmed_note + «Удалить»→requestConfirm (диалог удаления не изменён). InboxScreen: детали вместо корня, LaunchedEffect(detailRecord.id, detailProposals) → load (обновление после Принять/Откатить), запись исчезла → closeDetail; блоки ошибок видны; RecordingCard кликабельна, действия убраны, ProposalsPanel/labelTitle перенесены (internal). MainActivity: recordDetailViewModel lazy. Тесты: InboxViewModelTest +5, RecordDetailTest 6, RecordDetailViewModelTest 7; 296 = 278 + 18. Замечания: MEDIUM (не блокер) — блок ошибок detailState.error внутри if (lists.isNotEmpty()) → при сбое load списки пусты и ошибка/«Повторить» не видны; LOW — устаревшие завершения корутин в RecordDetailViewModel (toggleItem/load перезаписывают состояние при смене recordingId, _state.value вместо update); LOW — take(52) суррогаты; LOW — префикс только «Идея:/идея:»; двойной load; цитата в AlertDialog без скролла; нет теста delete другой записи; FlakyListRepository.failItemsOf не покрыт; now/zone без remember; частичный сбой itemsOf → общий LOAD_FAILED. Границы: Room v6/миграции/зависимости/разрешения/гварды §5.2/RecordingLifecycle/RecordingLinkCounterImpl/ProposalViewModel/ListRepository не тронуты; секции «Будильник»/«Обязательство» отложены и задокументированы; #27-E/F не добавлены.
---

## Проход #48 (18.12.2026) — задача #27-E (время из текста → будильник), ревью

**Вердикт: OK.** `9e38ebe5` + `bb497838`, CI run 50278133301 success, 341/341 (296 + 45). `domain/ReminderTextParser`: чистый JVM; normalize lowercase+ё→е; [^а-я] границы; «позавчера» до «вчера»; вчера/позавчера → null; день послезавтра/завтра/сегодня; время `в HH[:MM]` (валидация 0..23/0..59); «через N минут/час/дня» (0 и неизвестные → null, без числа → null); день+время → today+(0|1|2) по zone, «сегодня»+прошлое → null; время без дня ≤ now → null; день без времени → null; «через N» → now+N; приоритет день без времени → null. `alarms/ReminderAutoScheduler`: дефолты now/zone/newId; один now/zone; идемпотентность any { recordingId == id } (в т.ч. CANCELLED/DONE); state = ReminderRules.apply(SUGGESTED, SCHEDULE); Reminder(recordingId, text trim, dueAt, timeZone, CRITICAL, SET, journal [scheduled]); add (CE пробрасывается, прочее → null); schedule try/catch: сбой/CE → deleteQuietly(id) best-effort + null/rethrow; возврат Reminder. `inbox/ReminderMeta`: reminderFor (только SET/FIRED/DONE, самое раннее; только CANCELLED → null); formatReminderTime → ReminderTimeLabel (Today/Tomorrow/Date dd.MM HH:mm); reminderZone с fallback. `InboxViewModel`: reminderRepository: ReminderRepository? = null (дефолт), UiState.reminders, load/reloadRecords подгружают (null/сбой → пусто без ошибки, CE пробрасывается). `InboxScreen`: RecordingCard reminder → строка inbox_reminder_meta «будильник %1$s» (reminderTimeText); `RecordDetailViewModel`: (listRepository, reminderRepository, scope), UiState.reminders, load/toggleItem/retry перечитывают (сбой reminderRepository не валит списки); `RecordDetailScreen`: секция Будильник (detail_section_reminder, detail_reminder_due + reminders_state_*, без кнопок). VoicePlanApp: reminderAutoScheduler lazy; MainActivity: onRecorded → suggest + lifecycleScope.launch { runCatching { reminderAutoScheduler.onRecorded(recording) } }; InboxViewModel получает reminderRepository; RecordDetailViewModel с reminderRepository. strings.xml: inbox_reminder_meta, detail_section_reminder, detail_reminder_due, reminder_time_today/tomorrow/date. Тесты: ReminderTextParserTest 19, ReminderAutoSchedulerTest 11, ReminderMetaTest 6, AutoReminderIntegrationTest 4, InboxViewModelTest +3, RecordDetailViewModelTest +2; 341 = 296 + 45. Дефекты LOW (не блокеры): ложное срабатывание «в N» без времени («купить в 5 яблок» → 05:00) — паритет с прототипом; deleteQuietly не в NonCancellable при отмене; «в 10:3» → 10:00. Замечания (не блокеры): гонка onRecorded/reload меты; идемпотентность без Mutex; runCatching глотает CE в MainActivity; сбой reminderRepository скрывает мету; гонки RecordDetailViewModel из #27-D; блок ошибок списков детали внутри if; секция Будильник показывает CANCELLED (история) vs карточка скрывает; недостижимая ветка; now/zone без remember; «вчера» в любом месте отменяет разбор (как в прототипе). Границы: Room v6/миграции/зависимости/разрешения/ReminderRules/Journal/AlarmManagerScheduler/AlarmPlanner/Resumer/FireHandler/ReminderViewModel/RecordingLinkCounterImpl/RecordingLifecycle не тронуты; #27-F не добавлен; секция «Обязательство» отсутствует (KDoc). Удаление записи напоминание не удаляет (KDoc).
---

## Проход #49 (18.12.2026) — задача #27-F («Списки» до прототипа), ревью

**Вердикт: OK.** `5ce1ba8c`, CI run 50281467401 success, 360/360 (341 + 19). `lists/ListMeta.kt`: ListsProgress(done,total)+open; progressFor(items, topLevelOnly) (done = DONE, total = все или parentId==null); progressFraction (0 при total<=0, clamp 0..1); isComplete (total>0 && done==total); ListSourceRef (Manual/Unavailable/FromRecording(createdAt, confirmed)) + listSourceRef (MANUAL→Manual; RECORDING→recordingId ?: list.id; нет→Unavailable); ItemFragment (Text/Recording(createdAt)) + itemFragment (MANUAL→null; recordingId=item.recordingId ?: list.recordingId; confirmed→Text; иначе Recording; нет→null). `ListViewModel`: inboxRepository: InboxRepository? = null (дефолт), UiState.recordingsById, loadData → loadRecordings (null/сбой → пусто, ошибка не ставится, CE пробрасывается), действия/reload не изменены, карта обновляется после действий. `ListsScreen(viewModel, onOpenRecording = {})`: «Покупки» — блок «Всего купить» (lists_total_title, lists_progress_ratio, полоса по progressFraction) + карточка группы (источник по listSourceRef: manual / из текста/записи + formatRecordTime / недоступен; lists_group_progress + полоса; фрагменты пунктов/подпунктов по itemFragment; «Всё куплено» + «К задаче» при isComplete и recordingId != null; добавление пункта OutlinedTextField+Button, rememberSaveable(listId), очистка после ввода; сворачивание/подпункты/«Новый список» не сломаны); «Дела» — источник, progressFor(true) строкой, фрагменты, «Подпункт»/добавление как были (без полосы). MainActivity: ListViewModel с inboxRepository; ListsScreen(listsViewModel, onOpenRecording = { viewModel.openDetail(recordId); screenState.intValue = 0 }) — openDetail при отсутствии записи no-op, screen=3 не задет. strings.xml: 9 новых русских ключей, lists_source_recording удалён. Тесты: ListMetaTest 14, ListViewModelTest +5; 360 = 341 + 19. Замечания (не блокеры): очистка поля ввода до результата addItem/addSubItem (при сбое текст теряется; расходится с «не терять»); «К задаче» видна при удалённой записи (openDetail no-op); now/zone без remember; отсутствие списка по listId в LazyColumn; сбой inboxRepository скрывает подписи источников до reload; VM списков не перечитывает данные при повторном входе; полоса — Box fillMaxWidth(fraction). Границы: Room v6/миграции/ListRepository/RoomListRepository/ListDao/гварды §5.2/RecordingLinkCounterImpl/RecordingLifecycle/InboxViewModel (кроме openDetail)/RecordDetailViewModel/напоминания не тронуты; #27-F в объёме; «Показать все продукты»/«Скрыть купленное»/свайпы/undo/подпункты в «Покупках» не добавлены.
---

## Проход #50 (18.12.2026) — задача #28 (хвосты #27), ревью

**Вердикт: OK.** `0fa909e6` + `e30739e4`, CI run 50284873722 success, 372/372 (360 + 12). MEDIUM #47: блок ошибок детали вынесен из if(lists.isNotEmpty()), секция открывается при lists.isNotEmpty() || error!=null, карточки — только при непустых; при сбое перечитывания lists/itemsByList не обнуляются (LOAD_FAILED); первичный сбой + retry ок. LOW #47: RecordDetailViewModel — generation, load применяет результат только при gen == generation && recordingId актуален, toggleItem захватывает recordingId/gen, все записи через _state.update, CE пробрасывается, ACTION_FAILED/LOAD_FAILED сохранены. shortTitle: take(52) high surrogate → cut-1, префикс ^[иИ][дД][еЕ][яЯ]:\s* без IGNORE_CASE, KDoc. LOW #46: InboxViewModel.cycleLabel под labelMutex (deadlock исключён — mutex только там), CE пробрасывается, тест с delay. LOW #48: ReminderAutoScheduler.deleteQuietly в NonCancellable, CE из schedule пробрасывается после компенсации; тест с delay в delete. ReminderTextParser: шаблон с (?:[:.](\d{2})(?![\d:]))?(?![а-я\d:]), негативы 10:3/10:/10:30:00; «в 5 яблок» — KDoc-ограничение. LOW #49: addItemSuccessCount/addSubItemSuccessCount в UiState, инкремент в runAction(onSuccess) только после успеха; ListsScreen — очистка по счётчику/закрытие диалога подпункта по счётчику; «К задаче» только при isComplete && source is FromRecording. Косметика: now/zone через remember в InboxScreen/RecordDetailScreen/ListsScreen. Тесты: RecordDetailTest +2, ReminderTextParserTest +1, ReminderAutoSchedulerTest +1, RecordDetailViewModelTest +2, InboxViewModelTest +2, ListViewModelTest +2, ProposalViewModelTest +1, ReminderViewModelTest +1; 372 = 360 + 12. Дефекты LOW (не блокеры): глобальные счётчики успеха сбрасывают черновик другой карточки; двойной тап до прихода счётчика может создать дубль; «в 10.3» → 10:00; toggleItem/load одного поколения (узкое окно). Замечания (не блокеры): generation не синхронизирован (main); критическая секция cycleLabel включает reloadRecords; remember now/zone не переключает «сегодня/завтра» без перекомпоновки. Границы: схема Room v6/миграции/зависимости/разрешения/гварды §5.2/RecordingLifecycle/RecordingLinkCounterImpl/ReminderRules/ReminderJournal/AlarmManagerScheduler/AlarmPlanner/ReminderResumer/ReminderFireHandler/MainActivity не тронуты; сознательно не сделано перечислено; run/* не тронут.
---

## Проход #51 (18.12.2026) — задача #29 (осознанно отложенное из #28), ревью

**Вердикт: OK.** `474f26d5`, CI run 50289251950 success, 384/384 (372 + 12). `ListViewModel.refresh() { load() }` (KDoc; init/retry/runAction не изменены; успех снимает LOAD_FAILED, несброс tab/collapsedItemIds/addItemSuccessCount/addSubItemSuccessCount; CE пробрасывается); `ListsScreen` — LaunchedEffect(Unit) { refresh() } в корне (не в табах, не зависит от state — цикла нет, переключение «Покупки»/«Дела» не триггерит, поля rememberSaveable сохраняются). `ReminderViewModel.refresh() { load() }` (KDoc; resume() не вызывается; retry оставлен); `ReminderScreen` — отдельный LaunchedEffect(Unit) { refresh() }, не смешан с POST_NOTIFICATIONS/фокусом, DisposableEffect с resume() при возврате из настроек не тронут. `InboxDaoLabelTest` (Robolectric sdk=34, in-memory): updateLabel меняет type/confidence/source (IDEA/90/BATCH), сохраняет id/text/createdAt/retention/confirmed, одна строка; несуществующий id — без исключения; версия 6; @After закрывает БД; InboxDao/RoomInboxRepository не менялись. `RecordDetailViewModelTest`: failItemsOf покрыт для retry (после успешного load: LOAD_FAILED, прежние lists сохранены; восстановление → error null) и первичного load (пусто, retry → успех). ListViewModelTest +4, ReminderViewModelTest +3, InboxDaoLabelTest 3, RecordDetailViewModelTest +2; 384 = 372 + 12. Замечания (не блокиры): двойное чтение на первом входе (init+refresh, в KDoc); успешный refresh снимает ACTION_FAILED (как loadData); refresh не трогает validationError; лишние чтения БД при каждом входе (приемлемо для v1); три LaunchedEffect(Unit) в ReminderScreen без конфликта; InboxDaoLabelTest зависит только от Room+Robolectric (риск — известный сетевой флейк CI). Границы: схема Room v6/миграции/зависимости/разрешения/гварды §5.2/RecordingLifecycle/RecordingLinkCounterImpl/ReminderRules/ReminderJournal/AlarmManagerScheduler/ReminderResumer/ReminderFireHandler/ReminderAutoScheduler/ListRepository/InboxRepository/InboxDao/RoomInboxRepository не тронуты; run/* не тронут; новых строк/разрешений/зависимостей/облака нет; TimeZone в remember{} уже был — не менялся.

---

## Проход #52 (18.12.2026) — задача #30 (мелкий бэклог после #29), ревью

**Вердикт: OK.** `ade3a967` + `fd3bf0b4` (HEAD main), CI run 50296074523 success (workflow_dispatch), 391/391 (+7: ListViewModelTest +5, ReminderTextParserTest +2; 3 теста ListViewModelTest обновлены под map-API). Промежуточные: run 50295142738 упал на точке в имени JVM-теста (исправлено fd3bf0b4), run 50295635830 — 30 падений только на внешнем Robolectric-флейке MavenArtifactFetcher (27 старых Robolectric + 3 InboxDaoLabelTest), новые и JVM-тесты прошли. Проверено: ListViewModel — addItemSuccessCounts: Map<String,Int> по listId, addSubItemSuccessCounts по parentItemId, pendingAddItemTexts/pendingAddSubItemTexts; guard `pending[listId] == trimmed` до сброса ACTION_FAILED; синхронный сброс ACTION_FAILED + pending до launch; успех инкрементит счётчик и reload(), сбой — ACTION_FAILED без инкремента; finally снимает ключ только при совпадении значения, CE пробрасывается; два разных текста до advanceUntilIdle выполняются оба; runAction с onStart/onFinally (дефолты не меняют createList/toggleItem). ListsScreen: карточки читают свой ключ (addCount/lastAddCount rememberSaveable, LaunchedEffect(addCount) чистит input только своей карточки), кнопка «Добавить пункт» disabled при pending, диалог подпункта закрывается по addSubItemSuccessCounts[parentId] (remember(parentId), LaunchedEffect(parentId, subCount)), TextInputDialog confirmEnabled=true по умолчанию, для подпункта pending==null; «Новый список» без изменений; новых строк нет. ReminderTextParser: TIME с lookahead `[.,]\d`; «в 10.3», «в 10,3», «завтра в 10.3/10,3», «в 10.30.5», «в 10.3 км» → null; «завтра в 10.30» → 10:30, «завтра в 10.» → 10:00, «в 18:00, позвонить» → 18:00, «в 10:3/10:/10:30:00» → null, «в 5 яблок» без изменений; parseTime/parseDue не менялись; KDoc дополнен. ReminderScreen: ON_RESUME — canScheduleExact = …, затем if (waitingSettings) { waitingSettings=false; viewModel.resume() } else { viewModel.refresh() }; resume() безусловно не вызывается; LaunchedEffect(Unit) refresh, POST_NOTIFICATIONS, фокус/прокрутка/подсветка не тронуты; ReminderViewModel и ListsScreen не менялись. CI: actions/cache@v4 после setup-gradle@v4 до Build debug APK, path ~/.m2/repository, key robolectric-m2-${{ runner.os }}-${{ hashFiles('gradle/libs.versions.toml') }} (путь корректен: корень репо — VoicP\android\), restore-keys, ~/.gradle не кэшируется вручную; первый зелёный прогон — restore miss + cache saved (~130 МБ), hit ожидается на следующем. Границы: изменены только ListViewModel.kt, ListsScreen.kt, ReminderTextParser.kt, ReminderScreen.kt, ListViewModelTest.kt, ReminderTextParserTest.kt, .github/workflows/android.yml; Room v6/миграции/репозитории/DAO/гварды §5.2/RecordingLifecycle/RecordingLinkCounterImpl/ReminderRules/ReminderJournal/AlarmManagerScheduler/ReminderResumer/ReminderFireHandler/ReminderAutoScheduler/ListRepository/InboxRepository/InboxDao/RoomInboxRepository/MainActivity/Inbox*/RecordDetail*/WeekScreen/ReminderViewModel не тронуты; run/* не тронут; новых строк/разрешений/зависимостей/облака нет. Замечания (не блокирующие): guard по равенству pending[ключ]==trimmed — другой текст из кода допустим, UI-кнопка disabled; при сбое диалог подпункта остаётся с введённым текстом; ON_RESUME при первом показе даёт лишний refresh (init + LaunchedEffect(Unit) + ON_RESUME) — безвредно; «в 10, позвонить» (запятая не перед цифрой) → 10:00 по KDoc; известное ограничение — если пользователь остаётся на вкладке «Напоминания» в приложении, ON_RESUME не обновит карточку при срабатывании (нужен Flow/сигнал из AlarmReceiver); промежуточные падения CI — точка в имени теста и внешний Robolectric-флейк, финальный прогон зелёный.
