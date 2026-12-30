package io.github.leogalli.velin.core.arena;

/**
 * Legal IFAB arena documents used by validator and persistence tests.
 */
public final class ArenaFixtures {

    private ArenaFixtures() {
    }

    static String ifabYaml() {
        return ifabYaml(64.0, 2.00, false);
    }

    static String ifabYaml(double surfaceY, double goalDepth, boolean invertedPitch) {
        String y = Double.toString(surfaceY);
        String depth = Double.toString(goalDepth);
        String pitch = invertedPitch
                ? "pitch:\n  min: {x: 34.0, y: " + y + ", z: 52.5}\n  max: {x: -34.0, y: " + y + ", z: -52.5}\n  surfaceY: "
                        + y + "\n"
                : "pitch:\n  centre: {x: 0.0, y: " + y + ", z: 0.0}\n  length: 105.0\n  width: 68.0\n  yaw: 0.0\n  surfaceY: "
                        + y + "\n";
        return "schemaVersion: 1\n"
                + "id: riverside\n"
                + "displayName: Riverside\n"
                + "world: world\n"
                + "enabled: true\n"
                + "formats:\n"
                + "  - free_play\n"
                + "rulesPreset: OFFICIAL\n"
                + "physicsPreset: REALISTIC\n"
                + "surface: GRASS\n"
                + pitch
                + "goals:\n"
                + "  negativeZ:\n"
                + "    centre: {x: 0.0, y: " + y + ", z: -52.5}\n"
                + "    facingYaw: 180.0\n"
                + "    width: 7.32\n"
                + "    height: 2.44\n"
                + "    depth: " + depth + "\n"
                + "    postRadius: 0.06\n"
                + "  positiveZ:\n"
                + "    centre: {x: 0.0, y: " + y + ", z: 52.5}\n"
                + "    facingYaw: 0.0\n"
                + "    width: 7.32\n"
                + "    height: 2.44\n"
                + "    depth: " + depth + "\n"
                + "    postRadius: 0.06\n"
                + "penaltyAreas:\n"
                + "  negativeZ:\n"
                + "    min: {x: -20.16, y: " + y + ", z: -52.5}\n"
                + "    max: {x: 20.16, y: " + y + ", z: -36.0}\n"
                + "  positiveZ:\n"
                + "    min: {x: -20.16, y: " + y + ", z: 36.0}\n"
                + "    max: {x: 20.16, y: " + y + ", z: 52.5}\n"
                + "goalAreas:\n"
                + "  negativeZ:\n"
                + "    min: {x: -9.16, y: " + y + ", z: -52.5}\n"
                + "    max: {x: 9.16, y: " + y + ", z: -47.0}\n"
                + "  positiveZ:\n"
                + "    min: {x: -9.16, y: " + y + ", z: 47.0}\n"
                + "    max: {x: 9.16, y: " + y + ", z: 52.5}\n"
                + "centreSpot: {x: 0.0, y: " + y + ", z: 0.0}\n"
                + "penaltyMarks:\n"
                + "  negativeZ: {x: 0.0, y: " + y + ", z: -41.5}\n"
                + "  positiveZ: {x: 0.0, y: " + y + ", z: 41.5}\n"
                + "cornerArcs:\n"
                + "  - {x: -34.0, y: " + y + ", z: -52.5}\n"
                + "  - {x: 34.0, y: " + y + ", z: -52.5}\n"
                + "  - {x: -34.0, y: " + y + ", z: 52.5}\n"
                + "  - {x: 34.0, y: " + y + ", z: 52.5}\n"
                + "spawns:\n"
                + "  teamA:\n"
                + "    FORWARD:\n"
                + "      0: {x: -4.0, y: " + y + ", z: -8.0, yaw: 0.0}\n"
                + "  teamB:\n"
                + "    FORWARD:\n"
                + "      0: {x: 4.0, y: " + y + ", z: 8.0, yaw: 180.0}\n"
                + "  spectator:\n"
                + "    - {x: 0.0, y: " + y + ", z: -60.0, yaw: 0.0}\n"
                + "lobby:\n"
                + "  spawn: {x: 0.0, y: " + y + ", z: -70.0, yaw: 0.0}\n"
                + "celebrationCameras:\n"
                + "  - {x: 0.0, y: " + Double.toString(surfaceY + 8.0) + ", z: -40.0, yaw: 0.0, pitch: 10.0}\n"
                + "spectatorBounds:\n"
                + "  min: {x: -50.0, y: " + Double.toString(surfaceY - 1.0) + ", z: -80.0}\n"
                + "  max: {x: 50.0, y: " + Double.toString(surfaceY + 24.0) + ", z: 80.0}\n"
                + "wallsEnabled: false\n"
                + "snapshotRestore: false\n"
                + "maxSpectators: 16\n";
    }

    /**
     * Legal IFAB arena fixture.
     *
     * @return arena
     */
    public static Arena ifab() {
        return ArenaReader.read(ArenaDocuments.parse(ifabYaml(), "riverside.yml"));
    }
}
