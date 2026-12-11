package com.villagereputation.system;

/** Small, deterministic rules for displaying and describing the village news chronicle. */
public final class VillageChroniclePolicy {
    public static final int PAGE_SIZE = 4;
    public static final int MAX_ENTRIES = 12;

    public static int pageCount(int entryCount) {
        if (entryCount <= 0) return 0;
        return (Math.min(entryCount, MAX_ENTRIES) + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    public static boolean isValidPage(int page, int entryCount) {
        return page >= 0 && page < pageCount(entryCount);
    }

    public static int startIndex(int page) {
        return Math.max(0, page) * PAGE_SIZE;
    }

    public static int endExclusive(int page, int entryCount) {
        if (!isValidPage(page, entryCount)) return startIndex(page);
        return Math.min(Math.min(entryCount, MAX_ENTRIES), startIndex(page) + PAGE_SIZE);
    }

    /**
     * Supplies useful context for legacy event producers that only provide a
     * headline. Specific events may pass richer details directly to SavedData.
     */
    public static String defaultDetails(String headline) {
        if (headline == null || headline.isBlank()) return "Подробности события не сохранены.";
        String text = headline.toLowerCase(java.util.Locale.ROOT);

        if (containsAny(text, "караван", "торговец прибыл")) {
            return headline + ". В деревню пришли торговцы с товарами; жители могут обмениваться с ними припасами.";
        }
        if (containsAny(text, "ярмарк", "рыноч")) {
            return headline + ". На площади открылись торговые ряды, где жители предлагают свои товары и покупают нужные вещи.";
        }
        if (containsAny(text, "пир", "свадьб", "праздник", "зимн")) {
            return headline + ". Жители собрались вместе на общественное событие; оно помогает соседям общаться и поддерживать отношения.";
        }
        if (containsAny(text, "пожар", "огонь")) {
            return headline + ". Жителям нужно потушить огонь и убедиться, что рядом не осталось тлеющих костров.";
        }
        if (containsAny(text, "зомби", "разбойник", "разбойники", "нападают")) {
            return headline + ". Поселение подняло тревогу: жители ищут укрытие, а стража и защитники должны остановить угрозу.";
        }
        if (containsAny(text, "пропавш", "потерявш", "путешественник")) {
            return headline + ". Жители пытаются найти пропавшего человека или животное и вернуть его в безопасное место.";
        }
        if (containsAny(text, "контракт", "заказ", "попросили игрока найти")) {
            return headline + ". Это деревенская просьба: её можно выполнить, поговорив с жителями и передав нужные предметы или помощь.";
        }
        if (containsAny(text, "голем")) {
            return headline + ". Железный голем помогает охранять поселение; жителям важно поддерживать его в рабочем состоянии.";
        }
        if (containsAny(text, "страж", "лучник")) {
            return headline + ". Защитники поселения следят за безопасностью и помогают жителям во время нападений.";
        }
        if (containsAny(text, "мэром", "мэра")) {
            return headline + ". Мэр представляет поселение, принимает важные решения и помогает координировать жизнь деревни.";
        }
        if (containsAny(text, "ребёнок", "родился")) {
            return headline + ". В семье жителей появился новый ребёнок; родные будут заботиться о нём, пока он растёт.";
        }
        if (containsAny(text, "погиб", "умер", "смерт", "убил")) {
            return headline + ". Эта потеря затронула жителей поселения; соседи могут скорбеть и вспоминать погибшего.";
        }
        if (containsAny(text, "ссор", "поссор")) {
            return headline + ". Между соседями возник спор. Их отношения могут ухудшиться, а другие жители — услышать об этом.";
        }
        if (containsAny(text, "подарок", "помощь", "помог")) {
            return headline + ". Добрые поступки укрепляют отношения жителей и помогают поселению справляться с повседневными делами.";
        }
        if (containsAny(text, "украл", "краж", "вор")) {
            return headline + ". Пропажа вещей ухудшает доверие и безопасность; жители могут сообщить о случившемся страже.";
        }
        if (containsAny(text, "шахтёр", "добычу", "охотник")) {
            return headline + ". Работник принёс результат своей смены, пополнив общие запасы поселения.";
        }
        if (containsAny(text, "поселил", "новые жители", "новый житель")) {
            return headline + ". Население деревни пополнилось, поэтому у поселения стало больше соседей и работников.";
        }
        if (containsAny(text, "строитель", "строительств", "дом", "постро")) {
            return headline + ". Жители расширяют поселение и обустраивают новые места для жизни и работы.";
        }
        if (containsAny(text, "еда", "запас", "фермер", "семена")) {
            return headline + ". Состояние запасов влияет на благополучие деревни; жители стараются пополнить склад и подготовить еду.";
        }
        if (containsAny(text, "торгов", "обмен", "купил", "продал")) {
            return headline + ". Сделка повлияла на отношения и хозяйство поселения; товары и запасы деревни обновляются.";
        }
        return headline + ". Событие сохранено в хронике поселения, и жители могут вспоминать о нём в разговорах.";
    }

    private static boolean containsAny(String text, String... fragments) {
        for (String fragment : fragments) {
            if (text.contains(fragment)) return true;
        }
        return false;
    }

    private VillageChroniclePolicy() {}
}
