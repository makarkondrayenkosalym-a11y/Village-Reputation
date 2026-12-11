## Village Reputation 1.23 — большая коллекция достижений

- **Вкладка всегда видна:** корневое достижение и пять разделов «Репутация», «Задания», «Забота», «События» и «Секреты» открываются при входе в мир. Не нужно предварительно зарабатывать достижение.
- **Всего 34 достижения:** сохранены все 14 прежних и добавлены 20 новых. Они используют стандартную систему достижений Minecraft, уведомления и сохранение.
- **Кошки и собаки:** отдельные достижения за возвращение кошки, пяти кошек и пропавшей собаки.
- **Помощь жителям:** поиск пропавшего соседа, ремонт голема, хлеб для деревни и помощь фермеру.
- **События:** тушение пожаров, встреча каравана, возвращение торговца и путешественника, защита от разбойников. За повторные события есть отдельные ступени.
- **Коллекционные цели:** 5 и 25 завершённых заданий, помощь в 3 и 10 разных деревнях, 5 и 10 разных типов поручений/событий.
- В нескольких названиях есть игровые и поп-культурные подмигивания: «Кот в сапогах», «Хатико бы одобрил», «Доктор Айболит», «Мстители, общий сбор!», «Я — легенда добрых дел».
- Счётчики и уникальные деревни хранятся в данных игрока; русская и английская локализации обновлены.
- Все достижения привязаны к реальным успешным точкам завершения событий мода; принятие, отказ, отмена и истечение срока не засчитываются.

Передача проекта и аудит: **HANDOFF_V1.23.md** и **AUDIT_LOG_V1.23.md**.

---

## Village Reputation 1.22 — достижения деревни

- **Настоящие достижения Minecraft:** вкладка «Жизнь деревни» в стандартном меню, всплывающие уведомления, обычные, скрытые и редкие испытания.
- **Репутация:** 60 — первое доверие, 80 — уважение, 100 — герой, 0 — изгой.
- **Задания:** 1, 3, 10 и 50 успешных заданий жителей. Считаются поиск собаки, поиск жителя, поставки и успешные личные просьбы/события; принятие, отмена и провал не засчитываются.
- **Скрытые испытания:** убийство жителя, пять убийств и чёрное клеймо за убийство с падением репутации до нуля.
- **Легендарные достижения:** герой трёх и пяти разных деревень; восстановление репутации с 0 до 100 в той же деревне.
- Счётчики задач/убийств и списки деревень хранятся в данных игрока; открытия сохраняются стандартной системой достижений Minecraft.
- Добавлены JUnit-тесты порогов.

Передача проекта и аудит: **HANDOFF_V1.22.md** и **AUDIT_LOG_V1.22.md**.

---

## Village Reputation 1.21 — мольбы о пощаде после убийства

- **Просьбы оставить в живых:** после убийства жителя испуганные жители теперь не только убегают и обвиняют игрока, но и прямо умоляют не убивать их, просят пощадить, напоминают о семье и зовут стражу на помощь.
- **Первая реплика:** когда испуганный житель впервые обращается к убийце, он обязательно произносит просьбу о пощаде. Дальше просьбы чередуются с возмущёнными и испуганными фразами.
- **Разные слова по репутации:** при 71–100 житель потрясён и надеется, что игрок остановится; при 31–70 просит не трогать его и оставить в живых; при 0–30 кричит, зовёт на помощь и умоляет не делать его следующей жертвой.
- **Сохранены ограничения версии 1.20:** память об убийце действует до 90 секунд, побег продолжается при приближении игрока, а правило самообороны не изменено.
- Добавлены автоматические тесты фраз о пощаде и их соответствия диапазонам репутации.

Передача проекта и аудит: **HANDOFF_V1.21.md** и **AUDIT_LOG_V1.21.md**.

---

## Village Reputation 1.20 — хроника деревни и настоящая реакция на убийство жителей

