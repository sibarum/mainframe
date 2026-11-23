package dev.mainframe;

import dev.mainframe.core.Effect;
import dev.mainframe.core.MacroKeys;
import dev.mainframe.core.Messages.Macro;
import dev.mainframe.core.Swatch;
import dev.vexelray.framework.shell.Window;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.IconButton;
import dev.vexelray.gui.widget.Segment;
import dev.vexelray.gui.widget.TextField;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Macro window's page (docs/action-bar.md, *Editing one*): a macro's label, icon, colour and effect, a preview of
 * its button, the keys it presses and the question it asks first, each changed as it is touched; and Delete and Done.
 *
 * <h2>The macro shown is the window's own while it is open</h2>
 *
 * <p>The frame says which macro to show ({@code Editing}); from then on this page keeps that macro as the person
 * changes it ({@link #macro}), and the view sends the whole of it with each change. Nothing else changes what a macro
 * says (moving one or deleting it does not), so the page never waits on the frame's echo, and a touch made before the
 * echo of the last one is never lost to it. The frame's word counts again when it names another macro, or none.
 *
 * <p>Nothing is rebuilt: the icons and swatches are built once, and a change of macro only shows them otherwise, so
 * nothing changes in one frame. Built in the {@code TREE} phase into a window declared by name ({@code Recipes.macro}),
 * as Settings is.
 */
final class MacroPage {

    /** The window's name: {@code Messages.MACRO_WINDOW}, the frame's to show and hide, and {@code ottermate}'s. */
    static final String KEY = dev.mainframe.core.Messages.MACRO_WINDOW;

    static final int W = 640;
    static final int H = 700;

    /** How many icons a row of the library holds. */
    private static final int ICONS_PER_ROW = 10;

    /** What a script may refer to in this window, as {@code macro/<landmark>}. */
    static final String LABEL = "macro.label";
    static final String KEYS = "macro.keys";
    static final String KEYS_SAID = "macro.keys-said";
    static final String CONFIRM = "macro.confirm";
    static final String EFFECT = "macro.effect";
    static final String PREVIEW = "macro.preview";
    static final String DELETE = "macro.delete";
    static final String DONE = "macro.done";

    /** An icon of the library's landmark, {@code macro.icon.play}; a colour's, {@code macro.colour.teal}. */
    static String iconLandmark(String name) {
        return "macro.icon." + name;
    }

    static String colourLandmark(Swatch s) {
        return "macro.colour." + s.name().toLowerCase(java.util.Locale.ROOT);
    }

    static final String DOES = "macro.does";
    static final String SCRIPT = "macro.script";
    static final String SCRIPT_SAID = "macro.script-said";
    static final String CHOOSE = "macro.choose";
    static final String NEW_SCRIPT = "macro.new-script";
    static final String EDIT_SCRIPT = "macro.edit-script";

    private static final String NO_SCRIPT = "No script chosen yet: choose one, or make a new one.";

    private static final String SCRIPT_HINT = "It runs in the tab in front, typed at its prompt, so it sees the tab's "
            + "folder and environment, and can change them.";

    private static final String KEYS_HINT = "Text, and keys in braces: {Enter}, {Esc}, {Tab}, {Up}, {Ctrl+C}, {Alt+B}, "
            + "{F5}. {{} is a brace.";

    private final Gui gui;
    private final TextField label;
    private final TextField keys;
    private final Node keysSaid;
    private final TextField confirm;
    private final Segment<Effect> effect;
    private final Node outlineNote;
    private final MacroButton preview;
    private final Button delete;
    private final Button done;
    private final Segment<Boolean> does;
    private final Node keysRow;
    private final Node scriptRow;
    private final Node script;
    private final dev.vexelray.gui.widget.Tooltip scriptTip;
    private final Button choose;
    private final Button newScript;
    private final Button editScript;
    private final Node scriptSaid;
    /** Whether the script's row is shown: the window's own until a script is chosen ({@link #runsScript(boolean)}). */
    private boolean scripted;
    private final Map<String, IconButton> icons = new LinkedHashMap<>();
    private final Map<String, String> iconAt = new HashMap<>();
    private final Map<Swatch, IconButton> colours = new EnumMap<>(Swatch.class);
    private final Map<String, Swatch> colourAt = new HashMap<>();

    /** The macro shown, as the person has made it; empty before the frame names one. */
    private Optional<Macro> macro = Optional.empty();

    MacroPage(Window window) {
        this.gui = window.gui();

        label = new TextField(gui).name(LABEL);
        label.node().width(Length.rem(18f));
        gui.landmark(LABEL, label.node());

        List<Node> iconRows = new ArrayList<>();
        Node row = null;
        for (Map.Entry<String, Icon> e : MacroLook.ICONS.entrySet()) {
            if (icons.size() % ICONS_PER_ROW == 0) {
                row = gui.row().gap(Length.dp(4));
                iconRows.add(row);
            }
            IconButton b = new IconButton(gui, e.getValue(), e.getKey()).name(iconLandmark(e.getKey()))
                    .toggle(true).tip(e.getKey());
            gui.landmark(iconLandmark(e.getKey()), b.node());
            icons.put(e.getKey(), b);
            iconAt.put(b.address(), e.getKey());
            row.append(b.node());
        }
        Node iconGrid = gui.column().gap(Length.dp(4)).children(iconRows.toArray(Node[]::new));

        Node colourRow = gui.row().gap(Length.dp(4));
        for (Swatch s : Swatch.values()) {
            String name = s.name().charAt(0) + s.name().substring(1).toLowerCase(java.util.Locale.ROOT);
            IconButton b = new IconButton(gui, Icon.RECORD, name).name(colourLandmark(s))
                    .ink(MacroLook.COLOURS.get(s)).tip(name);
            gui.landmark(colourLandmark(s), b.node());
            colours.put(s, b);
            colourAt.put(b.address(), s);
            colourRow.append(b.node());
        }

        effect = new Segment<Effect>(gui).name(EFFECT).option("Plain", Effect.PLAIN).option("Glow", Effect.GLOW)
                .option("Shadow", Effect.SHADOW).option("Outline", Effect.OUTLINE).option("Bold", Effect.BOLD);
        effect.show(Effect.PLAIN);
        gui.landmark(EFFECT, effect.node());
        outlineNote = small("Outline is not drawn yet, so it shows plain (docs/framework-notes.md, FN-31).")
                .visible(false);

        preview = MacroButton.of(gui, PREVIEW);
        gui.landmark(PREVIEW, preview.button().node());

        keys = new TextField(gui).name(KEYS);
        keys.node().width(Length.FILL);
        gui.landmark(KEYS, keys.node());
        keysSaid = small(KEYS_HINT).width(Length.FILL);
        gui.landmark(KEYS_SAID, keysSaid);

        does = new Segment<Boolean>(gui).name(DOES).option("Presses keys", false).option("Runs a script", true);
        does.show(false);
        gui.landmark(DOES, does.node());

        script = gui.text(NO_SCRIPT).textColor(Role.INK).wordWrap(false).width(Length.FILL)
                .ellipsis(dev.vexelray.gui.core.text.Ellipsis.MIDDLE);
        scriptTip = new dev.vexelray.gui.widget.Tooltip(gui);
        gui.landmark(SCRIPT, script);
        choose = new Button(gui, "Choose…").name(CHOOSE);
        gui.landmark(CHOOSE, choose.node());
        newScript = new Button(gui, "New script").name(NEW_SCRIPT);
        gui.landmark(NEW_SCRIPT, newScript.node());
        new dev.vexelray.gui.widget.Tooltip(gui).attach(newScript.node(), "Make a script in ~/.mainframe/macros, in the "
                + "language of the shell new tabs run, and open it in VexelRay IDE.");
        editScript = new Button(gui, "Edit").name(EDIT_SCRIPT).enabled(false);
        gui.landmark(EDIT_SCRIPT, editScript.node());
        scriptSaid = small(SCRIPT_HINT).width(Length.FILL);
        gui.landmark(SCRIPT_SAID, scriptSaid);

        keysRow = row("Presses", gui.column().gap(Length.dp(4)).width(Length.FILL).children(keys.node(), keysSaid));
        scriptRow = row("Runs", gui.column().gap(Length.dp(6)).width(Length.FILL).children(script,
                gui.row().gap(Length.dp(8)).children(choose.node(), newScript.node(), editScript.node()), scriptSaid))
                .visible(false);

        confirm = new TextField(gui).name(CONFIRM);
        confirm.node().width(Length.FILL);
        gui.landmark(CONFIRM, confirm.node());

        delete = new Button(gui, "Delete…").name(DELETE);
        gui.landmark(DELETE, delete.node());
        done = new Button(gui, "Done").kind(Button.Kind.PRIMARY).name(DONE);
        gui.landmark(DONE, done.node());

        Node body = gui.column().gap(Length.rem(0.9f)).padding(Length.rem(1.5f)).width(Length.FILL)
                .height(Length.grow(1f))
                .children(
                        row("Label", label.node()),
                        row("Icon", iconGrid),
                        row("Colour", colourRow),
                        row("Effect", gui.column().gap(Length.dp(4)).children(effect.node(), outlineNote)),
                        row("Looks like", preview.button().node()),
                        row("Does", does.node()),
                        keysRow,
                        scriptRow,
                        row("Ask first", gui.column().gap(Length.dp(4)).width(Length.FILL).children(confirm.node(),
                                small("Asked before it presses anything, with Run and Cancel. Blank: it runs at once."))),
                        gui.box().height(Length.grow(1f)),
                        gui.row().gap(Length.dp(8)).width(Length.FILL).children(delete.node(),
                                gui.box().width(Length.grow(1f)), done.node()));
        gui.root().direction(Direction.COLUMN)
                .background(Role.PAGE)
                .children(window.titleBar().node(), body);
    }

    private Node row(String name, Node control) {
        return gui.row().gap(Length.rem(1f)).alignItems(AlignItems.START).width(Length.FILL).children(
                gui.text(name).textColor(Role.DIM).width(Length.rem(6.5f)),
                gui.column().width(Length.grow(1f)).alignItems(AlignItems.START).children(control));
    }

    private Node small(String text) {
        return gui.text(text).textSize(Length.rem(0.8125f)).textColor(Role.DIM);
    }

    /**
     * The frame names the macro to show. Another macro than the one shown is shown whole, its words put in the fields;
     * the same one keeps what the person has made of it (see the class's note); none leaves the page as it was, since
     * the window is being put away.
     */
    void editing(Optional<Macro> named) {
        if (named.isEmpty() || macro.map(Macro::id).equals(named.map(Macro::id))) {
            return;
        }
        macro = named;
        Macro m = named.get();
        label.text(m.label());
        keys.text(m.keys());
        confirm.text(m.confirm());
        runsScript(!m.script().isBlank());
        show(m);
    }

    /**
     * Show the script's row, or the keys': what the person chose under <i>Does</i>. The window's own until a script is
     * chosen, since a macro with no script yet presses its keys; so choosing <i>Runs a script</i> changes nothing yet.
     */
    void runsScript(boolean on) {
        scripted = on;
        does.show(on);
        keysRow.visible(!on);
        scriptRow.visible(on);
        scriptProblem("");
    }

    /** Whether the script's row is shown. */
    boolean runsScript() {
        return scripted;
    }

    /** Why the script could not be made or opened, or the row's own words when {@code why} is blank. */
    void scriptProblem(String why) {
        scriptSaid.text(why.isBlank() ? SCRIPT_HINT : why).textColor(why.isBlank() ? Role.DIM : Role.DANGER);
    }

    /** The person changed the macro: it is {@code m} now. Shown, and kept as what the next change is made from. */
    void changed(Macro m) {
        macro = Optional.of(m);
        show(m);
    }

    /** Everything but the fields, which say what the person typed: the icon and colour chosen, the effect, the preview. */
    private void show(Macro m) {
        String icon = MacroLook.ICONS.containsKey(m.icon()) ? m.icon() : MacroLook.ICONS.keySet().iterator().next();
        icons.forEach((name, b) -> b.on(name.equals(icon)));
        colours.forEach((s, b) -> b.icon(s == m.colour() ? Icon.SUCCESS : Icon.RECORD));
        effect.show(m.effect());
        outlineNote.visible(m.effect() == Effect.OUTLINE);
        preview.show(m);
        MacroKeys.Spelled spelled = MacroKeys.parse(m.keys());
        keysSaid.text(spelled.ok() ? KEYS_HINT : spelled.problem())
                .textColor(spelled.ok() ? Role.DIM : Role.DANGER);
        String path = m.script().isBlank() ? NO_SCRIPT : m.script();
        script.text(path).textColor(m.script().isBlank() ? Role.FAINT : Role.INK);
        scriptTip.attach(script, path);
        editScript.enabled(!m.script().isBlank());
    }

    /** The macro shown, as the person has made it. */
    Optional<Macro> macro() {
        return macro;
    }

    /** The library's icon a button is, by its address. */
    Optional<String> icon(String address) {
        return Optional.ofNullable(iconAt.get(address));
    }

    /** The swatch a button is, by its address. */
    Optional<Swatch> colour(String address) {
        return Optional.ofNullable(colourAt.get(address));
    }

    Gui gui() {
        return gui;
    }

    String labelAddress() {
        return label.address();
    }

    String keysAddress() {
        return keys.address();
    }

    String confirmAddress() {
        return confirm.address();
    }

    String effectAddress() {
        return effect.address();
    }

    String deleteAddress() {
        return delete.address();
    }

    String doesAddress() {
        return does.address();
    }

    String chooseAddress() {
        return choose.address();
    }

    String newScriptAddress() {
        return newScript.address();
    }

    String editScriptAddress() {
        return editScript.address();
    }

    String doneAddress() {
        return done.address();
    }

    String iconAddress(String name) {
        return icons.get(name).address();
    }

    String colourAddress(Swatch s) {
        return colours.get(s).address();
    }

    /** What the keys line says now: for a test. */
    boolean keysWrong() {
        return macro.map(m -> !MacroKeys.parse(m.keys()).ok()).orElse(false);
    }
}
