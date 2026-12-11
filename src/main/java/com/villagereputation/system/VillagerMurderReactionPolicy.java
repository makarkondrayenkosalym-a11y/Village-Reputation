package com.villagereputation.system;

/** Reputation-aware lines used by villagers who witnessed a resident being killed. */
public final class VillagerMurderReactionPolicy {
    private static final String[] TRUSTED = {
            "Это... это была случайность? Ты ведь не хотел его убивать...",
            "Ты столько раз помогал нам. Скажи, что это не было намеренно!",
            "Пожалуйста, не подходи... Я всё ещё надеюсь, что ты не хотел этого.",
            "Я думал, тебе можно доверять. Что же ты наделал?"
    };

    private static final String[] UNEASY = {
            "Не подходи! Ты только что убил нашего соседа!",
            "Стража! Он убил жителя! Держитесь от него подальше!",
            "Убирайся отсюда! Нам страшно рядом с тобой!",
            "Что ты творишь?! Здесь живут люди, а не мишени!"
    };

    private static final String[] HOSTILE = {
            "Убийца! Вон из нашей деревни!",
            "Чудовище! Ты убил нашего соседа!",
            "Не подпускайте его к домам! Он опасен!",
            "Тебе здесь не место, убийца. Убирайся!"
    };

    public static boolean mayBeTreatedAsAccident(int reputationBeforeKilling) {
        return reputationBeforeKilling >= 71;
    }

    public static int tierFor(int reputationBeforeKilling) {
        if (mayBeTreatedAsAccident(reputationBeforeKilling)) return 2;
        return reputationBeforeKilling >= 31 ? 1 : 0;
    }

    public static String reaction(int reputationBeforeKilling, int variant) {
        String[] lines = switch (tierFor(reputationBeforeKilling)) {
            case 2 -> TRUSTED;
            case 1 -> UNEASY;
            default -> HOSTILE;
        };
        return lines[Math.floorMod(variant, lines.length)];
    }

    private VillagerMurderReactionPolicy() {}
}