- **Хроника событий:** в разговоре с жителем выбери «Что нового в деревне?». Последние записи теперь открываются списком по 4 события на страницу (до 12 записей); можно листать вперёд и назад и нажимать на конкретное событие, чтобы прочитать подробности. Пока листаешь журнал, ссылки обновляют окно просмотра, чтобы не приходилось торопиться.
- **Подробности событий:** к новым записям сохраняется развёрнутое описание. Для старых типов событий добавлены понятные пояснения, чтобы подробная карточка не повторяла один заголовок. Заголовки и описания сохраняются в данных деревни.
- **Совместимость миров:** старые сохранения с прежним списком новостей читаются без сброса — для старых записей подробности формируются из имеющегося заголовка; новые подробные записи сохраняются отдельно.
- **Убийство жителя:** если игрок убивает жителя и свидетели это видят, жители запоминают убийцу на 90 секунд. Они убегают от него, а при приближении могут выкрикивать разные реплики. Это не просто штраф репутации и общая просьба не драться.
- **Реакция зависит от репутации до убийства:** при 71–100 жители могут надеяться, что это была случайность; при 31–70 — пугаются и требуют держаться подальше; при 0–30 — прямо оскорбляют и называют игрока убийцей. Самооборона по уже существующему правилу не запускает эту реакцию.
- **Свидетели:** все загруженные жители, зарегистрированные в той же деревне, получают память о происшествии. Они могут убегать не только в момент убийства, но и позже, если игрок подойдёт к ним. Мод не загружает чанки специально.
- Добавлены unit-тесты для страниц хроники, описаний событий и границ репутации для реакций.

Подробности реализации, совместимость и ручная проверка: **HANDOFF_V1.20.md** и **AUDIT_LOG_V1.20.md**.

### Предыдущая версия
Подробности v1.18: HANDOFF_V1.18.md и AUDIT_LOG_V1.18.md.

---

## Village Reputation 1.18 — быстрое развитие деревни и улучшенная жизнь жителей

- **Расширение поселения:** новый строительный проект планируется примерно каждые два игровых дня. Цикл распределяет развитие между домами, фермами/рабочими зданиями и общественными объектами; лимит дополнительных построек увеличен до 80.
- **Строительство:** дома, фермы, загоны, конюшни и рабочие здания выбираются из ванильных структур текущего биома. Назначенный строитель размещает блоки постепенно; скорость его работы и перемещения увеличена. Если строителя или ресурсов нет, деревня может добавить готовую ванильную хозяйственную постройку.
- **Инфраструктура:** добавлены небольшие ванильные фонтаны и штабеля сена из запасов деревни; новые предметы и блоки не регистрируются. Дороги к новым объектам становятся шире — три блока.
- **Возраст жителей:** дети достигают 18 лет примерно за 36 игровых дней; после совершеннолетия возраст снова идёт медленно — один год за 20 игровых дней. Это не ускоряет старение взрослых и не сокращает их обычную продолжительность жизни.
- **Задание с собакой:** шанс получить его повышен с 10% до 30% среди выдаваемых деревенских заказов; поиск безопасного места для волка расширен до 160 попыток.
- **Совместимость:** сохранённые стройки и данные деревень продолжают использовать прежний формат; при первом обновлении старые возрастные значения не скачут вперёд.

Подробности изменений, тесты, ограничения и ручной игровой чек-лист: **HANDOFF_V1.18.md** и **AUDIT_LOG_V1.18.md**.

### Предыдущая версия
Подробности v1.17: HANDOFF_V1.17.md и AUDIT_LOG_V1.17.md.

---

## Village Reputation 1.16 — охотник, пастух, собачье задание и восстановление жителей

- **Охотник:** охотится на обычных животных и скелетов в пределах деревни, избегает загона пастуха и передаёт добычу в общие запасы деревни. Поиск ограничен радиусом, запас каждого ресурса — существующим лимитом экономики.
- **Пастух:** строит загон из обычных дубовых заборов и калитки, приводит овец/коров, один раз создаёт небольшое начальное стадо при отсутствии овец, стрижёт шерсть и разводит животных за пшеницу. Ограничения: до 8 овец и 4 коров; в деревне назначается один пастух.
- **Шахтёр:** не более двух назначенных шахтёров на деревню. Каждый продолжает собственную сохранённую шахту и ищет новый участок возле её сохранённого входа, когда старый маршрут исчерпан или стал непригоден.
- **Застрявшие жители:** проверяется отсутствие движения по активному пути, а не просто неподвижность. Разговоры, сон, паника, бой и обычные действия исключены; после возврата действует задержка.
- **Задание про собаку:** житель просит найти обычного ванильного волка рядом с деревней. Игрок обнаруживает его сам, приручает и возвращает к исходному жителю; кличка, UUID собаки, заказчик и срок сохраняются.
- Новых блоков, предметов и зависимостей не добавлено; используются ванильные сущности, заборы, калитка, ножницы, пшеница и существующее хранилище деревни.

