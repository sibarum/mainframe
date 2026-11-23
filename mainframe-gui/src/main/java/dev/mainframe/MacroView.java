package dev.mainframe;

import dev.mainframe.core.Effect;
import dev.mainframe.core.Messages.ChangeMacro;
import dev.mainframe.core.Messages.DeleteMacro;
import dev.mainframe.core.Messages.Editing;
import dev.mainframe.core.Messages.Macro;
import dev.mainframe.core.Messages.EditMacroScript;
import dev.mainframe.core.Messages.MacroScriptOpened;
import dev.mainframe.core.Messages.Prefs;
import dev.mainframe.core.Messages.ShellChoice;
import dev.mainframe.core.MacroScript;
import dev.vexelray.framework.core.PickFile;
import dev.vexelray.framework.core.Picked;
import dev.vexelray.framework.api.Subscribe;
import dev.vexelray.framework.core.WindowCommand;
import dev.vexelray.gui.widget.Button;
import dev.vexelray.gui.widget.Segment;
import dev.vexelray.gui.widget.TextField;
import sibarum.atchung.Sender;

import java.util.function.UnaryOperator;

/**
 * The Macro window's view (docs/action-bar.md, *Editing one*): the macro the frame names, shown on the
 * {@link MacroPage}, and each touch of a control told back as {@link ChangeMacro}, the whole macro with the one thing
 * changed, which the frame puts on the bar and saves. A third {@code @View}, beside the main window's and Settings':
 * each hears every widget message and keeps to its own widgets by their address.
 */
@dev.vexelray.framework.api.View
final class MacroView {

    /** The file picker's question for a macro's script: the framework answers with the same id. */
    static final long PICK = 0x3ac_5c41L;

    private final MacroPage page;
    private final Sender<ChangeMacro> change;
    private final Sender<DeleteMacro> delete;
    private final Sender<WindowCommand> windows;
    private final Sender<PickFile> pick;
    private final Sender<EditMacroScript> editScript;

    /** The shell new tabs run, as Settings last said: what a new script is written for. */
    private MacroScript.Shell shell = MacroScript.Shell.platform();

    MacroView(MacroPage page, Sender<ChangeMacro> change, Sender<DeleteMacro> delete, Sender<WindowCommand> windows,
              Sender<PickFile> pick, Sender<EditMacroScript> editScript) {
        this.page = page;
        this.change = change;
        this.delete = delete;
        this.windows = windows;
        this.pick = pick;
        this.editScript = editScript;
    }

    /** What new tabs run: the launch's command line, else the chosen shell, else the first; a new script is written for it. */
    @Subscribe
    public void prefs(Prefs p) {
        String line = !p.override().isBlank() ? p.override()
                : p.shells().stream().filter(c -> c.id().equals(p.prefs().shell())).findFirst()
                        .or(() -> p.shells().stream().findFirst()).map(ShellChoice::line).orElse("");
        shell = MacroScript.Shell.of(line).orElse(MacroScript.Shell.platform());
    }

    /** <i>Does</i>: keys, which forgets the script, or a script, which waits for one to be chosen or made. */
    private void does(Segment.Changed m) {
        if (m.segment().equals(page.doesAddress()) && m.value() instanceof Boolean script) {
            page.runsScript(script);
            if (!script) {
                change(x -> x.withScript(""));
            }
        }
    }

    /** The file the person picked for the script; nothing when they cancelled. */
    @Subscribe
    public void picked(Picked m) {
        if (m.id() == PICK && !m.path().isBlank()) {
            change(x -> x.withScript(m.path()));
        }
    }

    /**
     * The script made or opened: a new one is this macro's script now, if the window still shows the macro it was made
     * for; and what stopped the IDE, said under the row (the frame says it in a dialog too).
     */
    @Subscribe
    public void scriptOpened(MacroScriptOpened m) {
        if (page.macro().map(Macro::id).filter(id -> id == m.macro()).isEmpty()) {
            return;
        }
        if (!m.script().isBlank()) {
            change(x -> x.withScript(m.script()));
        }
        page.scriptProblem(m.problem());
    }

    @Subscribe
    public void editing(Editing m) {
        page.editing(m.macro());
    }

    /** The macro as shown, made otherwise by {@code how}; nothing when it is no different, or none is shown. */
    private void change(UnaryOperator<Macro> how) {
        page.macro().ifPresent(was -> {
            Macro now = how.apply(was);
            if (!now.equals(was)) {
                page.changed(now);
                change.send(new ChangeMacro(now));
            }
        });
    }

    /** The label, the keys or the question, as typed. Filling a field for another macro says the same, and changes nothing. */
    @Subscribe
    public void typed(TextField.Changed m) {
        if (m.field().equals(page.labelAddress())) {
            change(x -> x.withLabel(m.text()));
        } else if (m.field().equals(page.keysAddress())) {
            change(x -> x.withKeys(m.text()));
        } else if (m.field().equals(page.confirmAddress())) {
            change(x -> x.withConfirm(m.text()));
        }
    }

    /** The effect, or <i>Does</i>. */
    @Subscribe
    public void segment(Segment.Changed m) {
        if (m.segment().equals(page.effectAddress()) && m.value() instanceof Effect e) {
            change(x -> x.withEffect(e));
        }
        does(m);
    }


    /** An icon, a colour, Delete… or Done. The preview presses nothing. */
    @Subscribe
    public void pressed(Button.Pressed m) {
        page.icon(m.button()).ifPresent(icon -> change(x -> x.withIcon(icon)));
        page.colour(m.button()).ifPresent(colour -> change(x -> x.withColour(colour)));
        if (m.button().equals(page.chooseAddress())) {
            String start = page.macro().map(Macro::script).filter(s -> !s.isBlank())
                    .map(s -> java.nio.file.Path.of(s).getParent()).map(String::valueOf).orElse("");
            pick.send(PickFile.open(PICK, start, java.util.List.of()));
        } else if (m.button().equals(page.newScriptAddress())) {
            page.macro().ifPresent(x -> editScript.send(new EditMacroScript(x.id(), "", x.label(), shell)));
        } else if (m.button().equals(page.editScriptAddress())) {
            page.macro().filter(x -> !x.script().isBlank())
                    .ifPresent(x -> editScript.send(new EditMacroScript(x.id(), x.script(), x.label(), shell)));
        } else if (m.button().equals(page.deleteAddress())) {
            page.macro().ifPresent(x -> delete.send(new DeleteMacro(x.id())));
        } else if (m.button().equals(page.doneAddress())) {
            windows.send(WindowCommand.hide(MacroPage.KEY));
        }
    }
}
