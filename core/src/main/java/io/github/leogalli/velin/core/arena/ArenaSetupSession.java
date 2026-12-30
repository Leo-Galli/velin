package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ValidationStatus;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Per-admin setup wizard session. Chat controls and wand points mutate a draft.
 *
 * <p>The session never reports an arena as enable-ready unless the geometry
 * validator returns success.
 */
public final class ArenaSetupSession {

    private final UUID playerId;
    private final ArenaDraft draft;
    private final Deque<ArenaDraft> undo = new ArrayDeque<>();
    private final ArenaGeometryValidator validator = new ArenaGeometryValidator();
    private SetupStep step = SetupStep.IDENTITY;
    private VisualLayer layer = VisualLayer.ALL;

    /**
     * Creates a session.
     *
     * @param playerId editing admin
     * @param draft working arena
     */
    public ArenaSetupSession(UUID playerId, ArenaDraft draft) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.draft = Objects.requireNonNull(draft, "draft");
    }

    /**
     * Editing player.
     *
     * @return player id
     */
    public UUID playerId() {
        return playerId;
    }

    /**
     * Working draft.
     *
     * @return draft
     */
    public ArenaDraft draft() {
        return draft;
    }

    /**
     * Current step.
     *
     * @return step
     */
    public SetupStep step() {
        return step;
    }

    /**
     * Current visualizer layer.
     *
     * @return layer
     */
    public VisualLayer layer() {
        return layer;
    }

    /**
     * Opening or current prompt lines.
     *
     * @return lines
     */
    public List<String> prompt() {
        List<String> lines = new ArrayList<>();
        lines.add("Setup " + draft.id().value() + " step " + step.name() + ".");
        lines.add(instruction());
        lines.add("Chat: next, back, undo, cancel, save, validate, visualize, enable.");
        return lines;
    }

    /**
     * Returns whether {@code raw} is a wizard chat control for this session.
     *
     * @param raw chat text
     * @return {@code true} when the session should consume the message
     */
    public boolean consumesChat(String raw) {
        String command = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (command.equals("next")
                || command.equals("back")
                || command.equals("undo")
                || command.equals("cancel")
                || command.equals("save")
                || command.equals("validate")
                || command.equals("visualize")
                || command.equals("enable")) {
            return true;
        }
        if (step != SetupStep.GOAL_SIZE) {
            return false;
        }
        return command.equals("width")
                || command.equals("height")
                || command.equals("depth")
                || command.startsWith("width ")
                || command.startsWith("height ")
                || command.startsWith("depth ");
    }

    /**
     * Applies a chat control or numeric prompt.
     *
     * @param raw chat text
     * @return response lines
     */
    public List<String> chat(String raw) {
        String text = raw == null ? "" : raw.trim();
        String command = text.toLowerCase(Locale.ROOT);
        if ("next".equals(command)) {
            return next();
        }
        if ("back".equals(command)) {
            return back();
        }
        if ("undo".equals(command)) {
            return undoLast();
        }
        if ("validate".equals(command)) {
            return validateLines();
        }
        if ("visualize".equals(command)) {
            return List.of("Visualizer layer " + layer.name() + ".");
        }
        if ("cancel".equals(command) || "save".equals(command) || "enable".equals(command)) {
            return List.of(command);
        }
        if (step == SetupStep.GOAL_SIZE) {
            return goalSize(command);
        }
        return List.of("Unknown setup control. Use next, back, undo, cancel, save, validate, visualize, or enable.");
    }

    /**
     * Records playing-surface Y from the admin's standing position.
     *
     * @param y standing Y
     * @return response lines
     */
    public List<String> acceptStandingSurface(double y) {
        pushUndo();
        draft.setSurfaceY(y);
        return List.of("Surface Y set to " + y + ". Type next to continue.");
    }

    /**
     * Applies a wand left-click point for the current step.
     *
     * @param pose clicked pose
     * @return response lines
     */
    public List<String> place(ArenaPose pose) {
        pushUndo();
        return switch (step) {
            case PITCH_CORNERS -> placeCorner(pose.point());
            case SURFACE -> {
                draft.setSurfaceY(pose.point().y());
                yield List.of("Surface Y set to " + pose.point().y() + ". Type next to continue.");
            }
            case GOALS -> placeGoal(pose.point());
            case CENTRE -> {
                draft.setCentreSpot(pose.point());
                yield List.of("Centre spot set. Type next to continue.");
            }
            case PENALTY_MARKS -> placeMark(pose.point());
            case ROLE_SPAWNS -> placeSpawn(pose);
            case LOBBY_SPECTATOR -> placeLobbyOrSpectator(pose);
            case CAMERAS -> {
                draft.addCamera(pose);
                yield List.of("Celebration camera placed. Add another or type next.");
            }
            default -> {
                undo.pop();
                yield List.of("This step does not take a wand point. " + instruction());
            }
        };
    }

    /**
     * Undoes the last point of the current step.
     *
     * @return response lines
     */
    public List<String> undoLast() {
        if (undo.isEmpty()) {
            return List.of("Nothing to undo.");
        }
        draft.restoreFrom(undo.pop());
        return List.of("Undid the last setup point.");
    }

    /**
     * Cycles the visualizer layer.
     *
     * @return new layer
     */
    public VisualLayer cycleLayer() {
        VisualLayer[] values = VisualLayer.values();
        layer = values[(layer.ordinal() + 1) % values.length];
        return layer;
    }

    /**
     * Validates the draft without enabling it.
     *
     * @return status, or a failure listing missing fields
     */
    public ValidationStatus validate() {
        Optional<Arena> arena = draft.toArena(false);
        if (arena.isEmpty()) {
            return ValidationStatus.failure(draft.missingForSave());
        }
        return validator.validate(arena.get(), null);
    }

    /**
     * Validates with live world access.
     *
     * @param world world access
     * @return status
     */
    public ValidationStatus validate(ArenaWorldAccess world) {
        Optional<Arena> arena = draft.toArena(false);
        if (arena.isEmpty()) {
            return ValidationStatus.failure(draft.missingForSave());
        }
        return validator.validate(arena.get(), world);
    }

    /**
     * Builds the arena for save. Enable is refused when validation fails.
     *
     * @param enableRequested whether the admin asked to enable
     * @param world optional world access
     * @return save result
     */
    public SaveResult save(boolean enableRequested, ArenaWorldAccess world) {
        Optional<Arena> disabled = draft.toArena(false);
        if (disabled.isEmpty()) {
            return new SaveResult(Optional.empty(), false, ValidationStatus.failure(draft.missingForSave()));
        }
        ValidationStatus status = validator.validate(disabled.get(), world);
        if (enableRequested && !status.valid()) {
            return new SaveResult(Optional.of(disabled.get()), false, status);
        }
        if (enableRequested) {
            return new SaveResult(draft.toArena(true), true, status);
        }
        return new SaveResult(disabled, false, status);
    }

    /**
     * Validation lines for chat or console.
     *
     * @return lines
     */
    public List<String> validateLines() {
        ValidationStatus status = validate();
        if (status.valid()) {
            return List.of("Arena " + draft.id().value() + " is valid.");
        }
        List<String> lines = new ArrayList<>();
        lines.add("Arena " + draft.id().value() + " failed validation:");
        for (String failure : status.failures()) {
            lines.add("- " + failure);
        }
        return lines;
    }

    /**
     * Accepts automatic defaults for the current step when they exist.
     *
     * @return response lines
     */
    public List<String> next() {
        List<String> blocked = missingForStep();
        if (!blocked.isEmpty() && !canAutoFill()) {
            return blocked;
        }
        autoFill();
        if (step == SetupStep.SAVE) {
            return List.of("Type save to write the arena, or enable to save and enable.");
        }
        if (step == SetupStep.VALIDATE) {
            List<String> lines = new ArrayList<>(validateLines());
            step = SetupStep.SAVE;
            lines.addAll(prompt());
            return lines;
        }
        step = SetupStep.values()[step.ordinal() + 1];
        return prompt();
    }

    /**
     * Returns to the previous step.
     *
     * @return prompt
     */
    public List<String> back() {
        if (step == SetupStep.IDENTITY) {
            return prompt();
        }
        step = SetupStep.values()[step.ordinal() - 1];
        return prompt();
    }

    private List<String> missingForStep() {
        return switch (step) {
            case PITCH_CORNERS -> draft.cornerA() == null || draft.cornerB() == null
                    ? List.of("Set pitch corner A and corner B with the wand, or confirm current bounds with next.")
                    : List.of();
            case SURFACE -> draft.surfaceY() == null
                    ? List.of("Stand on the playing surface and left-click, or type next to use your current Y.")
                    : List.of();
            case GOALS -> draft.negativeZGoalCentre() == null || draft.positiveZGoalCentre() == null
                    ? List.of("Set both goal centres, or type next to place them on the goal-line midpoints.")
                    : List.of();
            case ROLE_SPAWNS -> draft.nextMissingSpawn()
                    .map(slot -> List.of("Place " + slot.label() + "."))
                    .orElse(List.of());
            case LOBBY_SPECTATOR -> {
                List<String> missing = new ArrayList<>();
                if (draft.lobby() == null) {
                    missing.add("Place the lobby spawn.");
                }
                if (draft.spectators().isEmpty()) {
                    missing.add("Place at least one spectator spawn.");
                }
                yield missing;
            }
            default -> List.of();
        };
    }

    private boolean canAutoFill() {
        return step == SetupStep.IDENTITY
                || step == SetupStep.GOAL_SIZE
                || step == SetupStep.CENTRE
                || step == SetupStep.PENALTY_MARKS
                || step == SetupStep.CAMERAS
                || step == SetupStep.VALIDATE
                || step == SetupStep.SAVE
                || (step == SetupStep.PITCH_CORNERS && draft.cornerA() != null && draft.cornerB() != null)
                || (step == SetupStep.SURFACE && draft.surfaceY() != null)
                || (step == SetupStep.GOALS && draft.pitch().isPresent())
                || (step == SetupStep.ROLE_SPAWNS && draft.nextMissingSpawn().isEmpty())
                || (step == SetupStep.LOBBY_SPECTATOR && draft.lobby() != null && !draft.spectators().isEmpty());
    }

    private void autoFill() {
        if (step == SetupStep.GOALS && draft.pitch().isPresent()) {
            PitchSpec pitch = draft.pitch().orElseThrow();
            if (draft.negativeZGoalCentre() == null) {
                draft.setGoalCentre(GoalEnd.NEGATIVE_Z, ArenaMarkingFactory.goalOnLine(
                                pitch,
                                GoalEnd.NEGATIVE_Z,
                                draft.goalWidth(),
                                draft.goalHeight(),
                                draft.goalDepth(),
                                draft.postRadius())
                        .centre());
            }
            if (draft.positiveZGoalCentre() == null) {
                draft.setGoalCentre(GoalEnd.POSITIVE_Z, ArenaMarkingFactory.goalOnLine(
                                pitch,
                                GoalEnd.POSITIVE_Z,
                                draft.goalWidth(),
                                draft.goalHeight(),
                                draft.goalDepth(),
                                draft.postRadius())
                        .centre());
            }
        }
        if (step == SetupStep.CENTRE && draft.centreSpot() == null && draft.pitch().isPresent()) {
            draft.setCentreSpot(draft.pitch().orElseThrow().centre());
        }
    }

    private List<String> placeCorner(ArenaPoint point) {
        if (draft.cornerA() == null) {
            draft.setCornerA(point);
            return List.of("Pitch corner A set. Place corner B.");
        }
        draft.setCornerB(point);
        return List.of("Pitch corner B set. Type next to continue.");
    }

    private List<String> placeGoal(ArenaPoint point) {
        if (draft.negativeZGoalCentre() == null) {
            draft.setGoalCentre(GoalEnd.NEGATIVE_Z, point);
            return List.of("Negative-Z goal centre set. Place the positive-Z goal centre.");
        }
        draft.setGoalCentre(GoalEnd.POSITIVE_Z, point);
        return List.of("Positive-Z goal centre set. Type next to continue.");
    }

    private List<String> placeMark(ArenaPoint point) {
        if (draft.negativeZPenaltyMark() == null) {
            draft.setPenaltyMark(GoalEnd.NEGATIVE_Z, point);
            return List.of("Negative-Z penalty mark set. Place the positive-Z mark or type next.");
        }
        draft.setPenaltyMark(GoalEnd.POSITIVE_Z, point);
        return List.of("Positive-Z penalty mark set. Type next to continue.");
    }

    private List<String> placeSpawn(ArenaPose pose) {
        Optional<SetupSpawnSlot> next = draft.nextMissingSpawn();
        if (next.isEmpty()) {
            return List.of("All required role spawns are placed. Type next.");
        }
        draft.putSpawn(next.get(), pose);
        return draft.nextMissingSpawn()
                .map(slot -> List.of("Placed spawn. Next: " + slot.label() + "."))
                .orElse(List.of("All required role spawns are placed. Type next."));
    }

    private List<String> placeLobbyOrSpectator(ArenaPose pose) {
        if (draft.lobby() == null) {
            draft.setLobby(pose);
            return List.of("Lobby spawn set. Place spectator spawns, then type next.");
        }
        draft.addSpectator(pose);
        return List.of("Spectator spawn placed. Add another or type next.");
    }

    private List<String> goalSize(String command) {
        String[] parts = command.split("\\s+");
        if (parts.length == 2) {
            try {
                double value = Double.parseDouble(parts[1]);
                if ("width".equals(parts[0])) {
                    draft.setGoalSize(value, draft.goalHeight(), draft.goalDepth());
                    return List.of("Goal width set to " + value + " m.");
                }
                if ("height".equals(parts[0])) {
                    draft.setGoalSize(draft.goalWidth(), value, draft.goalDepth());
                    return List.of("Goal height set to " + value + " m.");
                }
                if ("depth".equals(parts[0])) {
                    draft.setGoalSize(draft.goalWidth(), draft.goalHeight(), value);
                    return List.of("Goal depth set to " + value + " m.");
                }
            } catch (NumberFormatException exception) {
                return List.of("Goal size must be a number in metres.");
            }
        }
        return List.of("Use width, height, or depth followed by metres, or type next for IFAB defaults.");
    }

    private String instruction() {
        return switch (step) {
            case IDENTITY -> "Confirm arena " + draft.id().value() + " in world " + draft.worldName() + " with next.";
            case PITCH_CORNERS -> "Left-click pitch corner A, then corner B.";
            case SURFACE -> "Stand on the playing surface and left-click to set surface Y.";
            case GOALS -> "Left-click the negative-Z goal centre, then the positive-Z goal centre.";
            case GOAL_SIZE -> "Confirm width "
                    + draft.goalWidth()
                    + " m, height "
                    + draft.goalHeight()
                    + " m, depth "
                    + draft.goalDepth()
                    + " m. Chat width/height/depth or next.";
            case CENTRE -> "Left-click the centre spot, or type next for the geometric centre.";
            case PENALTY_MARKS -> "Left-click penalty marks, or type next for automatic placement.";
            case ROLE_SPAWNS -> draft.nextMissingSpawn()
                    .map(slot -> "Place " + slot.label() + ".")
                    .orElse("Required role spawns are placed. Type next.");
            case LOBBY_SPECTATOR -> "Left-click the lobby spawn, then spectator spawns.";
            case CAMERAS -> "Left-click optional celebration cameras, or type next to skip.";
            case VALIDATE -> "Type validate to print every failure, then next.";
            case SAVE -> "Type save, or enable to save and enable only if validation succeeds.";
        };
    }

    private void pushUndo() {
        undo.push(draft.copy());
    }

    /**
     * Result of a wizard save.
     *
     * @param arena arena to write, empty when the draft is incomplete
     * @param enabled whether enable succeeded
     * @param validation validation status
     */
    public record SaveResult(Optional<Arena> arena, boolean enabled, ValidationStatus validation) {
    }
}
