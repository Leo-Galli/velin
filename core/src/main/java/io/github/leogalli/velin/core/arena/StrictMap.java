package io.github.leogalli.velin.core.arena;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Strict map walker for arena documents. Unknown keys and missing keys fail closed.
 */
final class StrictMap {

    private final String path;
    private final Map<String, Object> values;

    private StrictMap(String path, Map<String, Object> values) {
        this.path = path;
        this.values = values;
    }

    static StrictMap root(Object document) {
        return section("arena", document);
    }

    static StrictMap section(String path, Object raw) {
        if (!(raw instanceof Map<?, ?> map)) {
            throw new ArenaParseException(path + " must be a mapping");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = stringifyKey(path, entry.getKey());
            values.put(key, entry.getValue());
        }
        return new StrictMap(path, values);
    }

    void requireExactKeys(Set<String> required, Set<String> optional) {
        for (String key : values.keySet()) {
            if (!required.contains(key) && !optional.contains(key)) {
                throw new ArenaParseException(path + " has unknown key '" + key + "'");
            }
        }
        for (String key : required) {
            if (!values.containsKey(key) || values.get(key) == null) {
                throw new ArenaParseException(path + " is missing required key '" + key + "'");
            }
        }
    }

    boolean has(String key) {
        return values.containsKey(key) && values.get(key) != null;
    }

    Object raw(String key) {
        return values.get(key);
    }

    StrictMap child(String key) {
        return section(path + "." + key, requirePresent(key));
    }

    /**
     * Walks a nested mapping stored under an arbitrary object, used for list entries.
     *
     * @param path error path
     * @param raw nested mapping
     * @return walker
     */
    static StrictMap nested(String path, Object raw) {
        return section(path, raw);
    }

    String string(String key) {
        Object value = requirePresent(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new ArenaParseException(path + "." + key + " must be a non-blank string");
        }
        return text;
    }

    boolean bool(String key) {
        Object value = requirePresent(key);
        if (value instanceof Boolean flag) {
            return flag;
        }
        throw new ArenaParseException(path + "." + key + " must be a boolean");
    }

    boolean boolOrDefault(String key, boolean fallback) {
        if (!has(key)) {
            return fallback;
        }
        return bool(key);
    }

    int integer(String key) {
        Object value = requirePresent(key);
        if (value instanceof Integer number) {
            return number;
        }
        if (value instanceof Long number && number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) {
            return number.intValue();
        }
        throw new ArenaParseException(path + "." + key + " must be an integer");
    }

    double decimal(String key) {
        return decimalValue(path + "." + key, requirePresent(key));
    }

    List<Object> list(String key) {
        Object value = requirePresent(key);
        if (!(value instanceof List<?> list)) {
            throw new ArenaParseException(path + "." + key + " must be a list");
        }
        return new ArrayList<>(list);
    }

    <E extends Enum<E>> E enumerate(String key, Class<E> type) {
        String raw = string(key);
        try {
            return Enum.valueOf(type, raw);
        } catch (IllegalArgumentException exception) {
            throw new ArenaParseException(path + "." + key + " has unknown value '" + raw + "'", exception);
        }
    }

    Set<String> keys() {
        return Set.copyOf(values.keySet());
    }

    String path() {
        return path;
    }

    static double decimalValue(String path, Object value) {
        if (value instanceof Number number) {
            double decimal = number.doubleValue();
            if (!Double.isFinite(decimal)) {
                throw new ArenaParseException(path + " must be finite");
            }
            return decimal;
        }
        throw new ArenaParseException(path + " must be a number");
    }

    static String stringifyKey(String path, Object raw) {
        if (raw instanceof String key) {
            if (key.isBlank()) {
                throw new ArenaParseException(path + " contains a blank key");
            }
            return key;
        }
        if (raw instanceof Integer || raw instanceof Long) {
            return raw.toString();
        }
        throw new ArenaParseException(path + " contains a non-string or blank key");
    }

    static String slotKey(Object key, String path) {
        return stringifyKey(path, key);
    }

    static int parseSlot(String key, String path) {
        try {
            int slot = Integer.parseInt(key);
            if (slot < 0) {
                throw new ArenaParseException(path + " slot index must be >= 0");
            }
            return slot;
        } catch (NumberFormatException exception) {
            throw new ArenaParseException(path + " slot key must be an integer: " + key, exception);
        }
    }

    static String normalizeFormat(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private Object requirePresent(String key) {
        if (!values.containsKey(key) || values.get(key) == null) {
            throw new ArenaParseException(path + " is missing required key '" + key + "'");
        }
        return values.get(key);
    }
}
