package io.github.leogalli.velin.plugin;

import java.lang.reflect.Method;

/**
 * Applies plain display names without compiling against Adventure types.
 *
 * <p>The shadow JAR relocates {@code net.kyori}, so plugin sources must not import
 * Adventure classes. Runtime lookup uses the Paper-provided Component API.
 */
final class PaperPlainText {

    private PaperPlainText() {
    }

    static void itemName(org.bukkit.inventory.meta.ItemMeta meta, String text) {
        invoke(meta, "displayName", text);
        invoke(meta, "itemName", text);
    }

    static void entityName(org.bukkit.Nameable named, String text) {
        invoke(named, "customName", text);
    }

    static void textDisplay(Object display, String text) {
        invoke(display, "text", text);
    }

    static void actionBar(org.bukkit.entity.Player player, String text) {
        try {
            Class<?> component = Class.forName("net.kyori.adventure.text.Component");
            Object value = component.getMethod("text", String.class).invoke(null, text);
            for (Method candidate : player.getClass().getMethods()) {
                if (candidate.getName().equals("sendActionBar")
                        && candidate.getParameterCount() == 1
                        && candidate.getParameterTypes()[0].isAssignableFrom(component)) {
                    candidate.invoke(player, value);
                    return;
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // Older servers without Adventure action bars skip the temporary charge meter.
        }
    }

    static String plain(Object component) {
        if (component == null) {
            return "";
        }
        try {
            Class<?> serializer = Class.forName("net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer");
            Object instance = serializer.getMethod("plainText").invoke(null);
            Class<?> componentType = Class.forName("net.kyori.adventure.text.Component");
            Object text = instance.getClass().getMethod("serialize", componentType).invoke(instance, component);
            return text == null ? "" : text.toString();
        } catch (ReflectiveOperationException ignored) {
            return component.toString();
        }
    }

    private static void invoke(Object target, String method, String text) {
        try {
            Class<?> component = Class.forName("net.kyori.adventure.text.Component");
            Method factory = component.getMethod("text", String.class);
            Object value = factory.invoke(null, text);
            for (Method candidate : target.getClass().getMethods()) {
                if (candidate.getName().equals(method)
                        && candidate.getParameterCount() == 1
                        && candidate.getParameterTypes()[0].isAssignableFrom(component)) {
                    candidate.invoke(target, value);
                    return;
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // Older servers keep the unnamed wand or marker; the session still works.
        }
    }
}
