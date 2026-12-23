package io.github.leogalli.velin.core.platform;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * Spawns and updates the client-visible football and its hit helper.
 *
 * <p>Spawn and remove must run on the region that owns the ball location.
 * Updates publish a snapshot and then schedule display mutations on the
 * display and interaction entity schedulers.
 */
public interface BallRenderer {

    /**
     * Spawns a non-persistent ball visual at {@code location}.
     *
     * @param location ball centre
     * @param snapshot initial published state
     * @return live display handle
     */
    BallDisplay spawn(Location location, BallSnapshot snapshot);

    /**
     * Moves and rotates an existing display to match {@code snapshot}.
     *
     * @param display live handle
     * @param location world location of the ball centre
     * @param snapshot published ball state
     */
    void update(BallDisplay display, Location location, BallSnapshot snapshot);

    /**
     * Removes one display pair.
     *
     * @param display live handle
     */
    void remove(BallDisplay display);

    /**
     * Removes every display spawned by this renderer.
     */
    void removeAll();

    /**
     * Returns the number of live display pairs.
     *
     * @return live count
     */
    int liveCount();

    /**
     * Server-side entities that make up {@code display}, if this renderer
     * spawned real Bukkit entities. Packet-only renderers return an empty list.
     *
     * @param display live handle
     * @return tracked entities, never {@code null}
     */
    default List<Entity> trackedEntities(BallDisplay display) {
        return List.of();
    }
}
