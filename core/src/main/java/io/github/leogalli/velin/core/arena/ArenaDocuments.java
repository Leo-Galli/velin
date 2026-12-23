package io.github.leogalli.velin.core.arena;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Loads YAML or JSON arena documents into a generic tree.
 *
 * <p>JSON is a subset of YAML, so one safe loader covers both import paths.
 * Duplicate keys fail closed. Syntax errors fail closed.
 */
public final class ArenaDocuments {

    private ArenaDocuments() {
    }

    /**
     * Reads a document from disk.
     *
     * @param file arena file
     * @return root object
     */
    public static Object load(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return parse(reader, file.getFileName().toString());
        } catch (IOException exception) {
            throw new ArenaParseException("Cannot read " + file.getFileName(), exception);
        }
    }

    /**
     * Parses a YAML or JSON document from text.
     *
     * @param text document text
     * @param label file label used in errors
     * @return root object
     */
    public static Object parse(String text, String label) {
        try (Reader reader = new java.io.StringReader(text)) {
            return parse(reader, label);
        } catch (IOException exception) {
            throw new ArenaParseException("Cannot parse " + label, exception);
        }
    }

    /**
     * Returns whether {@code file} is a supported arena document.
     *
     * @param file candidate file
     * @return {@code true} for {@code .yml}, {@code .yaml}, or {@code .json}
     */
    public static boolean supported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".yml") || name.endsWith(".yaml") || name.endsWith(".json");
    }

    /**
     * Returns whether {@code file} is a JSON import.
     *
     * @param file candidate file
     * @return {@code true} for {@code .json}
     */
    public static boolean json(Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json");
    }

    private static Object parse(Reader reader, String label) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        Yaml yaml = new Yaml(new SafeConstructor(options));
        try {
            Object document = yaml.load(reader);
            if (document == null) {
                throw new ArenaParseException(label + " is empty");
            }
            return document;
        } catch (ArenaParseException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ArenaParseException(label + " is not valid YAML or JSON: " + exception.getMessage(), exception);
        }
    }
}
