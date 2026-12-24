package org.telegram.messenger.foxmes;

import com.google.gson.JsonArray;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;

import java.nio.charset.StandardCharsets;
import java.util.List;

final class FoxMesReportHandlers {

    private FoxMesReportHandlers() {
    }

    static void register(FoxMesTransport transport, FoxMesRuntime runtime) {
        transport.on(TLRPC.TL_messages_report.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_report req = (TLRPC.TL_messages_report) r.request;
            String option = req.option != null ? new String(req.option, StandardCharsets.UTF_8) : "";
            String comment = req.message != null ? req.message : "";
            FoxMesModels.ReportResult result = sendPeerReport(runtime, req.peer, req.id, option, null, comment);
            if (result == null) {
                r.fail(400, "PEER_ID_INVALID");
                return;
            }
            r.reply(toTL(result));
        });

        transport.on(TLRPC.TL_messages_reportSpam.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_messages_reportSpam req = (TLRPC.TL_messages_reportSpam) r.request;
            FoxMesModels.ReportResult result = sendPeerReport(runtime, req.peer, null, null, "spam", "");
            r.reply(result != null ? FoxMesHandlers.boolTrue() : new TLRPC.TL_boolFalse());
        });

        transport.on(TL_account.reportPeer.class, FoxMesTransport.Lane.IO, r -> {
            TL_account.reportPeer req = (TL_account.reportPeer) r.request;
            String reason = reasonCode(req.reason);
            String comment = req.message != null ? req.message : "";
            FoxMesModels.ReportResult result = sendPeerReport(runtime, req.peer, null, null, reason, comment);
            r.reply(result != null ? FoxMesHandlers.boolTrue() : new TLRPC.TL_boolFalse());
        });

        transport.on(TLRPC.TL_channels_reportSpam.class, FoxMesTransport.Lane.IO, r -> {
            TLRPC.TL_channels_reportSpam req = (TLRPC.TL_channels_reportSpam) r.request;
            long channelId = req.channel != null ? req.channel.channel_id : 0;
            if (channelId <= 0) {
                r.reply(new TLRPC.TL_boolFalse());
                return;
            }
            FoxMesJson.Body body = reportBody(req.id, null, "spam", "");
            runtime.api.reportChat(channelId, body);
            r.reply(FoxMesHandlers.boolTrue());
        });
    }

    private static FoxMesModels.ReportResult sendPeerReport(
            FoxMesRuntime runtime,
            TLRPC.InputPeer peer,
            List<Integer> messageIds,
            String option,
            String reason,
            String comment) throws Exception {
        if (peer == null) {
            return null;
        }
        FoxMesJson.Body body = reportBody(messageIds, option, reason, comment);
        if (peer instanceof TLRPC.TL_inputPeerChannel || peer instanceof TLRPC.TL_inputPeerChannelFromMessage) {
            long channelId = peer.channel_id;
            if (channelId <= 0) {
                return null;
            }
            return runtime.api.reportChat(channelId, body);
        }
        long userId = FoxMesHandlers.peerUserId(peer, runtime);
        if (userId <= 0) {
            return null;
        }
        long chatId = runtime.chatForPeer(userId);
        if (chatId > 0) {
            return runtime.api.reportChat(chatId, body);
        }
        return runtime.api.reportUser(userId, body);
    }

    private static FoxMesJson.Body reportBody(
            List<Integer> messageIds,
            String option,
            String reason,
            String comment) {
        FoxMesJson.Body body = FoxMesJson.body();
        if (messageIds != null && !messageIds.isEmpty()) {
            JsonArray ids = new JsonArray();
            for (Integer id : messageIds) {
                if (id != null && id > 0) {
                    ids.add(id);
                }
            }
            body.put("messageIds", ids);
        }
        if (option != null) {
            body.put("option", option);
        }
        if (reason != null) {
            body.put("reason", reason);
        }
        if (comment != null) {
            body.put("comment", comment);
        }
        return body;
    }

    private static TLRPC.ReportResult toTL(FoxMesModels.ReportResult dto) {
        String kind = dto != null && dto.kind != null ? dto.kind : "reported";
        if ("choose_option".equals(kind)) {
            TLRPC.TL_reportResultChooseOption out = new TLRPC.TL_reportResultChooseOption();
            out.title = dto.title != null ? dto.title : "";
            for (FoxMesModels.ReportOption item : dto.options()) {
                if (item == null || item.id == null || item.id.isEmpty() || item.text == null || item.text.isEmpty()) {
                    continue;
                }
                TLRPC.TL_messageReportOption opt = new TLRPC.TL_messageReportOption();
                opt.text = item.text;
                opt.option = item.id.getBytes(StandardCharsets.UTF_8);
                out.options.add(opt);
            }
            return out;
        }
        if ("add_comment".equals(kind)) {
            TLRPC.TL_reportResultAddComment out = new TLRPC.TL_reportResultAddComment();
            out.optional = dto.optional;
            if (out.optional) {
                out.flags |= TLObject.FLAG_0;
            }
            out.option = (dto.option != null ? dto.option : "").getBytes(StandardCharsets.UTF_8);
            return out;
        }
        return new TLRPC.TL_reportResultReported();
    }

    private static String reasonCode(TLRPC.ReportReason reason) {
        if (reason instanceof TLRPC.TL_inputReportReasonSpam) {
            return "spam";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonViolence) {
            return "violence";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonPornography) {
            return "pornography";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonChildAbuse) {
            return "child_abuse";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonCopyright) {
            return "copyright";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonFake) {
            return "fake";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonIllegalDrugs) {
            return "illegal_drugs";
        }
        if (reason instanceof TLRPC.TL_inputReportReasonPersonalDetails) {
            return "personal_details";
        }
        return "other";
    }
}
