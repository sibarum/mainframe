package dev.mainframe.core;

/**
 * How a macro's icon is drawn (docs/action-bar.md, *The library*): as it is, with a glow of its colour, with a shadow,
 * outlined, or bold. The view gives each its {@code IconView} setting; what is saved is the name.
 */
public enum Effect {
    PLAIN, GLOW, SHADOW, OUTLINE, BOLD;

    /** The effect a saved name stands for; anything unknown is {@link #PLAIN}. */
    static Effect named(String name) {
        for (Effect e : values()) {
            if (e.name().equalsIgnoreCase(name.strip())) {
                return e;
            }
        }
        return PLAIN;
    }
}
