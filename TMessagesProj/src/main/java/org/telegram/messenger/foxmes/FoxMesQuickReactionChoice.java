package org.telegram.messenger.foxmes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class FoxMesQuickReactionChoice {
    public static final class Entry {
        public final int id;
        public final String emoji;
        public final int order;
        public final boolean standard;

        public Entry(int id, String emoji, int order) {
            this(id, emoji, order, false);
        }

        public Entry(int id, String emoji, int order, boolean standard) {
            this.id = id;
            this.emoji = FoxMesTL.bareEmoji(emoji);
            this.order = order;
            this.standard = standard;
        }
    }

    public static List<Entry> ordered(List<Entry> catalog) {
        ArrayList<Entry> result = new ArrayList<>();
        for (Entry entry : catalog) {
            if (entry.id > 0 && entry.emoji != null && !entry.emoji.isEmpty()) result.add(entry);
        }
        result.sort(Comparator.comparingInt(entry -> entry.order));
        return result;
    }

    public static String encode(int id) { return "animated_" + id; }

    public static String encode(Entry entry) {
        return entry.standard ? entry.emoji : encode(entry.id);
    }

    public static Long id(String value) {
        if (value == null || !value.startsWith("animated_")) return null;
        try {
            long id = Long.parseLong(value.substring(9));
            return id > 0 && id <= Integer.MAX_VALUE ? id : null;
        } catch (NumberFormatException ignored) { return null; }
    }

    public static String migrate(String saved, List<Entry> catalog) {
        if (saved == null) return null;
        List<Entry> entries = ordered(catalog);
        if (entries.isEmpty()) return saved;
        Long selectedId = id(saved);
        if (selectedId != null) {
            for (Entry entry : entries) {
                if (entry.id == selectedId) return encode(entry);
            }
            return saved;
        }
        String bare = FoxMesTL.bareEmoji(saved);
        for (Entry entry : entries) {
            if (bare.equals(entry.emoji)) return encode(entry);
        }
        return effective(null, catalog);
    }

    public static String effective(String saved, List<Entry> catalog) {
        List<Entry> entries = ordered(catalog);
        Long selectedId = id(saved);
        if (selectedId != null) {
            for (Entry entry : entries) if (entry.id == selectedId) return encode(entry);
            return encode(selectedId.intValue());
        } else if (saved != null && !saved.isEmpty()) {
            String bare = FoxMesTL.bareEmoji(saved);
            if (entries.isEmpty() && !bare.isEmpty()) return bare;
            for (Entry entry : entries) if (bare.equals(entry.emoji)) return encode(entry);
        }
        for (Entry entry : entries) if ("\uD83D\uDC4D".equals(entry.emoji)) return encode(entry);
        return entries.isEmpty() ? null : encode(entries.get(0));
    }
}
