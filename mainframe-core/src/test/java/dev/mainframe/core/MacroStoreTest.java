package dev.mainframe.core;

import dev.mainframe.core.Messages.Macro;
import dev.mainframe.core.Messages.MacrosRead;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The macros' file, {@code macros.csv} (docs/action-bar.md). */
class MacroStoreTest {

    @TempDir
    Path home;

    @Test
    void noFileIsNoMacrosAndNothingWrong() {
        assertEquals(new MacrosRead(List.of(), ""), MacroStore.read(home.resolve("macros.csv")));
    }

    @Test
    void rowsAreReadByTheirColumnsNamesInTheirOrder() throws Exception {
        Path file = home.resolve("macros.csv");
        Files.writeString(file, "﻿keys,Label,icon,colour,effect,confirm\r\n"
                + "git status{Enter},Status,REFRESH,teal,glow,\r\n"
                + "\"./deploy, then wait{Enter}\",Deploy,rocket,mauve,sparkle,\"Deploy to production?\"\r\n");
        MacrosRead r = MacroStore.read(file);
        assertEquals("", r.problem());
        assertEquals(List.of(
                new Macro(1, "Status", "refresh", Swatch.TEAL, Effect.GLOW, "git status{Enter}", "", ""),
                new Macro(2, "Deploy", "rocket", Swatch.INK, Effect.PLAIN, "./deploy, then wait{Enter}", "",
                        "Deploy to production?")), r.all(), "an unknown colour or effect is the first");
    }

    @Test
    void aRowThatDoesNothingIsLeftOffTheBarAndSaid() {
        MacrosRead r = MacroStore.parse("label,keys\r\nEmpty,\r\nOne,a{Enter}\r\n", Path.of("macros.csv"));
        assertEquals(1, r.all().size());
        assertEquals(1, r.all().getFirst().id(), "numbered among those on the bar");
        assertTrue(r.problem().contains("line 2 says no keys"), r.problem());
    }

    @Test
    void whatIsWrittenIsReadBack() {
        List<Macro> all = List.of(new Macro(1, "Quit, now", "stop", Swatch.RED, Effect.BOLD, "{Esc}:q!{Enter}", "",
                "Leave without saving?"));
        assertEquals(all, MacroStore.parse(MacroStore.format(all), Path.of("macros.csv")).all());
    }
}
