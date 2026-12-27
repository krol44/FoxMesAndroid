package org.telegram.messenger.foxmes;

import android.text.TextUtils;

import org.telegram.messenger.foxmes.FoxMesModels.PinnedState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class FoxMesPins {

    static final class Change {
        final ArrayList<Integer> added = new ArrayList<>();
        final ArrayList<Integer> removed = new ArrayList<>();
    }

    private static final WeakHashMap<FoxMesStore, Map<Long, Set<Integer>>> cache = new WeakHashMap<>();

    private FoxMesPins() {
    }

    private static Set<Integer> cachedSet(FoxMesStore store, long chatId) {
        Map<Long, Set<Integer>> byChat = cache.get(store);
        if (byChat == null) {
            byChat = new HashMap<>();
            cache.put(store, byChat);
        }
        Set<Integer> ids = byChat.get(chatId);
        if (ids != null) {
            return ids;
        }
        ids = new HashSet<>();
        String saved = store.get("pins_" + chatId);
        if (saved != null) {
            int split = saved.indexOf('|');
            if (split >= 0 && split + 1 < saved.length()) {
                for (String item : saved.substring(split + 1).split(",")) {
                    try {
                        ids.add(Integer.parseInt(item));
                    } catch (NumberFormatException ignore) {
                    }
                }
            }
        }
        byChat.put(chatId, ids);
        return ids;
    }

    static synchronized Change replace(FoxMesStore store, long chatId, PinnedState state) {
        String key = "pins_" + chatId;
        long knownRevision = -1;
        LinkedHashSet<Integer> previous = new LinkedHashSet<>();
        String saved = store.get(key);
        if (saved != null) {
            int split = saved.indexOf('|');
            try {
                knownRevision = Long.parseLong(split < 0 ? saved : saved.substring(0, split));
                if (split >= 0 && split + 1 < saved.length()) {
                    for (String id : saved.substring(split + 1).split(",")) {
                        previous.add(Integer.parseInt(id));
                    }
                }
            } catch (NumberFormatException e) {
                knownRevision = -1;
                previous.clear();
            }
        }
        if (state.pinRevision < knownRevision) {
            return null;
        }
        List<Integer> current = state.messageIds();
        Change change = new Change();
        for (Integer id : previous) {
            if (!current.contains(id)) {
                change.removed.add(id);
            }
        }
        for (Integer id : current) {
            if (!previous.contains(id)) {
                change.added.add(id);
            }
        }
        store.put(key, state.pinRevision + "|" + TextUtils.join(",", current));
        Map<Long, Set<Integer>> byChat = cache.get(store);
        if (byChat == null) {
            byChat = new HashMap<>();
            cache.put(store, byChat);
        }
        byChat.put(chatId, new HashSet<>(current));
        return change;
    }

    static synchronized void markPinned(FoxMesStore store, long chatId, int messageId, boolean pinned) {
        if (store == null || chatId == 0 || messageId <= 0) {
            return;
        }
        Set<Integer> ids = cachedSet(store, chatId);
        if (pinned) {
            ids.add(messageId);
        } else {
            ids.remove(messageId);
        }
    }

    static synchronized void clearChat(FoxMesStore store, long chatId) {
        if (store == null || chatId == 0) {
            return;
        }
        Map<Long, Set<Integer>> byChat = cache.get(store);
        if (byChat != null) {
            byChat.put(chatId, new HashSet<>());
        }
    }

    static synchronized void clearCache(FoxMesStore store) {
        if (store != null) {
            cache.remove(store);
        }
    }

    static synchronized boolean isPinned(FoxMesStore store, long chatId, int messageId) {
        if (store == null || chatId == 0 || messageId <= 0) {
            return false;
        }
        return cachedSet(store, chatId).contains(messageId);
    }

    static boolean isPinned(int account, long dialogId, int messageId) {
        if (messageId <= 0) {
            return false;
        }
        FoxMesRuntime runtime = FoxMesRuntime.getInstance(account);
        long chatId = runtime.chatOfMessage(messageId, dialogId);
        if (chatId == 0 && dialogId < 0) {
            chatId = runtime.chatForPeer(dialogId);
            if (chatId == 0) {
                chatId = -dialogId;
            }
        }
        return chatId != 0 && isPinned(runtime.store(), chatId, messageId);
    }
}
