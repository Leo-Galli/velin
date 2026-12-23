package io.github.leogalli.velin.platform.paper;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.core.platform.BallDisplay;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Paper {@code 1.21+} ball renderer using a non-persistent {@link ItemDisplay}
 * visual and a non-persistent {@link Interaction} hit helper.
 *
 * <p>{@code ItemDisplay} has no useful hitbox. The interaction entity is the
 * client targeting aid. Server hit tests still use the true sphere in later
 * control work. Each update teleports with {@code teleportDuration = 1} and
 * interpolates the orientation quaternion over one tick.
 */
public final class PaperBallRenderer implements BallRenderer {

    private static final Display.Brightness FULL_BRIGHTNESS = new Display.Brightness(15, 15);

    private final PlatformScheduler scheduler;
    private final Map<UUID, LiveBall> live = new ConcurrentHashMap<>();

    /**
     * Creates a renderer that schedules entity mutations through {@code scheduler}.
     *
     * @param scheduler platform scheduler
     */
    public PaperBallRenderer(PlatformScheduler scheduler) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public BallDisplay spawn(Location location, BallSnapshot snapshot) {
        Location centre = Objects.requireNonNull(location, "location").clone();
        World world = Objects.requireNonNull(centre.getWorld(), "world");
        Objects.requireNonNull(snapshot, "snapshot");
        UUID id = UUID.randomUUID();
        ItemDisplay display = world.spawn(centre, ItemDisplay.class, entity -> configureDisplay(entity, snapshot));
        Location hitbox = centre.clone();
        hitbox.setY(DisplayMath.interactionY(centre.getY()));
        Interaction interaction = world.spawn(hitbox, Interaction.class, PaperBallRenderer::configureInteraction);
        live.put(id, new LiveBall(display, interaction, identity()));
        return new BallDisplay(id);
    }

    @Override
    public void update(BallDisplay ballDisplay, Location location, BallSnapshot snapshot) {
        LiveBall ball = live.get(Objects.requireNonNull(ballDisplay, "ballDisplay").id());
        if (ball == null) {
            return;
        }
        Location centre = Objects.requireNonNull(location, "location").clone();
        Objects.requireNonNull(snapshot, "snapshot");
        scheduler.runOn(ball.display, () -> applyDisplay(ball, centre, snapshot));
        Location hitbox = centre.clone();
        hitbox.setY(DisplayMath.interactionY(centre.getY()));
        scheduler.runOn(ball.interaction, () -> applyInteraction(ball.interaction, hitbox));
    }

    @Override
    public void remove(BallDisplay ballDisplay) {
        LiveBall ball = live.remove(Objects.requireNonNull(ballDisplay, "ballDisplay").id());
        if (ball == null) {
            return;
        }
        removeEntity(ball.display);
        removeEntity(ball.interaction);
    }

    @Override
    public void removeAll() {
        for (UUID id : live.keySet()) {
            remove(new BallDisplay(id));
        }
    }

    @Override
    public int liveCount() {
        return live.size();
    }

    @Override
    public List<Entity> trackedEntities(BallDisplay ballDisplay) {
        LiveBall ball = live.get(Objects.requireNonNull(ballDisplay, "ballDisplay").id());
        if (ball == null) {
            return List.of();
        }
        return List.of(ball.display, ball.interaction);
    }

    private void applyDisplay(LiveBall ball, Location centre, BallSnapshot snapshot) {
        ItemDisplay display = ball.display;
        if (!display.isValid()) {
            return;
        }
        double[] next = new double[4];
        DisplayMath.orientation(snapshot, next);
        DisplayMath.shortestPath(ball.lastOrientation, next);
        System.arraycopy(next, 0, ball.lastOrientation, 0, 4);
        display.setTeleportDuration(1);
        display.teleport(centre);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(1);
        display.setTransformation(transformation(next));
    }

    private static void applyInteraction(Interaction interaction, Location hitbox) {
        if (!interaction.isValid()) {
            return;
        }
        interaction.teleport(hitbox);
    }

    private void removeEntity(org.bukkit.entity.Entity entity) {
        if (entity == null || !entity.isValid()) {
            return;
        }
        if (Bukkit.isOwnedByCurrentRegion(entity)) {
            entity.remove();
            return;
        }
        scheduler.runOn(entity, () -> {
            if (entity.isValid()) {
                entity.remove();
            }
        });
    }

    private static void configureDisplay(ItemDisplay display, BallSnapshot snapshot) {
        display.setPersistent(false);
        display.setGravity(false);
        display.setInvulnerable(true);
        display.setSilent(true);
        display.setItemStack(ItemStack.of(Material.SNOWBALL));
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        display.setBillboard(Display.Billboard.FIXED);
        display.setBrightness(FULL_BRIGHTNESS);
        display.setTeleportDuration(1);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(1);
        double[] orientation = new double[4];
        DisplayMath.orientation(snapshot, orientation);
        display.setTransformation(transformation(orientation));
    }

    private static void configureInteraction(Interaction interaction) {
        interaction.setPersistent(false);
        interaction.setGravity(false);
        interaction.setInvulnerable(true);
        interaction.setSilent(true);
        interaction.setInteractionWidth(DisplayMath.INTERACTION_SIZE);
        interaction.setInteractionHeight(DisplayMath.INTERACTION_SIZE);
        interaction.setResponsive(true);
    }

    private static Transformation transformation(double[] xyzW) {
        Quaternionf rotation = new Quaternionf(
                (float) xyzW[0], (float) xyzW[1], (float) xyzW[2], (float) xyzW[3]);
        return new Transformation(
                new Vector3f(),
                rotation,
                new Vector3f(DisplayMath.DISPLAY_SCALE, DisplayMath.DISPLAY_SCALE, DisplayMath.DISPLAY_SCALE),
                new Quaternionf());
    }

    private static double[] identity() {
        return new double[] {0.0, 0.0, 0.0, 1.0};
    }

    private static final class LiveBall {

        private final ItemDisplay display;
        private final Interaction interaction;
        private final double[] lastOrientation;

        private LiveBall(ItemDisplay display, Interaction interaction, double[] lastOrientation) {
            this.display = display;
            this.interaction = interaction;
            this.lastOrientation = lastOrientation;
        }
    }
}
