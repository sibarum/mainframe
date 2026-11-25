package dev.mainframe;

import dev.mainframe.Intent.Command;
import dev.mainframe.core.Messages.AddTab;
import dev.mainframe.core.Messages.ChangePrefs;
import dev.mainframe.core.Messages.Preferences;
import dev.mainframe.core.Messages.Prefs;
import dev.mainframe.core.Messages.CloseAsked;
import dev.mainframe.core.Messages.CloseTab;
import dev.mainframe.core.Messages.Front;
import dev.mainframe.core.Messages.Fronted;
import dev.mainframe.core.Messages.Header;
import dev.mainframe.core.Messages.NewTab;
import dev.mainframe.core.Messages.OpenAsked;
import dev.mainframe.core.Messages.EditWorkspaces;
import dev.mainframe.core.Messages.EditEnv;
import dev.mainframe.core.Messages.TypeInto;
import dev.mainframe.core.Messages.Touched;
import dev.mainframe.core.Messages.Notice;
import dev.mainframe.core.Messages.Output;
import dev.mainframe.core.Messages.Rename;
import dev.mainframe.core.Messages.Resized;
import dev.mainframe.core.Messages.Retitled;
import dev.mainframe.core.Messages.Shown;
import dev.mainframe.core.Messages.Submitted;
import dev.mainframe.core.Messages.Typed;
import dev.mainframe.core.Messages.Macro;
import dev.mainframe.core.Messages.MacroClicked;
import dev.mainframe.core.Messages.Macros;
import dev.mainframe.core.Messages.Play;
import dev.mainframe.core.Messages.NewMacro;
import dev.mainframe.core.Messages.EditMacro;
import dev.mainframe.core.Messages.MoveMacro;
import dev.mainframe.core.Messages.DeleteMacro;
import dev.mainframe.core.Messages.EditMacroScript;
import dev.mainframe.core.MacroKeys;
import dev.vexelray.gui.icons.IconView;
import dev.vexelray.gui.widget.Tooltip;
import dev.sibarum.suite.tty.TerminalScreen;
import dev.vexelray.framework.api.Subscribe;
import dev.vexelray.framework.core.WindowCommand;
import dev.vexelray.gui.core.Gui;
import dev.vexelray.gui.core.Node;
import dev.vexelray.gui.core.layout.LayoutEnums.AlignItems;
import dev.vexelray.gui.core.layout.Length;
import dev.vexelray.gui.core.style.Role;
import dev.vexelray.gui.core.text.TextFaces;
import dev.vexelray.gui.icons.Icon;
import dev.vexelray.gui.widget.IconButton;
import dev.vexelray.gui.core.input.ClaimScope;
import dev.vexelray.gui.core.input.ClickEvent;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.keymap.Action;
import dev.vexelray.gui.keymap.Keymap;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.MenuAction;
import dev.vexelray.gui.widget.Tabs;
import dev.vexelray.gui.widget.TextField;
import dev.vexelray.text.FontSet;
import dev.vexelray.text.GlyphLayout;
import sibarum.atchung.Sender;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The view: what the frame decided, shown, and what the person did, told. A {@code @View}, so it runs on the GUI
 * thread, in each frame's widget tick (threading.md, T7.4).
 *
 * <h2>It decides nothing</h2>
 *
 * <p>Which tabs there are, what each runs, when its shell starts and whether closing asks are the {@code Frame}'s, in
 * {@code -core}. This turns {@link AddTab} into a {@link TerminalScreen} in the bar and {@link CloseTab} into one
 * fewer, hands each tab's {@link Output} to its screen, and gives a key-map command to the screen in front. What the
 * person does to the bar (picking a tab, the +, a header's menu, the rename field) it tells the frame.
 *
 * <h2>It forwards the screens' messages with the tab's id</h2>
 *
 * <p>A screen publishes what goes to its program ({@code SENT}), its size in cells ({@code FITTED}) and its title
 * ({@code TITLED}) addressed by the window, not by itself, so a part keyed per tab cannot hear them as they are. The
 * view knows which screen is which tab, and sends each on keyed by the tab's id (docs/framework-notes.md, FN-2).
 *
 * <h2>The terminal has the keys; the action bar's field has MainFrame's</h2>
 *
 * <p>Copy, paste and paging apply while the screen in front has the keyboard, and move to each screen as it comes to
 * the front. Every other key the terminal has goes to its program. The tab and window commands apply while the action
 * bar's field has the keyboard, and Ctrl+Shift+B, everywhere, takes it there ({@link #commands}).
 *
 * <h2>What it sends is in its constructor</h2>
 *
 * <p>One {@link Sender} for each message it sends, so the processor sees every message the view can send without
 * reading a line of its body (ROADMAP fork 5). One mailbox is not declared: double-clicks on a header, which reach a
 * view only as the tree's click topic (FN-11).
 */
@dev.vexelray.framework.api.View
final class View {

    /** The most characters typed in one frame the view takes: see {@link #sent}. */
    static final int SENT_PER_FRAME = 1024;

    /** A header's own menu: the tab's, beside the bar's built-in ones. */
    static final MenuAction RENAME = MenuAction.of("rename", "Rename…");
    static final MenuAction CLOSE = MenuAction.of("close-tab", "Close");
    static final MenuAction ENV_TAB = MenuAction.of("env-tab", "Edit environment…");
    static final MenuAction ENV_WORKSPACE = MenuAction.of("env-workspace", "Edit workspace environment…");

    /** How long a tab's program is quiet after writing before its prompt counts as drawn (0.1's 300 ms). */
    static final java.time.Duration PROMPT_QUIET = java.time.Duration.ofMillis(300);

    /**
     * A tab's program has been quiet since its output number {@code seq}: the timer's, which the view sets after each
     * output while there is something to type into the tab, and which counts only if no output came since.
     */
    record Quiet(long id, long seq) {
        static final sibarum.atchung.Topic<Quiet> TOPIC = sibarum.atchung.Topic.edge(Quiet.class);
    }

    private final Gui gui;
    private final Keymap keys;
    private final Ui ui;
    private final Tabs tabs;
    private final Sender<Resized> resized;
    private final Sender<Typed> typed;
    private final Sender<Retitled> retitled;
    private final Sender<Shown> shown;
    private final Sender<Submitted> submitted;
    private final Sender<Fronted> fronted;
    private final Sender<NewTab> newTab;
    private final Sender<CloseAsked> closeAsked;
    private final Sender<Rename> rename;
    private final Sender<ChangePrefs> changePrefs;
    private final Sender<WindowCommand> windows;
    private final Sender<OpenAsked> openAsked;
    private final Sender<EditWorkspaces> editWorkspaces;
    private final Sender<EditEnv> editEnv;
    private final dev.vexelray.framework.core.Timer timer;
    private final Sender<Touched> touched;
    /** The tabs something was typed into, so each is said {@link Touched} once. */
    private final java.util.Set<Long> touchedTabs = new java.util.HashSet<>();
    private final Sender<Intent> intents;
    private final Sender<MacroClicked> macroClicked;
    private final Sender<NewMacro> newMacro;
    private final Sender<EditMacro> editMacro;
    private final Sender<MoveMacro> moveMacro;
    private final Sender<DeleteMacro> deleteMacro;
    private final Sender<EditMacroScript> editScript;

    /** Each macro's button, by the macro's id, and which macro each button's address is. */
    private final Map<Long, MacroButton> macroButtons = new HashMap<>();
    private final Map<String, Long> byMacro = new HashMap<>();

    /** The mono face's layout, one for every tab: it is only read. */
    private final GlyphLayout glyphs;

    /** The tabs' screens, in the bar's order, and which tab each screen's address is. */
    private final List<Long> order = new ArrayList<>();
    private final Map<Long, TerminalScreen> screens = new HashMap<>();
    /** What {@code --insert-path} is to type into a tab, by its id, until it is typed or the person types first. */
    private final Map<Long, String> inserts = new HashMap<>();
    /** How many outputs each such tab has had, so a quiet beat from before the last one counts for nothing. */
    private final Map<Long, Long> outputs = new HashMap<>();
    /** The quiet beat each such tab is waiting on. */
    private final Map<Long, dev.vexelray.framework.core.Timer.Scheduled> waits = new HashMap<>();
    private final Map<String, Long> byAddress = new HashMap<>();
    /** What each header says, as last set: a node's words cannot be read back, and the rename field starts from them. */
    private final Map<Long, String> headers = new HashMap<>();

    /**
     * Each tab's notice: the band above its terminal (docs/workspaces.md), built with the tab and kept, shown while it
     * has something to say; and which tab each band's × is.
     */
    private record Band(Node row, Node text, IconButton close) {
    }

    private final Map<Long, Band> bands = new HashMap<>();
    private final Map<String, Long> byClose = new HashMap<>();
    /** The tabs whose band is showing: what a node cannot be asked. */
    private final java.util.Set<Long> noticing = new java.util.HashSet<>();

    /** The key map's commands that apply to the screen in front, moved to each as it comes to the front. */
    private final List<Action> terminal = new ArrayList<>();

    /**
     * The settings as the frame last said them ({@link Prefs}): the terminals' type size, in the picture's pixels (a
     * terminal is a grid of cells, so its type is the person's to size, not the window's zoom), and the tab motion.
     */
    private Preferences prefs = Preferences.DEFAULT;

    /** The person asked to show or hide the action bar, and the frame has not yet said so: the focus follows it. */
    private boolean barAsked;

    /** Whether the action bar's field has the keyboard, as the focus events last said. */
    private boolean inField;

    /** The key map's Send, whose chord the Send button says ({@link #showSendChord}). */
    private Action sendAction;

    /** The tab whose new name is being typed, or {@link dev.mainframe.core.Messages#NO_TAB}. */
    private long renamingTab = dev.mainframe.core.Messages.NO_TAB;

    View(Gui gui, Keymap keys, Ui ui, Sender<Resized> resized, Sender<Typed> typed, Sender<Retitled> retitled,
            Sender<Shown> shown, Sender<Submitted> submitted, Sender<Fronted> fronted, Sender<NewTab> newTab,
            Sender<CloseAsked> closeAsked, Sender<Rename> rename, Sender<ChangePrefs> changePrefs,
            Sender<WindowCommand> windows, Sender<OpenAsked> openAsked, Sender<Touched> touched,
            OpenPage open, Sender<OpenPage.Key> openKeys, WorkspacesPage workspaces,
            Sender<WorkspacesPage.Key> workspacesKeys, Sender<EditWorkspaces> editWorkspaces, Sender<EditEnv> editEnv,
            dev.vexelray.framework.core.Timer timer, Sender<Intent> intents, Sender<MacroClicked> macroClicked,
            Sender<NewMacro> newMacro, Sender<EditMacro> editMacro, Sender<MoveMacro> moveMacro,
            Sender<DeleteMacro> deleteMacro, Sender<EditMacroScript> editScript) {
        this.editScript = editScript;
        this.macroClicked = macroClicked;
        this.newMacro = newMacro;
        this.editMacro = editMacro;
        this.moveMacro = moveMacro;
        this.deleteMacro = deleteMacro;
        this.editEnv = editEnv;
        this.timer = timer;
        this.editWorkspaces = editWorkspaces;
        this.gui = gui;
        this.keys = keys;
        this.ui = ui;
        this.tabs = ui.tabs();
        this.resized = resized;
        this.typed = typed;
        this.retitled = retitled;
        this.shown = shown;
        this.submitted = submitted;
        this.fronted = fronted;
        this.newTab = newTab;
        this.closeAsked = closeAsked;
        this.rename = rename;
        this.changePrefs = changePrefs;
        this.windows = windows;
        this.openAsked = openAsked;
        this.touched = touched;
        this.intents = intents;
        // The cell grid measures in the mono face the GUI draws it in: the standard set, mono first, then sans.
        FontSet fonts = TextFaces.standard().set();
        this.glyphs = fonts.layout(fonts.face("mono"));
        tabs.action(RENAME).action(ENV_TAB).action(ENV_WORKSPACE).action(CLOSE);
        commands(keys, open, openKeys, workspaces, workspacesKeys);
        showSendChord();   // the default for now: the person's own chords are read after the tree is built
        ui.menu(false, intents, windows, openAsked, editWorkspaces);
        // A double-click on a header renames its tab. The bar says nothing of one, so the tree's clicks are read,
        // in a mailbox of the widgets' tick like every other the view has (FN-11).
        gui.mailbox(gui.clicks(), this::clicked, 64);
        // Where the keyboard is, for Ctrl+Shift+B: to the action bar's field from anywhere else, away from it there.
        gui.mailbox(gui.focusEvents(), this::focused, 64);
    }

    /**
     * Every command the keyboard reaches, as a declaration: a stable id, what the person calls it, the chords it starts
     * with, and the {@link Intent} it sends. The chords are the person's to change from the app menu's
     * <i>Key bindings…</i>.
     *
     * <p><b>The terminal has every key but four.</b> A chord held here outranks the terminal's typing, so MainFrame's
     * own (tabs, text size, Open, Settings) are held only while the action bar's field has the keyboard, and the
     * terminal keeps Ctrl+Shift+C and Ctrl+Shift+V (copy, paste) and Shift+PageUp and Shift+PageDown (its scrollback),
     * as most terminals do. Ctrl+C, Ctrl+V and Esc reach the program as themselves. Ctrl+Shift+B is held everywhere: it
     * is the way from the terminal to the field (docs/action-bar.md, which also says why the passthrough switch went).
     */
    private void commands(Keymap keys, OpenPage open, Sender<OpenPage.Key> openKeys, WorkspacesPage workspaces,
                          Sender<WorkspacesPage.Key> workspacesKeys) {
        // Esc in the rename field puts it away. First, and moved to the field at once: two actions may not both
        // default to Esc in one place, and every action starts application-wide.
        command(keys, "tab.rename-cancel", "Cancel renaming the tab", Command.RENAME_CANCEL, Shortcut.of(Key.ESCAPE))
                .within(gui, ui.rename().node(), ClaimScope.FOCUSED);
        // The Open dialog's Esc, here for the same reason: an action can only be declared application-wide and moved
        // after, so the view whose Esc is first declared wins the place (docs/framework-notes.md, FN-14).
        keys.action("open.close", "Close the Open dialog", Shortcut.of(Key.ESCAPE))
                .sends(openKeys, new OpenPage.Key(false)).within(open.gui(), open.listNode(), ClaimScope.FOCUSED);
        // The Workspaces window's Esc (a field back as it was) and Ctrl+Shift+R (to the name), for the same reason:
        // the tab bar's Ctrl+Shift+R is declared below, application-wide, before it is moved to the action bar's field.
        keys.action("workspaces.cancel", "Put back the name being typed", Shortcut.of(Key.ESCAPE))
                .sends(workspacesKeys, new WorkspacesPage.Key(true))
                .within(workspaces.gui(), workspaces.root(), ClaimScope.VISIBLE);
        keys.action("workspaces.rename", "Rename the workspace", Shortcut.of(Key.R, Modifier.CONTROL, Modifier.SHIFT))
                .sends(workspacesKeys, new WorkspacesPage.Key(false))
                .within(workspaces.gui(), workspaces.root(), ClaimScope.VISIBLE);
        // The action bar's Ctrl+Enter, in its field only: Enter there is a new line, as in any many-line field.
        sendAction = command(keys, "action.send", "Send the action bar's text", Command.SEND,
                Shortcut.of(Key.ENTER, Modifier.CONTROL)).within(gui, ui.actionText().node(), ClaimScope.FOCUSED);
        terminal.add(command(keys, "terminal.copy", "Copy the selection", Command.COPY,
                Shortcut.of(Key.C, Modifier.CONTROL, Modifier.SHIFT)));
        terminal.add(command(keys, "terminal.paste", "Paste", Command.PASTE,
                Shortcut.of(Key.V, Modifier.CONTROL, Modifier.SHIFT)));
        terminal.add(command(keys, "terminal.page-back", "Scroll back a page", Command.PAGE_BACK,
                Shortcut.of(Key.PAGE_UP, Modifier.SHIFT)));
        terminal.add(command(keys, "terminal.page-on", "Scroll on a page", Command.PAGE_ON,
                Shortcut.of(Key.PAGE_DOWN, Modifier.SHIFT)));
        // Everywhere, the terminal included: the way to the field, where the rest are.
        command(keys, "view.actionbar", "Show or hide the action bar, or go to it", Command.ACTION_BAR_KEY,
                Shortcut.of(Key.B, Modifier.CONTROL, Modifier.SHIFT));
        List<Action> field = List.of(
                command(keys, "view.larger", "Larger text", Command.LARGER,
                        Shortcut.of(Key.EQUAL, Modifier.CONTROL), Shortcut.of(Key.NUMPAD_ADD, Modifier.CONTROL)),
                command(keys, "view.smaller", "Smaller text", Command.SMALLER,
                        Shortcut.of(Key.MINUS, Modifier.CONTROL), Shortcut.of(Key.NUMPAD_SUBTRACT, Modifier.CONTROL)),
                command(keys, "view.normal", "Normal text size", Command.NORMAL,
                        Shortcut.of(Key.DIGIT_0, Modifier.CONTROL), Shortcut.of(Key.NUMPAD_0, Modifier.CONTROL)),
                command(keys, "tab.new", "New tab", Command.NEW_TAB,
                        Shortcut.of(Key.T, Modifier.CONTROL, Modifier.SHIFT), Shortcut.of(Key.T, Modifier.CONTROL)),
                command(keys, "tab.close", "Close the tab, after asking", Command.CLOSE_TAB,
                        Shortcut.of(Key.W, Modifier.CONTROL)),
                command(keys, "tab.close-now", "Close the tab without asking", Command.CLOSE_NOW,
                        Shortcut.of(Key.W, Modifier.CONTROL, Modifier.SHIFT)),
                command(keys, "tab.rename", "Rename the tab", Command.RENAME,
                        Shortcut.of(Key.R, Modifier.CONTROL, Modifier.SHIFT)),
                command(keys, "tab.next", "Next tab", Command.NEXT_TAB, Shortcut.of(Key.TAB, Modifier.CONTROL)),
                command(keys, "tab.previous", "Previous tab", Command.PREVIOUS_TAB,
                        Shortcut.of(Key.TAB, Modifier.CONTROL, Modifier.SHIFT)),
                keys.action("app.open", "Open a workspace or a folder", Shortcut.of(Key.O, Modifier.CONTROL))
                        .sends(openAsked, new OpenAsked()),
                keys.action("app.settings", "Settings", Shortcut.of(Key.COMMA, Modifier.CONTROL))
                        .sends(windows, WindowCommand.show(SettingsPage.KEY)));
        for (Action a : field) {
            a.within(gui, ui.actionText().node(), ClaimScope.FOCUSED);
        }
    }

    private Action command(Keymap keys, String id, String label, Command command, Shortcut... chords) {
        return keys.action(id, label, chords).sends(intents, new Intent(command));
    }

    @Subscribe
    public void intent(Intent intent) {
        intent.command().on(this);
    }

    // ------------------------------------------------------------------ what the frame says

    /**
     * A tab: its terminal is drawn in {@link Look#TERMINAL}, paints that answer in whichever look is in force, so a
     * change of look recolours what is already on screen with nothing run here (docs/framework-notes.md, FN-29).
     */
    @Subscribe
    public void addTab(AddTab m) {
        TerminalScreen screen = new TerminalScreen(gui, glyphs, Type.MONO, prefs.fontPx())
                .name("terminal-" + m.id()).pseudoconsole().colors(Look.TERMINAL);
        screens.put(m.id(), screen);
        byAddress.put(screen.address(), m.id());
        headers.put(m.id(), m.header());
        order.add(m.id());
        Band band = band(m.id());
        bands.put(m.id(), band);
        byClose.put(band.close().address(), m.id());
        Node page = gui.column().width(Length.FILL).height(Length.FILL).children(band.row(), screen.node());
        tabs.add(m.header(), page);
    }

    /** The frame put a tab in front: show it. What the bar says it selected is then heard as {@link #selected}. */
    @Subscribe
    public void front(Front m) {
        int at = order.indexOf(m.id());
        if (at >= 0) {
            tabs.select(at);
            shownInFront(m.id());
        }
    }

    @Subscribe
    public void closeTab(CloseTab m) {
        int at = order.indexOf(m.id());
        TerminalScreen screen = screens.remove(m.id());
        if (at < 0 || screen == null) {
            return;
        }
        if (renamingTab == m.id()) {
            endRename(false);
        }
        order.remove(at);
        byAddress.remove(screen.address());
        headers.remove(m.id());
        Band band = bands.remove(m.id());
        if (band != null) {
            byClose.remove(band.close().address());
        }
        noticing.remove(m.id());
        tabs.remove(at);
        screen.close();
    }

    /** The settings, as the frame says them: every screen's type size, and how the bar changes tabs. */
    @Subscribe
    public void prefs(Prefs m) {
        Preferences next = m.prefs();
        if (next.fontPx() != prefs.fontPx()) {
            for (TerminalScreen s : screens.values()) {
                s.fontPx(next.fontPx());
            }
        }
        if (next.motion() != prefs.motion()) {
            ui.motion(next.motion());
        }
        boolean bar = next.actionBar() != prefs.actionBar();
        prefs = next;
        if (bar) {
            if (next.actionBar()) {
                showSendChord();
            }
            ui.actionBar(next.actionBar());
            ui.menu(next.actionBar(), intents, windows, openAsked, editWorkspaces);
            // The keyboard follows a bar the person just showed or hid; one shown at launch leaves it on the terminal.
            if (barAsked) {
                barAsked = false;
                TerminalScreen s = front();
                if (next.actionBar()) {
                    gui.focus(ui.actionText().node());
                } else if (s != null) {
                    gui.focus(s.node());
                }
            }
        }
    }

    // ------------------------------------------------------------------ the action bar (docs/action-bar.md)

    /**
     * Ctrl+Shift+B: from anywhere but the action bar's field, to it, shown first if it is hidden; from the field, the
     * bar hidden and the keyboard back on the terminal. So it is both the way to MainFrame's chords and the way back.
     */
    void actionBarKey() {
        if (prefs.actionBar() && !inField) {
            gui.focus(ui.actionText().node());
        } else {
            toggleActionBar();
        }
    }

    /** The keyboard moved: whether it is now in the action bar's field. */
    private void focused(dev.vexelray.gui.core.input.FocusEvent e) {
        if (e.nodeId() == ui.actionText().node().id()) {
            inField = e.gained();
            if (e.gained()) {
                showSendChord();
            }
        }
    }

    /**
     * Send's label: the chord that sends from the field, as the key map has it now (the first, if the person gave it
     * more than one), or "Send" while it has none. The key map tells nobody of a rebind (docs/framework-notes.md,
     * FN-32), so this is asked again whenever the bar is shown and whenever the field takes the keyboard: after a
     * rebind, the person comes back to the field to use it.
     */
    private void showSendChord() {
        List<dev.vexelray.gui.core.input.Trigger> chords = keys.chords(sendAction);
        ui.send().label(chords.isEmpty() ? "Send" : chords.get(0).text());
    }

    /** Show the action bar, or hide it: asked of the frame, which saves it, and shown when it says so. */
    void toggleActionBar() {
        barAsked = true;
        changePrefs.send(new ChangePrefs(prefs.withActionBar(!prefs.actionBar())));
    }

    /**
     * Send: the field's text typed into the tab in front and run there, as if the person had typed it and pressed
     * Enter, so it is submitted (closing asks) and touched ({@code --insert-path} stands down). The field is emptied
     * and keeps the keyboard, ready for the next.
     */
    void send() {
        long id = frontId();
        TerminalScreen screen = screens.get(id);
        if (screen == null) {
            return;
        }
        typedForPerson(id, InsertText.sent(ui.actionText().text(), screen.terminal().bracketedPaste()), true);
        ui.actionText().text("");
        gui.focus(ui.actionText().node());   // a click on Send took the keyboard; the next line is typed in the field
    }

    /**
     * What the person had MainFrame type into tab {@code id}, as if they had typed it there: it is the tab's input, so
     * {@code --insert-path} stands down, and with an Enter in it ({@code enters}) the tab counts as submitted to.
     */
    private void typedForPerson(long id, String text, boolean enters) {
        typed.send(new Typed(id, text));
        if (enters) {
            submitted.send(new Submitted(id));
        }
        if (touchedTabs.add(id)) {
            touched.send(new Touched(id));
            inserts.remove(id);
        }
    }

    // ------------------------------------------------------------------ the action bar's macros

    /**
     * The bar's macros, as the frame says them: a button each, kept by the macro's id and changed in place, arranged in
     * the frame's order with the + last, so a button moved slides and one gone leaves. Each has its own menu: edit it,
     * move it along, or delete it.
     */
    @Subscribe
    public void macros(Macros m) {
        java.util.Set<Long> now = new java.util.HashSet<>();
        List<Node> row = new ArrayList<>();
        int place = 0;
        for (Macro macro : m.all()) {
            MacroButton b = macroButtons.computeIfAbsent(macro.id(), id -> MacroButton.of(gui, "macro-" + id));
            b.show(macro);
            byMacro.put(b.button().address(), macro.id());
            gui.landmark(Landmarks.macro(++place), b.button().node());
            dev.vexelray.gui.core.input.Menu.Builder menu = dev.vexelray.gui.core.input.Menu.builder()
                    .item(Icon.EDIT, "Edit macro…", editMacro, new EditMacro(macro.id()));
            if (!macro.script().isBlank()) {
                // Opens the script in VexelRay IDE; the shell is only what a new one would be written for.
                menu.item(Icon.FILE, "Edit script", editScript, new EditMacroScript(macro.id(), macro.script(),
                        macro.label(), dev.mainframe.core.MacroScript.Shell.platform()));
            }
            gui.menu(b.button().node(), menu
                    .separator()
                    .item(Icon.ARROW_LEFT, "Move left", moveMacro, new MoveMacro(macro.id(), -1))
                    .item(Icon.ARROW_RIGHT, "Move right", moveMacro, new MoveMacro(macro.id(), 1))
                    .separator()
                    .item(Icon.TRASH, "Delete…", deleteMacro, new DeleteMacro(macro.id()))
                    .build());
            now.add(macro.id());
            row.add(b.button().node());
        }
        macroButtons.keySet().removeIf(id -> {
            if (now.contains(id)) {
                return false;
            }
            byMacro.values().remove(id);
            return true;
        });
        row.add(ui.newMacro().node());
        ui.macros().arrange(row);
    }

    /**
     * A macro's keys, pressed in tab {@code id} as the frame says, after any question it had: text typed as itself, and
     * each key spelled by that tab's screen, as the key pressed there would be (so {@code {Up}} honours a program's
     * cursor-key mode). Alt and a letter is Esc and the letter, as the screen sends it.
     */
    @Subscribe
    public void play(Play p) {
        TerminalScreen screen = screens.get(p.id());
        MacroKeys.Spelled spelled = MacroKeys.parse(p.keys());
        if (screen == null || !spelled.ok()) {
            return;
        }
        StringBuilder out = new StringBuilder();
        boolean enters = false;
        for (MacroKeys.Stroke s : spelled.strokes()) {
            enters |= s.enter();
            if (s.key().isEmpty()) {
                out.append(s.text());
                continue;
            }
            Key k = s.key().get();
            String seq = screen.keySequence(k, s.ctrl(), s.alt(), s.shift());
            if (seq != null) {
                out.append(seq);
                if (s.alt() && !s.ctrl() && k.name().length() == 1) {
                    out.append(s.shift() ? k.name() : k.name().toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        if (!out.isEmpty()) {
            typedForPerson(p.id(), out.toString(), enters);
        }
    }

    /** A tab's notice band: one line in the danger colour, and a × that puts it away. Hidden until it says something. */
    private Band band(long id) {
        Node text = gui.text("").textColor(Role.DANGER).width(Length.grow(1f));
        IconButton close = new IconButton(gui, Icon.CLOSE, "Dismiss").name("notice-close-" + id);
        Node row = gui.row().gap(Length.dp(8)).alignItems(AlignItems.CENTER).width(Length.FILL)
                .padding(Length.dp(4), Length.dp(10)).background(Role.PANEL)
                .visible(false).children(text, close.node());
        return new Band(row, text, close);
    }

    /** What the band above a tab's terminal says; blank puts it away. */
    @Subscribe
    public void notice(Notice m) {
        Band band = bands.get(m.id());
        if (band != null) {
            band.text().text(m.text());
            band.row().visible(!m.text().isBlank());
            if (m.text().isBlank()) {
                noticing.remove(m.id());
            } else {
                noticing.add(m.id());
            }
        }
    }

    @Subscribe
    public void header(Header m) {
        int at = order.indexOf(m.id());
        if (at >= 0) {
            tabs.title(at, m.text());
            headers.put(m.id(), m.text());
        }
    }

    /**
     * What a tab's program wrote, fed to its screen, and said to be shown: its shell sends the next only then, so a
     * program writing faster than the screen draws waits rather than overflowing this mailbox (FN-9). Said for a tab
     * already gone too, so its shell never waits on a screen that will not come.
     */
    @Subscribe
    public void output(Output m) {
        TerminalScreen screen = screens.get(m.id());
        if (screen != null) {
            screen.feed(m.text());
        }
        if (inserts.containsKey(m.id())) {
            long seq = outputs.merge(m.id(), 1L, Long::sum);
            java.util.Optional.ofNullable(waits.remove(m.id())).ifPresent(dev.vexelray.framework.core.Timer.Scheduled::cancel);
            waits.put(m.id(), timer.after(PROMPT_QUIET, Quiet.TOPIC, new Quiet(m.id(), seq)));
        }
        shown.send(new Shown(m.id()));
    }

    // ------------------------------------------------------------------ what the screens say, sent on with the tab

    /**
     * A screen sends a message per character typed, all in the frame they arrive in, and this hears them in the next:
     * so this mailbox holds a frame's worth of typing, which a script's {@code type} makes a line's worth. One more
     * than it holds halts the application (docs/framework-notes.md, FN-8). A CR or LF typed means something may now be
     * running, which the frame hears once per tab as {@link Submitted}, not as every key.
     */
    @Subscribe(capacity = SENT_PER_FRAME)
    public void sent(TerminalScreen.Sent m) {
        Long id = byAddress.get(m.terminal());
        if (id != null) {
            typed.send(new Typed(id, m.text()));
            if (m.typed() && touchedTabs.add(id)) {
                touched.send(new Touched(id));
                inserts.remove(id);   // the person typed first: text arriving in the middle of theirs would be nobody's line
            }
            if (m.typed() && (m.text().indexOf('\r') >= 0 || m.text().indexOf('\n') >= 0)) {
                submitted.send(new Submitted(id));
            }
        }
    }

    @Subscribe
    public void fitted(TerminalScreen.Fitted m) {
        Long id = byAddress.get(m.terminal());
        if (id != null) {
            resized.send(new Resized(id, m.cols(), m.rows()));
        }
    }

    @Subscribe
    public void titled(TerminalScreen.Titled m) {
        Long id = byAddress.get(m.terminal());
        if (id != null) {
            retitled.send(new Retitled(id, m.title()));
        }
    }

    // ------------------------------------------------------------------ --insert-path

    /**
     * Text to type on a tab's input line once its program has drawn its prompt: once it has written and then been quiet
     * for {@link #PROMPT_QUIET} (0.1's rule), and only if the person has typed nothing there first.
     */
    @Subscribe
    public void typeInto(TypeInto m) {
        if (!touchedTabs.contains(m.id()) && !InsertText.unsafe(m.text())) {
            inserts.put(m.id(), m.text());
        }
    }

    /**
     * A tab's program has been quiet since an output: if none came since, its prompt is drawn, so the text goes on its
     * input line after a space, as a paste when the shell asked for bracketed paste, with the cursor taken home so what
     * the person types next is the command it is an argument of. Never a line end: running it is the person's Enter.
     */
    @Subscribe
    public void quiet(Quiet m) {
        TerminalScreen screen = screens.get(m.id());
        String text = inserts.get(m.id());
        if (text == null || screen == null || outputs.getOrDefault(m.id(), 0L) != m.seq()) {
            return;
        }
        inserts.remove(m.id());
        outputs.remove(m.id());
        waits.remove(m.id());
        typed.send(new Typed(m.id(), InsertText.typed(text, screen.terminal().bracketedPaste())));
        typed.send(new Typed(m.id(), screen.cursorKey('H', 1)));
    }

    // ------------------------------------------------------------------ what the bar says

    /** The bar selected a tab: a click on its header, Ctrl+Tab, or the frame's own {@link Front}. */
    @Subscribe
    public void selected(Tabs.Selected m) {
        if (!m.tabs().equals(tabs.address()) || m.index() < 0 || m.index() >= order.size()) {
            return;
        }
        long id = order.get(m.index());
        shownInFront(id);
        fronted.send(new Fronted(id));
    }

    /** A header's own menu: Rename… or Close, for that tab, whichever is in front. */
    @Subscribe
    public void chosen(Tabs.Chosen m) {
        if (!m.at().equals(tabs.address()) || !(m.item() instanceof Integer at) || at < 0 || at >= order.size()) {
            return;
        }
        long id = order.get(at);
        if (m.action().equals(RENAME.id())) {
            startRename(id);
        } else if (m.action().equals(CLOSE.id())) {
            closeAsked.send(new CloseAsked(id, true));
        } else if (m.action().equals(ENV_TAB.id()) || m.action().equals(ENV_WORKSPACE.id())) {
            editEnv.send(new EditEnv(id, m.action().equals(ENV_TAB.id())));
        }
    }

    /** The +, Send, a macro, or a notice's ×. */
    @Subscribe
    public void pressed(Button.Pressed m) {
        Long dismissed = byClose.get(m.button());
        if (dismissed != null) {
            bands.get(dismissed).row().visible(false);
            noticing.remove(dismissed);
            return;
        }
        Long macro = byMacro.get(m.button());
        if (macro != null) {
            macroClicked.send(new MacroClicked(macro));
            // A click took the keyboard: left on the button, the next space would press it again.
            gui.focus(ui.actionText().node());
            return;
        }
        if (m.button().equals(ui.newMacro().address())) {
            newMacro.send(new NewMacro());
            return;
        }
        if (m.button().equals(ui.send().address())) {
            send();
        } else if (m.button().equals(ui.plus().address())) {
            newTab();
        }
    }

    /** Enter in the rename field: the name it holds is the tab's. */
    @Subscribe
    public void named(TextField.Submitted m) {
        if (m.field().equals(ui.rename().address())) {
            endRename(true);
        }
    }

    /** A second click on a header: rename that tab. */
    private void clicked(ClickEvent e) {
        if (e.clicks() != 2) {
            return;
        }
        for (int i = 0; i < order.size(); i++) {
            if (tabs.header(i).id() == e.nodeId()) {
                startRename(order.get(i));
                return;
            }
        }
    }

    /** A tab's screen, or null: for a test reading the view on the GUI thread. */
    TerminalScreen screen(long id) {
        return screens.get(id);
    }

    /** Whether a tab's notice band is showing: for a test. */
    boolean noticing(long id) {
        return noticing.contains(id);
    }

    /** Which tab's band a × address dismisses: for a test. */
    String noticeClose(long id) {
        Band band = bands.get(id);
        return band == null ? "" : band.close().address();
    }

    /** The address of macro {@code id}'s button, or null with none: for a test. */
    String macroAddress(long id) {
        MacroButton b = macroButtons.get(id);
        return b == null ? null : b.button().address();
    }

    /** Macro {@code id}'s button, or null with none: for a test. */
    Button macroButton(long id) {
        MacroButton b = macroButtons.get(id);
        return b == null ? null : b.button();
    }

    /** Whether the action bar is shown, as the frame last said: for a test. */
    boolean actionBarShown() {
        return prefs.actionBar();
    }

    /** The tab being renamed, or {@code NO_TAB}: for a test. */
    long renaming() {
        return renamingTab;
    }

    // ------------------------------------------------------------------ what the person did, by chord or menu

    /** The tab in front, or {@code NO_TAB}. */
    private long frontId() {
        int at = tabs.selected();
        return at >= 0 && at < order.size() ? order.get(at) : dev.mainframe.core.Messages.NO_TAB;
    }

    /** The screen in front, or null with no tabs. */
    private TerminalScreen front() {
        return screens.get(frontId());
    }

    /** A tab is in front: a script finds it by its landmark, the keyboard is its, and so are the terminal's chords. */
    private void shownInFront(long id) {
        TerminalScreen screen = screens.get(id);
        if (screen == null) {
            return;
        }
        gui.landmark(Landmarks.TERMINAL, screen.node());
        for (Action a : terminal) {
            a.within(gui, screen.node(), ClaimScope.FOCUSED);
        }
        if (renamingTab == dev.mainframe.core.Messages.NO_TAB) {
            gui.focus(screen.node());
        }
    }

    void copy() {
        TerminalScreen s = front();
        if (s != null) {
            s.copySelection();
        }
    }

    void paste() {
        TerminalScreen s = front();
        if (s != null) {
            s.paste();
        }
    }

    void page(int direction) {
        TerminalScreen s = front();
        if (s != null) {
            s.page(direction);
        }
    }

    /**
     * A step up ({@code 1}) or down ({@code -1}) the sizes, or back to the first run's ({@code 0}): asked of the frame,
     * which saves it, and shown when it says so ({@link #prefs}), as a change in the settings window is.
     */
    void fontSize(int direction) {
        changePrefs.send(new ChangePrefs(prefs.stepped(direction)));
    }

    void newTab() {
        newTab.send(new NewTab());
    }

    void closeFront(boolean ask) {
        long id = frontId();
        if (id != dev.mainframe.core.Messages.NO_TAB) {
            closeAsked.send(new CloseAsked(id, ask));
        }
    }

    /** The next tab ({@code 1}) or the previous ({@code -1}), round the ends. */
    void cycle(int direction) {
        int n = order.size();
        if (n > 1) {
            tabs.select(Math.floorMod(tabs.selected() + direction, n));
        }
    }

    void startRename() {
        long id = frontId();
        if (id != dev.mainframe.core.Messages.NO_TAB) {
            startRename(id);
        }
    }

    private void startRename(long id) {
        int at = order.indexOf(id);
        if (at < 0) {
            return;
        }
        if (tabs.selected() != at) {
            tabs.select(at);
        }
        renamingTab = id;
        ui.renaming(true, headers.getOrDefault(id, ""));
        gui.focus(ui.rename().node());
    }

    /** Put the rename field away; with {@code keep}, the name it holds goes to the frame, a blank one included. */
    void endRename(boolean keep) {
        long id = renamingTab;
        if (id == dev.mainframe.core.Messages.NO_TAB) {
            return;
        }
        renamingTab = dev.mainframe.core.Messages.NO_TAB;
        if (keep) {
            rename.send(new Rename(id, ui.rename().text()));
        }
        ui.renaming(false, "");
        TerminalScreen s = front();
        if (s != null) {
            gui.focus(s.node());
        }
    }
}
