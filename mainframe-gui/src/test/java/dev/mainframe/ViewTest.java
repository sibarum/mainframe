package dev.mainframe;

import dev.mainframe.core.Messages.AddTab;
import dev.mainframe.core.Messages.AddRow;
import dev.mainframe.core.Messages.DeleteWorkspace;
import dev.mainframe.core.Messages.EditWorkspaces;
import dev.mainframe.core.Messages.MoveRow;
import dev.mainframe.core.Messages.NewWorkspace;
import dev.mainframe.core.Messages.Recorded;
import dev.mainframe.core.Messages.RenameRow;
import dev.mainframe.core.Messages.RenameWorkspace;
import dev.mainframe.core.Messages.Select;
import dev.mainframe.core.Messages.Showing;
import dev.mainframe.core.Messages.Undo;
import dev.vexelray.gui.widget.Deck;
import dev.vexelray.gui.widget.Placement;
import dev.mainframe.core.Messages.ChangePrefs;
import dev.mainframe.core.Messages.Preferences;
import dev.mainframe.core.Messages.Prefs;
import dev.mainframe.core.Messages.ShellChoice;
import dev.mainframe.core.TabMotion;
import dev.vexelray.framework.core.PickFile;
import dev.vexelray.framework.core.Picked;
import dev.vexelray.gui.widget.Segment;
import dev.mainframe.core.Messages.CloseAsked;
import dev.mainframe.core.Messages.Fronted;
import dev.mainframe.core.Messages.NewTab;
import dev.mainframe.core.Messages.OpenAsked;
import dev.mainframe.core.Messages.OpenFolder;
import dev.mainframe.core.Messages.OpenWorkspace;
import dev.mainframe.core.Messages.Tiles;
import dev.mainframe.core.Messages.Touched;
import dev.mainframe.core.Workspace;
import dev.vexelray.gui.widget.ListView;
import dev.mainframe.core.Messages.Notice;
import dev.mainframe.core.Messages.Rename;
import dev.mainframe.core.Messages.Submitted;
import dev.mainframe.core.Messages.CloseTab;
import dev.mainframe.core.Messages.Front;
import dev.mainframe.core.Messages.Output;
import dev.mainframe.core.Messages.Resized;
import dev.mainframe.core.Messages.Retitled;
import dev.mainframe.core.Messages.Shown;
import dev.mainframe.core.Messages.Typed;
import dev.sibarum.suite.tty.TerminalScreen;
import dev.vexelray.framework.shell.Shell;
import dev.vexelray.framework.shell.VexelApplication;
import dev.vexelray.gui.core.input.Shortcut;
import dev.vexelray.gui.keymap.Action;
import dev.vexelray.gui.keymap.Keymap;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Tabs;
import dev.vexelray.gui.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sibarum.tactroller.api.Key;
import sibarum.tactroller.api.Modifier;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The whole application, built headless by the generated wiring (no window, no GPU) and driven through the same
 * messages the frame and the screens send.
 *
 * <p>{@code VexelApplication.tree} runs the wiring as far as the tree and starts the components, exactly as in the
 * window. No window opens, so the framework never says {@code WindowOpened} for the main one, and the frame starts no
 * tab and no shell: the test plays the frame's part by publishing what it would. The view runs in frames, and there is
 * no loop to run them, so the test runs them itself ({@code VexelApplication.frame}): this thread is the GUI thread.
 */
class ViewTest {

    private Shell shell;
    private MainFrameAppWiring wiring;
    private final List<Object> heard = new CopyOnWriteArrayList<>();

    private <T> void subscribe(sibarum.atchung.Topic<T> topic) {
        shell.bus().subscribe(topic, heard::add);
    }

    @BeforeEach
    void build() {
        // The tree runs the real frame and jobs, which save settings and start processes: never on the real home.
        // target-linux/ on Linux, where the build goes (the parent pom's native-linux note).
        assertTrue(System.getProperty("user.home").replace('\\', '/').matches(".*/target(-linux)?/test-home"),
                "tests run on a home of their own (the parent pom's surefire): " + System.getProperty("user.home"));
        assertEquals("off", System.getProperty("mainframe.launch"), "and start no process");
        wiring = new MainFrameAppWiring();
        shell = VexelApplication.tree(wiring, new String[0]);
        shell.bus().subscribe(Resized.TOPIC, heard::add);
        shell.bus().subscribe(Typed.TOPIC, heard::add);
        shell.bus().subscribe(Retitled.TOPIC, heard::add);
        shell.bus().subscribe(Shown.TOPIC, heard::add);
        shell.bus().subscribe(Submitted.TOPIC, heard::add);
        shell.bus().subscribe(Fronted.TOPIC, heard::add);
        shell.bus().subscribe(NewTab.TOPIC, heard::add);
        shell.bus().subscribe(CloseAsked.TOPIC, heard::add);
        shell.bus().subscribe(Rename.TOPIC, heard::add);
        shell.bus().subscribe(ChangePrefs.TOPIC, heard::add);
        shell.bus().subscribe(PickFile.TOPIC, heard::add);
        shell.bus().subscribe(OpenWorkspace.TOPIC, heard::add);
        shell.bus().subscribe(OpenFolder.TOPIC, heard::add);
        shell.bus().subscribe(Touched.TOPIC, heard::add);
        shell.bus().subscribe(OpenAsked.TOPIC, heard::add);
        for (var t : List.of(Select.TOPIC, NewWorkspace.TOPIC, RenameWorkspace.TOPIC, DeleteWorkspace.TOPIC, AddRow.TOPIC,
                MoveRow.TOPIC, RenameRow.TOPIC, Undo.TOPIC, EditWorkspaces.TOPIC, dev.mainframe.core.Messages.EditEnv.TOPIC,
                dev.mainframe.core.Messages.EditScript.TOPIC, dev.mainframe.core.Messages.MacroClicked.TOPIC,
                dev.mainframe.core.Messages.NewMacro.TOPIC, dev.mainframe.core.Messages.ChangeMacro.TOPIC,
                dev.mainframe.core.Messages.DeleteMacro.TOPIC, dev.vexelray.framework.core.WindowCommand.TOPIC,
                dev.mainframe.core.Messages.EditMacroScript.TOPIC)) {
            subscribe(t);
        }
    }

