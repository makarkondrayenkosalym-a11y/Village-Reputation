# Village Reputation 1.16 — аудит реализации

Проверяемая версия: Minecraft Java 1.20.1 / Forge 47.2.0 / Java 17.  
Source commit: `f5ffa97cb8ec2e8f7b5f093dc6fa7064f3264af7`.  
Рабочая ветка: `feature/v1.16-hunter-shepherd-dog-rescue-stuck-residents`.

## Проверка требований

| Требование | Реализация | Риск / остаточная проверка |
|---|---|---|
| Охотник охотится локально | Список ванильных целей ограничен, радиус деревни 40 и радиус от охотника 24; дети/привязанные/загон исключены | Нужен игровой тест pathfinding и фактического убийства |
| Мясо, кожа, кости | LivingDropsEvent перехватывает дропы жертв, убитых охотником, и добавляет stock; кости дополнительно подбираются рядом | Проверить, что источник урона в фактическом событии — сам Villager, лимит stock обрабатывается |
| Пастух и загон | Обычные дубовые заборы/калитка 5×5; поиск ровной незанятой площадки в радиусе 10–30 | Не терраформит; в деревне на склоне может долго не найти площадку |
| Начальное стадо | 2 овцы только если поблизости нет овец; успех добавления сущностей проверяется до сохранения флага | Проверить после перезапуска и при занятых позициях |
| Разведение без бесконечности | 2 единицы wheat за одну попытку, cooldown 12000 тиков, максимум 8 sheep / 4 cows, включая малышей | Подсчёт животных — по локальной зоне радиусом 32 от центра деревни |
| Стрижка | Взрослая нестриженая овца помечается остриженной, wool по цвету попадает в stock | Это внутренняя ванильная операция, без выбрасывания шерсти на землю; проверить частоту |
| Один/два шахтёра | `MAX_MINERS_PER_VILLAGE=2`; расстояние между новыми площадками 36; local search radius 6 | Старые физические шахты не удаляются, максимум относится к назначениям/активным шахтным данным |
| Продолжение шахты | NBT ключи `vr_miner_site`, `vr_miner_route`, `vr_miner_index`, target/returning/exhausted сохраняют вход и прогресс | Повторный запуск, выгрузка чанка и depletion нужно проверить в игре |
| Возврат застрявших | Только active path, no movement/no path-index progress 2400 ticks, safe spot radius 6 | Проверить в игре, что длинная законная навигация не создаёт ложное срабатывание |
| Не телепортировать обычные действия | Исключены разговор/сон/паника/бой/урон/интеракция/вода/верхом и отсутствие активного пути | Нужен тест vanilla social meeting, sleep и conversation |
| Задание собаки | Обычный Wolf, spawn 18–34, без location marker, exact UUID player/giver, возврат к исходному villager | Проверить interaction event, wolf owner/follow AI и persistence |
| Сохранение | Job roles через VillageSavedData, животные/загон/таймеры в VillageSavedData, шахты в NBT villager, заказ/UUID на Player и marker Wolf | Проверить restart с активным квестом и выгруженным chunk |
| Не добавлять блоки/предметы | Только существующие Minecraft блоки, предметы, entity types и professions | Новые регистрации отсутствуют |

## Основные параметры

- `MAX_MINERS_PER_VILLAGE = 2`
- `MINER_LOCAL_SITE_RADIUS = 6`, separation = 36
- Новые роли охотника/пастуха назначаются с population 10+
- Один пастух на деревню
- Hunter village radius = 40, hunter local radius = 24
- Shepherd pen: 5×5, поиск 10–30 блоков, кандидатная область проверяется как ровная/свободная
- Starter sheep = 2; cap sheep = 8; cap cows = 4
- Breeding cost = 2 wheat; interval = 12000 ticks
- Stuck detection = 2400 ticks no progress; sample each 20 ticks; teleport cooldown = 6000 ticks
- Dog spawn ring = 18–34; player/giver return = 8; dog/giver and dog/player return = 12; reward = 8 reputation

## Build and verification

- Финальный GitHub Actions run `48757297186`: success на source commit `f5ffa97...`.
- `gradle --no-daemon clean build` успешен.
- 87 аннотированных `@Test` методов в 16 тестовых файлах; Gradle task `:test` успешен.
- JAR version подтверждена непосредственно из `META-INF/mods.toml` как 1.16.
- Размер 414426 bytes; SHA-256 `6840f7414e2f73abd0fb0ac1cc2ebf5850ee03817587439b363f0162601d4ac0`.
- Artifact ID `16505993089`; artifact zip size — около 394 KB.
- GitHub Actions run: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/actions/runs/48757297186

## Исправленные CI-ошибки

1. Hunter/shepherd first compile: Entity import и неверные `distanceToSqr(BlockPos)`; исправлены.
2. Dog quest compile: API `Wolf#setTame(boolean)` (не двухпараметрический вызов) и пять старых вызовов `clearVillageOrder` с новой сигнатурой; исправлены.
3. Dog persistence cleanup: недостающий `java.util.UUID` import; исправлен в последнем source commit.
4. Финальный clean build после исправления — success.

## Что не является доказанным

GitHub Actions не запускает клиент Minecraft или мир. Поэтому до manual smoke test не утверждать:
- что все новые роли появляются в каждой деревне при любых населениях/профессиях;
- что navigation охотника стабильно находит животных/скелетов в сложном рельефе;
- что пастух всегда может привести животное через калитку и не оставляет его снаружи;
- что волк всегда возвращается к заказчику в любом ландшафте;
- что любые необычные ситуации выгрузки/перезагрузки сущностей уже покрыты.

Следующий исполнитель обязан выполнить чек-лист в `HANDOFF_V1.16.md` на копии мира и отметить фактические результаты, прежде чем начинать крупную следующую функцию.
