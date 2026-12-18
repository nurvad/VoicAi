# run/tests.md — результаты тестов

## Проход #4 (15.12.2026) — задача #3, тест в браузере

**Результат: PASS** (с оговоркой: браузерный инструмент недоступен внутри подагента `vp-tester`; чек-лист тестировщика выполнен оркестратором в основном чате, наблюдения ниже — фактические).

### Проверено
- «Инбокс» загружается, 7 записей, 3 вкладки; ошибок консоли нет (`console` пуст).
- Гвард подтверждения: запись r1 с 2 открытыми предложениями — кнопка «Подтвердить текст» неактивна, пояснение «2 ссылки на запись. Сначала примите или отклоните предложения». После отклонения предложений кнопка активна.
- После принятия списка «Подарок маме» (3 пункта) пояснение сменилось на «4 ссылки на запись (1 предложение, 3 пункта списка). Сначала примите или отклоните предложения и отметьте пункты списков» — кнопка снова неактивна.
- Свайп влево по неподтверждённой записи r5 (есть аудио): запись осталась, тост «Удаление записи — только через подтверждение текста (§5.2)».
- Свайп влево по подтверждённой r0 (на неё ссылаются пункты): запись осталась, тост «Нельзя удалить: 3 ссылки на запись».
- Свайп влево по r4 (подтверждена, ссылок нет): запись удалена, тост «Запись удалена · Вернуть»; кнопка «Вернуть» восстановила r4 (снова 7 записей).
- Источник пункта: у неподтверждённой r1 пункты и список показывают «запись 08:12» / «из записи 08:12»; после подтверждения текста r1 — «текст» / «из текста 08:12».
- Подтверждение r1: экран с замком и предупреждением о необратимости; после подтверждения запись удалена, пункты остались и ссылаются на текст.
- Переключение табов (Инбокс/Списки/Неделя) и вкладок Покупки/Дела — без ошибок.

### Найдено
- [блокер проверки] `vp-tester` не может управлять встроенным браузером из подагента — тесты выполняются оркестратором по чек-листу.
- Остальные не-блокирующие дефекты — см. run/review.md проход #3.

### Ограничения проверки
- Полный сценарий дня (запись с микрофона, батч-разбор «Разобрать сейчас», недельный экран с реальными числами) отдельно не прогонялся — остаётся за задачей #2.

## Проход #6 (15.12.2026) — задача #4, тест в браузере (оркестратор)

**Результат: PASS.** Консоль пуста, ошибок нет.

- Неделя: подпись «14–20 декабря» (текущая неделя), полосы 100/75/42/33/8 %, «Висит 4» совпадает с инбоксом.
- Текст → «Позвонить завтра в 9:30…»: карточка с «будильник завтра, 09:30» (время из текста).
- Текст → «Вспомнить, что вчера в 10…»: будильник НЕ поставлен (прошедшее время не срочный маркер).
- Переключение табов и возврат на Инбокс без ошибок; записи добавляются, счётчики пересчитываются.

## Проход #7 (15.12.2026) — задача #5, тест в браузере (оркестратор)

**Результат: PASS.** Консоль пуста.

- «ввести текстом» в доке: открывается лист «Текст мысли», подсказка «Метка типа — предложение правил, меняется свайпом».
- «Позвонить сегодня в 09:00» (прошедшее время) → будильник НЕ поставлен.
- «Позвонить сегодня в 23:30» (будущее) → «будильник сегодня, 23:30».
- Захват: pointerdown на PTT → «Пишу на диск», подсказка «Отпустите кнопку — запись остановится»; pointerup → «Распознавание» → отмена ✕ → через 1,2 с новая запись НЕ появилась (счётчик 9 → 9), призрачной записи нет.
- Свайп по чипу типа: «Задача» → «Идея», тост «Метка изменена: Идея · фильтры пересчитаны».
- Свайп влево по неподтверждённой r5: запись осталась, тост «Удаление записи — только через подтверждение текста (§5.2)» — гвард не сломан.

## Проход #8 (15.12.2026) — задача #2, полный сценарий дня (оркестратор)

**Результат: PASS.** Консоль пуста, ошибок нет.

- Захват: удержание PTT 1,2 с → отпускание → «Распознавание» → через ~1 с запись в инбоксе: «Купить молоко, хлеб и что-нибудь к завтраку · сохранено локально · ждёт разбора», тост «Сохранено локально · метка: список 84%» (8 записей).
- Батч «Разобрать сейчас»: оверлей «данные уходят в облако · Собираю предложения из 4 записей…», затем «всё разобрано»; счётчики недели пересчитались (надиктовано 13, висит 5).
- Детали записи: предложение «Список «Продукты» · 3 пункта», кнопка «Подтвердить текст» неактивна с пояснением «1 ссылка на запись. Сначала примите или отклоните предложения».
- Принятие предложения: созданы пункты с собственными источниками «запись 14:10»; пояснение сменилось на «3 ссылки на запись. Сначала отметьте пункты списков».
- Отметка 3 пунктов → кнопка активна → экран «Подтвердить текст?» с предупреждением о необратимости → подтверждение: «14:10 · текст подтверждён», «Запись удалена после подтверждения».
- Списки → Покупки: «Продукты · из текста 14:10 · 3 / 3», пункты помечены «текст», «Всё куплено».
- Офлайн/онлайн: переключатель меняет «онлайн» → «офлайн», тост «Офлайн. Захват, метки, будильники и списки работают.»; обратно — «онлайн».
- Неделя: «14–20 декабря», надиктовано 13, подтверждено 10, сделано 8, висит 4, старше 7 дней 1 — согласовано с инбоксом.

