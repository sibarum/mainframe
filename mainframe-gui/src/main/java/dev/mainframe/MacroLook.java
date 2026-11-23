package dev.mainframe;

import dev.mainframe.core.Effect;
import dev.mainframe.core.Swatch;
import dev.vexelray.gui.core.style.Oklab;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.icons.IconView;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * How a macro's button looks (docs/action-bar.md, *The library*): the icons a macro may wear, by the name its file
 * gives, its colours as roles of the look in force, and its icon's effects. Values only; the view applies them.
 *
 * <h2>The colours follow the look</h2>
 *
 * <p>Each swatch but ink is a hue at the accent's lightness and about the danger colour's strength, worked out from the
 * palette as the theme's own {@link Role#CAUTION} and {@link Role#SUCCESS} are, so a macro reads in the light look and
 * the dark with nothing declared per look.
 *
 * <h2>Outline is drawn plain</h2>
 *
 * <p>{@code IconView.outline} draws only where the canvas shader was composed with {@code Effects.OUTLINE}, and the
 * framework's shader is not, with no way for an application to add it (docs/framework-notes.md, FN-31). So an outlined
 * macro is kept as the file says, and drawn as a plain one until the framework can.
 */
final class MacroLook {

    /** The icons on offer, by the name a macro's file gives, in the order a picker would show them. The first is the default. */
    static final Map<String, Icon> ICONS = icons();

    static final Map<Swatch, Role> COLOURS = colours();

    static final Map<Effect, Consumer<IconView>> EFFECTS = effects();

    private MacroLook() {
    }

    /** The icon called {@code name}; one the library does not have is its first. */
    static Icon icon(String name) {
        return ICONS.getOrDefault(name, ICONS.values().iterator().next());
    }

    private static Map<String, Icon> icons() {
        Map<String, Icon> m = new LinkedHashMap<>();
        m.put("play", Icon.PLAY);
        m.put("stop", Icon.STOP);
        m.put("pause", Icon.PAUSE);
        m.put("refresh", Icon.REFRESH);
        m.put("save", Icon.SAVE);
        m.put("trash", Icon.TRASH);
        m.put("search", Icon.SEARCH);
        m.put("terminal", Icon.TERMINAL);
        m.put("shell", Icon.SHELL);
        m.put("folder", Icon.FOLDER);
        m.put("file", Icon.FILE);
        m.put("edit", Icon.EDIT);
        m.put("copy", Icon.COPY);
        m.put("paste", Icon.PASTE);
        m.put("up", Icon.ARROW_UP);
        m.put("down", Icon.ARROW_DOWN);
        m.put("enter", Icon.KEY_ENTER);
        m.put("esc", Icon.KEY_ESC);
        m.put("bookmark", Icon.BOOKMARK);
        m.put("link", Icon.LINK);
        m.put("lock", Icon.LOCK);
        m.put("bell", Icon.NOTIFICATION);
        m.put("settings", Icon.SETTINGS);
        m.put("caution", Icon.CAUTION);
        m.put("success", Icon.SUCCESS);
        m.put("workspace", Icon.WORKSPACE);
        m.put("automation", Icon.AUTOMATION);
        m.put("home", Icon.HOME);
        m.put("record", Icon.RECORD);
        m.put("step", Icon.STEP);
        return Collections.unmodifiableMap(m);
    }

    /** A hue at the accent's lightness, as strong as the theme's caution colour: the derivation Role.CAUTION uses. */
    private static Role hue(double degrees) {
        return p -> Oklab.polar(p.accent().l(), p.danger().chroma() * 0.85, degrees).toColor();
    }

    private static Map<Swatch, Role> colours() {
        Map<Swatch, Role> m = new EnumMap<>(Swatch.class);
        m.put(Swatch.INK, Role.INK);
        m.put(Swatch.BLUE, hue(250));
        m.put(Swatch.TEAL, hue(195));
        m.put(Swatch.GREEN, hue(145));
        m.put(Swatch.AMBER, hue(85));
        m.put(Swatch.ORANGE, hue(55));
        m.put(Swatch.RED, hue(25));
        m.put(Swatch.VIOLET, hue(305));
        return Collections.unmodifiableMap(m);
    }

    /** Each effect, set whole: every one names all four settings, so changing from one to another leaves nothing behind. */
    private static Map<Effect, Consumer<IconView>> effects() {
        Map<Effect, Consumer<IconView>> m = new EnumMap<>(Effect.class);
        m.put(Effect.PLAIN, v -> v.glow(0f).shadow(0f).weight(0f));
        m.put(Effect.GLOW, v -> v.glow(0.15f).shadow(0f).weight(0f));
        m.put(Effect.SHADOW, v -> v.glow(0f).shadow(0.07f).weight(0f));
        m.put(Effect.OUTLINE, v -> v.glow(0f).shadow(0f).weight(0f));   // drawn plain: FN-31
        m.put(Effect.BOLD, v -> v.glow(0f).shadow(0f).weight(0.04f));
        return Collections.unmodifiableMap(m);
    }
}
