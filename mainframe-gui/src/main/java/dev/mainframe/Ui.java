package dev.mainframe;

import dev.mainframe.core.TabMotion;
import dev.vexelray.framework.core.WindowCommand;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.input.Menu;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.LayoutEnums.Direction;
import dev.vexelray.gui.core.layout.LayoutEnums.Justify;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.icons.IconView;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.IconButton;
import dev.vexelray.gui.widget.Tabs;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.gui.widget.TitleBar;
import sibarum.atchung.Sender;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The window: the framework's title bar, with the application's Terminal menu after its lockup, over the tab bar,
 * whose pages are the tabs' terminals.
 *
 * <h2>It holds no state</h2>
 *
 * <p>The tabs are the view's to add and remove, as the frame says; this only builds the regions once and keeps them,
 * and the view shows, hides and fills them. Nothing is rebuilt, so nothing on screen changes in one frame: a tab
 * arriving slides in ({@link Motion#change}), and the rename field fades in and out.
 *
 * <h2>The bar's end</h2>
 *
 * <p>The + (a new tab) and the rename field stand at the tab bar's right
 * end. {@code Tabs} has no place for an application's own nodes beside its headers, nor over one, so they float in a
 * box round the tabs, pushed to its right edge (a floated node is kept inside its parent), and the rename field is
 * there rather than over the header it renames (docs/framework-notes.md, FN-10).
 *
 * <p>Built in the {@code TREE} phase, before there is a window, and needing none: that is what lets a test build the
 * real tree headless.
 */
final class Ui {

    /** The application's menu after the lockup; a script reaches it as {@code TitleBar.menuLandmark(TERMINAL_MENU)}. */
    static final String TERMINAL_MENU = "terminal";

    private final TitleBar titleBar;
    private final Tabs tabs;
    private final IconButton plus;
    private final TextField rename;
    private final Map<TabMotion, Consumer<Tabs>> motions = new EnumMap<>(TabMotion.class);
    private final Node renaming;
    private final Node actionBar;
    private final Node macros;
    private final IconButton newMacro;
    private final TextField text;
    private final Button send;

    Ui(Gui gui, Motion motion, TitleBar titleBar) {
        this.titleBar = titleBar;
        // Always shown, even with one tab: the + stands at its end (docs/shape.md, ruled).
        tabs = new Tabs(gui).name("tabs").closable(false).slide(motion.change);
        tabs.node().width(Length.FILL).height(Length.grow(1f));
        motions.put(TabMotion.SLIDE, t -> t.slide(motion.change));
        motions.put(TabMotion.FADE, t -> t.crossfade(motion.change));
        motions.put(TabMotion.NONE, t -> t.slide(null));
        gui.landmark(Landmarks.TABS, tabs.node());

        plus = new IconButton(gui, Icon.PLUS, "New tab").name(Landmarks.NEW_TAB);
        gui.landmark(Landmarks.NEW_TAB, plus.node());

        rename = new TextField(gui).name(Landmarks.RENAME);
        rename.node().width(Length.rem(12f));
        gui.landmark(Landmarks.RENAME, rename.node());
        renaming = gui.row().gap(Length.dp(6)).alignItems(AlignItems.CENTER).visible(false)
                .children(gui.text("Rename to").textColor(Role.INK), rename.node());

        Node end = gui.row().gap(Length.dp(6)).alignItems(AlignItems.CENTER)
                .padding(Length.dp(3), Length.dp(6))
                .children(renaming, plus.node())
                // Far right: a floated node is clamped inside its parent, so this lands against the right edge.
                .floatAt(Length.rem(10_000f), Length.ZERO);
        Node body = gui.box().width(Length.FILL).height(Length.grow(1f)).children(tabs.node(), end);

        // The action bar (docs/action-bar.md): a row of the root's column under the tabs' box, so showing it takes its
        // height from the terminal rather than covering it. Built once and only shown and hidden.
        text = new TextField(gui).name(Landmarks.ACTION_TEXT).multiline(true).wordWrap(true)
                // It keeps its slot: growing over its neighbours would cover the terminal, which is what the bar is not.
                .overhang(false);
        text.node().width(Length.grow(1f)).height(Length.rem(4.5f));
        gui.landmark(Landmarks.ACTION_TEXT, text.node());
        // Send is the Enter key's symbol, since Enter is what it presses: the framework's primary Button with its label
        // left empty and the icon put before it, as MacroButton does, and no gap so the icon sits in the middle.
        // IconButton is icon-only but never filled (docs/framework-notes.md, FN-32). The row stretches it to the
        // field's height, so the two line up top and bottom.
        send = new Button(gui, "").kind(Button.Kind.PRIMARY).name(Landmarks.ACTION_SEND);
        IconView sendIcon = IconView.of(gui, Icon.KEY_ENTER).size(Length.rem(1.5f)).tint(Role.ON_ACTION);
        sendIcon.node().hitInert(true);
        send.node().gap(Length.ZERO).justify(Justify.CENTER);
        send.node().insert(sendIcon.node(), 0);
        gui.landmark(Landmarks.ACTION_SEND, send.node());
        // The person's macros, above the field: the view keeps a button per macro and arranges them here, the + last,
        // which makes a new one. So the row is there with none, and the + is how the first is made. More than fit
        // scroll sideways.
        newMacro = new IconButton(gui, Icon.PLUS, "New macro").name(Landmarks.NEW_MACRO);
        gui.landmark(Landmarks.NEW_MACRO, newMacro.node());
        macros = gui.row().gap(Length.dp(6)).alignItems(AlignItems.CENTER).width(Length.FILL).scroll(true, false)
                .children(newMacro.node());
        gui.landmark(Landmarks.MACROS, macros);
        Node input = gui.row().gap(Length.dp(8)).alignItems(AlignItems.STRETCH).width(Length.FILL)
                .children(text.node(), send.node());
        actionBar = gui.column().gap(Length.dp(6)).width(Length.FILL)
                .padding(Length.dp(6), Length.dp(8)).background(Role.PANEL).visible(false)
                .children(macros, input);
        gui.landmark(Landmarks.ACTION_BAR, actionBar);

        // The brand sheet's wordmark in the lockup, rather than the name in the bar's type (Wordmark).
        TitleBar.Wordmark wordmark = Wordmark.bar(gui);
        titleBar.wordmark(wordmark);
        gui.landmark(Landmarks.WORDMARK, wordmark.node());
        // No title after the menus: the wordmark already says whose window it is, and the title, in the menus' shade,
        // read as a menu that did nothing when clicked (FN-27). The OS's window title stays the app's.
        titleBar.title("");

        titleBar.menu(TERMINAL_MENU, "Terminal", Menu.NONE);

        gui.root().direction(Direction.COLUMN)
                .background(Role.PAGE)
                .children(titleBar.node(), body, actionBar);
    }

    TextField actionText() {
        return text;
    }

    Button send() {
        return send;
    }

    /** Show the action bar, or not: the terminal above gives it its height, or takes it back. */
    void actionBar(boolean shown) {
        actionBar.visible(shown);
    }

    /** The row the macros' buttons stand in, in their order, then the +: the view's to fill ({@code arrange}). */
    Node macros() {
        return macros;
    }

    /** The + at the end of the macros: a new one. */
    IconButton newMacro() {
        return newMacro;
    }

    Tabs tabs() {
        return tabs;
    }

    IconButton plus() {
        return plus;
    }

    TextField rename() {
        return rename;
    }

    /** How the bar changes tabs from now on, as Settings says. */
    void motion(TabMotion m) {
        motions.get(m).accept(tabs);
    }

    /** Show the rename field holding {@code text}, all of it selected so typing replaces it; or put it away. */
    void renaming(boolean on, String text) {
        if (on) {
            rename.text(text).select(0, text.length());
        }
        renaming.visible(on);
    }

    /**
     * The Terminal menu, declared again. Each line names the key-map action it stands for, so it says that action's
     * chord as the person has it now; those chords work from the action bar's field, and Ctrl+Shift+B from anywhere.
     * The menu is how to reach a command with the keyboard in the terminal and the bar hidden.
     */
    void menu(boolean actionBar, Sender<Intent> intents, Sender<WindowCommand> windows,
              Sender<dev.mainframe.core.Messages.OpenAsked> open,
              Sender<dev.mainframe.core.Messages.EditWorkspaces> edit) {
        Menu menu = Menu.builder()
                .item("New tab", intents, new Intent(Intent.Command.NEW_TAB)).command("tab.new")
                .item(Icon.OPEN, "Open…", open, new dev.mainframe.core.Messages.OpenAsked()).command("app.open")
                .item("Close tab", intents, new Intent(Intent.Command.CLOSE_TAB)).command("tab.close")
                .item("Rename tab…", intents, new Intent(Intent.Command.RENAME)).command("tab.rename")
                .item("Workspaces…", edit, new dev.mainframe.core.Messages.EditWorkspaces("", false))
                .separator()
                .item("Next tab", intents, new Intent(Intent.Command.NEXT_TAB)).command("tab.next")
                .item("Previous tab", intents, new Intent(Intent.Command.PREVIOUS_TAB)).command("tab.previous")
                .separator()
                .item("Larger text", intents, new Intent(Intent.Command.LARGER)).command("view.larger")
                .item("Smaller text", intents, new Intent(Intent.Command.SMALLER)).command("view.smaller")
                .item("Normal text size", intents, new Intent(Intent.Command.NORMAL)).command("view.normal")
                .item("Action bar", intents, new Intent(Intent.Command.ACTION_BAR)).command("view.actionbar")
                .toggle(actionBar)
                .separator()
                .item(Icon.SETTINGS, "Settings…", windows, WindowCommand.show(SettingsPage.KEY)).command("app.settings")
                .build();
        titleBar.menu(TERMINAL_MENU, "Terminal", menu);
    }
}
