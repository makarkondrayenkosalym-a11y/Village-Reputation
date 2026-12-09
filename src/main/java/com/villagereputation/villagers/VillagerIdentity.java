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

    private static final String[] NAMES = {
            "Алексей", "Андрей", "Анна", "Арина", "Борис", "Варвара", "Василий", "Вера",
            "Виктор", "Галина", "Георгий", "Дарья", "Денис", "Ева", "Егор", "Елена",
            "Иван", "Илья", "Ирина", "Кирилл", "Ксения", "Лев", "Лидия", "Максим",
            "Мария", "Марк", "Матвей", "Михаил", "Надежда", "Никита", "Ольга", "Павел",
            "Полина", "Роман", "Светлана", "Семён", "София", "Степан", "Тимофей", "Фёдор",
            "Юлия", "Ярослав", "Агата", "Артём", "Владимир", "Григорий", "Зоя", "Константин",
            "Лариса", "Мирон", "Нина", "Пётр", "Руслан", "Татьяна", "Филипп", "Эмма"
    };

    private static final String[] QUIRKS = {
            "Мне нравятся цветы. Особенно те, что растут у домов.",
            "Я люблю кошек. Они делают деревню уютнее.",
            "По вечерам я иногда смотрю на закат.",
            "Когда есть время, люблю порыбачить.",
            "Собираю красивые камни, если попадаются.",
            "Люблю слушать истории путешественников.",
            "Мне нравится ухаживать за садом.",
            "Стараюсь помогать соседям, когда могу."
    };

    public static void initialize(Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.getBoolean(INITIALIZED)) return;

        Random random = new Random(seed(villager.getUUID()));
        String name = villager.hasCustomName()
                ? villager.getCustomName().getString()
                : NAMES[random.nextInt(NAMES.length)];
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
