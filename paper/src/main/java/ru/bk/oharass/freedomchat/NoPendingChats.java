package ru.bk.oharass.freedomchat;

import net.minecraft.network.chat.LastSeenMessagesValidator;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.lang.reflect.Field;
import java.util.logging.Level;
import java.util.logging.Logger;

final class NoPendingChats implements Listener {
    private final Logger logger;
    private final Field lastSeenMessages;
    private final Field lastSeenCount;

    private NoPendingChats(final Logger logger, final Field lastSeenMessages, final Field lastSeenCount) {
        this.logger = logger;
        this.lastSeenMessages = lastSeenMessages;
        this.lastSeenCount = lastSeenCount;
    }

    static NoPendingChats create(final Logger logger) {
        try {
            final Field lastSeenMessages = ServerGamePacketListenerImpl.class.getDeclaredField("lastSeenMessages");
            lastSeenMessages.setAccessible(true);
            final Field lastSeenCount = LastSeenMessagesValidator.class.getDeclaredField("lastSeenCount");
            lastSeenCount.setAccessible(true);
            return new NoPendingChats(logger, lastSeenMessages, lastSeenCount);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            logger.log(Level.SEVERE, "Could not reach the server's chat acknowledgement tracking. Players may still be "
                    + "kicked with \"Too many unacknowledged chat messages\".", ex);
            return null;
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(final PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    void apply(final Player player) {
        final ServerGamePacketListenerImpl connection = ((CraftPlayer) player).getHandle().connection;
        try {
            final LastSeenMessagesValidator current = (LastSeenMessagesValidator) lastSeenMessages.get(connection);
            if (current instanceof NonTrackingValidator) {
                return;
            }
            lastSeenMessages.set(connection, new NonTrackingValidator(lastSeenCount.getInt(current)));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            logger.log(Level.WARNING, "Could not disable chat acknowledgement tracking for " + player.getName(), ex);
        }
    }

    static final class NonTrackingValidator extends LastSeenMessagesValidator {
        NonTrackingValidator(final int lastSeenCount) {
            super(lastSeenCount);
        }

        @Override
        public void addPending(final MessageSignature message) {
        }
    }
}