## Проход #9 (15.12.2026) — задача #6, text-first в браузере (оркестратор)

**Результат: PASS.** Консоль пуста, ошибок нет.

- Инбокс: метрики «захвачено 12, подтверждено 9, сделано 5, висит 4, старше 7 дней 1»; док — основная кнопка «Ввести текстом», вторичная ссылка «Голос — будущий трек (макет)».
- «Ввести текстом» → лист «Текст мысли» → «Купить хлеб и молоко» → «Сохранить локально»: карточка «Список 80% 15:43 … сохранено локально» (8 записей).
- Детали новой записи: нет плеера (`hasPlayer=false`), текст «Текст сохранён локально. Первичный источник — этот текст; аудио в v1 нет.»
- Гвард подтверждения: «Подтвердить текст» неактивна, «2 ссылки на запись. Сначала примите или отклоните предложения»; после отклонения предложений — экран «Подтвердить текст?», текст «Подтверждение удалит запись/оригинал; текст станет первичным источником…».
- Неделя: «Захвачено 13 …», подпись «14–20 декабря».
- Поиск по странице: `GigaAM|sherpa|Vosk` — 0 совпадений.

## Проход #10 (15.12.2026) — задача #7, CI и APK (vp-tester)

**Результат: PASS.**
- Последний run на main: `49550051136` («Android CI», push, `completed/success`, head `123a90ea44c093c161cbe2bbf99e19d26b52958e`), https://github.com/nurvad/VoicAi/actions/runs/49550051136 . Предыдущие: 49549626924 success, 49548614353 success (первая сборка скелета), 49548415465 failure (ранняя попытка с setup-android@v3, исправлена).
- Jobs run 49550051136: job `build` success; шаги «Build debug APK» и «Upload debug APK» — success.
- Артефакт `app-debug-apk`, id `16883956617`, 9 435 679 байт, `expired=false`, создан 2026-12-15T13:23:35Z.
- Артефакт скачан (HTTP 200), распакован: внутри `app-debug.apk` 9 839 018 байт, ZIP (130 записей): AndroidManifest.xml, resources.arsc, classes.dex (18 МБ), classes2-4.dex; блок подписи `APK Sig Block 42` присутствует; SHA-256 `778FAAD0911F911EE0CC323599DA1037C41C9563086DEA54DA627E6FE5716F79`.
- `.github/workflows/android.yml` (617 байт): ubuntu-latest, checkout@v4, setup-java@v4 temurin 17, setup-gradle@v4 Gradle 8.9, `gradle :app:assembleDebug --no-daemon`, upload-artifact `app-debug-apk`; секретов нет.
- Дерево main: `.github-token.txt` отсутствует; 40 записей, секретов нет.

### Ограничения
- APK не устанавливался на устройство/эмулятор (нет SDK/эмулятора в стенде); бинарный AndroidManifest не разбирался (нет aapt/apktool).
- Замечания по гигиене CI: нет блока `permissions` и `timeout-minutes`.

## Проход #11 (15.12.2026) — задача #8, юнит-тесты в CI (vp-tester)

**Результат: PASS.**
- Run `49552388928` на коммите `caee8797…` — `completed/success`, https://github.com/nurvad/VoicAi/actions/runs/49552388928 ; run `49553100240` (`c52d4e71…`, run-файлы) — тоже success.
- Job `build` (id 152569836658): шаги «Build debug APK», «Run unit tests», «Upload test results» — success; в логе «BUILD SUCCESSFUL».
- Артефакт `test-results` (id 16885807156, 5910 байт) распакован: `index.html` — tests=9, failures=0, ignored=0, 100 %; `classes/com.voiceplan.app.domain.LabelingRulesTest.html` — 9 тестов, все passed; имена совпадают с `LabelingRulesTest.kt`.
- Артефакт `app-debug-apk` (id 16885398420): zip 9 438 133 байт, внутри `app-debug.apk` 9 838 976 байт.
- Дерево main: 5 файлов `domain/*.kt` + `LabelingRulesTest.kt`; токена/секретов нет.

### Ограничения
- В артефакте только HTML-отчёт Gradle, JUnit XML отсутствует; failures=0 по HTML.

## Проход #12 (15.12.2026) — задача #9, CI и APK (vp-tester)

**Результат: PASS.**
- Run `49557605933` на коммите `7db8d737…` — `completed/success`, https://github.com/nurvad/VoicAi/actions/runs/49557605933 ; шаги «Build debug APK» и «Run unit tests» — success.
- Артефакт `test-results` (id 16886634348): index.html — 17 tests, 0 failures, 0 ignored; `LabelingRulesTest` 9, `InboxViewModelTest` 8 — все passed.
- Артефакт `app-debug-apk` (id 16888267414): внутри `app-debug.apk` 9 858 924 байт, ZIP с AndroidManifest.xml/resources.arsc/classes.dex…classes7.dex.
- Дерево main: Recording.kt, InboxRepository.kt, InboxViewModel.kt, InboxScreen.kt, InboxViewModelTest.kt на месте; `AndroidManifest.xml` без `<uses-permission>`; токена/секретов нет; сетевых/ASR-зависимостей нет.

### Ограничения
- APK не устанавливался на устройство/эмулятор (нет SDK); UI-поведение подтверждено косвенно юнит-тестами ViewModel в CI.

## Проход #13 (15.12.2026) — задача #10, CI и APK (vp-tester)

