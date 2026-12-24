package org.telegram.messenger.foxmes;

import android.content.SharedPreferences;
import org.telegram.messenger.MessagesController;
import java.util.ArrayList;
import java.util.List;

public final class FoxMesQuickReaction {
    private static final String KEY = "reaction_on_double_tap";

    public static List<FoxMesQuickReactionChoice.Entry> catalog(int account) {
        ArrayList<FoxMesQuickReactionChoice.Entry> entries = new ArrayList<>();
        FoxMesModels.ReactionCatalog catalog = FoxMesRuntime.getInstance(account).catalog();
        if (catalog != null) {
            for (FoxMesModels.ReactionCatalogItem item : catalog.availableReactions()) {
                entries.add(new FoxMesQuickReactionChoice.Entry(item.id, item.emoji, item.order, item.standard));
            }
        }
        return FoxMesQuickReactionChoice.ordered(entries);
    }

    public static synchronized String get(int account) {
        SharedPreferences prefs = MessagesController.getEmojiSettings(account);
        List<FoxMesQuickReactionChoice.Entry> catalog = catalog(account);
        String saved = prefs.getString(KEY, null);
        if (!catalog.isEmpty() && saved != null) {
            String migrated = FoxMesQuickReactionChoice.migrate(saved, catalog);
            if (migrated != null && !migrated.equals(saved)) {
                prefs.edit().putString(KEY, migrated).apply();
                saved = migrated;
            }
        }
        String effective = FoxMesQuickReactionChoice.effective(saved, catalog);
        return effective != null ? effective : "";
    }

    public static synchronized void set(int account, String value) {
        List<FoxMesQuickReactionChoice.Entry> catalog = catalog(account);
        String migrated = FoxMesQuickReactionChoice.migrate(value, catalog);
        if (migrated == null || migrated.isEmpty()) return;
        Long id = FoxMesQuickReactionChoice.id(migrated);
        if (id != null) {
            for (FoxMesQuickReactionChoice.Entry entry : catalog) {
                if (entry.id == id) {
                    MessagesController.getEmojiSettings(account).edit().putString(KEY, FoxMesQuickReactionChoice.encode(entry)).apply();
                    return;
                }
            }
            MessagesController.getEmojiSettings(account).edit().putString(KEY, migrated).apply();
            return;
        }
        String bare = FoxMesTL.bareEmoji(migrated);
        if (catalog.isEmpty() && !bare.isEmpty()) {
            MessagesController.getEmojiSettings(account).edit().putString(KEY, bare).apply();
            return;
        }
        for (FoxMesQuickReactionChoice.Entry entry : catalog) {
            if (bare.equals(entry.emoji)) {
                MessagesController.getEmojiSettings(account).edit().putString(KEY, FoxMesQuickReactionChoice.encode(entry)).apply();
                return;
            }
        }
    }
}
