package io.github.leogalli.velin.platform.legacy.render;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.core.platform.BallDisplay;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.platform.legacy.PacketEventsRuntime;
import io.github.leogalli.velin.platform.legacy.capability.ClientVersionProbe;
import io.github.leogalli.velin.platform.legacy.capability.MinecraftVersion;
import io.github.leogalli.velin.platform.legacy.metadata.LegacyMetadata;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Packet-only armor-stand football and slime hitbox for clients or servers
 * that cannot use {@code ItemDisplay}.
 *
 * <p>Entity ids come from {@link SpigotReflectionUtil#generateEntityId()} so
 * they cannot collide with live server entities. Metadata indices follow the
 * viewer protocol. Each spawn is sent only to players in the ball world.
 */
public final class PacketArmorStandBallRenderer implements BallRenderer {

    private final Map<UUID, LivePacketBall> live = new ConcurrentHashMap<>();

    /**
     * Creates a packet renderer. PacketEvents must already be initialized
     * before {@link #spawn} is called.
     */
    public PacketArmorStandBallRenderer() {
    }

    @Override
    public BallDisplay spawn(org.bukkit.Location location, BallSnapshot snapshot) {
        requirePackets();
        org.bukkit.Location centre = Objects.requireNonNull(location, "location").clone();
        Objects.requireNonNull(snapshot, "snapshot");
        World world = Objects.requireNonNull(centre.getWorld(), "world");
        UUID id = UUID.randomUUID();
        LivePacketBall ball = new LivePacketBall(
                SpigotReflectionUtil.generateEntityId(),
                SpigotReflectionUtil.generateEntityId(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                world,
                centre);
        live.put(id, ball);
        showToWorld(ball);
        return new BallDisplay(id);
    }

    /**
     * Allocates packet entity ids for an existing display handle without
     * sending spawn packets. Used when the server visual is {@code ItemDisplay}
     * and only some viewers need the armor-stand fallback.
     *
     * @param display primary display handle
     * @param location ball centre
     */
    public void spawnOverlay(BallDisplay display, org.bukkit.Location location) {
        requirePackets();
        Objects.requireNonNull(display, "display");
        org.bukkit.Location centre = Objects.requireNonNull(location, "location").clone();
        World world = Objects.requireNonNull(centre.getWorld(), "world");
        live.put(
                display.id(),
                new LivePacketBall(
                        SpigotReflectionUtil.generateEntityId(),
                        SpigotReflectionUtil.generateEntityId(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        world,
                        centre));
    }

    @Override
    public void update(BallDisplay display, org.bukkit.Location location, BallSnapshot snapshot) {
        LivePacketBall ball = live.get(Objects.requireNonNull(display, "display").id());
        if (ball == null) {
            return;
        }
        org.bukkit.Location centre = Objects.requireNonNull(location, "location").clone();
        Objects.requireNonNull(snapshot, "snapshot");
        ball.centre = centre;
        teleportViewers(ball);
    }

    @Override
    public void remove(BallDisplay display) {
        LivePacketBall ball = live.remove(Objects.requireNonNull(display, "display").id());
        if (ball == null) {
            return;
        }
        destroyViewers(ball);
    }

    @Override
    public void removeAll() {
        for (UUID id : List.copyOf(live.keySet())) {
            remove(new BallDisplay(id));
        }
    }

    @Override
    public int liveCount() {
        return live.size();
    }

    /**
     * Spawns every live packet ball for {@code player}.
     *
     * @param player viewer
     */
    public void show(Player player) {
        Objects.requireNonNull(player, "player");
        for (LivePacketBall ball : live.values()) {
            if (sameWorld(player, ball)) {
                spawnFor(player, ball);
            }
        }
    }

    /**
     * Destroys every live packet ball for {@code player}.
     *
     * @param player viewer
     */
    public void hide(Player player) {
        Objects.requireNonNull(player, "player");
        for (LivePacketBall ball : live.values()) {
            destroyFor(player, ball);
        }
    }

    /**
     * Spawns one packet ball for {@code player} if it is still live.
     *
     * @param player viewer
     * @param display live handle
     */
    public void show(Player player, BallDisplay display) {
        LivePacketBall ball = live.get(Objects.requireNonNull(display, "display").id());
        if (ball != null && sameWorld(player, ball)) {
            spawnFor(player, ball);
        }
    }

    /**
     * Destroys one packet ball for {@code player}.
     *
     * @param player viewer
     * @param display live handle
     */
    public void hide(Player player, BallDisplay display) {
        LivePacketBall ball = live.get(Objects.requireNonNull(display, "display").id());
        if (ball != null) {
            destroyFor(player, ball);
        }
    }

    private void showToWorld(LivePacketBall ball) {
        for (Player player : ball.world.getPlayers()) {
            spawnFor(player, ball);
        }
    }

    private void teleportViewers(LivePacketBall ball) {
        Vector3d stand = standPosition(ball.centre);
        Vector3d slime = slimePosition(ball.centre);
        WrapperPlayServerEntityTeleport standTeleport =
                new WrapperPlayServerEntityTeleport(ball.standId, stand, 0.0f, 0.0f, false);
        WrapperPlayServerEntityTeleport slimeTeleport =
                new WrapperPlayServerEntityTeleport(ball.slimeId, slime, 0.0f, 0.0f, false);
        for (Player player : viewers(ball)) {
            send(player, standTeleport);
            send(player, slimeTeleport);
        }
    }

    private void destroyViewers(LivePacketBall ball) {
        WrapperPlayServerDestroyEntities destroy =
                new WrapperPlayServerDestroyEntities(ball.standId, ball.slimeId);
        for (Player player : viewers(ball)) {
            send(player, destroy);
        }
        ball.viewers.clear();
    }

    private void spawnFor(Player player, LivePacketBall ball) {
        MinecraftVersion version = viewerVersion(player);
        Location standLocation = packetLocation(ball.centre, LegacyBallGeometry.standFeetY(ball.centre.getY()));
        Location slimeLocation = packetLocation(ball.centre, LegacyBallGeometry.slimeFeetY(ball.centre.getY()));
        send(player, new WrapperPlayServerSpawnEntity(
                ball.standId, ball.standUuid, EntityTypes.ARMOR_STAND, standLocation, 0.0f, 0, null));
        send(player, new WrapperPlayServerEntityMetadata(ball.standId, standMetadata(version)));
        send(player, new WrapperPlayServerEntityEquipment(
                ball.standId,
                List.of(new Equipment(
                        EquipmentSlot.HELMET,
                        ItemStack.builder().type(ItemTypes.SNOWBALL).amount(1).build()))));
        send(player, new WrapperPlayServerSpawnEntity(
                ball.slimeId, ball.slimeUuid, EntityTypes.SLIME, slimeLocation, 0.0f, 0, null));
        send(player, new WrapperPlayServerEntityMetadata(ball.slimeId, slimeMetadata(version)));
        ball.viewers.add(player.getUniqueId());
    }

    private void destroyFor(Player player, LivePacketBall ball) {
        send(player, new WrapperPlayServerDestroyEntities(ball.standId, ball.slimeId));
        ball.viewers.remove(player.getUniqueId());
    }

    private static List<EntityData<?>> standMetadata(MinecraftVersion version) {
        List<EntityData<?>> metadata = new ArrayList<>();
        metadata.add(new EntityData<>(LegacyMetadata.FLAGS_INDEX, EntityDataTypes.BYTE, LegacyMetadata.INVISIBLE_FLAG));
        metadata.add(new EntityData<>(
                LegacyMetadata.armorStandFlagsIndex(version),
                EntityDataTypes.BYTE,
                (byte) (LegacyMetadata.STAND_SMALL
                        | LegacyMetadata.STAND_NO_BASE_PLATE
                        | LegacyMetadata.STAND_MARKER)));
        return metadata;
    }

    private static List<EntityData<?>> slimeMetadata(MinecraftVersion version) {
        List<EntityData<?>> metadata = new ArrayList<>();
        metadata.add(new EntityData<>(LegacyMetadata.FLAGS_INDEX, EntityDataTypes.BYTE, LegacyMetadata.INVISIBLE_FLAG));
        if (LegacyMetadata.slimeSizeIsByte(version)) {
            metadata.add(new EntityData<>(
                    LegacyMetadata.slimeSizeIndex(version),
                    EntityDataTypes.BYTE,
                    (byte) LegacyBallGeometry.SLIME_SIZE));
        } else {
            metadata.add(new EntityData<>(
                    LegacyMetadata.slimeSizeIndex(version), EntityDataTypes.INT, LegacyBallGeometry.SLIME_SIZE));
        }
        return metadata;
    }

    private static MinecraftVersion viewerVersion(Player player) {
        MinecraftVersion client = ClientVersionProbe.version(player);
        if (client != null) {
            return client;
        }
        try {
            return MinecraftVersion.parse(Bukkit.getMinecraftVersion());
        } catch (IllegalArgumentException | NoSuchMethodError exception) {
            return MinecraftVersion.parse(Bukkit.getBukkitVersion());
        }
    }

    private static Location packetLocation(org.bukkit.Location centre, double y) {
        return new Location(centre.getX(), y, centre.getZ(), 0.0f, 0.0f);
    }

    private static Vector3d standPosition(org.bukkit.Location centre) {
        return new Vector3d(centre.getX(), LegacyBallGeometry.standFeetY(centre.getY()), centre.getZ());
    }

    private static Vector3d slimePosition(org.bukkit.Location centre) {
        return new Vector3d(centre.getX(), LegacyBallGeometry.slimeFeetY(centre.getY()), centre.getZ());
    }

    private static boolean sameWorld(Player player, LivePacketBall ball) {
        return player.getWorld().equals(ball.world);
    }

    private static List<Player> viewers(LivePacketBall ball) {
        List<Player> players = new ArrayList<>();
        for (UUID id : ball.viewers) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                players.add(player);
            }
        }
        return players;
    }

    private static void send(Player player, com.github.retrooper.packetevents.wrapper.PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
    }

    private static void requirePackets() {
        if (!PacketEventsRuntime.active()) {
            throw new IllegalStateException("PacketEvents is not active");
        }
    }

    private static final class LivePacketBall {

        private final int standId;
        private final int slimeId;
        private final UUID standUuid;
        private final UUID slimeUuid;
        private final World world;
        private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
        private org.bukkit.Location centre;

        private LivePacketBall(
                int standId, int slimeId, UUID standUuid, UUID slimeUuid, World world, org.bukkit.Location centre) {
            this.standId = standId;
            this.slimeId = slimeId;
            this.standUuid = standUuid;
            this.slimeUuid = slimeUuid;
            this.world = world;
            this.centre = centre;
        }
    }
}
