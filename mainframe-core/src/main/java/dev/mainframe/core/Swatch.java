package dev.mainframe.core;

/**
 * The colour a macro's button is drawn in (docs/action-bar.md, *The library*): one of eight, each a hue the view works
 * out from the look in force, so a macro reads in the light look and the dark. What is saved is the name.
 */
public enum Swatch {
    INK, BLUE, TEAL, GREEN, AMBER, ORANGE, RED, VIOLET;

    /** The swatch a saved name stands for; anything unknown is {@link #INK}. */
    static Swatch named(String name) {
        for (Swatch s : values()) {
            if (s.name().equalsIgnoreCase(name.strip())) {
                return s;
            }
        }
        return INK;
    }
}