**Результат: PASS.**
- Run `49561608151` на коммите `34ca4d5c…` — `completed/success`, https://github.com/nurvad/VoicAi/actions/runs/49561608151 ; job build success, шаги Build debug APK и Run unit tests success. Run `49562428951` на run-коммите — тоже success.
- Артефакт `test-results` (id 16890946917): **23 tests, 0 failures, 0 ignored**; `RecordingMapperTest` 4, `LabelingRulesTest` 9, `InboxViewModelTest` 10 — все passed.
- Артефакт `app-debug-apk` (id 16891496282): zip 9 470 155 б, внутри `app-debug.apk` 9 875 386 б, 134 записи (AndroidManifest.xml + classes.dex…classes8.dex).
- Дерево main: data/local/{RecordingEntity,InboxDao,AppDatabase,RecordingMapper}.kt, data/RoomInboxRepository.kt, VoicePlanApp.kt; AndroidManifest.xml содержит android:name=".VoicePlanApp" и не содержит `<uses-permission>`; токена/секретов нет; сторонних ASR/облачных SDK нет.

### Ограничения
- Реальный запуск APK на устройстве/эмуляторе не выполнялся (нет SDK); проверка — по API, тестам и структуре APK.

## Проходы #14–#15 (15.12.2026) — задача #11, CI и APK (vp-tester)

