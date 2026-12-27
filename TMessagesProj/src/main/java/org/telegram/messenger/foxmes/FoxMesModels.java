package org.telegram.messenger.foxmes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class FoxMesModels {

    private FoxMesModels() {
    }

    static <T> List<T> list(List<T> value) {
        return value != null ? value : Collections.emptyList();
    }

    public static class StickerFavoritesState {
        @SerializedName("sticker_ids") public List<Integer> emojiIds;
        public Long revision;
        public int limit;
        boolean valid() {
            if (revision == null || revision < 0 || limit != FoxMesStickerFavorites.LIMIT || emojiIds == null || emojiIds.size() > limit) return false;
            java.util.HashSet<Integer> ids = new java.util.HashSet<>();
            for (Integer id : emojiIds) if (id == null || id <= 0 || !ids.add(id)) return false;
            return true;
        }
    }

    public static final String CAPABILITY_EPHEMERAL_MEDIA = "ephemeral-media-v1";
    public static final String CAPABILITY_HISTORY_TTL = "history-ttl-v1";

    public static class User {
        public long id;
        public String username;
        @SerializedName("display_name")
        public String displayName;
        @SerializedName("avatar_url")
        public String avatarUrl;
        @SerializedName("avatar_id")
        public String avatarId;
        @SerializedName("current_profile_photo_id") public String currentProfilePhotoId;
        @SerializedName("photos_revision") public Long photosRevision;
        // Present only on payloads built for this account; null means "not stated".
        public Boolean blocked;
        @SerializedName("is_contact") public Boolean isContact;
        @SerializedName("contact_name")
        public String contactName;
        @SerializedName("contact_photo_url")
        public String contactPhotoUrl;
        @SerializedName("original_display_name")
        public String originalDisplayName;
        @SerializedName("contact_note")
        public String contactNote;
        @SerializedName("peer_appearance") public PeerAppearance appearance;
        @SerializedName("registered_at") public String registeredAt;
        public Boolean verified;
        public Boolean premium;
        @SerializedName("verification_revision") public Long verificationRevision;
        @SerializedName("emoji_status") public EmojiStatus emojiStatus;
    }

    public static class StatusAsset {
        public long id;
        public String url;
        @SerializedName("document_id") public long documentId;
        @SerializedName("preview_url") public String previewUrl;
        @SerializedName("mime_type") public String mimeType;
    }
    public static class EmojiStatus { public StatusAsset asset; public Long until; public long revision; }
    public static class StatusCatalog { public List<StatusAsset> items; }

    public static class ChatRequest {
        public String status;
        @SerializedName("requester_id") public long requesterId;
        @SerializedName("recipient_id") public long recipientId;
        public String date;
        @SerializedName("retry_at") public String retryAt;
    }

    public static class ChatRequestResult {
        @SerializedName("chat_id") public long chatId;
        @SerializedName("user_id") public long userId;
        public ChatRequest request;
        public boolean hidden;
    }

    public static class PeerAppearance {
        @SerializedName("name_color_id") public Integer nameColorId;
        @SerializedName("background_emoji_id") public Long backgroundEmojiId;
        @SerializedName("profile_color_id") public Integer profileColorId;
        @SerializedName("profile_background_emoji_id") public Long profileBackgroundEmojiId;
        public long revision;
    }
    public static class ColorOption {
        public int id;
        public List<Integer> light, dark, palette;
        @SerializedName("dark_palette") public List<Integer> darkPalette;
    }
    public static class ColorCatalog { public int hash; public List<ColorOption> colors; }
    public static class BackgroundIcon { public long id, size; public String emoji; @SerializedName("asset_url") public String assetUrl; }
    public static class BackgroundIcons { public int hash; public List<BackgroundIcon> emojis; }
    public static class AppearanceOperation { public String status; public User result; }

    public static class Me extends User {
        public FoxMesFolders.Capabilities folders;
        @SerializedName("event_seq")
        public Long eventSeq;
        public List<String> capabilities;
        @SerializedName("can_disable_auto_delete")
        public Boolean canDisableAutoDelete;

        public List<String> capabilities() {
            return list(capabilities);
        }
    }

    public static class Entity {
        public String type;
        public int offset;
        public int length;
        public String data;
        @SerializedName("emoji_id")
        public Long emojiId;
        @SerializedName("preview_disabled")
        public Boolean previewDisabled;
        @SerializedName("preview_above")
        public Boolean previewAbove;
        @SerializedName("preview_large")
        public Boolean previewLarge;
        @SerializedName("preview_small")
        public Boolean previewSmall;
    }

    public static class Reaction {
        @SerializedName("user_id")
        public long userId;
        @SerializedName("emoji_id")
        public int emojiId;
        public String emoji;
        public Boolean standard;
    }

    public static class EmojiDocument {
        public int id;
        public String emoji;
        public String url;
        public String mime;
        public int width;
        public int height;
        public long size;
        @SerializedName("set_id")
        public int setId;
        @SerializedName("text_color")
        public boolean textColor;

        boolean video() {
            return "video/webm".equals(mime);
        }

        boolean lottie() {
            return "application/x-tgsticker".equals(mime);
        }
    }

    public static class ReactionCatalogItem extends EmojiDocument {
        public int order;
        public boolean standard;
        @SerializedName("appear_animation")
        public EmojiDocument appearAnimation;
        @SerializedName("select_animation")
        public EmojiDocument selectAnimation;
        @SerializedName("center_icon")
        public EmojiDocument centerIcon;
        @SerializedName("around_animation")
        public EmojiDocument aroundAnimation;
    }

    public static class InteractionLink {
        public String emoji;
        public int order;
    }

    public static class InteractionEffect extends EmojiDocument {
        public List<InteractionLink> links;

        public List<InteractionLink> links() {
            return list(links);
        }
    }

    public static class ReactionEffects {
        @SerializedName("by_emoji")
        public Map<String, EmojiDocument> byEmoji;
        public List<EmojiDocument> generic;

        public Map<String, EmojiDocument> byEmoji() {
            return byEmoji != null ? byEmoji : Collections.emptyMap();
        }

        public List<EmojiDocument> generic() {
            return list(generic);
        }
    }

    public static class MessageEffect {
        public long id;
        public String emoji;
        @SerializedName("sticker_kind")
        public String stickerKind;
        public EmojiDocument sticker;
        public EmojiDocument animation;
    }

    public static class AnimatedEmojisCatalog {
        @SerializedName("animated_emojis")
        public List<EmojiDocument> animatedEmojis;
        @SerializedName("interaction_effects")
        public List<InteractionEffect> interactionEffects;
        @SerializedName("reaction_effects")
        public ReactionEffects reactionEffects;
        @SerializedName("message_effects")
        public List<MessageEffect> messageEffects;

        public List<EmojiDocument> animatedEmojis() {
            return list(animatedEmojis);
        }

        public List<InteractionEffect> interactionEffects() {
            return list(interactionEffects);
        }

        public List<MessageEffect> messageEffects() {
            return list(messageEffects);
        }
    }

    public static class EmojiDocuments {
        public List<EmojiDocument> items;
    }

    public static class StickerSet {
        public static final String KIND_EMOJI = "emoji";
        public int id;
        public String kind;
        public String title;
        @SerializedName("short_name")
        public String shortName;
        @SerializedName("status_allowed")
        public boolean statusAllowed;
        @SerializedName("default")
        public boolean isDefault;
        public List<EmojiDocument> items;

        boolean emoji() {
            return KIND_EMOJI.equals(kind);
        }

        public List<EmojiDocument> items() {
            return list(items);
        }
    }

    public static class InstalledStickerSets {
        public List<Integer> emoji;
        public List<Integer> sticker;

        public List<Integer> of(boolean emojiKind) {
            return list(emojiKind ? emoji : sticker);
        }
    }

    public static class StickerSetsState {
        public InstalledStickerSets installed;
        public Long revision;

        boolean valid() {
            return installed != null && revision != null && revision >= 0;
        }
    }

    public static class EmojiGroup {
        public String title;
        public EmojiDocument icon;
        public List<String> emoticons;
    }

    public static class StickerSetsCatalog extends StickerSetsState {
        public List<StickerSet> sets;
        public List<EmojiGroup> groups;

        public List<StickerSet> sets() {
            return list(sets);
        }

        public List<EmojiGroup> groups() {
            return list(groups);
        }
    }

    public static class ReactionCatalog {
        @SerializedName("available_reactions")
        public List<ReactionCatalogItem> availableReactions;
        @SerializedName("max_selected")
        public int maxSelected;
        @SerializedName("top_reactions")
        public List<Integer> topReactions;
        @SerializedName("recent_reactions")
        public List<Integer> recentReactions;

        public List<ReactionCatalogItem> availableReactions() {
            return list(availableReactions);
        }

        public List<Integer> topReactions() {
            return list(topReactions);
        }

        public List<Integer> recentReactions() {
            return list(recentReactions);
        }
    }

    public static class Attachment {
        public long id;
        public String url;
        public String name;
        public String mime;
        public Long size;
        public Integer width;
        public Integer height;
        @SerializedName("as_file")
        public Boolean asFile;
        @SerializedName("poster_url")
        public String posterUrl;
        @SerializedName("file_unique_id")
        public String fileUniqueId;
        @SerializedName("poster_file_unique_id")
        public String posterFileUniqueId;
        public String kind;
        @SerializedName("duration_ms")
        public Long durationMs;
        public String performer;
        public String title;
        public Boolean spoiler;
        public String sha256;
        public String waveform;
    }

    public static class WebPage {
        public String url;
        @SerializedName("display_url")
        public String displayUrl;
        public String type;
        @SerializedName("site_name")
        public String siteName;
        public String title;
        public String description;
        @SerializedName("image_url")
        public String imageUrl;
        @SerializedName("image_width")
        public Integer imageWidth;
        @SerializedName("image_height")
        public Integer imageHeight;
        public Boolean pending;
        public Boolean above;
        public Boolean large;
        public Boolean small;
    }

    public static class ReplyTo {
        @SerializedName("chat_id")
        public Long chatId;
        @SerializedName("author_id")
        public Long authorId;
        @SerializedName("author_name")
        public String authorName;
        public String text;
    }

    public static class ForwardedFrom {
        @SerializedName("message_id")
        public Integer messageId;
        @SerializedName("author_id")
        public Long authorId;
        @SerializedName("author_name")
        public String authorName;
        @SerializedName("source_date")
        public String sourceDate;
    }

    public static class Location {
        public double latitude;
        public double longitude;
        public String title;
        public String address;
    }

    public static class CallInfo {
        public static final String STATE_RINGING = "ringing";
        public static final String STATE_ACTIVE = "active";
        public static final String STATE_MISSED = "missed";
        public static final String STATE_ENDED = "ended";

        @SerializedName("call_id")
        public String callId;
        public Boolean video;
        public String reason;
        public Integer duration;
        public Boolean conference;
        public String state;
        public List<Long> participants;

        public List<Long> participants() {
            return list(participants);
        }
    }

    public static class Ephemeral {
        public static final String MODE_TIMER = "timer";
        public static final String MODE_ONCE = "once";
        public static final String STATE_PENDING = "pending";
        public static final String STATE_OPENED = "opened";
        public static final String STATE_EXPIRED = "expired";

        public String mode;
        @SerializedName("ttl_seconds")
        public Integer ttlSeconds;
        public String state;
        @SerializedName("media_kind")
        public int mediaKind;
        @SerializedName("opened_at")
        public String openedAt;
        @SerializedName("expires_at")
        public String expiresAt;

        public boolean isExpired() {
            return STATE_EXPIRED.equals(state);
        }

        public boolean isOpened() {
            return STATE_OPENED.equals(state);
        }

        public boolean isViewOnce() {
            return MODE_ONCE.equals(mode);
        }
    }

    public static class EphemeralViewed {
        @SerializedName("message_id")
        public int messageId;
        public Ephemeral ephemeral;
    }

    public static class Message {
        public int id;
        @SerializedName("chat_id")
        public long chatId;
        @SerializedName("sender_id")
        public long senderId;
        public String text;
        @SerializedName("client_nonce")
        public String clientNonce;
        @SerializedName("reply_to_id")
        public Integer replyToId;
        @SerializedName("created_at")
        public String createdAt;
        @SerializedName("edited_at")
        public String editedAt;
        public int revision;
        public List<Entity> entities;
        @SerializedName("grouped_id")
        public Long groupedId;
        public List<Attachment> attachments;
        public List<Reaction> reactions;
        @SerializedName("reaction_revision")
        public long reactionRevision;
        public Boolean silent;
        @SerializedName("from_scheduled")
        public Boolean fromScheduled;
        @SerializedName("video_timestamp")
        public Integer videoTimestamp;
        public String delivery;
        @SerializedName("delivered_at")
        public String deliveredAt;
        @SerializedName("read_at")
        public String readAt;
        @SerializedName("web_page")
        public WebPage webPage;
        @SerializedName("reply_to")
        public ReplyTo replyTo;
        @SerializedName("forwarded_from")
        public ForwardedFrom forwardedFrom;
        public Location location;
        public EmojiDocument sticker;
        public CallInfo call;
        public FoxMesChatAppearance.Action action;
        public Ephemeral ephemeral;
        @SerializedName("ttl_period")
        public int ttlPeriod;
        @SerializedName("effect_id")
        public long effectId;

        public String text() {
            return text != null ? text : "";
        }

        public List<Entity> entities() {
            return list(entities);
        }

        public List<Attachment> attachments() {
            return list(attachments);
        }

        public List<Reaction> reactions() {
            return list(reactions);
        }
    }

    public static class Draft {
        public String text;
        @SerializedName("reply_to_id")
        public int replyToId;
        @SerializedName("reply_to_chat_id")
        public Long replyToChatId;
        public long revision;
    }

    public static class ReadState {
        @SerializedName("reader_id")
        public long readerId;
        @SerializedName("read_through_id")
        public int readThroughId;
        @SerializedName("read_at")
        public String readAt;
        @SerializedName("unread_count")
        public int unreadCount;
        @SerializedName("state_revision")
        public long stateRevision;
        @SerializedName("first_unread_id")
        public Integer firstUnreadId;

        // A native history position, separate from the server's human-read watermark.
        public int savedHistoryReadId() {
            return unreadCount > 0 && firstUnreadId != null && firstUnreadId > 0
                    ? Math.max(readThroughId, firstUnreadId - 1) : readThroughId;
        }
    }

    public static class ReceiptState {
        public ReadState inbox;
        public ReadState outbox;
    }

    public static class NotificationSettings {
        @SerializedName("mute_until")
        public long muteUntil;
        @SerializedName("show_previews")
        public Boolean showPreviews;
        @SerializedName("sound_none")
        public boolean soundNone;
        @SerializedName("settings_revision")
        public long settingsRevision;

        public boolean showPreviews() {
            return showPreviews == null || showPreviews;
        }
    }

    public static class NotificationDefaults {
        @SerializedName("mute_until")
        public long muteUntil;
        @SerializedName("sound_none")
        public boolean soundNone;
        @SerializedName("settings_revision")
        public long settingsRevision;
    }

    public static class Chat {
        public long id;
        public String type;
        public String title;
        @SerializedName("member_ids")
        public List<Long> memberIds;
        public List<User> members;
        @SerializedName("owner_id")
        public long ownerId;
        @SerializedName("last_message")
        public Message lastMessage;
        @SerializedName("unread_count")
        public int unreadCount;
        @SerializedName("receipt_state")
        public ReceiptState receiptState;
        public boolean pinned;
        @SerializedName("pinned_rank")
        public long pinnedRank;
        @SerializedName("marked_unread")
        public boolean markedUnread;
        public boolean archived;
        @SerializedName("created_at")
        public String createdAt;
        @SerializedName("updated_at")
        public String updatedAt;
        public Draft draft;
        @SerializedName("is_saved")
        public Boolean isSaved;
        public User peer;
        @SerializedName("notification_settings")
        public NotificationSettings notificationSettings;
        public FoxMesChatAppearance.Appearance appearance;
        public FoxMesChatAppearance.WallpaperState wallpaper;
        @SerializedName("theme_emoticon") public String themeEmoticon;
        @SerializedName("ttl_period")
        public int ttlPeriod;
        @SerializedName("category_id")
        public Integer categoryId;
        public ChatRequest request;

        public List<Long> memberIds() {
            return list(memberIds);
        }

        public List<User> members() {
            return list(members);
        }

        public boolean isSavedChat() {
            return (isSaved != null && isSaved) || "saved".equals(type);
        }

        public boolean isTopicChannel() {
            return categoryId != null && categoryId > 0;
        }
    }

    public static class SetHistoryTTLResult {
        public boolean ok;
        @SerializedName("operation_id")
        public String operationId;
        @SerializedName("chat_id")
        public long chatId;
        @SerializedName("ttl_period")
        public int ttlPeriod;
        public Message message;
    }

    public static class MessageTTLItem {
        public int id;
        @SerializedName("ttl_period")
        public int ttlPeriod;
    }

    public static class MessageTTLUpdated {
        @SerializedName("chat_id")
        public long chatId;
        public List<MessageTTLItem> items;

        public List<MessageTTLItem> items() {
            return list(items);
        }
    }

    public static class MessagesPage {
        public List<Message> items;
        @SerializedName("has_more_before")
        public boolean hasMoreBefore;
        @SerializedName("has_more_after")
        public boolean hasMoreAfter;
        @SerializedName("next_before")
        public int nextBefore;
        @SerializedName("next_after")
        public int nextAfter;
        public Integer total;

        public List<Message> items() {
            return list(items);
        }
    }

    public static class AuthStart {
        public String request;
        @SerializedName("user_code")
        public String userCode;
        @SerializedName("verification_url")
        public String verificationUrl;
        @SerializedName("expires_at")
        public String expiresAt;
        public int interval;
    }

    public static class AuthPoll {
        public String status;
        public Integer interval;
        @SerializedName("access_token")
        public String accessToken;
        @SerializedName("token_type")
        public String tokenType;
        @SerializedName("session_id")
        public Long sessionId;
        @SerializedName("session_secret")
        public String sessionSecret;
        public User user;

        public String sealedToken() {
            byte[] secret = FoxMesSealedCrypto.unb64(sessionSecret);
            if (sessionId == null || sessionId <= 0 || secret == null || secret.length != FoxMesSealedCrypto.KEY_SIZE) {
                return null;
            }
            return FoxMesSealed.Token.encode(sessionId, secret);
        }
    }

    public static class DeleteResult {
        public Boolean ok;
        @SerializedName("deleted_ids")
        public List<Integer> deletedIds;
        @SerializedName("skipped_pinned_ids")
        public List<Integer> skippedPinnedIds;
        @SerializedName("rejected_ids")
        public List<Integer> rejectedIds;
    }

    public static class PinnedState {
        @SerializedName("message_ids")
        public List<Integer> messageIds;
        @SerializedName("top_message_id")
        public int topMessageId;
        @SerializedName("pin_revision")
        public long pinRevision;

        public List<Integer> messageIds() {
            return list(messageIds);
        }
    }

    public static class Reminder {
        public int id;
        @SerializedName("chat_id")
        public long chatId;
        @SerializedName("sender_id")
        public long senderId;
        public String text;
        public List<Entity> entities;
        @SerializedName("reply_to_id")
        public Integer replyToId;
        public List<Attachment> attachments;
        public EmojiDocument sticker;
        @SerializedName("deliver_at")
        public long deliverAt;
        @SerializedName("deliver_when_online")
        public boolean deliverWhenOnline;
        public long revision;
        @SerializedName("grouped_id")
        public Long groupedId;
        public boolean silent;
        @SerializedName("effect_id")
        public long effectId;

        public String text() {
            return text != null ? text : "";
        }

        public List<Entity> entities() {
            return list(entities);
        }

        public List<Attachment> attachments() {
            return list(attachments);
        }
    }

    public static class ReminderList {
        public List<Reminder> items;

        public List<Reminder> items() {
            return list(items);
        }
    }

    public static class Gif {
        public long id;
        public String url;
        @SerializedName("poster_url")
        public String posterUrl;
        public String name;
        public String mime;
        public Long size;
        public Integer width;
        public Integer height;
        public String sha256;
    }

    public static class GifList {
        public List<Gif> items;
        @SerializedName("has_more")
        public boolean hasMore;

        public List<Gif> items() {
            return list(items);
        }
    }

    public static class PresenceList {
        public static class Item {
            public User user;
            public Boolean online;
            @SerializedName("last_seen_at")
            public String lastSeenAt;
        }

        public List<Item> items;

        public List<Item> items() {
            return list(items);
        }
    }

    public static class SearchPage {
        public List<Message> items;
        @SerializedName("has_more")
        public boolean hasMore;
        public int total;
        @SerializedName("next_before")
        public int nextBefore;

        public List<Message> items() {
            return list(items);
        }
    }

    public static class ItemsResult {
        public List<Message> items;
        @SerializedName("grouped_id")
        public Long groupedId;

        public List<Message> items() {
            return list(items);
        }
    }

    public static class CallHistoryItem {
        public long id;
        @SerializedName("peer_id")
        public long peerId;
        public boolean outgoing;
        public Boolean video;
        public String reason;
        public Integer duration;
        @SerializedName("message_id")
        public int messageId;
        public int date;
        public Boolean conference;
        @SerializedName("call_id")
        public Long callId;
        public String state;
        public List<Long> participants;

        public List<Long> participants() {
            return list(participants);
        }
    }

    public static class CallHistory {
        public List<CallHistoryItem> calls;
        public List<User> users;

        public List<CallHistoryItem> calls() {
            return list(calls);
        }

        public List<User> users() {
            return list(users);
        }
    }

    public static class Meet {
        public String url;
    }

    public static class Language {
        public String id;
        public String name;
        @SerializedName("native_name")
        public String nativeName;
        @SerializedName("built_in")
        public boolean builtIn;
        public int version;
    }

    public static class LanguageList {
        public List<Language> items;

        public List<Language> items() {
            return list(items);
        }
    }

    public static class LanguagePack {
        public Language language;
        public Map<String, String> strings;
    }

    public static class UserList {
        public List<User> items;

        public List<User> items() {
            return list(items);
        }
    }

    public static class ChatList {
        public List<Chat> items;

        public List<Chat> items() {
            return list(items);
        }
    }

    public static class Resolved {
        public User user;
        public Chat chat;
        public Boolean member;
    }

    public static class LinkPreview {
        @SerializedName("web_page")
        public WebPage webPage;
    }

    public static class UploadResult {
        public long id;
        public String poster;
    }

    public static class Event {
        public String type;
        public long seq;
        public JsonElement data;

        public JsonObject dataObject() {
            return data != null && data.isJsonObject() ? data.getAsJsonObject() : new JsonObject();
        }
    }

    public static class ReportOption {
        public String id;
        public String text;
    }

    public static class ReportResult {
        public String kind;
        public String title;
        public List<ReportOption> options;
        public String option;
        public boolean optional;

        public List<ReportOption> options() {
            return list(options);
        }
    }

    static <T> ArrayList<T> copy(List<T> value) {
        return new ArrayList<>(list(value));
    }
}