    @AfterEach
    void dispose() {
        shell.disposer().close();
    }

    /** Run frames until {@code test} holds: the view hears only in a frame, and this thread runs them. */
    private void eventually(String what, BooleanSupplier test) throws InterruptedException {
        long until = System.nanoTime() + 10_000_000_000L;
        VexelApplication.frame(shell);
        while (!test.getAsBoolean()) {
            if (System.nanoTime() > until) {
                throw new AssertionError("timed out waiting for " + what);
            }
            Thread.sleep(5);
            VexelApplication.frame(shell);
        }
    }

    private TerminalScreen tab(long id) throws InterruptedException {
        shell.bus().publish(AddTab.TOPIC, new AddTab(id, "work"));
        shell.bus().publish(Front.TOPIC, new Front(id));
        eventually("the tab's screen", () -> wiring.view().screen(id) != null);
        return wiring.view().screen(id);
    }

    @Test
    void aTabsScreenSaysItsSizeWithTheTabsId() throws Exception {
        tab(7);
        eventually("the size, as the tab's", () -> heard.stream().anyMatch(m -> m instanceof Resized r && r.id() == 7
                && r.cols() > 0 && r.rows() > 0));
        assertEquals(1, wiring.ui().tabs().count());
    }

    @Test
    void whatTheProgramWritesIsShownInItsTab() throws Exception {
        TerminalScreen screen = tab(3);
        shell.bus().publish(Output.TOPIC, new Output(3, "hello from the shell"));
        eventually("the text on the screen", () -> screen.allText().contains("hello from the shell"));
    }

    @Test
    void whatIsFedIsSaidToBeShownSoTheShellSendsMoreEvenForATabGone() throws Exception {
        TerminalScreen screen = tab(8);
        shell.bus().publish(Output.TOPIC, new Output(8, "drawn"));
        eventually("shown, as the tab's", () -> heard.contains(new Shown(8)));
        assertTrue(screen.allText().contains("drawn"), "fed before it is said to be shown");
        shell.bus().publish(Output.TOPIC, new Output(99, "for no tab"));
        eventually("shown, for a tab with no screen", () -> heard.contains(new Shown(99)));
    }

