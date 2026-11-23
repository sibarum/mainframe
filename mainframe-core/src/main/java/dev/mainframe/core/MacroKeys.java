package dev.mainframe.core;

import sibarum.tactroller.api.Key;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A key macro's keys, as the person spells them (docs/action-bar.md, *Macros*): text as itself, and in braces what is
 * not text, a key with any of Ctrl, Alt and Shift before it: {@code git status{Enter}}, {@code {Ctrl+C}},
 * {@code {Up}{Enter}}, {@code {Esc}:wq{Enter}}. {@code {{} is a brace.
 *
 * <p>This only reads the spelling. What each key sends is the terminal's to say, since it depends on what the program
 * asked for (application cursor keys): the view hands each {@link Stroke} to its screen, as a key pressed there would
 * be. So a macro's {@code {Up}} is exactly the Up key.
 */
public final class MacroKeys {

    /** One thing a macro does: text typed, or a key pressed with its modifiers. */
    public record Stroke(String text, Optional<Key> key, boolean ctrl, boolean alt, boolean shift) {

        static Stroke typed(String text) {
            return new Stroke(text, Optional.empty(), false, false, false);
        }

        /** Whether this is Enter: what makes a tab count as submitted to. */
        public boolean enter() {
            return key.filter(k -> k == Key.ENTER).isPresent() || text.indexOf('\r') >= 0;
        }
    }

    /** The strokes a spelling comes to, or why it comes to none: {@code problem} is blank when it is good. */
    public record Spelled(List<Stroke> strokes, String problem) {

        public Spelled {
            strokes = List.copyOf(strokes);
        }

        public boolean ok() {
            return problem.isEmpty();
        }

        static Spelled wrong(String problem) {
            return new Spelled(List.of(), problem);
        }
    }

    /** The keys a name in braces stands for, by its name in lower case. Letters are found by themselves. */
    private static final Map<String, Key> KEYS = Map.ofEntries(
            Map.entry("enter", Key.ENTER), Map.entry("return", Key.ENTER),
            Map.entry("esc", Key.ESCAPE), Map.entry("escape", Key.ESCAPE),
            Map.entry("backspace", Key.BACKSPACE),
            Map.entry("up", Key.UP), Map.entry("down", Key.DOWN), Map.entry("left", Key.LEFT), Map.entry("right", Key.RIGHT),
            Map.entry("home", Key.HOME), Map.entry("end", Key.END),
            Map.entry("insert", Key.INSERT), Map.entry("ins", Key.INSERT),
            Map.entry("delete", Key.DELETE), Map.entry("del", Key.DELETE),
            Map.entry("pageup", Key.PAGE_UP), Map.entry("pgup", Key.PAGE_UP),
            Map.entry("pagedown", Key.PAGE_DOWN), Map.entry("pgdn", Key.PAGE_DOWN),
            Map.entry("f1", Key.F1), Map.entry("f2", Key.F2), Map.entry("f3", Key.F3), Map.entry("f4", Key.F4),
            Map.entry("f5", Key.F5), Map.entry("f6", Key.F6), Map.entry("f7", Key.F7), Map.entry("f8", Key.F8),
            Map.entry("f9", Key.F9), Map.entry("f10", Key.F10), Map.entry("f11", Key.F11), Map.entry("f12", Key.F12));

    /** The letter keys, by their letter in lower case: read off the enum, since nothing here looks a name up by reflection. */
    private static final Map<Character, Key> LETTERS = letters();

    private MacroKeys() {
    }

    private static Map<Character, Key> letters() {
        java.util.HashMap<Character, Key> m = new java.util.HashMap<>();
        for (Key k : Key.values()) {
            String n = k.name();
            if (n.length() == 1 && n.charAt(0) >= 'A' && n.charAt(0) <= 'Z') {
                m.put(Character.toLowerCase(n.charAt(0)), k);
            }
        }
        return Map.copyOf(m);
    }

    /** Read {@code spelled}. Nothing in it is refused for being odd, only for being something no key is. */
    public static Spelled parse(String spelled) {
        List<Stroke> out = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < spelled.length()) {
            char c = spelled.charAt(i);
            if (c == '{' && spelled.startsWith("{{}", i)) {
                text.append('{');
                i += 3;
                continue;
            }
            if (c != '{') {
                if (c < 0x20 || c == 0x7f) {
                    return Spelled.wrong("A control character is in the text; spell the key in braces, as {Enter}.");
                }
                text.append(c);
                i++;
                continue;
            }
            int close = spelled.indexOf('}', i + 1);
            if (close < 0) {
                return Spelled.wrong("A { is not closed: \"" + spelled.substring(i) + "\". A brace itself is {{}.");
            }
            Optional<Stroke> key = chord(spelled.substring(i + 1, close));
            if (key.isEmpty()) {
                return Spelled.wrong("No key is called {" + spelled.substring(i + 1, close) + "}. Keys are Enter, Esc, "
                        + "Tab, Space, Backspace, Up, Down, Left, Right, Home, End, Insert, Delete, PageUp, PageDown, "
                        + "F1 to F12, and a letter with Ctrl or Alt, as {Ctrl+C}.");
            }
            if (!text.isEmpty()) {
                out.add(Stroke.typed(text.toString()));
                text.setLength(0);
            }
            out.add(key.get());
            i = close + 1;
        }
        if (!text.isEmpty()) {
            out.add(Stroke.typed(text.toString()));
        }
        return new Spelled(out, "");
    }

    /** What is between the braces: {@code Ctrl+Alt+X}, {@code Shift+Tab}, {@code Enter}. Empty when it is no key. */
    private static Optional<Stroke> chord(String inside) {
        String[] parts = inside.split("\\+", -1);
        boolean ctrl = false;
        boolean alt = false;
        boolean shift = false;
        for (int p = 0; p < parts.length - 1; p++) {
            switch (parts[p].strip().toLowerCase(Locale.ROOT)) {
                case "ctrl", "control" -> ctrl = true;
                case "alt" -> alt = true;
                case "shift" -> shift = true;
                default -> {
                    return Optional.empty();
                }
            }
        }
        String name = parts[parts.length - 1].strip().toLowerCase(Locale.ROOT);
        boolean mods = ctrl || alt || shift;
        if (name.equals("tab")) {
            // Tab is typing to a terminal, not a key it spells: as the screen sends it.
            return ctrl || alt ? Optional.empty() : Optional.of(Stroke.typed(shift ? "\u001b[Z" : "\t"));
        }
        if (name.equals("space")) {
            return mods ? Optional.empty() : Optional.of(Stroke.typed(" "));
        }
        Key key = KEYS.get(name);
        if (key != null) {
            return Optional.of(new Stroke("", Optional.of(key), ctrl, alt, shift));
        }
        if (name.length() == 1 && name.charAt(0) >= 'a' && name.charAt(0) <= 'z') {
            if (ctrl == alt) {
                // A letter alone, or Shift and a letter, is text; Ctrl and Alt together is no key a terminal spells.
                return ctrl || inside.isBlank() ? Optional.empty()
                        : Optional.of(Stroke.typed(shift ? name.toUpperCase(Locale.ROOT) : name));
            }
            return Optional.of(new Stroke("", Optional.of(LETTERS.get(name.charAt(0))), ctrl, alt, shift));
        }
        return Optional.empty();
    }
}
