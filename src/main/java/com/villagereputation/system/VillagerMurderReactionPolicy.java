package com.villagereputation.system;

/** Reputation-aware fear and pleading lines used by villagers who witnessed a resident being killed. */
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

    private static final String[] TRUSTED_PLEAS = {
            "Пожалуйста, не убивай меня! Я думал, тебе можно доверять...",
            "Прошу, остановись! Я ведь всегда считал тебя другом!",
            "Не надо... Я не хочу умирать. Пожалуйста, вспомни, как мы ладили!",
            "Умоляю, оставь меня в живых! Я верю, что ты ещё можешь остановиться!"
    };

    private static final String[] UNEASY_PLEAS = {
            "Пожалуйста, оставь меня в живых! Я ничего тебе не сделал!",
            "Не убивай меня! У меня дома семья, они меня ждут!",
            "Я не хочу умирать! Пожалуйста, просто уйди!",
            "Прошу, пощади меня! Я никому не причиню вреда!"
    };

    private static final String[] HOSTILE_PLEAS = {
            "Не подходи! Не убивай меня! Стража, помогите!",
            "Умоляю, оставь меня в живых! Я отдам тебе всё!",
            "Пожалуйста! Я не хочу быть следующим! Кто-нибудь, помогите!",
            "Не трогай меня! Я никому не расскажу, только пощади!"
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

    public static String pleadingReaction(int reputationBeforeKilling, int variant) {
        String[] lines = switch (tierFor(reputationBeforeKilling)) {
            case 2 -> TRUSTED_PLEAS;
            case 1 -> UNEASY_PLEAS;
            default -> HOSTILE_PLEAS;
        };
        return lines[Math.floorMod(variant, lines.length)];
    }

    public static int pleadingLineCount(int reputationBeforeKilling) {
        return switch (tierFor(reputationBeforeKilling)) {
            case 2 -> TRUSTED_PLEAS.length;
            case 1 -> UNEASY_PLEAS.length;
            default -> HOSTILE_PLEAS.length;
        };
    }

    private VillagerMurderReactionPolicy() {}
}