Подробные механики, CI, ограничения, оставшиеся риски и обязательная ручная проверка: **HANDOFF_V1.16.md** и **AUDIT_LOG_V1.16.md**.

### Предыдущая версия
Подробности v1.15: HANDOFF_V1.15.md и AUDIT_LOG_V1.15.md.

---

## Village Reputation 1.15 — лесник, строительство и шахтёр

- **Лесник:** теперь сажает заметно реже (не чаще раза примерно в 30 секунд) и только в лесном кольце вокруг деревни, в котором он позже может искать взрослые деревья для рубки. Радиус поиска деревьев увеличен, расстояние между новыми саженцами — тоже.
- **Строитель:** проверяет возможность начать новый дом примерно раз в **20 секунд** вместо минуты. Строит примерно в три раза быстрее: до **24 блоков за рабочий тик**.
- **Шаблоны домов:** служебные блоки структуры — фиолетовый пазл/jigsaw, structure block, structure void и barrier — больше не переносятся в мир. Они пропускаются во время размещения чертежа.
- **Шахтёр:** после добычи делает короткую паузу примерно в секунду, а после исчерпания/неподходящей стенки ищет новый участок возле своей шахты быстрее. Существующий напольный факел в позиции стены теперь переустанавливается как настенный.
- Лимит добычи за выход остаётся **64 блока**: остановка после четырёх блоков не является заданным лимитом; обычно маршрут заканчивается, если следующая стенка не подходит для безопасной добычи.

Точная реализация, совместимость, CI и ручные проверки: **HANDOFF_V1.15.md** и **AUDIT_LOG_V1.15.md**.

### Предыдущая версия
Подробности v1.14: HANDOFF_V1.14.md и AUDIT_LOG_V1.14.md.

---

# Village Reputation
See HANDOFF_V1.13.md and AUDIT_LOG_V1.13.md for compatibility, tests and remaining risks.

---

# Village Reputation

Мод для Minecraft Java Edition 1.20.1 на Forge 47.x (Java 17).

## Идея

Village Reputation развивает социальную жизнь деревень: репутация игрока отдельно для каждого поселения, воспоминания и слухи жителей, подарки, деревенская стража, торговля, экономика, события и восстановление повреждённых построек.

## Версия 1.7 — профессии и физическая работа жителей

- Безработные взрослые жители постепенно получают одну из новых ролей: шахтёр, лесник или строитель. Дети, нитвиты и жители с обычными профессиями не переназначаются.
- На одну роль приходится один работник в поселениях с 6–17 жителями и до двух работников при населении от 18. Назначения сохраняются в данных деревни.
- Для внешнего вида используются готовые профессии Minecraft: шахтёр выглядит как инструментальщик, лесник — как лучник, строитель — как каменщик. Новые текстуры и GeckoLib не нужны.
- Над работником показывается имя с названием его роли и видимый инструмент.
- Шахтёры добывают каменные блоки и ванильные руды в загруженных и достижимых местах; актуальные длинные шахты проходят через границы загруженных чанков без принудительной загрузки.
- Лесники рубят найденные деревья, собирают древесину и высаживают саженцы, если те попали в их груз.
- Shift + ПКМ пустой рукой по сундуку назначает или снимает склад деревни. Поддерживается до восьми складов; работники не используют случайные сундуки.
- Груз сохраняется в данных жителя до доставки. При смерти работника груз выпадает предметами, а не исчезает.
- Строители ходят к отмеченным повреждениям и восстанавливают разрешённые блоки, используя запас поселения или назначенный склад. Если строитель не может добраться до места или выгружен, продолжает работать прежний резервный ремонт. В 1.7 это пока ремонт существующих построек, а не строительство новых домов по чертежам.



## Версия 1.11 — стройка домов, безопасные шахты и известия о потерях

