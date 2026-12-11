# Village Reputation 1.17 — аудит реализации

Проверяемая ветка: `feature/v1.17-hunter-shepherd-torch-house`  
Base SHA: `108a6cb4bbc34039380033982215d1dc763423d6`  
Minecraft 1.20.1 / Forge 47.2.0 / Java 17.

## Таблица требований

| Требование пользователя | Кодовая реализация | Что ещё не доказано |
|---|---|---|
| Охотник не стоит без дела | После поиска реальной цели запускается лесной патруль; безопасная точка выбирается в радиусе 18–36, путь должен быть достижим | Нужен игровой тест pathfinding в лесу и на холмах |
| Охотник визуально работает | Железный меч, движение в лес, остановка, взмах и частицы при выдаче добычи | Это упрощённая симуляция сбора, не полноценная анимация разделки/переноса туши |
| Охотничьи ресурсы | 2–4 мяса случайного вида, шанс 1/3 кожи и 1/3 кости, лимит общего запаса сохранён | Проверить в игре, что известия и stock обновляются после нескольких патрулей |
| Пастух строит загон | 160 попыток на поиск, retry 200 тиков, более широкий набор типов безопасного пола; мелкая заменяемая растительность удаляется перед установкой забора | Неровный склон/большие препятствия могут не дать найти подходящую площадку |
| Загон ванильный | Обычные дубовые заборы и калитка, без новых блоков или предметов | Проверить физический проход животных через gate |
| Факелы ставятся чаще | `MINER_TORCH_INTERVAL=2`, сохранённый персональный резерв64, stock деревни остаётся приоритетным источником | Проверить реальную частоту, доступность боковой поверхности и конечность резерва |
| Дома строятся чаще | `HOUSE_ATTEMPT_INTERVAL_TICKS=200`, `EXPANSION_INTERVAL=3600`, скорость строителя 24 блока/тик сохранена | Проверить экономику, не начинается ли стройка слишком часто для деревенского запаса |
| Сохранение старых миров | Новые поля охотника/шахтёра записываются в PersistentData; старые значения и маршрут не очищаются; старый шахтёр при отсутствии резервного поля получает его единожды | Проверить миграцию сохранения 1.16 и рестарт |
| Совместимость | Никаких новых регистраций block/item/entity/dependency не добавлено; используется ванильный меч/калитка/забор/факел | Проверить запуск реального клиента с остальными установленными модами |

## Значения и лимиты

- Hunter patrol min/max: 18 / 36 blocks from village center.
- Hunter route search: up to 96 random candidate points per pass; woodland preferred, safe terrain fallback.
- Hunter wait at patrol point: 120–219 ticks; next patrol cooldown: 1800 ticks.
- Hunter reward: 2–4 meat, leather chance 1/3, bone chance 1/3; ordinary village stock cap applies.
- Shepherd site search: 160 tries per pass; retry every 200 ticks.
- Shepherd site ring: 10–30 blocks from center; pen outside dimensions 7×7, one fence gate; inner clear area is 5×5.
- Starter sheep: 2 once if none nearby.
- Herd caps unchanged: 8 sheep / 4 cows, including babies.
- Miner torch step: 2 cells; personal reserve: 64 torches, initialised once for each existing/new miner.
- House start attempt: 200 ticks (10 sec); village expansion retry interval: 3600 ticks (3 min).
- Builder placement speed remains 24 blocks per worker tick.
- Additional village building cap remains24.

## Code paths changed

- `VillageJobPolicy.java`: hunter patrol/torch values and area predicate.
- `VillageHerdPolicy.java`: larger/faster pen search policy.
- `VillagerJobsManager.java`: hunter sword, hunting/patrol/return/loot logic; reliable pen search and vegetation clearing; miner torch reserve and cadence.
- `VillageExpansionManager.java`: faster house start and village expansion retry timers.
- `gradle.properties`, `META-INF/mods.toml`: version1.17.
- `VillageJobPolicyTest.java`, `VillageHerdPolicyTest.java`: deterministic policy tests.
- `README.md`: feature summary.

## Build and verification record

- Проверенный source commit: `c56762236c91d2881a6ebf6dd2f922a125e42916`.
- После этого source commit в ветке были добавлены только `README.md`, `HANDOFF_V1.17.md` и `AUDIT_LOG_V1.17.md`; исполняемый код не менялся.
- GitHub Actions run **48763356485**, run number 470: **success**.
- Выполненная команда: `gradle --no-daemon clean build`.
- Успешные задачи: `:compileJava`, `:compileTestJava`, `:test`, `:check`, `:build`, `:reobfJar`; затем успешно загружен один JAR.
- JAR: `village_reputation-1.17.jar`, **417673 bytes**.
- SHA-256 JAR: `9cccc649d1319524880614c67d03edaf322b400a60826848159318e5e698ca43`.
- GitHub artifact ID: **16511507761**; ZIP size 405731 bytes; ZIP digest `89fa27a8a51d78b196d3bbd1ac4341d2d6f874bb8a23bc36bed593a0b24893a7`.
- Внутри собранного JAR проверено `META-INF/mods.toml`: `modId="village_reputation"`, `version="1.17"`, Forge `[47,)`, Minecraft `[1.20.1,1.20.2)`.
- `main` сравнен с baseline `754e13cdc9c8b3c9dc3319f86370dbb197057db4`: **identical**, main не изменён.
- PR не создавался, merge не выполнялся.

CI доказывает компиляцию, тесты и упаковку JAR, но не запускает клиент Minecraft или игровой мир. Живое поведение профессий обязательно проверить вручную.

## Остаточные риски

1. Навигация пастуха/калитки и перемещение животных зависят от ванильного pathfinder. Площадка не терраформируется и должна иметь безопасный примерно ровный пол.
2. Патруль охотника — не новая entity AI goal: он выполняется manager-ом на существующих тиках профессии; если житель выгружен или нет достижимой точки, действие отложится.
3. Лесной сбор ресурсов абстрактный и не создаёт туш или предметов в мире, чтобы не создавать бесконечный дроп.
4. Боковые факелы могут быть невозможны в конкретном сегменте из-за геометрии/блоков; функция пробует обе боковые стороны. Запас ограничен.
5. Ускоренная проверка строительства не гарантирует дом, если нет ресурсов/места/шаблона или лимит зданий достигнут.
6. Только live smoke test может выявить проблемы с world state, navigation, gate, actual entity drops, stock or chunk-unload behavior.

## Защита веток

- Рабочая ветка: `feature/v1.17-hunter-shepherd-torch-house`.
- База: 1.16 branch HEAD `108a6cb4bbc34039380033982215d1dc763423d6`.
- `main` baseline `754e13cdc9c8b3c9dc3319f86370dbb197057db4` не изменять.
- PR не создавать, ветки не сливать без прямой просьбы пользователя.