**Результат: PASS (финал — проход #15).**
- Проход #14 (промежуточный): run 49568932943 / 49572032318 success, 41/41 tests, но выявлено, что правки #18 залиты по неверному пути `android/app/...` — в сборку не попали. Исправлено коммитом 330a786 (перенос в корень, дубли удалены), run 49574267510 success.
- Проход #15 (финал): run `49576119142` на коммите `59237abc…` — success, https://github.com/nurvad/VoicAi/actions/runs/49576119142 ; шаги Build debug APK и Run unit tests — success. Run `49577020006` (run-файлы) — success.
- Артефакт `test-results` (id 16897328227): **55 tests, 0 failures, 0 ignored**; RecordingMapperTest 7, LabelingRulesTest 9, RecordingLifecycleTest 11, InboxViewModelTest 28.
- Артефакт `app-debug-apk` (id 16897616978): внутри `app-debug.apk` 9 899 594 байт.
- Дерево main: путей `android/...` нет; в корневом `app/.../domain/RecordingLifecycle.kt` sealed-причины, кириллицы/«§5.2» нет; AndroidManifest без `<uses-permission>`; токена/секретов нет; сторонних ASR/сети нет.
- Тесты гвардов и retention присутствуют и прошли (подтверждение/удаление по гвардам, идемпотентность confirm, retention RETAINED, отрицательный openLinks, сбой reload).

### Ограничения
- APK не устанавливался на устройстве/эмуляторе; XML JUnit-отчётов в артефакте нет — подсчёт по HTML-отчёту.

## Проход #16 (16.12.2026) — задача #12, концепт в GitHub (vp-tester)

**Результат: PASS.**
- Коммит 7f49a55c (и последующие правки bc6c4a61, 25666f05) в main: изменён только `VoicePlan-concept-v3.0.md`; на main есть В-33, запись в Приложении Б «Подтверждение текста не удаляет запись; удаление — отдельным действием», в §5.2 «не удаляется»/«retained»; фраза «запись будет удалена» встречается только в контексте отдельного удаления и в исторической В-17 с пометкой «(изменено В-33)».
- CI run на коммитах: 49802186744, 49803630094, 49805330018 — все success.
- Дерево main: один VoicePlan-concept-v3.0.md в корне, дублей нет; Android-код этими коммитами не тронут; токена/секретов нет.
- Локальный файл совпадает с версией на GitHub (blob sha).

### Ограничения
- Проверка по API; локальная сборка не требовалась (docs-only коммиты).

## Проход #17 (16.12.2026) — задача #13, CI и APK (vp-tester)

**Результат: PASS.**
- Run `49809527554` (коммит `dd5a7ce`) — success, https://github.com/nurvad/VoicAi/actions/runs/49809527554 ; финальный run `49810131585` (HEAD `d3606d1`, run-файлы) — success, https://github.com/nurvad/VoicAi/actions/runs/49810131585 . Ранний run `49808979822` (9b170cea) — failure (1 тест, исправлен dd5a7ce).
- Артефакт `test-results` (id 17007155241): **78 tests, 0 failures, 0 ignored**; ListRepositoryTest 11, RecordingMapperTest 7, LabelingRulesTest 9, RecordingLifecycleTest 11, InboxViewModelTest 28, ListViewModelTest 12.
- Артефакт `app-debug-apk` (id 17006892420): внутри `app-debug.apk` 9 990 610 байт.
- Дерево main: новые файлы domain/List*, data/ListRepository/RoomListRepository, data/local/ListEntity/ListItemEntity/ListDao/ListMapper, lists/ListViewModel/ListsScreen; путей android/... нет; AndroidManifest без `<uses-permission>`; AppDatabase version 3 + MIGRATION_2_3; токена/секретов нет; сторонних ASR/сети/новых зависимостей нет.

### Ограничения
- Локальной сборки/эмулятора нет; миграция v2→v3 проверена чтением SQL, не инструментальным тестом.

## Проход #18 (17.12.2026) — задача #14, концепт в GitHub (оркестратор по API)

**Результат: PASS.**
- Коммит 213f1a8e (и 63ae02b): изменён только `VoicePlan-concept-v3.0.md`; CI run 49994225635 — success (https://github.com/nurvad/VoicAi/actions/runs/49994225635), предыдущий 49994224136 — success.
- Локальный концепт совпадает с репозиторием (sha/sha256 сверены кодером); в файле есть В-34, исключение MANUAL в §2/§5/§5.2/§10, остаточных «List не создаётся вручную» нет.
- Код #13 не менялся; его CI-результат (78/78, run 49809527554/49810131585) остаётся в силе.

## Проход #19 (17.12.2026) — задача #15, CI и APK (vp-tester)

**Результат: PASS.**
- Run `49996649577` (коммит `a7063916`) — success, https://github.com/nurvad/VoicAi/actions/runs/49996649577 ; run-коммит `49997315829` (HEAD `a6bf717e`) — success, https://github.com/nurvad/VoicAi/actions/runs/49997315829 ; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results` (id 17090355631): **89 tests, 0 failures, 0 ignored**; ListRepositoryTest 11, AppDatabaseMigrationTest 2, ListMapperTest 5, RecordingMapperTest 7, LabelingRulesTest 9, RecordingLifecycleTest 11, InboxViewModelTest 28, ListViewModelTest 16. Тест «миграция v2 в v3 сохраняет записи и создаёт таблицы списков» и тесты listDao — passed.
- Артефакт `app-debug-apk` (id 17088713639): внутри `app-debug.apk` 9 990 182 байт.
- Дерево main: ListMapperTest.kt, AppDatabaseMigrationTest.kt на месте; `lists_group_manual` в strings.xml отсутствует; AndroidManifest без `<uses-permission>` (и в бинарном APK строк permission/INTERNET не найдено); токена/секретов нет; runtime-зависимости без сети/ASR; Robolectric — только testImplementation.

### Ограничения
- APK не устанавливался на устройство/эмулятор; merged-манифест проверялся поиском строк в APK (без aapt).

## Проходы #20–#21 (17.12.2026) — задача #16, CI и APK (vp-tester)

**Результат: PASS (финал — проход #21).**
- Проход #20: run 50001511293 (c6ae82f5) — success, 108/108 тестов; затем ревью #27 → CHANGES.
- Проход #21: run `50004162340` (bcd8c142) — success, https://github.com/nurvad/VoicAi/actions/runs/50004162340 ; run `50005213106` (a579e8c4, run-файлы) — success; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results`: **115 tests, 0 failures, 0 ignored**; ListRepositoryTest 11, AppDatabaseMigrationTest 3, ListMapperTest 5, RecordingMapperTest 7, ReminderMapperTest 3, LabelingRulesTest 9, RecordingLifecycleTest 11, ReminderRulesTest 5, InboxViewModelTest 28, ListViewModelTest 16, ReminderViewModelTest 17. Совпадение @Test с отчётом проверено.
- Артефакт `app-debug-apk`: внутри `app-debug.apk` 10 065 392 байт (135 записей, classes*.dex + AndroidManifest.xml).
- Дерево main (a579e8c4): путей android/... нет; файлы задачи на месте; AndroidManifest без `<uses-permission>`; в app/src/main нет AlarmManager/PendingIntent/BroadcastReceiver/NotificationManager (только комментарии); AppDatabase version 4 + MIGRATION_3_4; токена/секретов нет; новых зависимостей/ASR/сети нет.

### Ограничения
- APK не устанавливался на устройстве/эмуляторе; UI-поведение подтверждено юнит-тестами ViewModel и чтением кода.

## Проход #22 (17.12.2026) — задача #17, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50011462500` (commit c1bd003) — success, https://github.com/nurvad/VoicAi/actions/runs/50011462500 ; run-коммит `50011999712` (0754bd2) — success; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results` (id 17096147172): **140 tests, 0 failures, 0 ignored**; ListRepositoryTest 11, AppDatabaseMigrationTest 4, ListMapperTest 5, ProposalMapperTest 3, RecordingMapperTest 7, ReminderMapperTest 3, LabelingRulesTest 9, RecordingLifecycleTest 11, ReminderRulesTest 5, RuleProposalGeneratorTest 9, InboxViewModelTest 28, ProposalViewModelTest 12, ListViewModelTest 16, ReminderViewModelTest 17.
- Артефакт `app-debug-apk` (id 17096845044): внутри `app-debug.apk` 10 103 172 байт.
- Дерево main (0754bd2): путей android/... нет; все файлы задачи на месте; AppDatabase version 5 + MIGRATION_4_5; AndroidManifest без `<uses-permission>`; токена/секретов нет; gradle-файлы не менялись (новых зависимостей нет); в app/src/main нет сети/ASR.
- [инфо] Предшествующий (не относящийся к #17) run 50006527513 на docs-коммите f151c78 — failure; следующий за ним и все последующие — success.

### Ограничения
- Функциональное поведение UI на устройстве/эмуляторе не проверялось; вывод по 140/140 тестам и сборке APK.

## Проходы #23–#24 (17.12.2026) — задача #18, CI и APK (vp-tester)

**Результат: PASS (финал — проход #24).**
- Проход #23: run 50015383266 (ac1a3663) success, 154/154 (промежуточный run 50014970988 на 82b7636e — failure, исправлен); ревью #30 → CHANGES (кириллическое «И»).
- Проход #24: run `50018073760` (commit 7670f704, HEAD main) — success, https://github.com/nurvad/VoicAi/actions/runs/50018073760 ; шаги Build debug APK и Run unit tests — success; последующих run нет.
- Артефакт `test-results` (id 17099735846): **157 tests, 0 failures, 0 ignored**; ProposalViewModelTest 21, RuleProposalGeneratorTest 11, RecordingLinkCounterImplTest 6, остальные без изменений (итого 15 классов). В RuleProposalGeneratorTest passed: «LIST разбивается по слову и», «... без учёта регистра», «Индия внутри слова не делится».
- Артефакт `app-debug-apk` (id 17098312836): внутри `app-debug.apk` 10 119 556 байт.
- Дерево main: путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; gradle-файлы и strings.xml по хешам совпадают с 17c38394 (не менялись); коммит 7670f704 изменил только 7 Kotlin + run/log.md + run/tasks.md; токена/секретов нет.

### Ограничения
- Сборка/тесты только через CI; полный аудит всего содержимого репозитория на секреты не проводился (проверены изменённые файлы и дерево).

## Проход #25 (17.12.2026) — задача #19, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50028368276` (коммит 77733c25) — success, https://github.com/nurvad/VoicAi/actions/runs/50028368276 ; run-коммит `e7abaa32`: push-run `50029011313` — failure из-за сетевого флейка загрузки Robolectric в тестовом шаге (код не менялся), перезапуск `workflow_dispatch` → run `50029508652` — success, https://github.com/nurvad/VoicAi/actions/runs/50029508652 . Ранний run `50028044906` (1f4779fa) — ошибка компиляции `Nothing` в delete-дефолтах, исправлена явным `: Unit` (77733c25).
- Артефакт `test-results` финального run: **160 tests, 0 failures, 0 ignored**; ProposalViewModelTest 24, остальные без изменений (15 классов). APK в артефакте 10 119 556 байт.
- Дерево main: путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; в коммитах #19 менялись только Kotlin и run/*.md; gradle-файлы и strings.xml не менялись; токена/секретов нет.

### Ограничения
- Функциональность на устройстве/эмуляторе не проверялась; вывод по CI и юнит-тестам.

## Проход #26 (17.12.2026) — задача #20, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50038431960` (commit 4bcffbe9) — success, https://github.com/nurvad/VoicAi/actions/runs/50038431960 ; run-коммит `935a8b4f` — `50039064922` success; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results` (id 17108710029): **164 tests, 0 failures, 0 ignored**; ProposalViewModelTest 28, остальные без изменений (15 классов, сумма 164).
- Артефакт `app-debug-apk` (id 17107153782): внутри `app-debug.apk` 10 119 556 байт.
- Дерево main: путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; коммит #20 изменил только ListRepository.kt, ProposalViewModel.kt, 2 тест-класса, run/log.md, run/tasks.md (gradle-файлы и strings.xml не менялись); токена/секретов нет.

### Ограничения
- Только CI-артефакты и содержимое main по REST API; локальная/функциональная проверка на устройстве не проводилась.

## Проход #27 (17.12.2026) — задача #21, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50044643937` (49761b83, финальный run-коммит) — success, https://github.com/nurvad/VoicAi/actions/runs/50044643937 ; run `50044139412` (12b41770, код, workflow_dispatch) — success. Исходный push-run `50043698564` (12b41770) — failure из-за сетевого флейка Robolectric (MavenArtifactFetcher IOException), перезапущен → success.
- Артефакт `test-results` (31 297 б): **169 tests, 0 failures, 0 ignored**; ProposalViewModelTest 31, ListRepositoryTest 13, остальные без изменений (15 классов, сумма 169).
- Артефакт `app-debug-apk`: внутри `app-debug.apk` 10 119 556 байт.
- Дерево main (49761b83): путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; коммит 12b41770 изменил только 4 main-файла + 3 тест-класса; gradle/strings.xml не менялись; токена/секретов нет.

### Ограничения
- Только GitHub API и артефакты CI; APK не устанавливался на устройство; code-search на секреты — индикативный (ghp_/github_pat_ → 0).

## Проход #28 (17.12.2026) — задача #22, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50048397112` (d88f7c50, код) — success, https://github.com/nurvad/VoicAi/actions/runs/50048397112 ; run `50049397748` (6fb014b, run/log.md) — success, https://github.com/nurvad/VoicAi/actions/runs/50049397748 ; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results` (id 17114645301): **171 tests, 0 failures, 0 ignored**; ProposalViewModelTest 33, остальные без изменений (15 классов, сумма 171). В run-коммите те же 171/0/0.
- Артефакт `app-debug-apk` (id 17113370352): внутри `app-debug.apk` 10 119 556 байт.
- Дерево main: путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; коммит d88f7c50 изменил ProposalViewModel.kt, ProposalViewModelTest.kt, run/log.md, run/tasks.md — gradle-файлы, android.yml, strings.xml не менялись; токена/секретов нет.

### Ограничения
- Только GitHub API и артефакты CI; полного аудита истории на секреты не было; APK не устанавливался.

## Проход #29 (17.12.2026) — задача #23, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50052667551` (1c1692147, код) — success, https://github.com/nurvad/VoicAi/actions/runs/50052667551 ; run `50053445391` (b498fb72, run/log.md) — success; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results` (id 17113979648): **172 tests, 0 failures, 0 ignored**; ListViewModelTest 17, ProposalViewModelTest 33, остальные без изменений (15 классов, сумма 172).
- Артефакт `app-debug-apk` (id 17113749716): внутри `app-debug.apk` 10 120 404 байт.
- Дерево main (b498fb72): путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; коммит 1c169214 изменил ListViewModel.kt, ListsScreen.kt, strings.xml, ListViewModelTest.kt, run/tasks.md; docs-коммит b498fb72 — только run/log.md; gradle-файлы не менялись; lists_source_manual/lists_source_recording в strings.xml есть; токена/секретов нет.

### Ограничения
- Только GitHub API и артефакты CI; реальное поведение UI на устройстве не проверялось.

## Проход #30 (17.12.2026) — задача #24, CI и APK (vp-tester)

**Результат: PASS.**
- Run `50058083099` (5d18c5bb, код) — success, https://github.com/nurvad/VoicAi/actions/runs/50058083099 ; финальный run `50059233015` (2fd687b0, HEAD main) — success, https://github.com/nurvad/VoicAi/actions/runs/50059233015 ; шаги Build debug APK и Run unit tests — success.
- Артефакт `test-results` (id 17119975195): **173 tests, 0 failures, 0 ignored**; ReminderViewModelTest 18, ProposalViewModelTest 33, ListMapperTest 5, остальные без изменений (15 классов, сумма 173).
- Артефакт `app-debug-apk` (id 17117624623): zip 9 689 574 б, внутри `app-debug.apk` 10 120 820 байт.
- Дерево main (2fd687b): путей android/... нет; AppDatabase version 5 (миграции 1_2…4_5, новых нет); AndroidManifest без `<uses-permission>`; в strings.xml есть lists_unnamed; gradle-файлы в коммитах #24 не менялись (изменены логика, тесты, strings, run/*); токена/секретов нет (скан 90 файлов).

### Ограничения
- Функциональный прогон на устройстве/эмуляторе не выполнялся; проверка по CI и артефактам.

## Проход #40 (17.12.2026) — задача #25 (реальный AlarmManager), CI и устройство

**Статус: ожидание прогона на устройстве.** CI-часть — PASS; прогон на реальном устройстве выполняет человек (APK установит сам, результат сообщит).
- CI run `50074377212` — success, https://github.com/nurvad/VoicAi/actions/runs/50074377212 ; шаги Build debug APK и Run unit tests — success.
- Тесты: **208/208**, failures=0, ignored=0 (пакет alarms — 23; было 173, добавлено 35: AlarmPlannerTest, AlarmManagerSchedulerTest, ReminderResumerTest, ReminderReceiverTest, ReminderJournalTest, ReminderMapperTest +2, AppDatabaseMigrationTest v5→v6, ReminderViewModelTest +3).
- Артефакт `app-debug-apk` (id 17125249983): 9 717 991 байт.
- Дерево main (a7e23b73): AppDatabase version 6 (добавлена MIGRATION_5_6), манифест: POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, SCHEDULE_EXACT_ALARM (без USE_EXACT_ALARM); receiver AlarmReceiver exported=false; сторонних ASR/сети/зависимостей нет; токена/секретов нет.
- Проверка кодировки (17.12.2026): файлы репозитория без искажений; у 8 сообщений коммитов искажена кодировка (см. PROJECT.md §9, run/log.md) — не влияет на содержимое, история не переписывается.
- План прогона на устройстве (Xiaomi eeemylqsukr8di89, Android 14): установка APK; POST_NOTIFICATIONS/SCHEDULE_EXACT_ALARM; CRITICAL → setAlarmClock в dumpsys alarm и уведомление VISIBILITY_PRIVATE; ROUTINE exact/inexact; Doze (force-idle); reboot (перестановка SET из Room); смена часового пояса; discrepancy >60 с; ограничения MIUI. Результат — после сообщения человека.

### Ограничения
- Прогон на устройстве не выполнялся оркестратором — человек устанавливает APK и сообщит результат.
## Проход #41 (17.12.2026) — задача #25, прогон на реальном устройстве Xiaomi eeemylqsukr8di89 (Android 14, SDK 34)

**Статус: FAIL (дефекты, часть шагов не пройдена).** APK: CI run 50098789920 (213/213), sha256 `E06107BCC8493FD0B61FD1AD590975D393BB0996A77D2B72C31096E25DAF7C39` совпал с установленным (версия 0.1.0, установлена 19:28).

### Пройдено
- Экран «Напоминания»: запрос `POST_NOTIFICATIONS` на API 33+ показан и выдан; строка «Точность будильника: упрощённый» → «Настроить» открывает `Settings$AlarmsAndRemindersAppActivity` (с data package:), переключатель включён → после возврата (ON_RESUME) статус «точный», кнопка скрыта.
- CRITICAL `CriticalTest` на 19:35 (разрешение точности выдано): `dumpsys alarm` — `Alarm clock` (setAlarmClock, showIntent → MainActivity, operation → AlarmReceiver ACTION_FIRE), `RTC_WAKEUP origWhen=19:35:00 window=0`; сработал в 19:35:00.034 (+34 мс); уведомление: канал `reminders_critical`, importance=4, flags=0x10 (VISIBILITY_PRIVATE), android.title=«Напоминание», android.text=«CriticalTest»; состояние FIRED, журнал `[scheduled, fired]`, карточка «Журнал: поставлено 1 · сработало 1 · расхождений 0».
- ROUTINE `RoutineExact` на 19:40 (точность выдана): `RTC_WAKEUP origWhen=19:40:00 window=0 exactAllowReason=permission flags=0x5` (setExactAndAllowWhileIdle); сработал в 19:40:00.093 (+93 мс); уведомление канал `reminders` importance=3; FIRED, `[scheduled, fired]`.
- ROUTINE `RoutineInexact` на 19:45 (точность ОТОЗВАНА через «Настроить» → переключатель выключен; в приложении статус «упрощённый»): `dumpsys alarm` — `window=+2m29s772ms flags=0x20` (setAndAllowWhileIdle, inexact); сработал в 19:45:20.845 (+20,8 с, в пределах окна); FIRED, `[scheduled, fired]`; уведомление канала `reminders`.

### Дефекты
- **[HIGH] CRITICAL без разрешения точности не ставится, пользователь получает общее «Не удалось сохранить напоминание.»** Шаги: отозвать «Будильники и напоминания», выбрать «Критичное», создать → `dumpsys alarm` пуст, БД не содержит записи (rollbackAdd удалил), экран показывает `reminders_error_save`. Причина: `AlarmManagerScheduler.schedule` вызывает `setAlarmClock` без проверки `canScheduleExactAlarms()` — на Android 14 `setAlarmClock` требует SCHEDULE_EXACT_ALARM и бросает SecurityException (см. developer.android.com/about/versions/14/changes/schedule-exact-alarms; также подтверждено на устройстве). Ожидание по концепту §6: CRITICAL → setAlarmClock; при отозванном разрешении нужен осознанный путь (запросить разрешение/поставить CRITICAL с явной подсказкой/разрешить inexact для CRITICAL с предупреждением — решает супервизор). При выдаче разрешения CRITICAL работает (см. выше).
- **[HIGH] Перезагрузка: SET-напоминание не переставляется.** `RebootTest` (CRITICAL, 19:55, точность выдана перед перезагрузкой) создан 19:50:01.724; `adb reboot` 19:50:19. После boot в БД состояние SET, но в `dumpsys alarm` записей `com.voiceplan.app` нет, процесс приложения не стартовал → `BOOT_COMPLETED` не обработан. MIUI: автозапуск VoicePlan был выключен (173 приложениям запрещён автозапуск; в «Автозапуск в фоновом режиме» VoicePlan присутствует с выключенным переключателем; попытка включить его через adb-тап не дала эффекта — не подтверждено). После ручного запуска приложения в 19:58:42 (onCreate → resumer) время 19:55 уже прошло, будильник не поставлен; состояние осталось SET, и при повторном открытии экрана напоминаний карточка RebootTest отсутствует в списке (виден только список без неё; БД: 4 строки) — поведение resumer при `dueAt < now` не решено/не задокументировано.
- **[MEDIUM] После перезагрузки `SCHEDULE_EXACT_ALARM` стал granted=false** (хотя был выдан пользователем до перезагрузки); статус в приложении «упрощённый» корректен; для проверки дальнейших шагов разрешение пришлось выдать заново. Возможно особенность MIUI/Android 14 — зафиксировать в стенде.
- **[LOW] Фокус/клавиатура:** при открытии вкладки «Инбокс» поле ввода автоматически получает фокус на уже существующей записи (текст `. `), что затрудняет автоматизацию; после скрытия клавиатуры тапы по вкладкам сработали.

### Не проверено / ограничения
- Doze глубокий: `dumpsys deviceidle force-idle` на Xiaomi вернул «Unable to go deep idle; stopped at INACTIVE» — настоящий deep-idle не достигнут; `setAlarmClock`/fired проверены при выключенном экране (не в Doze).
- Журнал «расхождение» (discrepancy >60 с): не воспроизведён (fired в срок, задержка +20,8 с < 60 с).
- Смена часового пояса (`TIMEZONE_CHANGED`): не проверена — не дошло из-за дефекта BOOT/разрешений; автозапуск MIUI включить через adb не удалось.
- «Ночь в кармане»: не проводилась.
### Проход #42 — исправление дефектов прогона #41 (CI)
- Коммиты `20c8819d39a9707e68056e85eb29e2a75d387154` (fix) и `b8af25f771b164d5343d4c71b69e1a88c60fde1b` (тест); CI run **50112639532** — success, **219/219** тестов (213 + 6: AlarmManagerSchedulerTest +2, ReminderResumerTest +3, ReminderReceiverTest +1). Ревью #42 → OK.
- APK-артефакт `app-debug-apk` id 17143252315 (9 719 322 б). Прогон на устройстве не выполнялся (по решению человека «исправить, но без прогона»): CRITICAL без точности → inexact-fallback; просроченное SET при запуске приложения → FIRED (+discrepancy) и уведомление; BOOT_COMPLETED при выключенном автозапуске MIUI не доставляется — ограничение MIUI зафиксировано в KDoc.

## Проход #52 (18.12.2026) — задача #29, прогон на реальном устройстве Xiaomi eeemylqsukr8di89 (Android 14, SDK 34)

**Статус: PASS (по проверенным сценариям); часть сценариев не проверялась из-за ограничений adb/MIUI.**
- APK #29 (код 474f26d5, CI run 50289251950, 384/384): /sdcard/Download/voiceplan-29.apk, md5 74ed388c139172967ab4605b47be9dbb совпал с локальным; установлен человеком 14:58:38 (0.1.0, versionCode 1). Разрешения выданы через adb: POST_NOTIFICATIONS granted, SCHEDULE_EXACT_ALARM allow (статус «точный»).
- Способ подготовки данных: `adb shell input text` не принимает кириллицу (NPE в InputShellCommand.sendText), установка ADBKeyboard отклонена MIUI (INSTALL_FAILED_USER_RESTRICTED); поэтому 4 записи, 2 списка (7 пунктов, включая вложенный «сыр»), 2 напоминания (CRITICAL 15:06, ROUTINE 15:09) засеяны в Room через run-as при остановленном приложении (схема v6 без изменений), приложение запущено заново. Ввод с клавиатуры проверен ASCII-текстом.

### Пройдено
- «Инбокс»: засеянные записи отображаются (тип, %, время, «сохранено локально», «ждёт разбора»); мета «будильник сегодня, 15:06» у записи с CRITICAL. Свайп по карточке «Крем для рук закончился» влево→вправо сменил метку «Факт, 71%» → «Список, 71%»; в БД type=LIST, confidence/source не изменились.
- Сохранение через UI (ASCII): «milk bread eggs» и «milk bread» → кнопка «Сохранить локально» создала записи (TASK 79% и 78%), поле очистилось, после перезапуска обе вверху списка, у обеих «1 предложение» (автопредложение #27-C работает).
- «Списки»: «Всего купить» 0/4; вложенный пункт «сыр» под «что-нибудь к завтраку»; «Свернуть»/«Развернуть» скрывает/показывает дочерний пункт; переключение «Дела»/«Покупки» внутри вкладки не сбрасывает сворачивание и не дёргает refresh; отметка пунктов (включая дочерний) 1/4→3/4→4/4, «Открыто: 0 · Сделано: 4», появились «Всё куплено» и «К задаче»; «К задаче» открыла детали исходной записи; добавление пункта «tea» через поле+«Добавить пункт»: пункт появился (4/5, без подписи источника), поле очистилось, «Всё куплено» скрылось. Список MANUAL «Дела на выходные» на вкладке «Дела» (1/2) отображается.
- Детали записи: для «Позвонить маме завтра в 10:30» — «Задача, 76%», «Будильник: Поставлен: сегодня, 15:06», «Поставлено», «Подтвердить текст»; для записи со списком — секция «Списки и пункты» (4 / 4, вложенность), кнопка «Назад» возвращает.
- «Неделя»: Захвачено 4, Подтверждено 0, Сделано 1, Висит 4 (соответствует засеянным данным).
- «Напоминания» после запуска: ReminderResumer переставил оба SET-напоминания: CRITICAL → Alarm clock (setAlarmClock, showIntent → MainActivity, flags=0x3), exactAllowReason=permission, 15:06:00; ROUTINE → RTC_WAKEUP exact flags=0x5 (setExactAndAllowWhileIdle), 15:09:00.
- CRITICAL сработало в 15:06:00.043 (+43 мс): уведомление канал reminders_critical_v2, importance=4 HIGH, flags=0x10 (VISIBILITY_PRIVATE), android.title=«Напоминание», android.text=«Позвонить маме», contentIntent → MainActivity; журнал scheduled→fired, state FIRED. **#29 refresh на входе**: вкладка «Напоминания» была открыта до срабатывания (показывала «Поставлено»), после ухода на «Инбокс» и повторного входа карточка показала «Сработало» и «Журнал: поставлено 1 · сработало 1 · расхождений 0» без перезапуска приложения. Нажатие на уведомление через шторку → topResumedActivity com.voiceplan.app/.MainActivity, без падения.
- ROUTINE сработало в 15:09:00.029 (+29 мс): уведомление канал reminders_v2, importance=3, «Напоминание»/«Проверить почту»; после перехода на другую вкладку и возврата — «Сработало», журнал 1/1/0. Кнопка «Сделано» у сработавшего CRITICAL → state «Сделано», журнал сохранён.
- Догон просроченного SET при запуске (фикс #42): засеяно SET с dueAt на 5 мин в прошлом → при запуске приложение само перевело в FIRED: уведомление «Просроченное напоминание» (reminders_v2), «Сработало», журнал scheduled, fired, discrepancy, карточка «поставлено 1 · сработало 1 · расхождений 1».
- Смена часового пояса: `cmd alarm set-timezone Asia/Vladivostok` и обратно Europe/Moscow → TIMEZONE_CHANGED доставлен AlarmReceiver, SET-напоминание переставлено обеими сменами (новый объект Alarm, тот же абсолютный origWhen epoch 1797596880000, exactAllowReason=permission). Уведомлений/падений нет.

### Наблюдения (не дефекты по объёму #29)
- Если пользователь уже находится на вкладке «Напоминания» в момент срабатывания будильника, карточка не обновляется сама (LaunchedEffect(Unit) срабатывает только при входе на вкладку); после ухода/возврата — обновляется. Возможное развитие: подписка на изменения или обновление по ON_RESUME.
- После смены часового пояса при живом процессе «Напоминания» показывали время по ранее запомненному в remember{} поясу (15:28 вместо 22:28) — следствие remember{} (пункт #29 про TimeZone закрыт как уже сделанный); при пересоздании экрана/процесса пояс перечитается.
- Двойное чтение при первом входе на вкладки «Списки»/«Напоминания» (init + refresh) на устройстве безвредно, незаметно.

### Не проверялось / ограничения
- Ввод русского текста через UI на устройстве не проверялся (adb input text не умеет кириллицу, MIUI запретил установку тестовой клавиатуры): сценарии «русский текст → авто-напоминание #27-E», «текст-список → автосписок», «Разобрать сейчас»/принятие предложений, диалог «Новый список» проверены только JVM-тестами.
- Пути ошибок LOAD_FAILED/SAVE_FAILED/ACTION_FAILED (баннеры, retry) на устройстве не воспроизводились (нет способа вызвать сбой БД), покрыты JVM-тестами #28/#29.
- CRITICAL без разрешения точности (fallback на inexact, фикс #42) на устройстве повторно не проверялся — покрыт AlarmManagerSchedulerTest.
- Deep Doze, «ночь в кармане», discrepancy>60 с по реальному времени (кроме догона просроченного) — не проверялись (ограничение MiUI/времени).
- После прогона тестовые данные очищены (`pm clear com.voiceplan.app`), приложению заново выданы POST_NOTIFICATIONS и SCHEDULE_EXACT_ALARM; временный APK в /sdcard/Download удалён.