- Строитель регулярно проверяет ресурсы и свободную площадку; попытка начать дом выполняется примерно раз в 1200 игровых тиков. Выбирается случайный подходящий ванильный шаблон с учётом биома и уже построенных домов.
- Дом строится не мгновенно: назначенный строитель идёт к площадке и размещает до **8 блоков за рабочий тик**. Задание, шаблон, координаты, назначенный житель и индекс прогресса сохраняются в данных деревни; после перезапуска работа продолжается.
- После завершения дом отмечается в деревне, появляется сообщение в чат с координатами, новости деревни и праздничные звуки/частицы.
- Для дома подходят **20 досок любого одного вида ИЛИ 20 брёвен любого одного вида** (например, берёза, ель, акация, мангровое дерево), плюс 20 камня/булыжника суммарно. Разные виды древесины нельзя смешивать в одну неполную оплату.
- После исчерпания или отказа от старой шахты шахтёр ждёт один игровой день перед поиском нового участка. Это ограничивает создание множества незавершённых шахт подряд.
- Смерть зарегистрированного жителя теперь вызывает траур у жителей возле центра деревни и объявление игрокам рядом с поселением. Для погибшего шахтёра сообщение отдельно указывает, что он погиб в шахте.

## Версия 1.10 — широкие шахты, ресурсы и строительство домов

- Вход в шахту и проход расширены до **3 блоков в ширину и 3 блоков в высоту**. Шахтёр проверяет устойчивый пол на всех трёх дорожках, очищает боковые стенки и потолок, не трогает пол и не прокладывает проход через жидкости или гравий/песок.
- Лесник больше не срубает всё дерево мгновенно: он сохраняет список брёвен в NBT и срубает примерно **одно бревно в секунду**. Прогресс переживает сохранение мира и паузу между рабочими сменами.
- Брёвна, листва, саженцы и добыча шахтёра сразу добавляются в общие запасы деревни. Для новых добыч больше не требуется назначенный сундук. Старый личный груз из сохранений предыдущих версий по-прежнему может доставляться старым способом.
- Новый жилой дом требует **20 досок любого одного вида или 20 брёвен любого одного вида**, а также **20 камня/булыжника суммарно**. Материалы списываются из запасов только после успешной оплаты перед размещением; если шаблон не удалось поставить, материалы возвращаются. Без нужных запасов жилой дом не строится. Другие типы зданий сохраняют прежнюю систему расширения.
- Лесник расходует саженцы из общего запаса при восстановлении леса. Тип бонусного саженца сохраняется до завершения рубки, чтобы не подменять породу на дуб.

Ограничения старых версий: безопасное сечение шахты по-прежнему требует естественного пола на трёх дорожках; новый маршрут может остановиться у незагруженного чанка или опасного участка. Запас каждого предмета ограничен 4096 единицами. Фактическую навигацию, рост деревьев и постройку дома нужно проверить в игре на копии мира.
 
## Версия 1.9 — рабочие смены, шахты и склад деревни

- Шахтёры и лесники не принимают новые разговоры во время рабочей смены. Если смена начинается во время диалога, он корректно завершается и рабочий возвращается к сохранённому заданию. В свободное время общение остаётся доступным.
- Шахта выбирается за пределами жилой зоны: поверхность должна находиться в 44–72 блоках от центра деревни и не ближе 12 блоков к деревенским POI. Проверяются только уже загруженные чанки и достижимые маршруты.
- Ступенчатый вход углубляется на 4–10 блоков. Начиная с 1.14, шахтёр постепенно продвигает сохранённый горизонтальный проход до 80 дополнительных шагов (91 позиция с входом); маршрут может пересекать границу загруженного чанка, но не загружает новые чанки принудительно.
- Шахтёр сохраняет вход, направление, индекс пути и рабочую стенку в NBT жителя. После доставки он возвращается в ту же шахту, а не начинает новую каждый раз. При заполнении груза, добыче примерно восьми блоков за выход или окончании смены он идёт назад по уже проложенному пути.
- У рабочего забоя шахтёр ищет небольшую связанную жилу одной руды (до восьми рудных блоков в ограниченной зоне) и добывает её вместе с блоком, продвигающим проход. Пол не трогает; жидкости, гравий/песок, блок-сущности, выгруженные чанки и близкие POI исключаются.
- На маршруте ставятся факелы примерно через каждые четыре ячейки и у забоя. Сначала используется стеновой факел, при подходящих условиях — обычный факел на полу. Каждый факел расходует одну единицу `minecraft:torch` из запасов деревни; если запас пуст, факел не создаётся.
- Старые сохранённые шахтёрские маршруты 1.8 поддерживаются: направление восстанавливается из уже сохранённой лестницы.
- Инструменты соответствуют профессии и не ломаются: железная кирка шахтёра, железный топор лесника и железная лопата строителя.
- Во вкладке «Экономика» меню на V показывается полный постраничный список реальных запасов деревни с локализованными названиями предметов и количеством. Он использует существующий SavedData, складские сундуки и систему доставки.