    @Test
    void whatTheScreenSendsGoesToTheTabsShell() throws Exception {
        TerminalScreen screen = tab(4);
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "dir\r", true));
        eventually("the keys, as the tab's", () -> heard.contains(new Typed(4, "dir\r")));
    }

    @Test
    void theProgramsTitleGoesToTheFrameAsTheTabs() throws Exception {
        TerminalScreen screen = tab(6);
        shell.bus().publish(TerminalScreen.TITLED, new TerminalScreen.Titled(screen.address(), "pwsh"));
        eventually("the title, as the tab's", () -> heard.contains(new Retitled(6, "pwsh")));
    }

    @Test
    void aClosedTabLeavesTheBar() throws Exception {
        tab(1);
        tab(2);
        shell.bus().publish(CloseTab.TOPIC, new CloseTab(1));
        eventually("one tab left", () -> wiring.view().screen(1) == null && wiring.ui().tabs().count() == 1);
        assertTrue(wiring.view().screen(2) != null);
    }

    // ------------------------------------------------------------------ M2

    private void intent(Intent.Command command) {
        shell.bus().publish(Intent.INTENTS, new Intent(command));
    }

    @Test
    void theTabCommandsTellTheFrameAboutTheTabInFront() throws Exception {
        // Ids the frame in the tree will not give out; and the new tab last, since the frame in the tree answers it
        // with a tab of its own, which comes to the front.
        tab(101);
        tab(102);
        intent(Intent.Command.CLOSE_TAB);
        eventually("closing the front tab, asking", () -> heard.contains(new CloseAsked(102, true)));
        intent(Intent.Command.CLOSE_NOW);
        eventually("closing it without asking", () -> heard.contains(new CloseAsked(102, false)));
        intent(Intent.Command.NEW_TAB);
        eventually("a new tab asked for", () -> heard.contains(new NewTab()));
    }

    @Test
    void thePlusAsksForANewTab() throws Exception {
        tab(1);
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.ui().plus().address()));
        eventually("a new tab asked for", () -> heard.contains(new NewTab()));
    }

    @Test
    void nextTabGoesRoundTheEndAndTellsTheFrame() throws Exception {
        tab(1);
        tab(2);
        intent(Intent.Command.NEXT_TAB);
        eventually("the first tab fronted", () -> heard.contains(new Fronted(1)));
        assertEquals(0, wiring.ui().tabs().selected());
    }

    @Test
    void anEnterTypedIsSubmittedButAnAnswerTheScreenSendsIsNot() throws Exception {
        TerminalScreen screen = tab(4);
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "\u001b[1;1R\r", false));
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "x", true));
        eventually("the typed key", () -> heard.contains(new Typed(4, "x")));
        assertFalse(heard.contains(new Submitted(4)), "a reply is not the person submitting");
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "\r", true));
        eventually("submitted", () -> heard.contains(new Submitted(4)));
    }

    @Test
    void theHeaderMenuRenamesAndEnterNamesTheTab() throws Exception {
        tab(3);
        shell.bus().publish(Tabs.CHOSEN, new Tabs.Chosen(wiring.ui().tabs().address(), View.RENAME.id(), 0));
        eventually("the rename field up", () -> wiring.view().renaming() == 3);
        wiring.ui().rename().text("build");
        shell.bus().publish(TextField.SUBMITTED, new TextField.Submitted(wiring.ui().rename().address(), "build"));
        eventually("the name, as the tab's", () -> heard.contains(new Rename(3, "build")));
        assertEquals(dev.mainframe.core.Messages.NO_TAB, wiring.view().renaming());
    }

    @Test
    void escapeInTheRenameFieldNamesNothing() throws Exception {
        tab(3);
        intent(Intent.Command.RENAME);
        eventually("the rename field up", () -> wiring.view().renaming() == 3);
        intent(Intent.Command.RENAME_CANCEL);
        eventually("the field away", () -> wiring.view().renaming() == dev.mainframe.core.Messages.NO_TAB);
        assertTrue(heard.stream().noneMatch(m -> m instanceof Rename));
    }

    @Test
    void theHeaderMenuClosesAfterAsking() throws Exception {
        tab(1);
        tab(2);
        shell.bus().publish(Tabs.CHOSEN, new Tabs.Chosen(wiring.ui().tabs().address(), View.CLOSE.id(), 0));
        eventually("closing tab 1, asking", () -> heard.contains(new CloseAsked(1, true)));
    }

    /**
     * Ctrl+Shift+B with the bar shown and the keyboard in the terminal goes to the field, and hides nothing; from the
     * field it hides the bar.
     */
    @Test
    void ctrlShiftBGoesToTheFieldAndFromItHidesTheBar() throws Exception {
        tab(1);
        said(Preferences.DEFAULT.withActionBar(true));
        eventually("the bar shown", () -> wiring.view().actionBarShown());
        intent(Intent.Command.ACTION_BAR_KEY);
        for (int i = 0; i < 5; i++) {
            VexelApplication.frame(shell);
        }
        assertFalse(changed(p -> !p.actionBar()), "the first press only goes to the field");
        intent(Intent.Command.ACTION_BAR_KEY);
        eventually("the second hides the bar", () -> changed(p -> !p.actionBar()));
    }

    // ------------------------------------------------------------------ M3

    private static final List<ShellChoice> SHELLS = List.of(
            new ShellChoice("powershell", "Windows PowerShell", "powershell.exe"),
            new ShellChoice("cmd", "Command Prompt", "cmd.exe"));

    /** Play the frame saying what is set. */
    private void said(Preferences prefs) {
        shell.bus().publish(Prefs.TOPIC, new Prefs(prefs, SHELLS, "", List.of("day", "night")));
    }

    @Test
    void aSizeChordAsksTheFrameForTheNextSizeFromWhatItLastSaid() throws Exception {
        tab(1);
        said(Preferences.DEFAULT.withFontPx(24).withMotion(TabMotion.NONE));
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        intent(Intent.Command.SMALLER);
        eventually("the next size down from 24",
                () -> heard.contains(new ChangePrefs(Preferences.DEFAULT.withFontPx(20).withMotion(TabMotion.NONE))));
    }

    /** Whether some change the view sent holds {@code test}. */
    private boolean changed(java.util.function.Predicate<Preferences> test) {
        return heard.stream().anyMatch(m -> m instanceof ChangePrefs c && test.test(c.prefs()));
    }

    @Test
    void theSettingsWindowsControlsChangeWhatIsSet() throws Exception {
        Preferences now = Preferences.DEFAULT.withDir(java.util.Optional.of(java.nio.file.Path.of("C:/work")));
        said(now);
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        SettingsPage page = wiring.settings();
        shell.bus().publish(Segment.CHANGED, new Segment.Changed(page.sizeAddress(), 14));
        // The frame in the tree answers each change with its own settings (it heard no Startup), so each check is of
        // the one setting its control changed.
        eventually("the size", () -> changed(p -> p.fontPx() == 14));
        shell.bus().publish(Segment.CHANGED, new Segment.Changed(page.motionAddress(), TabMotion.FADE));
        eventually("the motion", () -> changed(p -> p.motion() == TabMotion.FADE));
        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.homeAddress()));
        eventually("home", () -> changed(p -> p.dir().isEmpty()));
    }

    @Test
    void chooseAsksThePickerAndTheFolderPickedIsWhereTabsStart() throws Exception {
        said(Preferences.DEFAULT);
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.settings().chooseAddress()));
        eventually("the picker asked", () -> heard.contains(PickFile.folder(SettingsView.PICK, "")));
        shell.bus().publish(Picked.TOPIC, Picked.cancelled(SettingsView.PICK));
        java.nio.file.Path work = java.nio.file.Path.of("C:/work").toAbsolutePath();
        shell.bus().publish(Picked.TOPIC, new Picked(SettingsView.PICK, work.toString()));
        eventually("the folder", () -> heard.contains(new ChangePrefs(Preferences.DEFAULT.withDir(
                java.util.Optional.of(work)))));
        assertEquals(1, heard.stream().filter(m -> m instanceof ChangePrefs).count(), "a cancel changes nothing");
    }

    // ------------------------------------------------------------------ M4.1

    @Test
    void aNoticeIsShownAboveItsTabsTerminalAndTheCrossPutsItAway() throws Exception {
        tab(5);
        shell.bus().publish(Notice.TOPIC, new Notice(5, "This tab's environment scripts did not run: cmd."));
        eventually("the band shown", () -> wiring.view().noticing(5));
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.view().noticeClose(5)));
        eventually("the band put away", () -> !wiring.view().noticing(5));
    }

    @Test
    void openAtLaunchChangesTheWorkspaceALaunchOpens() throws Exception {
        said(Preferences.DEFAULT);
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        shell.bus().publish(dev.vexelray.gui.widget.Select.COMMITTED,
                new dev.vexelray.gui.widget.Select.Committed(wiring.settings().startAddress(), java.util.Set.of("day")));
        eventually("the workspace", () -> changed(p -> p.startWorkspace().equals("day")));
    }

    // ------------------------------------------------------------------ M4.2

    private static final Workspace NIGHT = new Workspace("night",
            List.of(new Workspace.Entry("", "C:/work/db"), new Workspace.Entry("logs", "C:/work/web")));

    @Test
    void ctrlOAsksTheFrame() throws Exception {
        tab(1);
        shell.keymap().action("app.open").orElseThrow().run();
        eventually("asked", () -> heard.contains(new OpenAsked()));
    }

    @Test
    void withNoWorkspaceSavedCtrlOGoesStraightToTheFolderPicker() throws Exception {
        shell.bus().publish(Tiles.TOPIC, new Tiles(List.of()));
        eventually("the picker asked", () -> heard.contains(PickFile.folder(OpenView.PICK, "")));
        java.nio.file.Path work = java.nio.file.Path.of("C:/work").toAbsolutePath();
        shell.bus().publish(Picked.TOPIC, new Picked(OpenView.PICK, work.toString()));
        eventually("a tab for it", () -> heard.contains(new OpenFolder(work)));
    }

    @Test
    void enterOpensAWorkspaceInANewWindowAndTheRowMenuOpensItHere() throws Exception {
        shell.bus().publish(Tiles.TOPIC, new Tiles(List.of(NIGHT)));
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        assertFalse(heard.stream().anyMatch(m -> m instanceof PickFile), "with a workspace, the dialog, not the picker");
        String list = wiring.open().listAddress();
        OpenPage.Row night = new OpenPage.Row("night", NIGHT.describe());
        shell.bus().publish(ListView.ACTIVATED, new ListView.Activated(list, night));
        eventually("a new window", () -> heard.contains(new OpenWorkspace("night", false)));
        shell.bus().publish(ListView.CHOSEN, new ListView.Chosen(list, OpenPage.HERE.id(), night));
        eventually("this window", () -> heard.contains(new OpenWorkspace("night", true)));
        shell.bus().publish(ListView.ACTIVATED, new ListView.Activated(list, OpenPage.Row.FOLDER));
        eventually("the picker", () -> heard.contains(PickFile.folder(OpenView.PICK, "")));
    }

    @Test
    void ctrlEnterOpensTheSelectedWorkspaceHere() throws Exception {
        shell.bus().publish(Tiles.TOPIC, new Tiles(List.of(NIGHT)));
        String list = wiring.open().listAddress();
        OpenPage.Row night = new OpenPage.Row("night", NIGHT.describe());
        shell.bus().publish(ListView.SELECTED, new ListView.Selected(list, java.util.Set.of(night)));
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        shell.keymap().action("open.here").orElseThrow().run();
        eventually("this window", () -> heard.contains(new OpenWorkspace("night", true)));
    }

    @Test
    void theFirstKeyTypedIntoATabTouchesItOnce() throws Exception {
        TerminalScreen screen = tab(6);
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "\u001b[0n", false));
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "l", true));
        shell.bus().publish(TerminalScreen.SENT, new TerminalScreen.Sent(screen.address(), "s", true));
        eventually("both keys", () -> heard.contains(new Typed(6, "s")));
        assertEquals(1, heard.stream().filter(m -> m instanceof Touched).count(), "once, and not for a reply");
    }

    /**
     * The commands are on the framework's keymap, under their ids and with their default chords, which is what puts
     * the key button in the title bar and what the person's changes are stored against.
     */
    @Test
    void theCommandsAreOnTheKeymapWithTheirDefaults() {
        Keymap keys = shell.keymap();
        // The terminal holds Ctrl+Shift+C and Ctrl+Shift+V only: Ctrl+C, Ctrl+V and Esc are the program's.
        Action copy = keys.action("terminal.copy").orElseThrow();
        assertEquals(List.of(Shortcut.of(Key.C, Modifier.CONTROL, Modifier.SHIFT)), keys.chords(copy));
        Action paste = keys.action("terminal.paste").orElseThrow();
        assertEquals(List.of(Shortcut.of(Key.V, Modifier.CONTROL, Modifier.SHIFT)), keys.chords(paste));
        assertTrue(keys.action("terminal.interrupt").isEmpty(), "Esc is the program's");
    }

    // ------------------------------------------------------------------ the action bar (docs/action-bar.md)

    /** The rows of the last size the view said for tab {@code id}, or 0. */
    private int rows(long id) {
        int rows = 0;
        for (Object m : heard) {
            if (m instanceof Resized r && r.id() == id) {
                rows = r.rows();
            }
        }
        return rows;
    }

    @Test
    void theActionBarIsHiddenAndItsCommandAsksTheFrameToShowIt() throws Exception {
        tab(1);
        assertFalse(wiring.view().actionBarShown(), "hidden until asked for");
        intent(Intent.Command.ACTION_BAR);
        eventually("shown, asked of the frame", () -> changed(Preferences::actionBar));
        assertEquals(List.of(Shortcut.of(Key.B, Modifier.CONTROL, Modifier.SHIFT)),
                shell.keymap().chords(shell.keymap().action("view.actionbar").orElseThrow()));
    }

    /**
     * Shown, the bar is laid out inside the window, at its foot, and hidden again as the frame says. That the terminal
     * above gives it its rows, and takes them back, is seen with {@code ottermate}: a headless frame never ticks the
     * clock, so the bar's arrival and departure never finish here (FN-30).
     */
    @Test
    void theShownBarIsLaidOutAtTheWindowsFoot() throws Exception {
        tab(2);
        java.util.concurrent.atomic.AtomicReference<dev.vexelray.gui.core.layout.NodeLayout> field =
                new java.util.concurrent.atomic.AtomicReference<>();
        dev.vexelray.gui.core.spi.Seams.of(shell.gui()).onResize(wiring.ui().actionText().node(), field::set);
        said(Preferences.DEFAULT.withActionBar(true));
        eventually("the field laid out", () -> field.get() != null && field.get().present());
        float bottom = field.get().content().y() + field.get().content().h();
        assertTrue(field.get().content().y() > shell.appInfo().height() / 2f && bottom <= shell.appInfo().height(),
                "at the window's foot, inside it: " + field.get().content());
        said(Preferences.DEFAULT);
        eventually("hidden", () -> !wiring.view().actionBarShown());
    }

    @Test
    void sendTypesTheFieldIntoTheTabInFrontAndRunsIt() throws Exception {
        tab(4);
        said(Preferences.DEFAULT.withActionBar(true));
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        wiring.ui().actionText().text("cd web\nnpm test");
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.ui().send().address()));
        eventually("the lines, run", () -> heard.contains(new Typed(4, "cd web\rnpm test\r")));
        eventually("submitted, so closing asks", () -> heard.contains(new Submitted(4)));
        assertEquals("", wiring.ui().actionText().text(), "the field emptied for the next");
    }

    @Test
    void ctrlEnterInTheFieldSends() throws Exception {
        tab(5);
        wiring.ui().actionText().text("dir");
        Action send = shell.keymap().action("action.send").orElseThrow();
        assertEquals(List.of(Shortcut.of(Key.ENTER, Modifier.CONTROL)), shell.keymap().chords(send));
        send.run();
        eventually("the line, run", () -> heard.contains(new Typed(5, "dir\r")));
    }

    /** Send says the chord that sends, and says a new one once the field next has the keyboard. */
    @Test
    void sendSaysItsChordAsTheKeyMapHasIt() throws Exception {
        tab(7);
        said(Preferences.DEFAULT.withActionBar(true));
        eventually("Ctrl+Enter on Send", () -> sendSays().equals("Ctrl+Enter"));
        Keymap keys = shell.keymap();
        Action send = keys.action("action.send").orElseThrow();
        keys.bind(send, List.of(Shortcut.of(Key.S, Modifier.ALT)));
        shell.gui().focus(wiring.ui().actionText().node());
        eventually("Alt+S on Send", () -> sendSays().equals("Alt+S"));
        keys.unbind(send);
        shell.gui().focus(wiring.view().screen(7).node());
        shell.gui().focus(wiring.ui().actionText().node());
        eventually("Send, with no chord", () -> sendSays().equals("Send"));
    }

    /** The words on Send, as the tree reads them: its own and its children's. */
    private String sendSays() {
        var tree = shell.gui().semanticSnapshot();
        StringBuilder out = new StringBuilder();
        java.util.ArrayDeque<Long> next = new java.util.ArrayDeque<>(List.of(wiring.ui().send().node().id()));
        while (!next.isEmpty()) {
            var n = tree.node(next.pop());
            if (n == null) {
                continue;
            }
            if (n.text() != null) {
                out.append(n.text());
            }
            next.addAll(n.children());
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ the action bar's macros

    private static dev.mainframe.core.Messages.Macro macro(long id, String label, String keys) {
        return new dev.mainframe.core.Messages.Macro(id, label, "refresh", dev.mainframe.core.Swatch.TEAL,
                dev.mainframe.core.Effect.GLOW, keys, "", "");
    }

    @Test
    void theMacrosAreButtonsAndAPressTellsTheFrameWhich() throws Exception {
        tab(1);
        shell.bus().publish(dev.mainframe.core.Messages.Macros.TOPIC, new dev.mainframe.core.Messages.Macros(
                List.of(macro(4, "Status", "git status{Enter}"), macro(9, "Up", "{Up}"))));
        eventually("two buttons", () -> wiring.view().macroAddress(9) != null);
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.view().macroAddress(9)));
        eventually("the frame told", () -> heard.contains(new dev.mainframe.core.Messages.MacroClicked(9)));
        // Said again with one gone: its button goes, and the other keeps its own.
        String status = wiring.view().macroAddress(4);
        shell.bus().publish(dev.mainframe.core.Messages.Macros.TOPIC, new dev.mainframe.core.Messages.Macros(
                List.of(macro(4, "Status", "git status{Enter}"))));
        eventually("the second gone", () -> wiring.view().macroAddress(9) == null);
        assertEquals(status, wiring.view().macroAddress(4), "the same button, changed in place");
    }

    /** A pressed macro gives the keyboard to the action bar's field, so the next space is typed, not a second press. */
    @Test
    void aPressedMacroLeavesTheKeyboardInTheField() throws Exception {
        tab(2);
        said(Preferences.DEFAULT.withActionBar(true));
        shell.bus().publish(dev.mainframe.core.Messages.Macros.TOPIC, new dev.mainframe.core.Messages.Macros(
                List.of(macro(6, "Status", "git status{Enter}"))));
        eventually("its button", () -> wiring.view().macroAddress(6) != null);
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        long button = wiring.view().macroButton(6).node().id();
        shell.gui().focus(wiring.view().macroButton(6).node());
        eventually("the button has the keyboard", () -> focused(button));
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.view().macroAddress(6)));
        eventually("the frame told", () -> heard.contains(new dev.mainframe.core.Messages.MacroClicked(6)));
        long field = wiring.ui().actionText().node().id();
        eventually("the field has the keyboard", () -> focused(field));
    }

    /** Whether node {@code id} has the keyboard, as the tree reads it. */
    private boolean focused(long id) {
        VexelApplication.frame(shell);
        var n = shell.gui().semanticSnapshot().node(id);
        return n != null && n.focused();
    }

    @Test
    void aMacroPlaysItsKeysAsTheScreenSpellsThem() throws Exception {
        tab(3);
        shell.bus().publish(dev.mainframe.core.Messages.Play.TOPIC,
                new dev.mainframe.core.Messages.Play(3, "ls{Up}{Ctrl+C}{Alt+b}{Enter}"));
        eventually("the keys, as one", () -> heard.contains(new Typed(3, "ls\u001b[A\u0003\u001bb\r")));
        eventually("an Enter in it: submitted", () -> heard.contains(new Submitted(3)));
        assertEquals(1, heard.stream().filter(m -> m instanceof Touched).count());
    }

    // ------------------------------------------------------------------ the Macro window (slice 3)

    @Test
    void thePlusAtTheEndOfTheMacrosAsksForANewOne() throws Exception {
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.ui().newMacro().address()));
        eventually("a new macro asked for", () -> heard.contains(new dev.mainframe.core.Messages.NewMacro()));
    }

    /** The last change the Macro window sent, or null. */
    private dev.mainframe.core.Messages.Macro lastChange() {
        dev.mainframe.core.Messages.Macro m = null;
        for (Object o : heard) {
            if (o instanceof dev.mainframe.core.Messages.ChangeMacro c) {
                m = c.macro();
            }
        }
        return m;
    }

    @Test
    void theMacroWindowShowsTheMacroNamedAndEachTouchIsTheWholeMacroChanged() throws Exception {
        MacroPage page = wiring.macro();
        dev.mainframe.core.Messages.Macro m = macro(5, "Status", "git status{Enter}");
        shell.bus().publish(dev.mainframe.core.Messages.Editing.TOPIC,
                new dev.mainframe.core.Messages.Editing(java.util.Optional.of(m)));
        eventually("shown", () -> page.macro().equals(java.util.Optional.of(m)));

        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.iconAddress("stop")));
        eventually("the icon", () -> m.withIcon("stop").equals(lastChange()));
        // Made from what the window has made of it, not from the frame's last word: the icon is kept.
        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.colourAddress(dev.mainframe.core.Swatch.RED)));
        eventually("the colour, with the icon", () ->
                m.withIcon("stop").withColour(dev.mainframe.core.Swatch.RED).equals(lastChange()));
        // The frame's echo of the first change, arriving late, takes nothing back.
        shell.bus().publish(dev.mainframe.core.Messages.Editing.TOPIC,
                new dev.mainframe.core.Messages.Editing(java.util.Optional.of(m.withIcon("stop"))));
        shell.bus().publish(Segment.CHANGED, new Segment.Changed(page.effectAddress(), dev.mainframe.core.Effect.BOLD));
        eventually("the effect, with the rest", () -> m.withIcon("stop").withColour(dev.mainframe.core.Swatch.RED)
                .withEffect(dev.mainframe.core.Effect.BOLD).equals(lastChange()));

        shell.bus().publish(TextField.CHANGED, new TextField.Changed(page.keysAddress(), "{Hyper+Q}", 1));
        eventually("the keys", () -> lastChange() != null && lastChange().keys().equals("{Hyper+Q}"));
        assertTrue(page.keysWrong(), "and the window says they are wrong");
        shell.bus().publish(TextField.CHANGED, new TextField.Changed(page.labelAddress(), "Odd", 2));
        eventually("the label", () -> lastChange().label().equals("Odd") && lastChange().keys().equals("{Hyper+Q}"));

        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.deleteAddress()));
        eventually("delete asked", () -> heard.contains(new dev.mainframe.core.Messages.DeleteMacro(5)));
        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.doneAddress()));
        eventually("the window put away",
                () -> heard.contains(dev.vexelray.framework.core.WindowCommand.hide(MacroPage.KEY)));
    }

    @Test
    void anotherMacroNamedIsShownWhole() throws Exception {
        MacroPage page = wiring.macro();
        shell.bus().publish(dev.mainframe.core.Messages.Editing.TOPIC,
                new dev.mainframe.core.Messages.Editing(java.util.Optional.of(macro(5, "Status", "s{Enter}"))));
        eventually("the first", () -> page.macro().map(dev.mainframe.core.Messages.Macro::id).equals(java.util.Optional.of(5L)));
        dev.mainframe.core.Messages.Macro other = macro(6, "Quit", "{Esc}:q{Enter}");
        shell.bus().publish(dev.mainframe.core.Messages.Editing.TOPIC,
                new dev.mainframe.core.Messages.Editing(java.util.Optional.of(other)));
        eventually("the second", () -> page.macro().equals(java.util.Optional.of(other)));
        for (int i = 0; i < 5; i++) {
            VexelApplication.frame(shell);
        }
        assertEquals(java.util.Optional.of(other), page.macro(), "filling its fields changed nothing");
    }

    // ------------------------------------------------------------------ script macros (slice 4)

    @Test
    void theMacroWindowRunsAScriptChosenOrMadeAndKeysForgetIt() throws Exception {
        MacroPage page = wiring.macro();
        dev.mainframe.core.Messages.Macro m = macro(7, "Build", "b{Enter}");
        shell.bus().publish(dev.mainframe.core.Messages.Editing.TOPIC,
                new dev.mainframe.core.Messages.Editing(java.util.Optional.of(m)));
        eventually("shown", () -> page.macro().isPresent());
        assertFalse(page.runsScript(), "a macro with no script presses its keys");

        shell.bus().publish(Segment.CHANGED, new Segment.Changed(page.doesAddress(), true));
        eventually("the script's row", page::runsScript);
        assertTrue(heard.stream().noneMatch(o -> o instanceof dev.mainframe.core.Messages.ChangeMacro),
                "nothing changes until a script is chosen");

        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.chooseAddress()));
        eventually("the picker asked", () -> heard.stream().anyMatch(o -> o instanceof PickFile p
                && p.id() == MacroView.PICK && p.kind() == PickFile.Kind.OPEN));
        shell.bus().publish(Picked.TOPIC, new Picked(MacroView.PICK, "C:\\scripts\\build.ps1"));
        eventually("the script chosen",
                () -> lastChange() != null && lastChange().script().equals("C:\\scripts\\build.ps1"));

        shell.bus().publish(Button.PRESSED, new Button.Pressed(page.newScriptAddress()));
        eventually("a new one asked for", () -> heard.stream().anyMatch(o ->
                o instanceof dev.mainframe.core.Messages.EditMacroScript e && e.macro() == 7 && e.script().isEmpty()
                        && e.label().equals("Build")));
        shell.bus().publish(dev.mainframe.core.Messages.MacroScriptOpened.TOPIC,
                new dev.mainframe.core.Messages.MacroScriptOpened(7, "C:\\m\\build.ps1", "", ""));
        eventually("the new one is its script", () -> lastChange().script().equals("C:\\m\\build.ps1"));
        shell.bus().publish(dev.mainframe.core.Messages.MacroScriptOpened.TOPIC,
                new dev.mainframe.core.Messages.MacroScriptOpened(99, "C:\\m\\other.ps1", "", ""));
        for (int i = 0; i < 3; i++) {
            VexelApplication.frame(shell);
        }
        assertEquals("C:\\m\\build.ps1", page.macro().orElseThrow().script(),
                "another macro's script is not this one's");

        shell.bus().publish(Segment.CHANGED, new Segment.Changed(page.doesAddress(), false));
        eventually("keys again, the script forgotten", () -> lastChange().script().isEmpty() && !page.runsScript());
        assertEquals("b{Enter}", lastChange().keys(), "its keys as they were");
    }

    // ------------------------------------------------------------------ the Workspaces window

    private static final Workspace DAY = new Workspace("day", List.of(new Workspace.Entry("", "C:/work/api")));

    /** The component's word: day and night, night on the right, day opening at launch. */
    private void showNight() throws InterruptedException {
        shell.bus().publish(Showing.TOPIC, new Showing(List.of(DAY, NIGHT), "night", "day", "", "night shown."));
        eventually("night's cards", () -> wiring.workspaces().cards().size() == 2);
    }

    @Test
    void showingFillsTheListAndTheBoard() throws Exception {
        showNight();
        assertEquals(List.of("#0", "#1"), wiring.workspaces().cards());
        shell.bus().publish(Showing.TOPIC, new Showing(List.of(DAY, NIGHT), "day", "day", "", ""));
        eventually("day's one card", () -> wiring.workspaces().cards().size() == 1);
    }

    @Test
    void theListsGesturesTellTheComponent() throws Exception {
        showNight();
        String list = wiring.workspaces().listAddress();
        WorkspacesPage.Row day = new WorkspacesPage.Row("day", true);
        shell.bus().publish(ListView.SELECTED, new ListView.Selected(list, java.util.Set.of(day)));
        eventually("picked", () -> heard.contains(new Select("day")));
        shell.bus().publish(ListView.CHOSEN, new ListView.Chosen(list, WorkspacesPage.HERE.id(), day));
        eventually("opened here", () -> heard.contains(new OpenWorkspace("day", true)));
        shell.bus().publish(ListView.CHOSEN, new ListView.Chosen(list, WorkspacesPage.DELETE.id(), day));
        eventually("deleted", () -> heard.contains(new DeleteWorkspace("day")));
        shell.bus().publish(TextField.SUBMITTED, new TextField.Submitted(wiring.workspaces().nameAddress(), "evening"));
        eventually("renamed", () -> heard.contains(new RenameWorkspace("night", "evening")));
    }

    @Test
    void aCardDroppedIsAMoveAndItsMenuRenamesItsTab() throws Exception {
        showNight();
        shell.bus().publish(Deck.PLACED, new Deck.Placed(wiring.workspaces().deckAddress(), "#1",
                Placement.before("#0"), dev.vexelray.gui.core.drop.DropEffect.MOVE));
        eventually("moved", () -> heard.contains(new MoveRow("night", 1, 0)));

        shell.bus().publish(WorkspacesPage.CardAsk.TOPIC, new WorkspacesPage.CardAsk("#1", false));
        eventually("the field", () -> "#1".equals(wiring.workspacesView().card()));
        shell.bus().publish(TextField.SUBMITTED, new TextField.Submitted(wiring.workspaces().retitleAddress(), "web"));
        eventually("renamed", () -> heard.contains(new RenameRow("night", 1, "web")));
        assertEquals(null, wiring.workspacesView().card());
    }

    @Test
    void addFolderPicksOneAndItIsACard() throws Exception {
        showNight();
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.workspaces().addAddress()));
        eventually("the picker", () -> heard.contains(PickFile.folder(WorkspacesView.ADD_PICK, "")));
        java.nio.file.Path docs = java.nio.file.Path.of("C:/work/docs").toAbsolutePath();
        shell.bus().publish(Picked.TOPIC, new Picked(WorkspacesView.ADD_PICK, docs.toString()));
        eventually("added", () -> heard.contains(new AddRow("night", docs)));
    }

    @Test
    void aStepIsOneHistoryEntryWhoseUndoAsksTheComponent() throws Exception {
        showNight();
        shell.bus().publish(Recorded.TOPIC, new Recorded(7, "web added to night."));
        dev.vexelray.gui.core.edit.History history = wiring.workspaces().gui().history();
        eventually("recorded", history::canUndo);
        history.undo();
        eventually("asked", () -> heard.contains(new Undo(7)));
    }

    @Test
    void theOpenDialogsEditAndNewRowsOpenTheWorkspacesWindow() throws Exception {
        shell.bus().publish(Tiles.TOPIC, new Tiles(List.of(NIGHT)));
        String list = wiring.open().listAddress();
        shell.bus().publish(ListView.CHOSEN, new ListView.Chosen(list, OpenPage.EDIT.id(),
                new OpenPage.Row("night", NIGHT.describe())));
        eventually("edit night", () -> heard.contains(new EditWorkspaces("night", false)));
        shell.bus().publish(ListView.ACTIVATED, new ListView.Activated(list, OpenPage.Row.NEW));
        eventually("a new one", () -> heard.contains(new EditWorkspaces("", true)));
    }

    // ------------------------------------------------------------------ slice 4

    @Test
    void insertPathIsTypedOnceTheProgramHasWrittenAndGoneQuiet() throws Exception {
        tab(1);
        shell.bus().publish(dev.mainframe.core.Messages.TypeInto.TOPIC,
                new dev.mainframe.core.Messages.TypeInto(1, "'notes.txt'"));
        VexelApplication.frame(shell);
        assertFalse(heard.contains(new Typed(1, " 'notes.txt'")), "nothing before the program has written");
        shell.bus().publish(Output.TOPIC, new Output(1, "PS work> "));
        eventually("typed after the prompt", () -> heard.contains(new Typed(1, " 'notes.txt'")));
    }

    @Test
    void aHeadersMenuEditsTheTabsEnvironmentOrItsWorkspaces() throws Exception {
        tab(1);
        String bar = wiring.ui().tabs().address();
        shell.bus().publish(Tabs.CHOSEN, new Tabs.Chosen(bar, View.ENV_TAB.id(), 0));
        eventually("the tab's", () -> heard.contains(new dev.mainframe.core.Messages.EditEnv(1, true)));
        shell.bus().publish(Tabs.CHOSEN, new Tabs.Chosen(bar, View.ENV_WORKSPACE.id(), 0));
        eventually("the workspace's", () -> heard.contains(new dev.mainframe.core.Messages.EditEnv(1, false)));
    }

    @Test
    void theWorkspacesWindowsButtonEditsTheWorkspacesScript() throws Exception {
        showNight();
        shell.bus().publish(Button.PRESSED, new Button.Pressed(wiring.workspaces().envAddress()));
        eventually("night's script", () -> heard.contains(
                new dev.mainframe.core.Messages.EditScript("night", "", "", "", java.util.Optional.empty())));
    }
}
