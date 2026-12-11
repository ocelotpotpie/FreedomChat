package ru.bk.oharass.freedomchat;

import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.chat.LastSeenMessagesValidator;
import net.minecraft.network.chat.LastSeenTrackedEntry;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jetbrains.annotations.Nullable;
import ru.bk.oharass.freedomchat.mixins.LastSeenMessagesValidatorAccess;
import ru.bk.oharass.freedomchat.mixins.ServerGamePacketListenerImplAccess;

final class PendingChatAcks {
    private static final String PACKET_HANDLER = "packet_handler";
    private static final AttributeKey<MessageSignature> MISSED_SIGNATURE = AttributeKey.valueOf("freedom_missed_signature");

    PendingChatAcks() {
    }

    void forget(final Channel channel, final @Nullable MessageSignature signature) {
        if (signature == null) {
            return;
        }

        if (!(channel.pipeline().get(PACKET_HANDLER) instanceof Connection connection)) {
            return;
        }

        final PacketListener packetListener = connection.getPacketListener();
        if (!(packetListener instanceof ServerGamePacketListenerImpl listener)) {
            return;
        }

        final LastSeenMessagesValidator validator = ((ServerGamePacketListenerImplAccess) listener).freedomChat$getLastSeenMessages();
        synchronized (validator) {
            final ObjectList<LastSeenTrackedEntry> trackedMessages = ((LastSeenMessagesValidatorAccess) validator).freedomChat$getTrackedMessages();
            final MessageSignature missed = channel.attr(MISSED_SIGNATURE).getAndSet(null);
            if (missed != null) {
                remove(trackedMessages, missed);
            }
            if (!remove(trackedMessages, signature)) {
                channel.attr(MISSED_SIGNATURE).set(signature);
            }
        }
    }

    private static boolean remove(final ObjectList<LastSeenTrackedEntry> trackedMessages, final MessageSignature signature) {
        for (int i = trackedMessages.size() - 1; i >= 0; i--) {
            final LastSeenTrackedEntry entry = trackedMessages.get(i);
            if (entry != null && entry.pending() && signature.equals(entry.signature())) {
                trackedMessages.remove(i);
                return true;
            }
        }
        return false;
    }
}