Ограничения: шахта не переходит через границу чанка и не загружает новые чанки. Для выхода шахтёра к складу должен быть назначен складской сундук; при отсутствии места в хранилище груз остаётся у работника. Поиск далёкой площадки зависит от того, загружена ли территория 44–72 блока от центра. Многошахтёрские деревни пока не резервируют участки между шахтёрами, поэтому два работника могут выбрать близкие места. CI проверяет компиляцию и JUnit, но поведение необходимо отдельно проверить в Minecraft на копии сохранения.

## Версия 1.8 — безопасная добыча и лесозаготовка

- Шахтёры ищут ближайший подходящий участок за пределами плотной зоны деревни. Проверяются только уже загруженные чанки и доступные маршруты.
- Вместо добычи отдельных блоков рядом с собой шахтёр прокладывает короткую ступенчатую выработку через слой почвы к камню или ванильной руде. Сохраняет маршрут и выходит по уже расчищенной лестнице.
- Перед рытьём проверяются устойчивый естественный пол, два блока высоты, отсутствие жидкостей, гравийно-песчаных потолков и близких деревенских POI. Инвентарь и окончание смены заставляют шахтёра возвращаться.
- Лесник валит связанный ствол и ветви настоящего дерева, а не один случайный блок. Большинство листьев остаётся для естественного распада; небольшой образец листвы обрабатывается для обычного дропа саженцев.
- Добыча остаётся в сохраняемом грузе и переносится в назначенный склад. Если дерево слишком большое, участок не загружен или работа небезопасна, лесник пропускает его и ищет другое.

Ограничения: шахта неглубокая (до 7 ступеней) и строится в пределах одного загруженного чанка; это безопасная короткая выработка, а не бесконечная сеть тоннелей. Очень большие деревья (свыше 48 связанных брёвен), области с выгруженными чанками и деревья с неподдерживаемыми логами/листьями или почвой пропускаются. Шахтёрская добыча ограничена ванильным камнем и рудами. Лесник может обрабатывать модифицированные деревья, если их блоки входят в стандартные теги LOGS/LEAVES и основание распознаётся как природная почва. Сборка и автоматические тесты проверяют компиляцию и правила; фактическое поведение необходимо отдельно проверить в Minecraft.

## Сборка

1. Установи Java 17.
2. Открой проект в IntelliJ IDEA или Eclipse как Gradle-проект.
3. Дождись загрузки ForgeGradle и зависимостей.
4. Для разработки используй Gradle-задачи `runClient` и `runServer`.
5. Для релизного JAR запусти `gradle build`.
6. Готовый JAR появится в `build/libs/`.

GitHub Actions запускает `gradle clean build` при push или pull request в `main` и сохраняет JAR как workflow artifact. Проверки математической кривой репутационных цен расположены в `src/test/java`.

## Реализованные системы в текущей версии

