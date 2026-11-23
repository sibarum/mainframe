package dev.mainframe.core;

import dev.mainframe.core.Messages.Macro;
import dev.vexelray.gui.core.app.Settings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The macros' file, {@code macros.csv} beside the settings (docs/action-bar.md): one row per button, in the bar's
 * order, under a header naming the columns {@code label}, {@code icon}, {@code colour}, {@code effect}, {@code keys},
 * {@code script} and {@code confirm}, in any order, as a workspace's file is read. A missing file is no macros.
 *
 * <p>Nothing in a row stops the rest: an unknown colour or effect is the first, and a row that does nothing (no keys
 * and no script) is skipped and said. Whether its keys are spelled right is asked when it is clicked
 * ({@link MacroKeys}), so a row with a typo still shows, and says what is wrong.
 */
final class MacroStore {

    static final String FILE = "macros.csv";
    static final List<String> COLUMNS = List.of("label", "icon", "colour", "effect", "keys", "script", "confirm");

    private MacroStore() {
    }

    static Path file(Settings settings) {
        return settings.path().toAbsolutePath().getParent().resolve(FILE);
    }

    /** What {@code file} holds; nothing, with no problem, when it is not there. */
    static Messages.MacrosRead read(Path file) {
        if (!Files.exists(file)) {
            return new Messages.MacrosRead(List.of(), "");
        }
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8), file);
        } catch (IOException | RuntimeException e) {
            return new Messages.MacrosRead(List.of(), "Could not read " + file + ": " + e.getMessage());
        }
    }

    /** The rows of {@code text}, numbered from 1 in order; {@code file} is only for what a problem says. */
    static Messages.MacrosRead parse(String text, Path file) {
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        List<List<String>> rows = Workspace.rows(text);
        if (rows.isEmpty()) {
            return new Messages.MacrosRead(List.of(), "");
        }
        List<String> header = rows.getFirst().stream().map(h -> h.strip().toLowerCase(Locale.ROOT)).toList();
        List<Macro> macros = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            String keys = field(header, row, "keys");
            String script = field(header, row, "script").strip();
            if (keys.isEmpty() && script.isEmpty()) {
                skipped.add(String.valueOf(r + 1));
                continue;
            }
            macros.add(new Macro(macros.size() + 1, field(header, row, "label").strip(),
                    field(header, row, "icon").strip().toLowerCase(Locale.ROOT),
                    Swatch.named(field(header, row, "colour")), Effect.named(field(header, row, "effect")), keys,
                    script, field(header, row, "confirm").strip()));
        }
        String problem = skipped.isEmpty() ? "" : "In " + file + ", line" + (skipped.size() == 1 ? " " : "s ")
                + String.join(", ", skipped) + " say" + (skipped.size() == 1 ? "s" : "")
                + " no keys and no script, so " + (skipped.size() == 1 ? "it is" : "they are") + " not on the bar.";
        return new Messages.MacrosRead(macros, problem);
    }

    /** The file's text for {@code macros}: the header, then a row each. */
    static String format(List<Macro> macros) {
        StringBuilder out = new StringBuilder();
        Workspace.line(out, COLUMNS);
        for (Macro m : macros) {
            Workspace.line(out, List.of(m.label(), m.icon(), m.colour().name().toLowerCase(Locale.ROOT),
                    m.effect().name().toLowerCase(Locale.ROOT), m.keys(), m.script(), m.confirm()));
        }
        return out.toString();
    }

    private static String field(List<String> header, List<String> row, String name) {
        int at = header.indexOf(name);
        return at >= 0 && at < row.size() ? row.get(at) : "";
    }
}
