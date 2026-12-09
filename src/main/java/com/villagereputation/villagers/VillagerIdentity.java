package com.villagereputation.villagers;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;

import java.util.Random;
import java.util.UUID;

/**
 * Small, persistent identity for ordinary villagers.
 * Traits are intentionally simple and are revealed through behaviour, not stat screens.
 */
public final class VillagerIdentity {
    private static final String INITIALIZED = "vr_identity_initialized";

    private static final String[] MALE_NAMES = {
            "Алексей", "Андрей", "Борис", "Василий", "Виктор", "Георгий", "Денис", "Егор",
            "Иван", "Илья", "Кирилл", "Лев", "Максим", "Марк", "Матвей", "Михаил",
            "Никита", "Павел", "Роман", "Семён", "Степан", "Тимофей", "Фёдор", "Ярослав",
            "Артём", "Владимир", "Григорий", "Константин", "Мирон", "Пётр", "Руслан", "Филипп",
            "Антон", "Вадим", "Глеб", "Дмитрий", "Захар", "Олег", "Савелий", "Тихон"
    };
    private static final String[] FEMALE_NAMES = {
            "Анна", "Арина", "Варвара", "Вера", "Галина", "Дарья", "Ева", "Елена",
            "Ирина", "Ксения", "Лидия", "Мария", "Надежда", "Ольга", "Полина", "Светлана",
            "София", "Юлия", "Агата", "Зоя", "Лариса", "Нина", "Татьяна", "Эмма",
            "Алиса", "Валерия", "Виктория", "Екатерина", "Любовь", "Милана", "Наталья", "Раиса",
            "Таисия", "Ульяна", "Яна", "Анастасия", "Василиса", "Дарина", "Маргарита", "Ярослава"
    };
    private static final String[] MALE_SURNAMES = {
            "Берёзов", "Лесной", "Речной", "Морозов", "Ветров", "Зорин", "Тихонов", "Сосновский",
            "Мельников", "Каменев", "Рябинин", "Светлов", "Гордеев", "Орлов", "Белов", "Громов",
            "Смирнов", "Крылов", "Луговой", "Романов", "Серебряков", "Кузнецов", "Зайцев", "Миронов",
            "Ершов", "Волков", "Фомин", "Быстров", "Калинин", "Никитин", "Дубровин", "Поляков",
            "Синицын", "Котов", "Фролов", "Лаптев", "Соколов", "Баранов", "Макаров", "Чернов"
    };
    private static final String[] FEMALE_SURNAMES = {
            "Берёзова", "Лесная", "Речная", "Морозова", "Ветрова", "Зорина", "Тихонова", "Сосновская",
            "Мельникова", "Каменева", "Рябинина", "Светлова", "Гордеева", "Орлова", "Белова", "Громова",
            "Смирнова", "Крылова", "Луговая", "Романова", "Серебрякова", "Кузнецова", "Зайцева", "Миронова",
            "Ершова", "Волкова", "Фомина", "Быстрова", "Калинина", "Никитина", "Дубровина", "Полякова",
            "Синицына", "Котова", "Фролова", "Лаптева", "Соколова", "Баранова", "Макарова", "Чернова"
    };

    private static final String[] QUIRKS = {
            "Мне нравятся цветы. Особенно те, что растут у домов.",
            "Я люблю кошек. Они делают деревню уютнее.",
            "По вечерам я иногда смотрю на закат.",
            "Когда есть время, люблю порыбачить.",
            "Собираю красивые камни, если попадаются.",
            "Люблю слушать истории путешественников.",
            "Мне нравится ухаживать за садом.",
            "Стараюсь помогать соседям, когда могу.",
            "У меня есть кот, который считает мою кровать своей.",
            "Я храню старую семейную фотографию.",
            "Моя любимая еда — горячий грибной суп.",
            "Я иногда пою, когда никто не слышит.",
            "Люблю запах дождя после долгой засухи.",
            "У меня дома целая полка с ракушками и камешками.",
            "Мечтаю увидеть море хотя бы один раз.",
            "Я боюсь пауков, хотя никому в этом не признаюсь.",
            "Каждую весну сажаю у дома новые цветы.",
            "По утрам обязательно пью сладкий чай.",
            "Люблю старые песни, которые пела моя бабушка.",
            "Я умею печь яблочные пироги.",
            "В детстве мечтал стать путешественником.",
            "У меня есть любимая скамейка у речного берега.",
            "Я часто разговариваю с животными.",
            "Собираю перья красивых птиц.",
            "По вечерам люблю смотреть на звёзды.",
            "Мой пёс всегда встречает меня у двери.",
            "Я помню почти все деревенские праздники.",
            "Хочу научиться играть на скрипке.",
            "Иногда читаю одну и ту же книгу по нескольку раз.",
            "Я люблю тёплые вечера у камина.",
            "Мой кот боится грозы и прячется под столом.",
            "Стараюсь каждый день сделать кому-нибудь доброе дело."
    };