- Forge-проект для Minecraft 1.20.1 и Java 17.
- Сохраняемые данные деревень в SavedData.
- Приближённое обнаружение поселений по загруженным жителям и выбор ближайшей деревни в радиусе влияния.
- Индивидуальная репутация игроков: 0–100, стартовое значение 50.
- Обнаружение преступлений жителями: близость или прямая видимость.
- Штрафы за зрелый урожай возле компостера, кровати, рабочие блоки, некоторые блоки домов, изъятие вещей из сундуков, убийство жителей и големов.
- Постепенное распространение слухов между жителями; прощение возвращает +1 репутации каждые 6 реальных минут серверного времени до нейтральных 50 очков.
- Подарки по профессиям (+репутация и эффекты), с дневным лимитом; завершённая торговля также даёт +1 репутации, максимум 5 раз за игровой день.
- Отдельные сущности деревенской охраны — мечники и лучники с собственным внешним видом жителя, видимым оружием, патрулированием и боем с монстрами.
- Сохраняемые индивидуальные черты жителей: дружелюбие, смелость, общительность и трудолюбие.
- Сохранение имён и профессий известных жителей, семейных связей и короткой истории изменений репутации.
- Личная память жителей о подарках и преступлениях каждого игрока.
- Простые отношения между жителями и регистрация родительских связей при рождении ребёнка.
- Динамические торговые поправки по репутации и состоянию деревни; модификатор добавляется к ванильной специальной поправке предложения и снимается при закрытии торговли.
- Условные показатели экономики и небольшие запасы ресурсов.
- Случайное ежедневное событие с вероятностью, а не обязательное событие каждый день.
- Очередь восстановления разрешённых блоков в пустых местах; материалы расходуются из запасов деревни, подходящих контейнеров или инвентарей жителей.
- HUD рядом с деревней, меню на V, русская и английская локализация.
- Сетевые пакеты для отображения данных и изменения общих настроек мира.

## Команды репутации

Доступны игрокам с правами оператора (permission level 2):

- `/vrep add <player> <amount>` — повысить репутацию.
- `/vrep remove <player> <amount>` — понизить репутацию.
- `/village_reputation add <player> <amount>` и `/village_reputation remove <player> <amount>` — полные псевдонимы.

Команды изменяют репутацию в ближайшей известной деревне, где находится целевой игрок. Значение ограничено диапазоном 0–100; фактически применившееся изменение сопровождается эффектом и звуком.

## Ограничения текущей реализации

Это ранняя интегрированная версия, а не завершённый релиз всего технического задания.

- Обнаружение деревень пока приближённое: кластеры загруженных жителей, а не полная работа с POI и всеми модифицированными генераторами.
- Проверка собственности использует близость кроватей, рабочих блоков и компостеров. Это эвристика, поэтому редкие ложные срабатывания ещё возможны.
- Стража использует базовую логику целей, а не полноценные расписания, систему рангов и тактический бой.
- Семейные связи и дружба сохраняются, но полноценные семейные сценарии и анимации ещё не реализованы.
- Экономика пока смешанная и упрощённая; это не симулятор полной цепочки производства.
- Восстановление работает только для ограниченного набора блоков и не строит целые дома по полным шаблонам.
- Интерфейс показывает репутацию и историю изменений, имена/профессии жителей, социальные и семейные связи, экономические показатели, основные запасы и последние события; остаются дополнительные взаимодействия и полировка.
- Совместимость с модифицированными деревнями зависит от того, появляются ли там стандартные жители Minecraft.

## Настройки

Серверные настройки мода хранятся в данных мира. По утверждённому дизайну каждый игрок может переключать общие параметры через меню: стражу, события, восстановление и HUD.

## Лицензия

MIT. См. [LICENSE](LICENSE).


## Gameplay polish and stability

