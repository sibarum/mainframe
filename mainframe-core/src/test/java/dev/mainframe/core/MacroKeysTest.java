package dev.mainframe.core;

import dev.mainframe.core.MacroKeys.Spelled;
import dev.mainframe.core.MacroKeys.Stroke;
import org.junit.jupiter.api.Test;
import sibarum.tactroller.api.Key;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How a key macro's spelling is read (docs/action-bar.md, *Macros*). */
class MacroKeysTest {

    private static Stroke text(String t) {
        return new Stroke(t, Optional.empty(), false, false, false);
    }

    private static Stroke key(Key k, boolean ctrl, boolean alt, boolean shift) {
        return new Stroke("", Optional.of(k), ctrl, alt, shift);
    }

    @Test
    void textAndKeysInBraces() {
        Spelled s = MacroKeys.parse("git status{Enter}");
        assertTrue(s.ok());
        assertEquals(List.of(text("git status"), key(Key.ENTER, false, false, false)), s.strokes());
        assertTrue(s.strokes().getLast().enter());
    }

    @Test
    void modifiersInAnyCaseAndKeysByEitherName() {
        assertEquals(List.of(key(Key.C, true, false, false)), MacroKeys.parse("{Ctrl+C}").strokes());
        assertEquals(List.of(key(Key.X, false, true, true)), MacroKeys.parse("{alt+SHIFT+x}").strokes());
        assertEquals(List.of(key(Key.ESCAPE, false, false, false), text(":wq"), key(Key.ENTER, false, false, false)),
                MacroKeys.parse("{Esc}:wq{Return}").strokes());
        assertEquals(List.of(key(Key.PAGE_UP, false, false, true)), MacroKeys.parse("{Shift+PgUp}").strokes());
        assertEquals(List.of(key(Key.F12, false, false, false)), MacroKeys.parse("{F12}").strokes());
    }

    @Test
    void tabSpaceAndALetterAloneAreText() {
        assertEquals(List.of(text("\t")), MacroKeys.parse("{Tab}").strokes());
        assertEquals(List.of(text("\u001b[Z")), MacroKeys.parse("{Shift+Tab}").strokes());
        assertEquals(List.of(text(" ")), MacroKeys.parse("{Space}").strokes());
        assertEquals(List.of(text("Q")), MacroKeys.parse("{Shift+q}").strokes());
    }

    @Test
    void aBraceIsSpelledAsOne() {
        assertEquals(List.of(text("echo {"), key(Key.ENTER, false, false, false)),
                MacroKeys.parse("echo {{}{Enter}").strokes());
        assertEquals(List.of(text("a } b")), MacroKeys.parse("a } b").strokes(), "a closing brace alone is itself");
    }

    @Test
    void whatNoKeyIsIsSaid() {
        for (String wrong : List.of("{Hyper+Q}", "{Ctrl+Alt+Q}", "{Ctrl+Tab}", "{}", "{Ctrl+Space}", "ls{Enter")) {
            Spelled s = MacroKeys.parse(wrong);
            assertFalse(s.ok(), wrong);
            assertTrue(s.strokes().isEmpty(), wrong);
        }
        assertTrue(MacroKeys.parse("ls{Enter").problem().contains("not closed"));
        assertFalse(MacroKeys.parse("a\u0003b").ok(), "a control character must be spelled as a key");
    }

    @Test
    void nothingIsNothing() {
        assertEquals(new Spelled(List.of(), ""), MacroKeys.parse(""));
    }
}