    public static void initialize(Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.getBoolean(INITIALIZED)) return;

        Random random = new Random(seed(villager.getUUID()));
        boolean femaleName = random.nextBoolean();
        String firstName = femaleName
                ? FEMALE_NAMES[random.nextInt(FEMALE_NAMES.length)]
                : MALE_NAMES[random.nextInt(MALE_NAMES.length)];
        String surname = femaleName
                ? FEMALE_SURNAMES[random.nextInt(FEMALE_SURNAMES.length)]
                : MALE_SURNAMES[random.nextInt(MALE_SURNAMES.length)];
        String name = villager.hasCustomName()
                ? villager.getCustomName().getString()
                : firstName + " " + surname;
        String trait = chooseTrait(villager, random);
        String quirk = QUIRKS[random.nextInt(QUIRKS.length)];

        tag.putString("vr_identity_name", name);
        tag.putString("vr_identity_trait", trait);
        tag.putString("vr_identity_quirk", quirk);
        tag.putBoolean(INITIALIZED, true);

        if (!villager.hasCustomName()) {
            villager.setCustomName(Component.literal(name));
            villager.setCustomNameVisible(false);
        }
    }

    private static String chooseTrait(Villager villager, Random random) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        String[] traits;
        if (profession == VillagerProfession.FARMER) {
            traits = new String[]{"добродушный", "общительный", "спокойный", "деловой", "любознательный"};
        } else if (profession == VillagerProfession.LIBRARIAN
                || profession == VillagerProfession.CARTOGRAPHER) {
            traits = new String[]{"любознательный", "спокойный", "осторожный", "добродушный"};
        } else if (profession == VillagerProfession.WEAPONSMITH
                || profession == VillagerProfession.ARMORER
                || profession == VillagerProfession.TOOLSMITH) {
            traits = new String[]{"деловой", "серьёзный", "ворчливый", "добродушный"};
        } else if (profession == VillagerProfession.CLERIC) {
            traits = new String[]{"спокойный", "добродушный", "осторожный", "любознательный"};
        } else {
            traits = new String[]{"добродушный", "общительный", "любознательный",
                    "спокойный", "ворчливый", "осторожный", "деловой"};
        }
        return traits[random.nextInt(traits.length)];
    }

    private static long seed(UUID id) {
        return id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 23);
    }

    public static String name(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getString("vr_identity_name");
    }

    public static String trait(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getString("vr_identity_trait");
    }

    public static String personalDetail(Villager villager) {
        initialize(villager);
        return villager.getPersistentData().getString("vr_identity_quirk");
    }

    public static double ambientSpeechChance(Villager villager) {
        return switch (trait(villager)) {
            case "общительный" -> 0.42D;
            case "любознательный" -> 0.32D;
            case "добродушный" -> 0.28D;
            case "спокойный" -> 0.14D;
            case "деловой" -> 0.12D;
            case "серьёзный" -> 0.09D;
            case "ворчливый" -> 0.08D;
            case "осторожный" -> 0.06D;
            default -> 0.16D;
        };
    }

    public static long ambientCooldownTicks(Villager villager) {
        return switch (trait(villager)) {
            case "общительный" -> 20L * 28L;
            case "любознательный" -> 20L * 40L;
            case "добродушный" -> 20L * 45L;
            case "спокойный" -> 20L * 75L;
            case "деловой" -> 20L * 85L;
            case "ворчливый" -> 20L * 95L;
            case "серьёзный" -> 20L * 110L;
            case "осторожный" -> 20L * 130L;
            default -> 20L * 60L;
        };
    }

    public static int socialBonus(Villager villager) {
        return switch (trait(villager)) {
            case "общительный" -> 12;
            case "добродушный", "любознательный" -> 6;
            case "ворчливый", "осторожный" -> -8;
            default -> 0;
        };
    }

    private VillagerIdentity() {}
}
