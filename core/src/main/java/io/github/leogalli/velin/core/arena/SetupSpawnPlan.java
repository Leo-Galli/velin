package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Required spawn order for the formats enabled on an arena.
 */
public final class SetupSpawnPlan {

    private SetupSpawnPlan() {
    }

    /**
     * Builds the spawn sequence for both teams.
     *
     * @param formats enabled formats
     * @param rules rules preset
     * @return ordered slots
     */
    public static List<SetupSpawnSlot> required(Set<MatchFormat> formats, RulesPreset rules) {
        List<SetupSpawnSlot> slots = new ArrayList<>();
        addTeam(slots, true, formats, rules);
        addTeam(slots, false, formats, rules);
        return List.copyOf(slots);
    }

    private static void addTeam(
            List<SetupSpawnSlot> slots, boolean teamASide, Set<MatchFormat> formats, RulesPreset rules) {
        EnumSet<MatchFormat> enabled = formats.isEmpty() ? EnumSet.of(MatchFormat.FREE_PLAY) : EnumSet.copyOf(formats);
        int goalkeeper = 0;
        int defender = 0;
        int midfielder = 0;
        int forward = 0;
        int generic = 0;
        for (MatchFormat format : enabled) {
            switch (format) {
                case FIVE_V_FIVE -> {
                    goalkeeper = Math.max(goalkeeper, 1);
                    defender = Math.max(defender, 2);
                    midfielder = Math.max(midfielder, 1);
                    forward = Math.max(forward, 1);
                }
                case SEVEN_V_SEVEN -> {
                    goalkeeper = Math.max(goalkeeper, 1);
                    defender = Math.max(defender, 2);
                    midfielder = Math.max(midfielder, 2);
                    forward = Math.max(forward, 2);
                }
                case ELEVEN_V_ELEVEN -> {
                    goalkeeper = Math.max(goalkeeper, 1);
                    defender = Math.max(defender, 4);
                    midfielder = Math.max(midfielder, 3);
                    forward = Math.max(forward, 3);
                }
                case TWO_V_TWO -> generic = Math.max(generic, 2);
                case THREE_V_THREE -> generic = Math.max(generic, 3);
                case ONE_V_ONE, FREE_PLAY -> generic = Math.max(generic, 1);
            }
        }
        if (goalkeeper + defender + midfielder + forward == 0) {
            generic = Math.max(generic, 1);
        } else {
            generic = 0;
        }
        addRole(slots, teamASide, TacticalRole.GOALKEEPER, goalkeeper);
        addRole(slots, teamASide, TacticalRole.DEFENDER, defender);
        addRole(slots, teamASide, TacticalRole.MIDFIELDER, midfielder);
        addRole(slots, teamASide, TacticalRole.FORWARD, forward);
        for (int slot = 0; slot < generic; slot++) {
            slots.add(new SetupSpawnSlot(teamASide, null, slot));
        }
    }

    private static void addRole(List<SetupSpawnSlot> slots, boolean teamASide, TacticalRole role, int count) {
        for (int slot = 0; slot < count; slot++) {
            slots.add(new SetupSpawnSlot(teamASide, role, slot));
        }
    }
}
