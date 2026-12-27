package org.telegram.messenger.foxmes;

import android.widget.Toast;

import androidx.collection.LongSparseArray;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.foxmes.FoxMesModels.Chat;
import org.telegram.messenger.foxmes.FoxMesModels.MessageTTLItem;
import org.telegram.messenger.foxmes.FoxMesModels.MessageTTLUpdated;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_update;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FoxMesHistoryTTL {

    public static final int DEFAULT_MONTH_SECONDS = 30 * 24 * 60 * 60;

    private static final int[] PICKER_MINUTES = new int[]{
            0,
            1,
            5,
            15,
            30,
            60,
            3 * 60,
            6 * 60,
            12 * 60,
            60 * 24,
            2 * 60 * 24,
            3 * 60 * 24,
            4 * 60 * 24,
            5 * 60 * 24,
            6 * 60 * 24,
            7 * 60 * 24,
            2 * 7 * 60 * 24,
            3 * 7 * 60 * 24,
            30 * 60 * 24,
            2 * 30 * 60 * 24,
            3 * 30 * 60 * 24,
            4 * 30 * 60 * 24,
            5 * 30 * 60 * 24,
            6 * 30 * 60 * 24,
            365 * 60 * 24
    };

    private FoxMesHistoryTTL() {
    }

    public static int[] pickerValuesInMinutes() {
        return PICKER_MINUTES.clone();
    }

    public static String formatPickerMinutes(int minutes) {
        if (minutes <= 0) {
            return LocaleController.getString(R.string.AutoDeleteNever);
        }
        if (minutes < 60) {
            return LocaleController.formatPluralString("Minutes", minutes);
        }
        if (minutes < 60 * 24) {
            return LocaleController.formatPluralString("Hours", minutes / 60);
        }
        if (minutes < 7 * 60 * 24) {
            return LocaleController.formatPluralString("Days", minutes / (60 * 24));
        }
        if (minutes < 30 * 60 * 24) {
            return LocaleController.formatPluralString("Weeks", minutes / (7 * 60 * 24));
        }
        if (minutes < 365 * 60 * 24) {
            return LocaleController.formatPluralString("Months", minutes / (30 * 60 * 24));
        }
        return LocaleController.formatPluralString("Years", minutes / (365 * 60 * 24));
    }

    public static String formatTTLString(int ttl) {
        if (ttl < 60) {
            return LocaleController.formatPluralString("Seconds", ttl);
        } else if (ttl < 60 * 60) {
            return LocaleController.formatPluralString("Minutes", ttl / 60);
        } else if (ttl < 60 * 60 * 24) {
            return LocaleController.formatPluralString("Hours", ttl / 60 / 60);
        } else if (ttl < 60 * 60 * 24 * 7) {
            return LocaleController.formatPluralString("Days", ttl / 60 / 60 / 24);
        } else if (ttl < 60 * 60 * 24 * 30) {
            int days = ttl / 60 / 60 / 24;
            if (days % 7 == 0) {
                return LocaleController.formatPluralString("Weeks", days / 7);
            } else {
                return String.format("%s %s", LocaleController.formatPluralString("Weeks", days / 7), LocaleController.formatPluralString("Days", days % 7));
            }
        } else if (ttl < 60 * 60 * 24 * 365) {
            return LocaleController.formatPluralString("Months", Math.max(1, ttl / (60 * 60 * 24 * 30)));
        } else {
            return LocaleController.formatPluralString("Years", Math.max(1, ttl / (60 * 60 * 24 * 365)));
        }
    }

    public static String formatBadgeTime(int value) {
        if (value <= 0) {
            return "";
        }
        if (value < 60) {
            return value + LocaleController.getString(R.string.SecretChatTimerSeconds);
        } else if (value < 60 * 60) {
            return (value / 60) + LocaleController.getString(R.string.SecretChatTimerMinutes);
        } else if (value < 60 * 60 * 24) {
            return (value / 60 / 60) + LocaleController.getString(R.string.SecretChatTimerHours);
        } else if (value < 60 * 60 * 24 * 7) {
            return (value / 60 / 60 / 24) + LocaleController.getString(R.string.SecretChatTimerDays);
        } else if (value < 60 * 60 * 24 * 30) {
            return (value / 60 / 60 / 24 / 7) + LocaleController.getString(R.string.SecretChatTimerWeeks);
        } else if (value < 60 * 60 * 24 * 365) {
            return Math.max(1, value / 60 / 60 / 24 / 30) + LocaleController.getString(R.string.SecretChatTimerMonths);
        } else {
            return Math.max(1, value / 60 / 60 / 24 / 365) + LocaleController.getString(R.string.SecretChatTimerYears);
        }
    }

    public static boolean isProtectedFromAutoDelete(int account, TLRPC.Message message) {
        if (message == null || message.id <= 0) {
            return false;
        }
        if (message.pinned) {
            return true;
        }
        long dialogId = message.dialog_id != 0 ? message.dialog_id : MessageObject.getDialogId(message);
        return FoxMesPins.isPinned(account, dialogId, message.id);
    }

    public static boolean hasActiveMessageTTL(int account, TLRPC.Message message) {
        return message != null && message.ttl_period > 0 && !isProtectedFromAutoDelete(account, message);
    }

    public static ArrayList<Integer> filterAutoDeletable(int account, long dialogId, ArrayList<Integer> mids) {
        if (mids == null || mids.isEmpty()) {
            return new ArrayList<>();
        }
        ArrayList<Integer> filtered = new ArrayList<>(mids.size());
        MessagesController controller = MessagesController.getInstance(account);
        for (int i = 0; i < mids.size(); i++) {
            Integer id = mids.get(i);
            if (id == null) {
                continue;
            }
            if (FoxMesPins.isPinned(account, dialogId, id)) {
                continue;
            }
            MessageObject cached = controller.dialogMessagesByIds.get(id);
            if (cached != null && cached.messageOwner != null && cached.messageOwner.pinned) {
                continue;
            }
            filtered.add(id);
        }
        return filtered;
    }

    public static long resolveChatIdForHistoryTTL(TLRPC.InputPeer peer, FoxMesRuntime runtime) throws IOException {
        if (peer == null || runtime == null) {
            return 0;
        }
        if (peer instanceof TLRPC.TL_inputPeerSelf) {
            return 0;
        }
        if (peer instanceof TLRPC.TL_inputPeerUser) {
            long userId = peer.user_id;
            if (userId <= 0 || userId == runtime.selfId()) {
                return 0;
            }
            return runtime.ensureChatId(userId);
        }
        if (peer instanceof TLRPC.TL_inputPeerChat) {
            long groupId = peer.chat_id;
            if (groupId <= 0) {
                return 0;
            }
            long mapped = runtime.chatForPeer(-groupId);
            return mapped != 0 ? mapped : groupId;
        }
        if (peer instanceof TLRPC.TL_inputPeerChannel) {
            long channelId = peer.channel_id;
            if (channelId <= 0) {
                return 0;
            }
            long mapped = runtime.chatForPeer(-channelId);
            return mapped != 0 ? mapped : channelId;
        }
        return 0;
    }

    public static TLRPC.Peer tlPeerForInputPeer(TLRPC.InputPeer inputPeer, FoxMesRuntime runtime) {
        if (inputPeer instanceof TLRPC.TL_inputPeerChat) {
            TLRPC.TL_peerChat peer = new TLRPC.TL_peerChat();
            peer.chat_id = inputPeer.chat_id;
            return peer;
        }
        if (inputPeer instanceof TLRPC.TL_inputPeerChannel) {
            TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
            peer.channel_id = inputPeer.channel_id;
            return peer;
        }
        long userId = FoxMesHandlers.peerUserId(inputPeer, runtime);
        return FoxMesTL.peer(userId);
    }

    public static TLRPC.Peer tlPeerForChat(Chat chat, long dialogId) {
        if (chat != null && "group".equals(chat.type)) {
            TLRPC.TL_peerChat peer = new TLRPC.TL_peerChat();
            peer.chat_id = dialogId < 0 ? -dialogId : chat.id;
            return peer;
        }
        if (chat != null && "channel".equals(chat.type)) {
            TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
            peer.channel_id = dialogId < 0 ? -dialogId : chat.id;
            return peer;
        }
        if (dialogId < 0) {
            TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
            peer.channel_id = -dialogId;
            return peer;
        }
        return FoxMesTL.peer(dialogId);
    }

    public static long dialogIdForChat(FoxMesRuntime runtime, long chatId) {
        if (runtime == null || chatId == 0) {
            return 0;
        }
        long peer = runtime.peerForChat(chatId);
        if (peer != 0) {
            return peer;
        }
        Chat chat = runtime.chat(chatId);
        if (chat != null && ("group".equals(chat.type) || "channel".equals(chat.type))) {
            return -chat.id;
        }
        return 0;
    }

    public static void setDialogHistoryTTL(int account, long dialogId, int ttl) {
        setDialogHistoryTTL(account, dialogId, ttl, null);
    }

    public static void setDialogHistoryTTL(int account, long dialogId, int ttl, Utilities.Callback2<Boolean, TLRPC.TL_error> done) {
        MessagesController controller = MessagesController.getInstance(account);
        TLRPC.TL_messages_setHistoryTTL req = new TLRPC.TL_messages_setHistoryTTL();
        req.peer = controller.getInputPeer(dialogId);
        req.period = ttl;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
            if (response instanceof TLRPC.Updates) {
                controller.processUpdates((TLRPC.Updates) response, false);
                if (done != null) {
                    AndroidUtilities.runOnUIThread(() -> done.run(true, null));
                }
                return;
            }
            TLRPC.TL_error effectiveError = error;
            if (effectiveError == null) {
                effectiveError = new TLRPC.TL_error();
                effectiveError.code = 400;
                effectiveError.text = "FOXMES_INTERNAL";
            }
            final TLRPC.TL_error finalError = effectiveError;
            AndroidUtilities.runOnUIThread(() -> {
                if (done != null) {
                    done.run(false, finalError);
                } else if (ApplicationLoader.applicationContext != null) {
                    Toast.makeText(
                            ApplicationLoader.applicationContext,
                            FoxMesErrorText.message(finalError.text, finalError.code),
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        });
    }

    static boolean applyMessageTTLUpdated(FoxMesRuntime runtime, MessageTTLUpdated payload, Runnable ack) {
        if (runtime == null || payload == null || payload.chatId == 0) {
            return false;
        }
        long dialogId = dialogIdForChat(runtime, payload.chatId);
        if (dialogId == 0) {
            return false;
        }
        List<MessageTTLItem> items = payload.items();
        if (items.isEmpty()) {
            return false;
        }
        MessagesStorage storage = MessagesStorage.getInstance(runtime.account);
        ArrayList<Integer> clearTaskIds = new ArrayList<>();
        ArrayList<TLRPC.Update> updates = new ArrayList<>();
        for (MessageTTLItem item : items) {
            if (item == null || item.id <= 0) {
                continue;
            }
            boolean pinned = FoxMesPins.isPinned(runtime.store(), payload.chatId, item.id);
            int effectiveTtl = pinned ? 0 : Math.max(0, item.ttlPeriod);
            if (effectiveTtl == 0) {
                clearTaskIds.add(item.id);
            }
            TLRPC.Message stored = storage.getMessage(dialogId, item.id);
            if (stored != null) {
                if (!pinned && stored.pinned && effectiveTtl > 0) {
                    stored.pinned = false;
                }
                if (stored.pinned) {
                    effectiveTtl = 0;
                    if (!clearTaskIds.contains(item.id)) {
                        clearTaskIds.add(item.id);
                    }
                }
                stored.dialog_id = dialogId;
                stored.ttl_period = effectiveTtl;
                stored.flags = TLObject.setFlag(stored.flags, TLObject.FLAG_25, effectiveTtl > 0);
                TL_update.TL_updateEditMessage edit = new TL_update.TL_updateEditMessage();
                edit.message = stored;
                updates.add(edit);
            }
        }
        if (!clearTaskIds.isEmpty()) {
            cancelExpiryTasks(runtime.account, dialogId, clearTaskIds);
            clearCachedMessagesTTL(runtime.account, clearTaskIds);
        }
        if (updates.isEmpty()) {
            return false;
        }
        ArrayList<TLRPC.User> users = dialogId > 0 ? runtime.tlUsers(Collections.singletonList(dialogId)) : new ArrayList<>();
        runtime.updates.dispatch(updates, users, ack);
        return true;
    }

    static void clearTTLForPinnedMessages(FoxMesRuntime runtime, long dialogId, List<Integer> messageIds) {
        if (runtime == null || dialogId == 0 || messageIds == null || messageIds.isEmpty()) {
            return;
        }
        ArrayList<Integer> ids = new ArrayList<>();
        ArrayList<TLRPC.Update> updates = new ArrayList<>();
        MessagesStorage storage = MessagesStorage.getInstance(runtime.account);
        for (Integer id : messageIds) {
            if (id == null || id <= 0) {
                continue;
            }
            ids.add(id);
            TLRPC.Message stored = storage.getMessage(dialogId, id);
            if (stored != null && stored.ttl_period != 0) {
                stored.dialog_id = dialogId;
                stored.ttl_period = 0;
                stored.flags = TLObject.setFlag(stored.flags, TLObject.FLAG_25, false);
                TL_update.TL_updateEditMessage edit = new TL_update.TL_updateEditMessage();
                edit.message = stored;
                updates.add(edit);
            }
        }
        if (!ids.isEmpty()) {
            cancelExpiryTasks(runtime.account, dialogId, ids);
            clearCachedMessagesTTL(runtime.account, ids);
        }
        if (!updates.isEmpty()) {
            ArrayList<TLRPC.User> users = dialogId > 0 ? runtime.tlUsers(Collections.singletonList(dialogId)) : new ArrayList<>();
            runtime.updates.dispatch(updates, users, null);
        }
    }

    private static void cancelExpiryTasks(int account, long dialogId, ArrayList<Integer> ids) {
        LongSparseArray<ArrayList<Integer>> clear = new LongSparseArray<>();
        clear.put(dialogId, new ArrayList<>(ids));
        MessagesController.getInstance(account).getNewDeleteTask(clear, null);
    }

    private static void clearCachedMessagesTTL(int account, List<Integer> ids) {
        final ArrayList<Integer> copy = new ArrayList<>(ids);
        AndroidUtilities.runOnUIThread(() -> {
            MessagesController controller = MessagesController.getInstance(account);
            for (int i = 0; i < copy.size(); i++) {
                MessageObject obj = controller.dialogMessagesByIds.get(copy.get(i));
                if (obj != null && obj.messageOwner != null && obj.messageOwner.ttl_period != 0) {
                    obj.messageOwner.ttl_period = 0;
                    obj.messageOwner.flags = TLObject.setFlag(obj.messageOwner.flags, TLObject.FLAG_25, false);
                }
            }
        });
    }
}
