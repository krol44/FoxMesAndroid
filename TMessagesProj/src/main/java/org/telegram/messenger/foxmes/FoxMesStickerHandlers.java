package org.telegram.messenger.foxmes;

import android.text.TextUtils;

import org.telegram.messenger.foxmes.FoxMesModels.AnimatedEmojisCatalog;
import org.telegram.messenger.foxmes.FoxMesModels.EmojiDocument;
import org.telegram.messenger.foxmes.FoxMesModels.EmojiGroup;
import org.telegram.messenger.foxmes.FoxMesModels.InteractionEffect;
import org.telegram.messenger.foxmes.FoxMesModels.InteractionLink;
import org.telegram.messenger.foxmes.FoxMesModels.Language;
import org.telegram.messenger.foxmes.FoxMesModels.LanguagePack;
import org.telegram.messenger.foxmes.FoxMesModels.MessageEffect;
import org.telegram.messenger.foxmes.FoxMesModels.ReactionCatalogItem;
import org.telegram.messenger.foxmes.FoxMesModels.StickerSet;
import org.telegram.messenger.foxmes.FoxMesModels.StickerSetsCatalog;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.Vector;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class FoxMesStickerHandlers {

    private static final int SET_FORMAT = 9;
    private static final int FEATURED_COVERS = 5;

    private static final long STATUSES_SET_ID = 1L << 49;
    private static final long ANIMATED_EMOJI_SET_ID = (1L << 49) + 1;
    private static final long EMOJI_ANIMATIONS_SET_ID = (1L << 49) + 2;
    private static final long GENERIC_ANIMATIONS_SET_ID = (1L << 49) + 3;

    private static final String SHORT_ANIMATED_EMOJI = "AnimatedEmoji";
    private static final String SHORT_EMOJI_ANIMATIONS = "EmojiAnimations";
    private static final String SHORT_GENERIC_ANIMATIONS = "EmojiGenericAnimations";

    private static final String[] KEYCAP_EMOJIS = new String[]{
            "1⃣", "2⃣", "3⃣", "4⃣", "5⃣",
            "6⃣", "7⃣", "8⃣", "9⃣"
    };

    private FoxMesStickerHandlers() {
    }

    static void register(FoxMesTransport transport, FoxMesRuntime runtime) {
        transport.on(TLRPC.TL_messages_getAvailableReactions.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_getAvailableReactions req = (TLRPC.TL_messages_getAvailableReactions) r.request;
            r.reply(availableReactions(runtime, req.hash));
        });
        transport.on(TLRPC.TL_messages_getAvailableEffects.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_getAvailableEffects req = (TLRPC.TL_messages_getAvailableEffects) r.request;
            r.reply(availableEffects(runtime, req.hash));
        });
        transport.on(TLRPC.TL_messages_getTopReactions.class, FoxMesTransport.Lane.IO, r -> {
            FoxMesModels.ReactionCatalog catalog = runtime.ensureCatalog();
            List<Integer> ids = new ArrayList<>(catalog.topReactions());
            if (ids.isEmpty()) {
                for (ReactionCatalogItem item : sortedCatalog(catalog.availableReactions())) {
                    if (ids.size() >= 12) {
                        break;
                    }
                    ids.add(item.id);
                }
            }
            r.reply(reactions(ids, runtime));
        });
        transport.on(TLRPC.TL_messages_getRecentReactions.class, FoxMesTransport.Lane.IO, r -> {
            FoxMesModels.ReactionCatalog catalog = runtime.ensureCatalog();
            r.reply(reactions(catalog.recentReactions(), runtime));
        });
        transport.on(TLRPC.TL_messages_getDefaultTagReactions.class, FoxMesTransport.Lane.INLINE, r -> r.reply(reactions(new ArrayList<>(), runtime)));
        transport.on(TLRPC.TL_messages_getCustomEmojiDocuments.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_getCustomEmojiDocuments req = (TLRPC.TL_messages_getCustomEmojiDocuments) r.request;
            ArrayList<Integer> wanted = new ArrayList<>();
            for (Long id : req.document_id) {
                if (!FoxMesAppearanceHandlers.isIcon(id) && id > 0 && id <= Integer.MAX_VALUE) {
                    wanted.add(id.intValue());
                }
            }
            Map<Integer, EmojiDocument> documents = runtime.emojiDocuments(wanted);
            Vector<TLRPC.Document> result = new Vector<>(TLRPC.Document::TLdeserialize);
            for (Long id : req.document_id) {
                if (FoxMesAppearanceHandlers.isIcon(id)) {
                    result.objects.add(FoxMesAppearanceHandlers.document(runtime, id));
                    continue;
                }
                EmojiDocument item = id > 0 && id <= Integer.MAX_VALUE ? documents.get(id.intValue()) : null;
                if (item != null) {
                    result.objects.add(document(item, false));
                } else {
                    TLRPC.TL_documentEmpty empty = new TLRPC.TL_documentEmpty();
                    empty.id = id;
                    result.objects.add(empty);
                }
            }
            r.reply(result);
        });
        transport.on(TLRPC.TL_messages_getEmojiStickers.class, FoxMesTransport.Lane.IO, r -> r.reply(installedSets(runtime, true)));
        transport.on(TLRPC.TL_messages_getAllStickers.class, FoxMesTransport.Lane.IO, r -> r.reply(installedSets(runtime, false)));
        transport.on(TLRPC.TL_messages_getStickerSet.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_getStickerSet req = (TLRPC.TL_messages_getStickerSet) r.request;
            if (req.stickerset instanceof TLRPC.TL_inputStickerSetEmojiDefaultStatuses) {
                TLRPC.TL_messages_stickerSet set = new TLRPC.TL_messages_stickerSet();
                set.set = new TLRPC.TL_stickerSet();
                set.set.id = STATUSES_SET_ID;
                set.set.emojis = true;
                set.set.title = "Emoji statuses";
                set.set.short_name = "foxmes_statuses";
                for (TLRPC.EmojiStatus status : FoxMesPeerStatusHandlers.statuses(runtime).statuses) {
                    TLRPC.Document document = FoxMesPeerStatusHandlers.document(runtime, org.telegram.messenger.DialogObject.getEmojiStatusDocumentId(status));
                    if (document != null) set.documents.add(document);
                }
                set.set.count = set.documents.size();
                r.reply(set);
                return;
            }
            if (isAnimatedEmojiSet(req.stickerset)) {
                r.reply(animatedEmojiSet(runtime.ensureAnimatedEmojis()));
                return;
            }
            if (isEmojiAnimationsSet(req.stickerset)) {
                r.reply(emojiAnimationsSet(runtime.ensureAnimatedEmojis()));
                return;
            }
            if (isGenericAnimationsSet(req.stickerset)) {
                r.reply(genericAnimationsSet(runtime.ensureAnimatedEmojis()));
                return;
            }
            StickerSetsCatalog catalog = runtime.ensureStickerSets();
            StickerSet source = find(catalog, req.stickerset);
            if (source == null) {
                r.fail(400, "STICKERSET_INVALID");
                return;
            }
            r.reply(fullSet(catalog, source));
        });
        transport.on(TLRPC.TL_messages_getFeaturedStickers.class, FoxMesTransport.Lane.IO, r -> r.reply(featured(runtime, false)));
        transport.on(TLRPC.TL_messages_getFeaturedEmojiStickers.class, FoxMesTransport.Lane.IO, r -> r.reply(featured(runtime, true)));
        transport.on(TLRPC.TL_messages_readFeaturedStickers.class, FoxMesTransport.Lane.INLINE, r -> r.reply(new TLRPC.TL_boolTrue()));
        transport.on(TLRPC.TL_messages_getArchivedStickers.class, FoxMesTransport.Lane.INLINE, r -> r.reply(new TLRPC.TL_messages_archivedStickers()));
        transport.on(TLRPC.TL_messages_installStickerSet.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_installStickerSet req = (TLRPC.TL_messages_installStickerSet) r.request;
            StickerSet source = find(runtime.ensureStickerSets(), req.stickerset);
            if (source == null) {
                r.fail(400, "STICKERSET_INVALID");
                return;
            }
            runtime.setStickerSetInstalled(source.id, !req.archived);
            r.reply(new TLRPC.TL_messages_stickerSetInstallResultSuccess());
        });
        transport.on(TLRPC.TL_messages_uninstallStickerSet.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_uninstallStickerSet req = (TLRPC.TL_messages_uninstallStickerSet) r.request;
            StickerSet source = find(runtime.ensureStickerSets(), req.stickerset);
            if (source == null) {
                r.fail(400, "STICKERSET_INVALID");
                return;
            }
            runtime.setStickerSetInstalled(source.id, false);
            r.reply(new TLRPC.TL_boolTrue());
        });
        transport.on(TLRPC.TL_messages_toggleStickerSets.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_toggleStickerSets req = (TLRPC.TL_messages_toggleStickerSets) r.request;
            StickerSetsCatalog catalog = runtime.ensureStickerSets();
            for (TLRPC.InputStickerSet input : req.stickersets) {
                StickerSet source = find(catalog, input);
                if (source != null) {
                    runtime.setStickerSetInstalled(source.id, req.unarchive);
                }
            }
            r.reply(new TLRPC.TL_boolTrue());
        });
        transport.on(TLRPC.TL_messages_reorderStickerSets.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_reorderStickerSets req = (TLRPC.TL_messages_reorderStickerSets) r.request;
            if (req.masks) {
                r.reply(new TLRPC.TL_boolTrue());
                return;
            }
            runtime.orderStickerSets(req.emojis, req.order);
            r.reply(new TLRPC.TL_boolTrue());
        });
        transport.on(TLRPC.TL_messages_getEmojiGroups.class, FoxMesTransport.Lane.IO, r -> r.reply(groups(runtime)));
        transport.on(TLRPC.TL_messages_getEmojiStatusGroups.class, FoxMesTransport.Lane.IO, r -> r.reply(groups(runtime)));
        transport.on(TLRPC.TL_messages_getEmojiProfilePhotoGroups.class, FoxMesTransport.Lane.IO, r -> r.reply(groups(runtime)));
        transport.on(TLRPC.TL_messages_getEmojiStickerGroups.class, FoxMesTransport.Lane.IO, r -> r.reply(groups(runtime)));
        transport.on(TLRPC.TL_messages_getStickers.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_getStickers req = (TLRPC.TL_messages_getStickers) r.request;
            r.reply(byEmoji(runtime, req.emoticon));
        });
        transport.on(TLRPC.TL_messages_searchStickers.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_searchStickers req = (TLRPC.TL_messages_searchStickers) r.request;
            r.reply(search(runtime, req.emojis, req.q, req.emoticon));
        });
        transport.on(TLRPC.TL_messages_getRecentStickers.class, FoxMesTransport.Lane.INLINE, r -> r.reply(new TLRPC.TL_messages_recentStickers()));
        transport.on(TLRPC.TL_messages_getFavedStickers.class, FoxMesTransport.Lane.IO, r -> runtime.stickerFavorites().load(r));
        transport.on(TLRPC.TL_messages_faveSticker.class, FoxMesTransport.Lane.INLINE, r -> runtime.stickerFavorites().toggle(r));

        transport.on(TLRPC.TL_langpack_getLanguages.class, FoxMesTransport.Lane.IO, r -> {
            Vector<TLRPC.TL_langPackLanguage> result = new Vector<>(TLRPC.TL_langPackLanguage::TLdeserialize);
            for (Language language : runtime.api.languages().items()) {
                result.objects.add(language(language));
            }
            r.reply(result);
        });
        transport.on(TLRPC.TL_langpack_getLanguage.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_langpack_getLanguage req = (TLRPC.TL_langpack_getLanguage) r.request;
            for (Language language : runtime.api.languages().items()) {
                if (language.id.equalsIgnoreCase(req.lang_code)) {
                    r.reply(language(language));
                    return;
                }
            }
            r.fail(400, "LANG_CODE_NOT_SUPPORTED");
        });
        transport.on(TLRPC.TL_langpack_getLangPack.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_langpack_getLangPack req = (TLRPC.TL_langpack_getLangPack) r.request;
            r.reply(difference(runtime, req.lang_code, 0));
        });
        transport.on(TLRPC.TL_langpack_getDifference.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_langpack_getDifference req = (TLRPC.TL_langpack_getDifference) r.request;
            r.reply(difference(runtime, req.lang_code, req.from_version));
        });
    }

    private static boolean isAnimatedEmojiSet(TLRPC.InputStickerSet input) {
        if (input instanceof TLRPC.TL_inputStickerSetAnimatedEmoji) {
            return true;
        }
        if (input instanceof TLRPC.TL_inputStickerSetID && input.id == ANIMATED_EMOJI_SET_ID) {
            return true;
        }
        return input instanceof TLRPC.TL_inputStickerSetShortName
                && SHORT_ANIMATED_EMOJI.equalsIgnoreCase(input.short_name);
    }

    private static boolean isEmojiAnimationsSet(TLRPC.InputStickerSet input) {
        if (input instanceof TLRPC.TL_inputStickerSetID && input.id == EMOJI_ANIMATIONS_SET_ID) {
            return true;
        }
        return input instanceof TLRPC.TL_inputStickerSetShortName
                && SHORT_EMOJI_ANIMATIONS.equalsIgnoreCase(input.short_name);
    }

    private static boolean isGenericAnimationsSet(TLRPC.InputStickerSet input) {
        if (input instanceof TLRPC.TL_inputStickerSetEmojiGenericAnimations) {
            return true;
        }
        if (input instanceof TLRPC.TL_inputStickerSetID && input.id == GENERIC_ANIMATIONS_SET_ID) {
            return true;
        }
        return input instanceof TLRPC.TL_inputStickerSetShortName
                && SHORT_GENERIC_ANIMATIONS.equalsIgnoreCase(input.short_name);
    }

    private static TLRPC.messages_AvailableReactions availableReactions(FoxMesRuntime runtime, int requestedHash) throws IOException {
        List<ReactionCatalogItem> sorted = sortedCatalog(runtime.ensureCatalog().availableReactions());
        boolean hasStandard = false;
        for (ReactionCatalogItem item : sorted) {
            if (item.standard) {
                hasStandard = true;
                break;
            }
        }
        AnimatedEmojisCatalog animated = null;
        try {
            animated = runtime.ensureAnimatedEmojis();
        } catch (Exception e) {
            FoxMesLog.w("animated emojis for reactions: " + e.getMessage());
        }
        HashMap<String, EmojiDocument> animatedByEmoji = new HashMap<>();
        if (animated != null) {
            for (EmojiDocument doc : animated.animatedEmojis()) {
                String bare = FoxMesTL.bareEmoji(doc.emoji);
                if (!bare.isEmpty() && !TextUtils.isEmpty(doc.url) && !animatedByEmoji.containsKey(bare)) {
                    animatedByEmoji.put(bare, doc);
                }
            }
        }

        ArrayList<ReactionCatalogItem> activeItems = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        int hash = SET_FORMAT;
        for (ReactionCatalogItem item : sorted) {
            if (hasStandard && !item.standard) {
                continue;
            }
            String bare = FoxMesTL.bareEmoji(item.emoji);
            if (bare.isEmpty() || TextUtils.isEmpty(item.url) || !seen.add(bare)) {
                continue;
            }
            activeItems.add(item);
            hash = hash * 31 + item.id;
            hash = hash * 31 + (item.standard ? 1 : 0);
            hash = hash * 31 + item.url.hashCode();
            hash = hashSlot(hash, item.appearAnimation);
            hash = hashSlot(hash, item.selectAnimation);
            hash = hashSlot(hash, item.centerIcon);
            hash = hashSlot(hash, item.aroundAnimation);
        }

        ArrayList<Map.Entry<String, EmojiDocument>> inactiveEffects = new ArrayList<>();
        if (animated != null && animated.reactionEffects != null) {
            ArrayList<String> keys = new ArrayList<>(animated.reactionEffects.byEmoji().keySet());
            java.util.Collections.sort(keys);
            for (String key : keys) {
                String bare = FoxMesTL.bareEmoji(key);
                EmojiDocument effect = animated.reactionEffects.byEmoji().get(key);
                if (bare.isEmpty() || effect == null || TextUtils.isEmpty(effect.url) || !seen.add(bare)) {
                    continue;
                }
                inactiveEffects.add(new java.util.AbstractMap.SimpleImmutableEntry<>(bare, effect));
                hash = hash * 31 + bare.hashCode();
                hash = hash * 31 + effect.id;
                hash = hash * 31 + effect.url.hashCode();
            }
        }

        if (hash != 0 && requestedHash == hash) {
            return new TLRPC.TL_messages_availableReactionsNotModified();
        }

        TLRPC.TL_messages_availableReactions result = new TLRPC.TL_messages_availableReactions();
        result.hash = hash;
        for (ReactionCatalogItem item : activeItems) {
            String bare = FoxMesTL.bareEmoji(item.emoji);
            TLRPC.TL_availableReaction reaction = new TLRPC.TL_availableReaction();
            reaction.reaction = bare;
            reaction.title = !TextUtils.isEmpty(item.emoji) ? item.emoji : bare;
            if (item.standard) {
                TLRPC.Document appear = slotDocument(item.appearAnimation, item, FoxMesTL.REACTION_APPEAR_BIT, bare);
                TLRPC.Document select = slotDocument(item.selectAnimation, item, FoxMesTL.REACTION_SELECT_BIT, bare);
                TLRPC.Document center = slotDocument(item.centerIcon, item, FoxMesTL.REACTION_CENTER_BIT, bare);
                TLRPC.Document around = slotDocument(item.aroundAnimation, item, FoxMesTL.REACTION_AROUND_BIT, bare);
                reaction.static_icon = center;
                reaction.appear_animation = appear;
                reaction.select_animation = select;
                reaction.activate_animation = select;
                reaction.effect_animation = around;
                reaction.around_animation = around;
                reaction.center_icon = center;
                reaction.flags = TLObject.setFlag(reaction.flags, TLObject.FLAG_1, true);
            } else {
                TLRPC.Document doc = document(item, false);
                reaction.static_icon = doc;
                reaction.appear_animation = doc;
                reaction.select_animation = doc;
                reaction.activate_animation = doc;
                reaction.effect_animation = doc;
            }
            reaction.inactive = false;
            reaction.premium = false;
            result.reactions.add(reaction);
        }

        for (Map.Entry<String, EmojiDocument> entry : inactiveEffects) {
            String bare = entry.getKey();
            EmojiDocument effect = entry.getValue();
            EmojiDocument base = animatedByEmoji.get(bare);
            TLRPC.Document effectDoc = lottieDocument(effect, effect.id | FoxMesTL.EFFECT_BIT, bare, null);
            TLRPC.Document centerDoc = base != null
                    ? lottieDocument(base, base.id | FoxMesTL.ANIMATED_EMOJI_BIT, bare, new TLRPC.TL_inputStickerSetAnimatedEmoji())
                    : effectDoc;
            TLRPC.TL_availableReaction reaction = new TLRPC.TL_availableReaction();
            reaction.reaction = bare;
            reaction.title = bare;
            reaction.static_icon = centerDoc;
            reaction.appear_animation = centerDoc;
            reaction.select_animation = centerDoc;
            reaction.activate_animation = centerDoc;
            reaction.effect_animation = effectDoc;
            reaction.around_animation = effectDoc;
            reaction.center_icon = centerDoc;
            reaction.flags = TLObject.setFlag(reaction.flags, TLObject.FLAG_1, true);
            reaction.inactive = true;
            reaction.premium = false;
            result.reactions.add(reaction);
        }
        return result;
    }

    private static int hashSlot(int hash, EmojiDocument slot) {
        if (slot == null || TextUtils.isEmpty(slot.url)) {
            return hash * 31;
        }
        return hash * 31 + slot.url.hashCode();
    }

    private static TLRPC.Document slotDocument(EmojiDocument slot, EmojiDocument fallback, long bit, String bareEmoji) {
        EmojiDocument source = slot != null && !TextUtils.isEmpty(slot.url) ? slot : fallback;
        int id = source.id > 0 ? source.id : fallback.id;
        return lottieDocument(source, id | bit, bareEmoji, null);
    }

    private static TLRPC.messages_AvailableEffects availableEffects(FoxMesRuntime runtime, int requestedHash) throws IOException {
        AnimatedEmojisCatalog catalog = runtime.ensureAnimatedEmojis();
        int hash = SET_FORMAT;
        ArrayList<TLRPC.TL_availableEffect> effects = new ArrayList<>();
        LinkedHashMap<Long, TLRPC.Document> documents = new LinkedHashMap<>();

        for (MessageEffect item : catalog.messageEffects()) {
            if (item == null || item.id <= 0) {
                continue;
            }
            String bare = FoxMesTL.bareEmoji(item.emoji);
            if (bare.isEmpty()) {
                bare = "✨";
            }
            TLRPC.Document stickerDoc = null;
            if (item.sticker != null && !TextUtils.isEmpty(item.sticker.url)) {
                stickerDoc = effectStickerDocument(item.sticker, item.stickerKind, bare);
            }
            TLRPC.Document animationDoc = null;
            if (item.animation != null && !TextUtils.isEmpty(item.animation.url)) {
                animationDoc = lottieDocument(item.animation, item.animation.id | FoxMesTL.EFFECT_BIT, bare, null);
            }
            if (stickerDoc == null) {
                stickerDoc = animationDoc;
            }
            if (stickerDoc == null) {
                continue;
            }
            TLRPC.TL_availableEffect effect = new TLRPC.TL_availableEffect();
            effect.id = item.id;
            effect.emoticon = bare;
            effect.premium_required = false;
            effect.effect_sticker_id = stickerDoc.id;
            documents.put(stickerDoc.id, stickerDoc);
            if (animationDoc != null) {
                effect.effect_animation_id = animationDoc.id;
                effect.flags = TLObject.setFlag(effect.flags, TLObject.FLAG_1, true);
                documents.put(animationDoc.id, animationDoc);
            }
            effects.add(effect);
            hash = hash * 31 + (int) item.id;
            hash = hash * 31 + bare.hashCode();
            hash = hash * 31 + (int) stickerDoc.id;
            if (animationDoc != null) {
                hash = hash * 31 + (int) animationDoc.id;
            }
        }

        if (hash != 0 && requestedHash == hash) {
            return new TLRPC.TL_messages_availableEffectsNotModified();
        }
        TLRPC.TL_messages_availableEffects result = new TLRPC.TL_messages_availableEffects();
        result.hash = hash;
        result.effects.addAll(effects);
        result.documents.addAll(documents.values());
        return result;
    }

    private static TLRPC.Document effectStickerDocument(EmojiDocument item, String kind, String bareEmoji) {
        if ("emoji".equals(kind)) {
            return document(item, false);
        }
        if ("sticker".equals(kind)) {
            return document(item, true);
        }
        long bit = "animated_emoji".equals(kind) ? FoxMesTL.ANIMATED_EMOJI_BIT : FoxMesTL.EFFECT_BIT;
        TLRPC.InputStickerSet set = "animated_emoji".equals(kind) ? new TLRPC.TL_inputStickerSetAnimatedEmoji() : null;
        return lottieDocument(item, item.id | bit, bareEmoji, set);
    }

    private static TLRPC.TL_messages_stickerSet animatedEmojiSet(AnimatedEmojisCatalog catalog) {
        TLRPC.TL_messages_stickerSet result = new TLRPC.TL_messages_stickerSet();
        result.set = new TLRPC.TL_stickerSet();
        result.set.id = ANIMATED_EMOJI_SET_ID;
        result.set.access_hash = FoxMesTL.accessHash(result.set.id);
        result.set.title = "Animated Emoji";
        result.set.short_name = SHORT_ANIMATED_EMOJI;
        result.set.official = true;
        result.set.emojis = false;

        TLRPC.TL_inputStickerSetAnimatedEmoji inputSet = new TLRPC.TL_inputStickerSetAnimatedEmoji();
        LinkedHashMap<String, ArrayList<Long>> byEmoji = new LinkedHashMap<>();
        int hash = SET_FORMAT;
        for (EmojiDocument item : catalog.animatedEmojis()) {
            if (item == null || item.id <= 0 || TextUtils.isEmpty(item.url)) {
                continue;
            }
            String bare = FoxMesTL.bareEmoji(item.emoji);
            if (bare.isEmpty()) {
                continue;
            }
            TLRPC.Document doc = lottieDocument(item, item.id | FoxMesTL.ANIMATED_EMOJI_BIT, bare, inputSet);
            result.documents.add(doc);
            ArrayList<Long> ids = byEmoji.get(bare);
            if (ids == null) {
                ids = new ArrayList<>();
                byEmoji.put(bare, ids);
            }
            ids.add(doc.id);
            hash = hash * 31 + item.id;
            hash = hash * 31 + item.url.hashCode();
        }
        for (Map.Entry<String, ArrayList<Long>> entry : byEmoji.entrySet()) {
            TLRPC.TL_stickerPack pack = new TLRPC.TL_stickerPack();
            pack.emoticon = entry.getKey();
            pack.documents.addAll(entry.getValue());
            result.packs.add(pack);
        }
        result.set.count = result.documents.size();
        result.set.hash = hash;
        return result;
    }

    private static TLRPC.TL_messages_stickerSet emojiAnimationsSet(AnimatedEmojisCatalog catalog) {
        TLRPC.TL_messages_stickerSet result = new TLRPC.TL_messages_stickerSet();
        result.set = new TLRPC.TL_stickerSet();
        result.set.id = EMOJI_ANIMATIONS_SET_ID;
        result.set.access_hash = FoxMesTL.accessHash(result.set.id);
        result.set.title = "Emoji Animations";
        result.set.short_name = SHORT_EMOJI_ANIMATIONS;
        result.set.official = true;
        result.set.emojis = false;

        TLRPC.TL_inputStickerSetShortName inputSet = new TLRPC.TL_inputStickerSetShortName();
        inputSet.short_name = SHORT_EMOJI_ANIMATIONS;

        LinkedHashMap<Integer, LinkedHashSet<Long>> byOrder = new LinkedHashMap<>();
        LinkedHashMap<String, ArrayList<long[]>> byEmoji = new LinkedHashMap<>();
        int hash = SET_FORMAT;

        for (InteractionEffect item : catalog.interactionEffects()) {
            if (item == null || item.id <= 0 || TextUtils.isEmpty(item.url)) {
                continue;
            }
            String alt = FoxMesTL.bareEmoji(item.emoji);
            TLRPC.Document doc = lottieDocument(item, item.id | FoxMesTL.EFFECT_BIT, alt, inputSet);
            result.documents.add(doc);
            hash = hash * 31 + item.id;
            hash = hash * 31 + item.url.hashCode();

            List<InteractionLink> links = item.links();
            if (links.isEmpty() && !alt.isEmpty()) {
                addInteractionLink(byOrder, byEmoji, alt, 1, doc.id);
            } else {
                for (InteractionLink link : links) {
                    String bare = FoxMesTL.bareEmoji(link != null ? link.emoji : null);
                    if (bare.isEmpty()) {
                        continue;
                    }
                    int order = link.order > 0 ? link.order : 1;
                    addInteractionLink(byOrder, byEmoji, bare, order, doc.id);
                }
            }
        }

        for (int index = 1; index <= KEYCAP_EMOJIS.length; index++) {
            LinkedHashSet<Long> ids = byOrder.get(index);
            if (ids == null || ids.isEmpty()) {
                continue;
            }
            TLRPC.TL_stickerPack pack = new TLRPC.TL_stickerPack();
            pack.emoticon = KEYCAP_EMOJIS[index - 1];
            pack.documents.addAll(ids);
            result.packs.add(pack);
        }

        for (Map.Entry<String, ArrayList<long[]>> entry : byEmoji.entrySet()) {
            ArrayList<long[]> list = entry.getValue();
            list.sort(Comparator.comparingLong(a -> a[0]));
            TLRPC.TL_stickerPack pack = new TLRPC.TL_stickerPack();
            pack.emoticon = entry.getKey();
            LinkedHashSet<Long> unique = new LinkedHashSet<>();
            for (long[] pair : list) {
                unique.add(pair[1]);
            }
            pack.documents.addAll(unique);
            result.packs.add(pack);
        }

        result.set.count = result.documents.size();
        result.set.hash = hash;
        return result;
    }

    private static void addInteractionLink(Map<Integer, LinkedHashSet<Long>> byOrder,
                                           Map<String, ArrayList<long[]>> byEmoji,
                                           String bareEmoji, int order, long docId) {
        if (order >= 1 && order <= KEYCAP_EMOJIS.length) {
            LinkedHashSet<Long> orderSet = byOrder.get(order);
            if (orderSet == null) {
                orderSet = new LinkedHashSet<>();
                byOrder.put(order, orderSet);
            }
            orderSet.add(docId);
        }
        ArrayList<long[]> emojiList = byEmoji.get(bareEmoji);
        if (emojiList == null) {
            emojiList = new ArrayList<>();
            byEmoji.put(bareEmoji, emojiList);
        }
        emojiList.add(new long[]{order, docId});
    }

    private static TLRPC.TL_messages_stickerSet genericAnimationsSet(AnimatedEmojisCatalog catalog) {
        TLRPC.TL_messages_stickerSet result = new TLRPC.TL_messages_stickerSet();
        result.set = new TLRPC.TL_stickerSet();
        result.set.id = GENERIC_ANIMATIONS_SET_ID;
        result.set.access_hash = FoxMesTL.accessHash(result.set.id);
        result.set.title = "Generic Animations";
        result.set.short_name = SHORT_GENERIC_ANIMATIONS;
        result.set.official = true;
        result.set.emojis = false;

        TLRPC.TL_inputStickerSetEmojiGenericAnimations inputSet = new TLRPC.TL_inputStickerSetEmojiGenericAnimations();
        int hash = SET_FORMAT;
        List<EmojiDocument> items = catalog.reactionEffects != null ? catalog.reactionEffects.generic() : java.util.Collections.emptyList();
        for (EmojiDocument item : items) {
            if (item == null || item.id <= 0 || TextUtils.isEmpty(item.url)) {
                continue;
            }
            String bare = FoxMesTL.bareEmoji(item.emoji);
            TLRPC.Document doc = lottieDocument(item, item.id | FoxMesTL.EFFECT_BIT, bare, inputSet);
            result.documents.add(doc);
            if (!bare.isEmpty()) {
                TLRPC.TL_stickerPack pack = new TLRPC.TL_stickerPack();
                pack.emoticon = bare;
                pack.documents.add(doc.id);
                result.packs.add(pack);
            }
            hash = hash * 31 + item.id;
            hash = hash * 31 + item.url.hashCode();
        }
        result.set.count = result.documents.size();
        result.set.hash = hash;
        return result;
    }

    private static List<ReactionCatalogItem> sortedCatalog(List<ReactionCatalogItem> source) {
        ArrayList<ReactionCatalogItem> items = new ArrayList<>(source);
        java.util.Collections.sort(items, (a, b) -> Integer.compare(a.order, b.order));
        return items;
    }

    private static TLRPC.TL_messages_reactions reactions(List<Integer> ids, FoxMesRuntime runtime) {
        TLRPC.TL_messages_reactions result = new TLRPC.TL_messages_reactions();
        result.hash = ids.hashCode() * 31 + SET_FORMAT;
        for (Integer id : ids) {
            if (id == null || id <= 0) {
                continue;
            }
            String standardEmoji = runtime.standardReactionEmoji(id);
            if (!TextUtils.isEmpty(standardEmoji)) {
                result.reactions.add(FoxMesTL.emojiReaction(standardEmoji));
            } else {
                result.reactions.add(FoxMesTL.customEmojiReaction(id));
            }
        }
        return result;
    }

    static long documentId(EmojiDocument item, boolean asSticker) {
        return asSticker ? (item.id | FoxMesTL.STICKER_BIT) : item.id;
    }

    private static TLRPC.Document lottieDocument(EmojiDocument item, long docId, String altEmoji, TLRPC.InputStickerSet set) {
        boolean webm = item.video();
        boolean lottie = item.lottie() || TextUtils.isEmpty(item.mime);
        String mime = webm ? "video/webm" : lottie ? "application/x-tgsticker" : item.mime;
        int width = item.width > 0 ? item.width : 512;
        int height = item.height > 0 ? item.height : 512;
        String url = FoxMesHttp.absolute(item.url);
        FoxMesFileRef ref = new FoxMesFileRef();
        ref.flags = FoxMesFileRef.FLAG_CATALOG;
        ref.url = url;
        ref.mime = mime;
        TLRPC.TL_document document = new TLRPC.TL_document();
        if (!webm && !lottie) {
            ref.posterUrl = url;
            TLRPC.TL_photoSize thumb = new TLRPC.TL_photoSize();
            thumb.type = "m";
            thumb.w = width;
            thumb.h = height;
            document.thumbs.add(thumb);
            document.flags = TLObject.setFlag(document.flags, TLObject.FLAG_0, true);
        }
        document.id = docId;
        document.access_hash = FoxMesTL.accessHash(document.id);
        document.file_reference = ref.encode();
        document.date = FoxMesHandlers.now();
        document.mime_type = mime;
        document.size = item.size;
        document.dc_id = FoxMesTL.DC;
        TLRPC.TL_documentAttributeFilename fileName = new TLRPC.TL_documentAttributeFilename();
        fileName.file_name = "sticker" + (webm ? ".webm" : lottie ? ".tgs" : ".webp");
        document.attributes.add(fileName);
        TLRPC.TL_documentAttributeSticker sticker = new TLRPC.TL_documentAttributeSticker();
        sticker.alt = altEmoji != null ? altEmoji : "";
        sticker.stickerset = set != null ? set : new TLRPC.TL_inputStickerSetEmpty();
        document.attributes.add(sticker);
        if (webm) {
            TLRPC.TL_documentAttributeVideo video = new TLRPC.TL_documentAttributeVideo();
            video.w = width;
            video.h = height;
            video.duration = 3;
            document.attributes.add(video);
        } else {
            TLRPC.TL_documentAttributeImageSize size = new TLRPC.TL_documentAttributeImageSize();
            size.w = width;
            size.h = height;
            document.attributes.add(size);
        }
        return FoxMesTL.normalizeDocument(document);
    }

    static TLRPC.Document document(EmojiDocument item, boolean asSticker) {
        boolean webm = item.video();
        boolean lottie = item.lottie();
        String mime = webm ? "video/webm" : lottie ? "application/x-tgsticker" : "image/webp";
        int width = item.width > 0 ? item.width : (asSticker ? 512 : 100);
        int height = item.height > 0 ? item.height : (asSticker ? 512 : 100);
        String url = FoxMesHttp.absolute(item.url);
        FoxMesFileRef ref = new FoxMesFileRef();
        ref.flags = FoxMesFileRef.FLAG_CATALOG;
        ref.url = url;
        ref.mime = mime;
        TLRPC.TL_document document = new TLRPC.TL_document();
        if (!webm && !lottie) {
            ref.posterUrl = url;
            TLRPC.TL_photoSize thumb = new TLRPC.TL_photoSize();
            thumb.type = "m";
            thumb.w = width;
            thumb.h = height;
            document.thumbs.add(thumb);
            document.flags = TLObject.setFlag(document.flags, TLObject.FLAG_0, true);
        }
        document.id = documentId(item, asSticker);
        document.access_hash = FoxMesTL.accessHash(document.id);
        document.file_reference = ref.encode();
        document.date = FoxMesHandlers.now();
        document.mime_type = mime;
        document.size = item.size;
        document.dc_id = FoxMesTL.DC;
        TLRPC.TL_documentAttributeFilename fileName = new TLRPC.TL_documentAttributeFilename();
        fileName.file_name = (asSticker ? "sticker" : "emoji") + (webm ? ".webm" : lottie ? ".tgs" : ".webp");
        document.attributes.add(fileName);
        TLRPC.InputStickerSet set;
        if (item.setId > 0) {
            TLRPC.TL_inputStickerSetID byId = new TLRPC.TL_inputStickerSetID();
            byId.id = item.setId;
            byId.access_hash = FoxMesTL.accessHash(byId.id);
            set = byId;
        } else {
            set = new TLRPC.TL_inputStickerSetEmpty();
        }
        String alt = FoxMesTL.bareEmoji(item.emoji);
        if (asSticker) {
            TLRPC.TL_documentAttributeSticker sticker = new TLRPC.TL_documentAttributeSticker();
            sticker.alt = alt;
            sticker.stickerset = set;
            document.attributes.add(sticker);
        } else {
            TLRPC.TL_documentAttributeCustomEmoji emoji = new TLRPC.TL_documentAttributeCustomEmoji();
            emoji.alt = alt;
            emoji.stickerset = set;
            emoji.free = true;
            emoji.text_color = item.textColor;
            document.attributes.add(emoji);
        }
        if (webm) {
            TLRPC.TL_documentAttributeVideo video = new TLRPC.TL_documentAttributeVideo();
            video.w = width;
            video.h = height;
            video.duration = 3;
            document.attributes.add(video);
        } else {
            TLRPC.TL_documentAttributeImageSize size = new TLRPC.TL_documentAttributeImageSize();
            size.w = width;
            size.h = height;
            document.attributes.add(size);
        }
        return FoxMesTL.normalizeDocument(document);
    }

    private static TLRPC.TL_stickerSet set(StickerSetsCatalog catalog, StickerSet source) {
        boolean emoji = source.emoji();
        TLRPC.TL_stickerSet set = new TLRPC.TL_stickerSet();
        set.id = source.id;
        set.access_hash = FoxMesTL.accessHash(set.id);
        set.title = TextUtils.isEmpty(source.title) ? "FoxMes" : source.title;
        set.short_name = source.shortName != null ? source.shortName : "";
        set.count = source.items().size();
        int hash = SET_FORMAT;
        for (EmojiDocument item : source.items()) {
            hash = hash * 31 + item.id;
            hash = hash * 31 + (item.url != null ? item.url.hashCode() : 0);
        }
        set.hash = hash;
        set.emojis = emoji;
        set.official = true;
        set.installed = catalog.installed != null && catalog.installed.of(emoji).contains(source.id);
        if (set.installed) {
            set.installed_date = FoxMesHandlers.now();
            set.flags = TLObject.setFlag(set.flags, TLObject.FLAG_0, true);
        }
        if (!source.items().isEmpty()) {
            set.thumb_document_id = documentId(source.items().get(0), !emoji);
            set.flags = TLObject.setFlag(set.flags, TLObject.FLAG_8, true);
        }
        return set;
    }

    private static TLRPC.TL_messages_stickerSet fullSet(StickerSetsCatalog catalog, StickerSet source) {
        boolean emoji = source.emoji();
        TLRPC.TL_messages_stickerSet result = new TLRPC.TL_messages_stickerSet();
        result.set = set(catalog, source);
        for (EmojiDocument item : source.items()) {
            TLRPC.Document document = document(item, !emoji);
            result.documents.add(document);
            TLRPC.TL_stickerPack pack = new TLRPC.TL_stickerPack();
            pack.emoticon = item.emoji != null ? item.emoji : "";
            pack.documents.add(document.id);
            result.packs.add(pack);
        }
        return result;
    }

    private static StickerSet find(StickerSetsCatalog catalog, TLRPC.InputStickerSet input) {
        for (StickerSet source : catalog.sets()) {
            if (input instanceof TLRPC.TL_inputStickerSetID && input.id == source.id
                    || input instanceof TLRPC.TL_inputStickerSetShortName && source.shortName != null && source.shortName.equalsIgnoreCase(input.short_name)) {
                return source;
            }
        }
        return null;
    }

    private static TLRPC.TL_messages_emojiGroups groups(FoxMesRuntime runtime) throws IOException {
        TLRPC.TL_messages_emojiGroups result = new TLRPC.TL_messages_emojiGroups();
        int hash = SET_FORMAT;
        for (EmojiGroup source : runtime.ensureStickerSets().groups()) {
            if (source.icon == null || source.emoticons == null) {
                continue;
            }
            TLRPC.TL_emojiGroup group = new TLRPC.TL_emojiGroup();
            group.title = source.title != null ? source.title : "";
            group.icon_emoji_id = documentId(source.icon, false);
            group.emoticons.addAll(source.emoticons);
            result.groups.add(group);
            hash = hash * 31 + (int) group.icon_emoji_id;
            hash = hash * 31 + group.emoticons.hashCode();
        }
        result.hash = hash;
        return result;
    }

    private static TLRPC.TL_messages_stickers byEmoji(FoxMesRuntime runtime, String emoticon) throws IOException {
        StickerSetsCatalog catalog = runtime.ensureStickerSets();
        String needle = FoxMesTL.bareEmoji(emoticon);
        ArrayList<StickerSet> order = new ArrayList<>();
        if (catalog.installed != null) {
            for (Integer id : catalog.installed.of(false)) {
                for (StickerSet source : catalog.sets()) {
                    if (source.id == id && !source.emoji()) {
                        order.add(source);
                    }
                }
            }
        }
        for (StickerSet source : catalog.sets()) {
            if (!source.emoji() && !order.contains(source)) {
                order.add(source);
            }
        }
        TLRPC.TL_messages_stickers result = new TLRPC.TL_messages_stickers();
        for (StickerSet source : order) {
            for (EmojiDocument item : source.items()) {
                if (!needle.isEmpty() && needle.equals(FoxMesTL.bareEmoji(item.emoji))) {
                    result.stickers.add(document(item, true));
                }
            }
        }
        return result;
    }

    private static TLRPC.TL_messages_foundStickers search(FoxMesRuntime runtime, boolean emoji, String query, String emoticon) throws IOException {
        String haystack = FoxMesTL.bareEmoji((emoticon != null ? emoticon : "") + (query != null ? query : ""));
        String needle = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        TLRPC.TL_messages_foundStickers result = new TLRPC.TL_messages_foundStickers();
        for (StickerSet source : runtime.ensureStickerSets().sets()) {
            if (source.emoji() != emoji) {
                continue;
            }
            boolean byTitle = !needle.isEmpty() && source.title != null && source.title.toLowerCase(Locale.ROOT).contains(needle);
            for (EmojiDocument item : source.items()) {
                String alt = FoxMesTL.bareEmoji(item.emoji);
                if (byTitle || !alt.isEmpty() && haystack.contains(alt)) {
                    result.stickers.add(document(item, !emoji));
                }
            }
        }
        return result;
    }

    private static TLRPC.TL_messages_allStickers installedSets(FoxMesRuntime runtime, boolean emoji) throws IOException {
        StickerSetsCatalog catalog = runtime.ensureStickerSets();
        TLRPC.TL_messages_allStickers result = new TLRPC.TL_messages_allStickers();
        if (catalog.installed != null) {
            for (Integer id : catalog.installed.of(emoji)) {
                for (StickerSet source : catalog.sets()) {
                    if (source.id == id && source.emoji() == emoji) {
                        result.sets.add(set(catalog, source));
                    }
                }
            }
        }
        long hash = SET_FORMAT;
        for (TLRPC.StickerSet set : result.sets) {
            hash = hash * 31 + set.id;
            hash = hash * 31 + set.hash;
        }
        result.hash2 = hash;
        return result;
    }

    private static TLRPC.TL_messages_featuredStickers featured(FoxMesRuntime runtime, boolean emoji) throws IOException {
        StickerSetsCatalog catalog = runtime.ensureStickerSets();
        TLRPC.TL_messages_featuredStickers result = new TLRPC.TL_messages_featuredStickers();
        long hash = SET_FORMAT;
        for (StickerSet source : catalog.sets()) {
            if (source.emoji() != emoji || catalog.installed != null && catalog.installed.of(emoji).contains(source.id)) {
                continue;
            }
            TLRPC.StickerSetCovered covered;
            if (emoji) {
                TLRPC.TL_stickerSetFullCovered full = new TLRPC.TL_stickerSetFullCovered();
                TLRPC.TL_messages_stickerSet set = fullSet(catalog, source);
                full.set = set.set;
                full.packs = set.packs;
                full.documents = set.documents;
                covered = full;
            } else {
                TLRPC.TL_stickerSetMultiCovered multi = new TLRPC.TL_stickerSetMultiCovered();
                multi.set = set(catalog, source);
                for (EmojiDocument item : source.items()) {
                    if (multi.covers.size() >= FEATURED_COVERS) {
                        break;
                    }
                    multi.covers.add(document(item, true));
                }
                covered = multi;
            }
            result.sets.add(covered);
            hash = hash * 31 + source.id;
        }
        result.count = result.sets.size();
        result.hash = hash;
        return result;
    }

    private static TLRPC.TL_langPackLanguage language(Language source) {
        TLRPC.TL_langPackLanguage language = new TLRPC.TL_langPackLanguage();
        language.name = source.name;
        language.native_name = source.nativeName;
        language.lang_code = source.id;
        language.plural_code = source.id;
        language.official = true;
        language.translations_url = "";
        return language;
    }

    private static TLRPC.TL_langPackDifference difference(FoxMesRuntime runtime, String code, int fromVersion) throws IOException {
        LanguagePack pack = runtime.api.language(code);
        TLRPC.TL_langPackDifference result = new TLRPC.TL_langPackDifference();
        result.lang_code = code;
        result.from_version = fromVersion;
        result.version = pack.language != null ? pack.language.version : 0;
        if (pack.strings != null && (fromVersion == 0 || result.version != fromVersion)) {
            for (Map.Entry<String, String> entry : pack.strings.entrySet()) {
                TLRPC.TL_langPackString string = new TLRPC.TL_langPackString();
                string.key = entry.getKey();
                string.value = entry.getValue();
                result.strings.add(string);
            }
        }
        return result;
    }
}