- Guard creation now runs from the regular server entity tick, not inside the entity-join callback used during chunk loading. Spawn columns are checked for already-loaded chunks before the heightmap is queried.
- When a zombie is detected within the village alarm radius, one designated guard rings the nearest loaded village bell once and pursues that zombie. Other guards do not rally at the bell; they continue engaging nearby monsters. Village alarm cooldown: five real-time minutes while the world is running; responder pursuit timeout: one real-time minute.
- Villagers now react to reputation bands: below 30 they complain, insult the player and may call for guards; above 70 they greet and praise the player. Ambient speech is generally neutral at 30–70, but direct "How are you?" replies can remain dismissive up to 35 based on personal trust. Individual residents use varied lines with a per-player cooldown.
- Harming a village villager as a player removes 5 reputation per damaging hit and worsens that villager's personal memory. Two attacks against villagers in the same village within 15 seconds dispatch the village guard when guards are enabled.
- Guard movement paths refresh at a controlled interval, and zombie response targets are limited to a 64-block chase radius to avoid long cross-chunk path requests.
- Emeralds are accepted as a universal gift from every villager profession. Profession-themed gifts are also supported; one item from a tossed stack is processed at a time, with a short cooldown and the daily gift cap still enforced.
- Villagers now visibly react to players with high or low village reputation, and remember players who give gifts or trade successfully.
- The Russian dialogue catalogue now contains **2,627 lines in total**: 2,271 reputation-tiered lines, 266 profession-specific lines and 90 background-conversation lines. There are **2,090 unique phrase strings**. Each reputation tier has 451–458 lines across 21 contexts; personal topics include how the resident feels, free time, family, music, village news, rumours and stories.
- Multi-turn conversations keep the resident in place and facing the player. After each answer, the next choice menu appears after three seconds; the player then has 15 seconds to respond. Old chat buttons are invalidated, and the conversation closes safely on timeout, distance, death or logout.
- Residents can exchange overheard background lines while the player passes, including occasional arguments. Pair and player cooldowns keep the chat from flooding.
- Contextual reactions are triggered by actual gameplay events: placing blocks near residents, giving an accepted gift, completing a trade, stealing/damaging village property, hitting a villager, and killing a monster near residents. Each villager keeps a separate per-player cooldown for each context to prevent chat spam.
- The dialogue resource is validated at load time, and JUnit tests verify the expanded contexts, profession and background lines, conversation timing, and reputation boundaries.
- The HUD and village menu use a darker stone-and-gold Minecraft-style frame, clearer reputation colours, and segmented progress bars.
- Successful trades and gifts use villager particles, sounds, and clearer reputation feedback.


## Guards and theft response (latest)

- Each villager can accept up to **two gifts per Minecraft day**. The limit is tracked per resident, so gifts can be distributed across the village.
- Guards now have explicit attack damage, a faster movement speed and a wider follow range. Melee attacks trigger a weapon swing; archers use stronger arrows and visible bow shots.
- Taking valuable items from a chest near a village is tracked even when no villager can see the player. The village assigns a guard to pursue the thief for up to 90 seconds.
- Valuable items include emeralds, diamonds, gold/iron resources, netherite, enchanted books, totems, elytra, tridents, nether stars, beacons, shulker boxes, music discs and lapis.


## Reputation-scaled contracts and village travel

- Village supply contracts now scale through five difficulty bands: simple (0–29), normal (30–59), hard (60–79), expert (80–89), and legendary (90–100).
- Higher standing unlocks rarer materials, larger deliveries, and shorter deadlines. Positive reputation gains are also reduced to 50% from 80–89 and 25% from 90+, while legendary contracts give smaller rewards. This makes the 90+ hero range a long-term achievement rather than a quick grind.
- The V menu includes a paginated visited-villages directory with each settlement's coordinates, dimension, current reputation, and status. A village is recorded after the player comes within 48 blocks of its center.
- Reaching 100/100 reputation in a visited village unlocks its fast-travel button. The server validates the visit and reputation, checks the destination dimension, searches for a safe landing spot, and applies a short travel cooldown. The network protocol is versioned to prevent old clients from misreading the new travel packet.
- Reputation remains capped at 100, so the fast-travel threshold is 100/100 (not above 100).


## Village life events

The optional village-life event system adds occasional resident requests, public celebrations and rare incidents. Requests include food deliveries, a missing cat, a lost resident, farm supplies and iron golem repairs. Public events include markets, feasts, weddings and winter celebrations in cold biomes. Rare events can involve a caravan, a small fire, pillagers, a missing trader or a lost traveller.

Players receive clickable **Accept** and **Decline** chat choices. Declining has no reputation penalty, and an accepted event can be abandoned without a penalty. Requests and public events use separate long in-game cooldowns. Public celebrations and seasonal events run for loaded settlements independently of player proximity; personal requests and player-facing incidents are offered when a player is nearby.

Commands: `/villageevent status`, `/villageevent deliver`, and `/villageevent abandon`.


## Village Reputation 1.3 — player conversations

