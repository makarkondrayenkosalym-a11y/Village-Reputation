# Village Reputation 1.14 — лог передачи работы

Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17  
Предыдущая основа: feature/v1.13-active-workers  
Новая ветка: feature/v1.14-workers-mining-forestry-houses

## Что сделано

### Шахтёр
- Длина галереи увеличена до 80 шагов; максимальный сохранённый маршрут вместе с входом — 91 позиция.
- Убран запрет проходить через границу чанка. Маршрут и следующий блок могут находиться в разных чанках, если нужные блоки уже загружены.
- Убран такой же запрет у бокового сечения прохода: все три дорожки проверяются на загруженность и безопасность независимо.
- Лимит добычи увеличен до 64 блоков за выход. После этого шахтёр возвращается по сохранённой галерее и при следующем выходе продолжает работу.
- При неудачном построении навигационного пути шахтёр делает до шести повторных попыток, а не сразу объявляет шахту исчерпанной.
- Проверка достижения клетки допускает небольшое отклонение от центра блока, чтобы навигация не застревала из-за точного сравнения BlockPos.
- Настенные факелы ставятся примерно через каждые четыре шага. Индекс факела сохраняется только после успешной установки или обнаружения факела. При отсутствии опоры/ресурса попытка повторяется позже.
- Рабочая смена назначенных рабочих продлена до 08:00–22:00 по игровым часам.

### Лесник
- Лесник получает возобновляемый запас из 16 саженцев в дополнительную руку.
- Порода выбирается по последнему дереву, которое он рубил; до первой рубки — по биому.
- При посадке расходуется саженец из его собственной руки. Когда стопка заканчивается, она автоматически пополняется.
- Общие запасы деревни больше не обязательны для посадки; лесник не должен ждать выпадения саженца с листьев.
- Поиск точки посадки ограничен уже загруженными чанками и безопасным грунтом; загрузка чанков не форсируется.

### Строитель
- Строитель сам вызывает попытку начать дом во время своей смены, а не ждёт только проверки расширения деревни.
- Новая попытка выполняется не чаще одного раза в 1200 игровых тиков на деревню; таймер сохраняется в VillageSavedData.
- Убран прежний случайный шанс 20% на запуск дома.
- Поиск площадки расширен до 80 случайных кандидатов за попытку; дистанция от центра деревни — примерно 24–48 блоков.
- Лимит дополнительных зданий увеличен с 14 до 24.
- Строительство по-прежнему идёт постепенно, до 8 размещённых блоков за рабочий тик, а проект и индекс сохраняются.

## Точная стоимость дома

Это не «20 досок ИЛИ 20 камня». Требуется одновременно:

1. **20 досок одного вида** (например, 20 дубовых) ИЛИ **20 брёвен одного вида** (например, 20 еловых).
2. **20 каменных блоков суммарно**: камень и булыжник можно смешивать в оплате.

Пример подходящей оплаты: 20 берёзовых досок + 12 камня + 8 булыжника.  
Не подходит: 10 дубовых и 10 берёзовых досок, либо 20 досок без камня.

## Что считается подходящим местом

- Площадка находится примерно в 24–48 блоках от центра деревни.
- Все клетки основания должны быть на одинаковой высоте; грунт под ними должен быть естественным и устойчивым.
- В объёме дома не должно быть деревьев, жидкостей, других блоков или живых существ.
- Рядом не должно быть уже отмеченного здания или деревенского POI.
- Все необходимые чанки должны быть загружены.
- Строитель должен суметь проложить маршрут к точке подхода к площадке.

Если подходящего места нет в загруженной области, дом не начнётся до следующей попытки. Материалы списываются только когда площадка, шаблон и путь строителя уже проверены.

## Совместимость и сохранения

- Новое поле таймера попытки дома и ключи саженцев рабочего хранятся в SavedData/NBT; сброс существующего мира не требуется.
- Сохранённые шахтные маршруты 1.13 читаются; прежний максимум маршрута был меньше нового.
- Ранее построенные шахты и дома не удаляются.
- Запас саженцев хранится в NBT жителя и выдаётся ему при загрузке/рабочем тике.

## Что проверить в игре

