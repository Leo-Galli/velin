package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.ball.PhysicsPreset;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Mutable working copy of an arena during a setup session.
 *
 * <p>The draft may be incomplete. {@link #toArena(boolean)} succeeds only when
 * every schema-required field can be formed, including automatic markings.
 */
public final class ArenaDraft {

    private final ArenaId id;
    private String displayName;
    private String worldName;
    private final Set<MatchFormat> formats;
    private RulesPreset rulesPreset;
    private PhysicsPreset physicsPreset;
    private SurfaceType surface;
    private ArenaPoint cornerA;
    private ArenaPoint cornerB;
    private Double surfaceY;
    private double yawDegrees;
    private Double storedLength;
    private Double storedWidth;
    private ArenaPoint storedCentre;
    private ArenaPoint negativeZGoalCentre;
    private ArenaPoint positiveZGoalCentre;
    private double goalWidth = ArenaSchema.IFAB_GOAL_WIDTH_M;
    private double goalHeight = ArenaSchema.IFAB_GOAL_HEIGHT_M;
    private double goalDepth = ArenaSchema.DEFAULT_GOAL_DEPTH_M;
    private double postRadius = ArenaSchema.IFAB_POST_RADIUS_M;
    private ArenaPoint centreSpot;
    private ArenaPoint negativeZPenaltyMark;
    private ArenaPoint positiveZPenaltyMark;
    private final Map<TacticalRole, Map<Integer, ArenaPose>> teamA = new EnumMap<>(TacticalRole.class);
    private final Map<TacticalRole, Map<Integer, ArenaPose>> teamB = new EnumMap<>(TacticalRole.class);
    private final Map<Integer, ArenaPose> genericA = new LinkedHashMap<>();
    private final Map<Integer, ArenaPose> genericB = new LinkedHashMap<>();
    private final List<ArenaPose> spectators = new ArrayList<>();
    private ArenaPose lobby;
    private final List<ArenaPose> cameras = new ArrayList<>();
    private boolean wallsEnabled = true;
    private boolean snapshotRestore;
    private int maxSpectators = 8;

    /**
     * Creates an empty draft for a new arena.
     *
     * @param id arena identity
     * @param worldName Bukkit world name
     */
    public ArenaDraft(ArenaId id, String worldName) {
        this.id = id;
        this.displayName = id.value();
        this.worldName = worldName;
        this.formats = EnumSet.of(MatchFormat.FREE_PLAY);
        this.rulesPreset = RulesPreset.ARCADE;
        this.physicsPreset = PhysicsPreset.REALISTIC;
        this.surface = SurfaceType.GRASS;
        this.yawDegrees = 0.0;
    }

    /**
     * Copies a stored arena into a draft.
     *
     * @param arena stored arena
     * @return draft
     */
    public static ArenaDraft from(Arena arena) {
        ArenaDraft draft = new ArenaDraft(arena.id(), arena.worldName());
        draft.displayName = arena.displayName();
        draft.formats.clear();
        draft.formats.addAll(arena.formats());
        draft.rulesPreset = arena.rulesPreset();
        draft.physicsPreset = arena.physicsPreset();
        draft.surface = arena.surface();
        draft.surfaceY = arena.pitch().surfaceY();
        draft.yawDegrees = arena.pitch().yawDegrees();
        draft.storedLength = arena.pitch().lengthMetres();
        draft.storedWidth = arena.pitch().widthMetres();
        draft.storedCentre = arena.pitch().centre();
        LocalFrame frame = new LocalFrame(arena.pitch());
        draft.cornerA = frame.toWorld(new ArenaPoint(-arena.pitch().halfWidth(), 0.0, -arena.pitch().halfLength()));
        draft.cornerB = frame.toWorld(new ArenaPoint(arena.pitch().halfWidth(), 0.0, arena.pitch().halfLength()));
        draft.negativeZGoalCentre = arena.negativeZGoal().centre();
        draft.positiveZGoalCentre = arena.positiveZGoal().centre();
        draft.goalWidth = arena.negativeZGoal().widthMetres();
        draft.goalHeight = arena.negativeZGoal().heightMetres();
        draft.goalDepth = arena.negativeZGoal().depthMetres();
        draft.postRadius = arena.negativeZGoal().postRadiusMetres();
        draft.centreSpot = arena.markings().centreSpot();
        draft.negativeZPenaltyMark = arena.markings().negativeZPenaltyMark();
        draft.positiveZPenaltyMark = arena.markings().positiveZPenaltyMark();
        copyRoles(arena.spawns().teamA(), draft.teamA);
        copyRoles(arena.spawns().teamB(), draft.teamB);
        draft.genericA.putAll(arena.spawns().genericA());
        draft.genericB.putAll(arena.spawns().genericB());
        draft.spectators.addAll(arena.spawns().spectator());
        draft.lobby = arena.spawns().lobby();
        draft.cameras.addAll(arena.celebrationCameras());
        draft.wallsEnabled = arena.wallsEnabled();
        draft.snapshotRestore = arena.snapshotRestore();
        draft.maxSpectators = arena.maxSpectators();
        return draft;
    }

    /**
     * Replaces every mutable field with {@code source}, including nulls.
     *
     * @param source snapshot
     */
    public void restoreFrom(ArenaDraft source) {
        displayName = source.displayName;
        worldName = source.worldName;
        formats.clear();
        formats.addAll(source.formats);
        rulesPreset = source.rulesPreset;
        physicsPreset = source.physicsPreset;
        surface = source.surface;
        cornerA = source.cornerA;
        cornerB = source.cornerB;
        surfaceY = source.surfaceY;
        yawDegrees = source.yawDegrees;
        storedLength = source.storedLength;
        storedWidth = source.storedWidth;
        storedCentre = source.storedCentre;
        negativeZGoalCentre = source.negativeZGoalCentre;
        positiveZGoalCentre = source.positiveZGoalCentre;
        goalWidth = source.goalWidth;
        goalHeight = source.goalHeight;
        goalDepth = source.goalDepth;
        postRadius = source.postRadius;
        centreSpot = source.centreSpot;
        negativeZPenaltyMark = source.negativeZPenaltyMark;
        positiveZPenaltyMark = source.positiveZPenaltyMark;
        copyRoles(source.teamA, teamA);
        copyRoles(source.teamB, teamB);
        genericA.clear();
        genericA.putAll(source.genericA);
        genericB.clear();
        genericB.putAll(source.genericB);
        spectators.clear();
        spectators.addAll(source.spectators);
        lobby = source.lobby;
        cameras.clear();
        cameras.addAll(source.cameras);
        wallsEnabled = source.wallsEnabled;
        snapshotRestore = source.snapshotRestore;
        maxSpectators = source.maxSpectators;
    }

    /**
     * Deep copy used by undo.
     *
     * @return copy
     */
    public ArenaDraft copy() {
        ArenaDraft copy = new ArenaDraft(id, worldName);
        copy.displayName = displayName;
        copy.formats.clear();
        copy.formats.addAll(formats);
        copy.rulesPreset = rulesPreset;
        copy.physicsPreset = physicsPreset;
        copy.surface = surface;
        copy.cornerA = cornerA;
        copy.cornerB = cornerB;
        copy.surfaceY = surfaceY;
        copy.yawDegrees = yawDegrees;
        copy.storedLength = storedLength;
        copy.storedWidth = storedWidth;
        copy.storedCentre = storedCentre;
        copy.negativeZGoalCentre = negativeZGoalCentre;
        copy.positiveZGoalCentre = positiveZGoalCentre;
        copy.goalWidth = goalWidth;
        copy.goalHeight = goalHeight;
        copy.goalDepth = goalDepth;
        copy.postRadius = postRadius;
        copy.centreSpot = centreSpot;
        copy.negativeZPenaltyMark = negativeZPenaltyMark;
        copy.positiveZPenaltyMark = positiveZPenaltyMark;
        copyRoles(teamA, copy.teamA);
        copyRoles(teamB, copy.teamB);
        copy.genericA.putAll(genericA);
        copy.genericB.putAll(genericB);
        copy.spectators.addAll(spectators);
        copy.lobby = lobby;
        copy.cameras.addAll(cameras);
        copy.wallsEnabled = wallsEnabled;
        copy.snapshotRestore = snapshotRestore;
        copy.maxSpectators = maxSpectators;
        return copy;
    }

    /**
     * Arena identity.
     *
     * @return id
     */
    public ArenaId id() {
        return id;
    }

    /**
     * Display name.
     *
     * @return name
     */
    public String displayName() {
        return displayName;
    }

    /**
     * World name.
     *
     * @return world
     */
    public String worldName() {
        return worldName;
    }

    /**
     * Enabled formats.
     *
     * @return formats
     */
    public Set<MatchFormat> formats() {
        return Set.copyOf(formats);
    }

    /**
     * Rules preset.
     *
     * @return preset
     */
    public RulesPreset rulesPreset() {
        return rulesPreset;
    }

    /**
     * First pitch corner, if set.
     *
     * @return corner or {@code null}
     */
    public ArenaPoint cornerA() {
        return cornerA;
    }

    /**
     * Second pitch corner, if set.
     *
     * @return corner or {@code null}
     */
    public ArenaPoint cornerB() {
        return cornerB;
    }

    /**
     * Surface Y, if set.
     *
     * @return height or {@code null}
     */
    public Double surfaceY() {
        return surfaceY;
    }

    /**
     * Negative-Z goal centre, if set.
     *
     * @return point or {@code null}
     */
    public ArenaPoint negativeZGoalCentre() {
        return negativeZGoalCentre;
    }

    /**
     * Positive-Z goal centre, if set.
     *
     * @return point or {@code null}
     */
    public ArenaPoint positiveZGoalCentre() {
        return positiveZGoalCentre;
    }

    /**
     * Goal width.
     *
     * @return metres
     */
    public double goalWidth() {
        return goalWidth;
    }

    /**
     * Goal height.
     *
     * @return metres
     */
    public double goalHeight() {
        return goalHeight;
    }

    /**
     * Goal depth.
     *
     * @return metres
     */
    public double goalDepth() {
        return goalDepth;
    }

    /**
     * Post radius.
     *
     * @return metres
     */
    public double postRadius() {
        return postRadius;
    }

    /**
     * Centre spot override.
     *
     * @return point or {@code null}
     */
    public ArenaPoint centreSpot() {
        return centreSpot;
    }

    /**
     * Lobby pose.
     *
     * @return pose or {@code null}
     */
    public ArenaPose lobby() {
        return lobby;
    }

    /**
     * Spectator spawns.
     *
     * @return poses
     */
    public List<ArenaPose> spectators() {
        return List.copyOf(spectators);
    }

    /**
     * Celebration cameras.
     *
     * @return poses
     */
    public List<ArenaPose> cameras() {
        return List.copyOf(cameras);
    }

    /**
     * Current pitch when both corners and surface Y exist.
     *
     * @return pitch or empty
     */
    public Optional<PitchSpec> pitch() {
        if (surfaceY == null) {
            return Optional.empty();
        }
        if (storedCentre != null && storedLength != null && storedWidth != null && Math.abs(yawDegrees) > 0.0) {
            return Optional.of(new PitchSpec(storedCentre, storedLength, storedWidth, yawDegrees, surfaceY, false));
        }
        if (cornerA == null || cornerB == null) {
            return Optional.empty();
        }
        return Optional.of(ArenaMarkingFactory.pitchFromCorners(cornerA, cornerB, yawDegrees, surfaceY));
    }

    /**
     * Negative-Z goal when the pitch exists.
     *
     * @return goal or empty
     */
    public Optional<GoalSpec> negativeZGoal() {
        return goal(GoalEnd.NEGATIVE_Z, negativeZGoalCentre);
    }

    /**
     * Positive-Z goal when the pitch exists.
     *
     * @return goal or empty
     */
    public Optional<GoalSpec> positiveZGoal() {
        return goal(GoalEnd.POSITIVE_Z, positiveZGoalCentre);
    }

    /**
     * Records pitch corner A and clears stored oriented dimensions.
     *
     * @param point corner
     */
    public void setCornerA(ArenaPoint point) {
        this.cornerA = point;
        clearStoredPitch();
    }

    /**
     * Records pitch corner B and clears stored oriented dimensions.
     *
     * @param point corner
     */
    public void setCornerB(ArenaPoint point) {
        this.cornerB = point;
        clearStoredPitch();
    }

    /**
     * Records playing-surface Y and recentres stored pitch height.
     *
     * @param y surface plane
     */
    public void setSurfaceY(double y) {
        this.surfaceY = y;
        if (storedCentre != null) {
            storedCentre = new ArenaPoint(storedCentre.x(), y, storedCentre.z());
        }
    }

    /**
     * Records a goal centre.
     *
     * @param end goal end
     * @param point centre
     */
    public void setGoalCentre(GoalEnd end, ArenaPoint point) {
        if (end == GoalEnd.NEGATIVE_Z) {
            negativeZGoalCentre = point;
        } else {
            positiveZGoalCentre = point;
        }
    }

    /**
     * Sets both goal sizes.
     *
     * @param widthMetres inner width
     * @param heightMetres height
     * @param depthMetres depth
     */
    public void setGoalSize(double widthMetres, double heightMetres, double depthMetres) {
        this.goalWidth = widthMetres;
        this.goalHeight = heightMetres;
        this.goalDepth = depthMetres;
    }

    /**
     * Overrides the centre spot.
     *
     * @param point centre
     */
    public void setCentreSpot(ArenaPoint point) {
        this.centreSpot = point;
    }

    /**
     * Overrides a penalty mark.
     *
     * @param end goal end
     * @param point mark
     */
    public void setPenaltyMark(GoalEnd end, ArenaPoint point) {
        if (end == GoalEnd.NEGATIVE_Z) {
            negativeZPenaltyMark = point;
        } else {
            positiveZPenaltyMark = point;
        }
    }

    /**
     * Places the next required spawn.
     *
     * @param slot required slot
     * @param pose pose
     */
    public void putSpawn(SetupSpawnSlot slot, ArenaPose pose) {
        if (slot.role() == null) {
            generic(slot.teamASide()).put(slot.slot(), pose);
            return;
        }
        team(slot.teamASide()).computeIfAbsent(slot.role(), key -> new LinkedHashMap<>()).put(slot.slot(), pose);
    }

    /**
     * Returns whether a required spawn is already placed.
     *
     * @param slot required slot
     * @return {@code true} when present
     */
    public boolean hasSpawn(SetupSpawnSlot slot) {
        if (slot.role() == null) {
            return generic(slot.teamASide()).containsKey(slot.slot());
        }
        Map<Integer, ArenaPose> slots = team(slot.teamASide()).get(slot.role());
        return slots != null && slots.containsKey(slot.slot());
    }

    /**
     * First missing required spawn, if any.
     *
     * @return slot or empty
     */
    public Optional<SetupSpawnSlot> nextMissingSpawn() {
        for (SetupSpawnSlot slot : SetupSpawnPlan.required(formats, rulesPreset)) {
            if (hasSpawn(slot)) {
                continue;
            }
            // Existing arenas may store FORWARD or other roles instead of GENERIC slots.
            if (slot.role() == null && slotCount(slot.teamASide()) > slot.slot()) {
                continue;
            }
            return Optional.of(slot);
        }
        return Optional.empty();
    }

    private int slotCount(boolean teamASide) {
        int count = generic(teamASide).size();
        for (Map<Integer, ArenaPose> slots : team(teamASide).values()) {
            count += slots.size();
        }
        return count;
    }

    /**
     * Sets the lobby spawn.
     *
     * @param pose pose
     */
    public void setLobby(ArenaPose pose) {
        this.lobby = pose;
    }

    /**
     * Adds a spectator spawn.
     *
     * @param pose pose
     */
    public void addSpectator(ArenaPose pose) {
        spectators.add(pose);
    }

    /**
     * Adds a celebration camera.
     *
     * @param pose pose
     */
    public void addCamera(ArenaPose pose) {
        cameras.add(pose);
    }

    /**
     * Removes the last spectator spawn.
     *
     * @return {@code true} when one was removed
     */
    public boolean removeLastSpectator() {
        if (spectators.isEmpty()) {
            return false;
        }
        spectators.removeLast();
        return true;
    }

    /**
     * Removes the last camera.
     *
     * @return {@code true} when one was removed
     */
    public boolean removeLastCamera() {
        if (cameras.isEmpty()) {
            return false;
        }
        cameras.removeLast();
        return true;
    }

    /**
     * Lists missing schema pieces that still block a save.
     *
     * @return messages
     */
    public List<String> missingForSave() {
        List<String> missing = new ArrayList<>();
        if (pitch().isEmpty()) {
            missing.add("Pitch corners and surface Y are required");
        }
        if (negativeZGoal().isEmpty()) {
            missing.add("Negative-Z goal centre is required");
        }
        if (positiveZGoal().isEmpty()) {
            missing.add("Positive-Z goal centre is required");
        }
        nextMissingSpawn().ifPresent(slot -> missing.add("Missing spawn: " + slot.label()));
        if (lobby == null) {
            missing.add("Lobby spawn is required");
        }
        if (spectators.isEmpty()) {
            missing.add("At least one spectator spawn is required");
        }
        return missing;
    }

    /**
     * Builds a stored arena when the draft is complete enough to write.
     *
     * @param enabledRequested enable flag written to disk
     * @return arena or empty
     */
    public Optional<Arena> toArena(boolean enabledRequested) {
        if (!missingForSave().isEmpty()) {
            return Optional.empty();
        }
        PitchSpec pitch = pitch().orElseThrow();
        GoalSpec negative = negativeZGoal().orElseThrow();
        GoalSpec positive = positiveZGoal().orElseThrow();
        ArenaMarkings markings = ArenaMarkingFactory.markings(
                rulesPreset, pitch, negative, positive, centreSpot, negativeZPenaltyMark, positiveZPenaltyMark);
        ArenaSpawns spawns = new ArenaSpawns(teamA, teamB, genericA, genericB, spectators, lobby, null);
        AxisBox bounds = ArenaMarkingFactory.spectatorBounds(pitch, lobby, spectators);
        return Optional.of(new Arena(
                ArenaSchema.VERSION,
                id,
                displayName,
                worldName,
                enabledRequested,
                formats,
                rulesPreset,
                physicsPreset,
                surface,
                pitch,
                negative,
                positive,
                markings,
                spawns,
                cameras,
                bounds,
                wallsEnabled,
                snapshotRestore,
                maxSpectators));
    }

    /**
     * Snapshot used by visualizers even when the draft is incomplete.
     *
     * @return visual source
     */
    public ArenaDraft snapshot() {
        return copy();
    }

    Map<TacticalRole, Map<Integer, ArenaPose>> teamA() {
        return teamA;
    }

    Map<TacticalRole, Map<Integer, ArenaPose>> teamB() {
        return teamB;
    }

    Map<Integer, ArenaPose> genericA() {
        return genericA;
    }

    Map<Integer, ArenaPose> genericB() {
        return genericB;
    }

    ArenaPoint negativeZPenaltyMark() {
        return negativeZPenaltyMark;
    }

    ArenaPoint positiveZPenaltyMark() {
        return positiveZPenaltyMark;
    }

    private Optional<GoalSpec> goal(GoalEnd end, ArenaPoint centre) {
        Optional<PitchSpec> pitch = pitch();
        if (pitch.isEmpty()) {
            return Optional.empty();
        }
        GoalSpec automatic = ArenaMarkingFactory.goalOnLine(
                pitch.get(), end, goalWidth, goalHeight, goalDepth, postRadius);
        if (centre == null) {
            return Optional.empty();
        }
        return Optional.of(new GoalSpec(
                centre, automatic.facingYawDegrees(), goalWidth, goalHeight, goalDepth, postRadius));
    }

    private Map<TacticalRole, Map<Integer, ArenaPose>> team(boolean teamASide) {
        return teamASide ? teamA : teamB;
    }

    private Map<Integer, ArenaPose> generic(boolean teamASide) {
        return teamASide ? genericA : genericB;
    }

    private void clearStoredPitch() {
        storedCentre = null;
        storedLength = null;
        storedWidth = null;
        yawDegrees = 0.0;
    }

    private static void copyRoles(
            Map<TacticalRole, Map<Integer, ArenaPose>> source, Map<TacticalRole, Map<Integer, ArenaPose>> target) {
        target.clear();
        for (Map.Entry<TacticalRole, Map<Integer, ArenaPose>> entry : source.entrySet()) {
            target.put(entry.getKey(), new LinkedHashMap<>(entry.getValue()));
        }
    }
}