- Обычный ПКМ по взрослому жителю начинает разговор вместо автоматического открытия окна торговли.
- Житель останавливается и поворачивается к игроку на время разговора. После каждого ответа беседа продолжается: через 3 секунды появляется новое меню выбора, а на ответ даётся 15 секунд.
- Темы разговора включают знакомство, самочувствие, новости деревни, отдельные слухи, помощь, торговлю, свободное время, семью, музыку и истории; можно закончить беседу или нагрубить.
- Ответ зависит от репутации, профессии и личной памяти жителя. Например, при репутации около 30 вопрос о делах может вызвать холодный ответ; грубость ухудшает личное доверие, дружелюбные ответы постепенно укрепляют его.
- Просьбы о помощи теперь вызываются осознанным выбором игрока, а не случайным двойным нажатием.
- Торговля сохранена как отдельный вариант разговора; Shift + ПКМ по жителю по-прежнему используется для заказов и взаимодействия с мэром.
- Ответы проверяются сервером: житель должен быть жив, загружен, находиться рядом и принадлежать тому же поселению; устаревшие варианты диалога не выполняются.

- Семейные связи теперь учитываются в поведении взрослых жителей: родители могут подходить к своим детям и периодически проявлять заботу, а не игнорировать малышей.

- Публичные ярмарки, пиры, свадьбы и сезонные праздники теперь запускаются по времени поселения, даже если игрок находится далеко. Обрабатываются только загруженные центры деревень.


## Daily routines (1.6 foundation)

- Residents receive a deterministic daily routine state based on Minecraft world time, age group, profession and sociability.
- Adult routine phases cover morning preparation, profession-specific work periods, village meeting time, leisure, returning home and sleep; children have play and sleep periods.
- The schedule is an overlay: vanilla villager Brain behaviour still controls actual job-site work, bed use, panic and navigation. This avoids replacing core Minecraft AI and preserves compatibility with existing worlds.
- The mod's extra family interactions are limited to meeting/leisure and evening home periods; general socializing is limited to meeting/leisure hours.
- Routine state is stored in each villager's persistent entity data, so it requires no new mandatory SavedData fields and old worlds migrate automatically.
- Evening family time uses a larger search radius only for strong family bonds, helping spouses, parents and children find one another without pulling ordinary acquaintances across the village. Siblings are recognized through shared parents, while serious hostility still overrides the family approach behaviour.
- Public village events and the daily economy run during meeting hours; informal resident gatherings run during leisure time instead of interrupting the work period.
- Wheat is treated as a raw ingredient: complete groups of three are processed into bread before daily food consumption, rather than counting raw wheat as ready-to-eat food.
- Masons, fletchers, blacksmiths, leatherworkers, shepherds, librarians and cartographers also produce trade materials; paper and leather are processed into books. Stored food can buffer a shortage, but it no longer hides a long-term production deficit in the village's wellbeing score.
- Guard patrol destinations are selected on loaded, dry surface blocks; repair material searches skip unloaded chunks and only use inventories belonging to the same settlement.
- Villager trade, assault, birth and nearby-monster protection checks now prefer the resident's registered settlement and avoid cross-dimension or cross-village attribution.
- Building restoration is handled by a dedicated VillageRepairManager rather than the main event coordinator.
- Once per Minecraft day, nearby loaded settlements can send a visible named wandering-trader caravan carrying up to two surplus goods. Stock is removed at departure and credited on arrival; source reserves and destination demand are respected. If the route expires or the trader is killed, cargo is returned to the source settlement. Dispatch day and active route ID/expiry are persisted to prevent duplicate caravans after restarts or chunk unloads.

## Living village simulation (1.5)

- Daily food production uses the saved profession roster: farmers produce bread and wheat, high-diligence farms add vegetables, fishermen add fish, and butchers add meat. Production is capped by settlement population and each stock item is capped.
- Daily consumption scales with population; shortages lower food, wealth and wellbeing, while stable surplus improves food security.
- Food trade prices respond to actual stored supply: scarce goods cost more and abundant goods become cheaper, alongside reputation and village condition.
- Family gatherings invite a recorded parent to accompany a child when that parent is loaded nearby. Married residents seek each other out, share occasional affectionate moments and gradually strengthen their bond.
- When a spouse dies or is no longer registered in the settlement, the surviving partner's stale marriage link is cleared. A later wedding can form a new partnership. Unloaded chunks alone do not trigger widowhood.
- Social interactions and rumor propagation are restricted to residents of the same settlement, preventing accidental cross-village relationships.
