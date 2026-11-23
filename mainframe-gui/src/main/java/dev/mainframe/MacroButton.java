package dev.mainframe;

import dev.mainframe.core.Messages.Macro;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.icons.IconView;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Tooltip;

/**
 * A macro's button, as the action bar and the Macro window's preview both draw it: the framework's {@code Button},
 * with the macro's icon put before its label, so the press, the pointer's feedback and the focus are the framework's.
 * Built once and changed in place ({@link #show}).
 */
record MacroButton(Button button, IconView icon, Tooltip tip) {

    /** A button named {@code name} in its tree, saying nothing until it is shown a macro. */
    static MacroButton of(Gui gui, String name) {
        Button button = new Button(gui, "").name(name);
        IconView icon = IconView.of(gui, MacroLook.icon("")).size(Length.rem(1f));
        icon.node().hitInert(true);
        button.node().insert(icon.node(), 0);
        return new MacroButton(button, icon, new Tooltip(gui));
    }

    /** Say {@code m}: its label, icon, colour and effect, and in a tooltip what it does. */
    void show(Macro m) {
        button.label(m.label());
        icon.icon(MacroLook.icon(m.icon())).tint(MacroLook.COLOURS.get(m.colour()));
        MacroLook.EFFECTS.get(m.effect()).accept(icon);
        String does = !m.script().isBlank() ? "Runs " + m.script()
                : m.keys().isEmpty() ? "Presses nothing yet" : "Presses " + m.keys();
        tip.attach(button.node(), m.confirm().isBlank() ? does : does + ", after asking.");
    }
}
