package dev.mainframe.core;

import dev.mainframe.core.Messages.Macro;
import dev.vexelray.runtime.home.Settings;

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
 * <p>Nothing in a row stops the rest: an unknown colour or effect is the first. A row with no keys and no script is
 * kept (a macro just made has none yet) and says so when clicked. Whether its keys are spelled right is asked when it
 * is clicked ({@link MacroKeys}) and in the Macro window, so a row with a typo still shows, and says what is wrong.
 * The file is written whole by {@link WriteMacros} after every change the Macro window or a macro's menu makes.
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
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (row.stream().allMatch(String::isBlank)) {
                continue;   // ",,," is a line with nothing on it
            }
            macros.add(new Macro(macros.size() + 1, field(header, row, "label").strip(),
                    field(header, row, "icon").strip().toLowerCase(Locale.ROOT),
                    Swatch.named(field(header, row, "colour")), Effect.named(field(header, row, "effect")),
                    field(header, row, "keys"), field(header, row, "script").strip(),
                    field(header, row, "confirm").strip()));
        }
        return new Messages.MacrosRead(macros, "");
    }

    /** Write {@code macros} to {@code file}, whole: to a sibling first, then moved into place, as a workspace is. */
    static void write(Path file, List<Macro> macros) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, format(macros), StandardCharsets.UTF_8);
        Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE);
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