1. **Шахта:** в копии мира проверить, что шахтёр проходит через несколько чанков, не возвращается после первых блоков, размещает настенные факелы и возвращается после лимита 64 блоков.
2. **Лесник:** проверить, что саженец виден в дополнительной руке, пополняется после 16 посадок и деревья реально прорастают в выбранном биоме. Для деревьев с особой схемой роста один саженец может не дать вырасти большому дереву.
3. **Строитель:** проверить запуск дома примерно в течение нескольких игровых минут, выбор площадки, движение к ней и реальное размещение шаблона.
4. Если все площадки слишком неровные, заняты, находятся в незагруженных чанках или недостижимы, система отложит стройку. Она пока не выравнивает землю и не вырезает участок под дом.
5. В деревнях с населением меньше шести жителей система пока не назначает отдельного строителя.
6. CI и юнит-тесты не запускают живой Minecraft-клиент, поэтому навигация, рост деревьев и генерация дома требуют проверки в копии мира.
7. Сохраняются старые риски предыдущих версий, связанные с миграцией baseline старых физических сундуков складов.

## Контекст GitHub
- Ветка содержит изменения 1.14.
- main не менялся.
- Существующие PR не объединялись и не редактировались.
- Новый PR не создавался.
- Точная сборка и результат GitHub Actions указываются после проверки CI.

## Продолжение в новом чате
Прочитать этот файл и AUDIT_LOG_V1.14.md, проверить GitHub Actions для последнего commit ветки и получить итоговый JAR. Не менять main, не открывать PR и не объединять существующие PR без отдельного разрешения пользователя.


## Дополнение: проверка CI и исправленные ошибки

Проверка GitHub Actions в процессе работы выявила три промежуточные ошибки; их не скрывать и не считать текущим результатом:

- Commit `76b1ba6bd792f7d7d29d1a08422c8d9efcbf48db`, run `48737566850`: compile failed because `tryStartHouseConstruction` was private. Исправлено: метод стал public в последующем коммите.
- Commit `3533eda46a99c73b719f8147eaadbec353d5b02d`, run `48737945286`: compile passed, but two unit tests still expected old work schedule / 12-block mine trip.
- Commit `a89a5b3b3441db41cbd5661f55e05d74eee35258`, run `48738077088`: compile passed, same two stale policy test failures.
- Commit `39eb584fa6e9fd7d1a07666100ae53c88ca7e760`, run `48738371618`: compile passed and 76 of 77 tests passed. One remaining stale assertion still expected builder shift to end at 15:00; corrected in test-only commit `a9c46af741b5318a547eab607231a8a0ab3d96e6`.

**Final validation confirmed on 11 December 2026:**
- GitHub Actions run **48738710918** succeeded for source/doc branch commit `d1ba3c1ab73ef94c0eb6cf89b8b2e361f2251efa`.
- `gradle --no-daemon clean build` completed successfully, including compilation, tests and reobfuscation.
- The build artifact was uploaded successfully: artifact ID `16498172436`.
- All **77 unit tests passed**. Earlier failed runs listed below were intermediate commits with a compile-visibility error or stale test assertions; these were corrected before this successful run.
- Final local JAR checked: `Village-Reputation-1.14.jar`, 386046 bytes. Exact SHA-256 for the latest branch artifact will be appended after the final build run.

The Minecraft world itself was not run by CI. Real villager navigation, wall torch placement, tree growth and house placement still require a test in a copy of the user's world.

## Existing profession/trade caveat from v1.13

The worker's outfit is currently obtained by assigning a real vanilla villager profession: miner=toolsmith, forester=fletcher, builder=mason. During shifts the mod clears worksite-related Brain memories, but it does not globally remove vanilla trade offers or separate clothes from profession. If the user still requires workers not to trade, a separate follow-up is needed to block trading for assigned workers while preserving their visual appearance; do not claim this is already done.

Last source-code commit validated before this workflow adjustment: `d1ba3c1ab73ef94c0eb6cf89b8b2e361f2251efa`. A final workflow-path-filter build is running after this documentation/workflow update; query the branch and Actions before continuing.


## CI workflow adjustment

The workflow now skips pushes or pull requests that change only `README.md`, `HANDOFF_*.md` or `AUDIT_LOG_*.md`. Source/resource/workflow changes still trigger a full `clean build`. This lets future handoff/audit updates be saved without needlessly rebuilding the mod, while code changes still receive CI validation.
