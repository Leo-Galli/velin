package io.github.leogalli.velin.platform.legacy.capability;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import io.github.leogalli.velin.platform.legacy.PacketEventsRuntime;
import java.util.Objects;
import org.bukkit.entity.Player;

/**
 * Resolves a player's protocol version through PacketEvents, including
 * ViaVersion clients whose protocol is older than the server.
 */
public final class ClientVersionProbe {

    private ClientVersionProbe() {
    }

    /**
     * Returns the client capability profile for {@code player}.
     *
     * <p>When PacketEvents is inactive the server profile is used so a missing
     * injector cannot advertise a newer client than the server can prove.
     *
     * @param player online player
     * @param serverProfile fallback profile
     * @return client profile
     */
    public static CapabilityProfile profile(Player player, CapabilityProfile serverProfile) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(serverProfile, "serverProfile");
        MinecraftVersion client = version(player);
        if (client == null) {
            return serverProfile;
        }
        return CapabilityProfile.of(CapabilityBand.of(client));
    }

    /**
     * Parses the PacketEvents client release name, or {@code null} when unknown.
     *
     * @param player online player
     * @return client version
     */
    public static MinecraftVersion version(Player player) {
        Objects.requireNonNull(player, "player");
        if (!PacketEventsRuntime.active()) {
            return null;
        }
        ClientVersion clientVersion = PacketEvents.getAPI().getPlayerManager().getClientVersion(player);
        if (clientVersion == null) {
            return null;
        }
        try {
            return MinecraftVersion.parse(clientVersion.getReleaseName());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
