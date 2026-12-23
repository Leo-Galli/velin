package io.github.leogalli.velin.plugin;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.Collection;
import java.util.List;
import org.bukkit.command.CommandSender;

/**
 * Registers {@code /velin} through the Paper Brigadier lifecycle so Paper plugins
 * do not depend on the {@code plugin.yml} commands map.
 */
final class PaperCommandRegistrar {

    private PaperCommandRegistrar() {
    }

    static void register(VelinPlugin plugin, VelinCommand command) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar()
                    .register(
                            "velin",
                            "Velin association football",
                            List.of("vl", "football"),
                            new PaperVelinCommand(command));
        });
    }

    private static final class PaperVelinCommand implements BasicCommand {

        private final VelinCommand command;

        private PaperVelinCommand(VelinCommand command) {
            this.command = command;
        }

        @Override
        public void execute(CommandSourceStack stack, String[] args) {
            CommandSender sender = stack.getSender();
            command.execute(sender, args);
        }

        @Override
        public Collection<String> suggest(CommandSourceStack stack, String[] args) {
            return command.onTabComplete(stack.getSender(), null, "velin", args);
        }

        @Override
        public String permission() {
            return "velin.play";
        }
    }
}
