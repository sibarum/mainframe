package dev.mainframe;

import dev.mainframe.core.Effect;
import dev.mainframe.core.Messages.ChangeMacro;
import dev.mainframe.core.Messages.DeleteMacro;
import dev.mainframe.core.Messages.Editing;
import dev.mainframe.core.Messages.Macro;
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

    private final MacroPage page;
    private final Sender<ChangeMacro> change;
    private final Sender<DeleteMacro> delete;
    private final Sender<WindowCommand> windows;

    MacroView(MacroPage page, Sender<ChangeMacro> change, Sender<DeleteMacro> delete, Sender<WindowCommand> windows) {
        this.page = page;
        this.change = change;
        this.delete = delete;
        this.windows = windows;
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

    @Subscribe
    public void effect(Segment.Changed m) {
        if (m.segment().equals(page.effectAddress()) && m.value() instanceof Effect e) {
            change(x -> x.withEffect(e));
        }
    }

    /** An icon, a colour, Delete… or Done. The preview presses nothing. */
    @Subscribe
    public void pressed(Button.Pressed m) {
        page.icon(m.button()).ifPresent(icon -> change(x -> x.withIcon(icon)));
        page.colour(m.button()).ifPresent(colour -> change(x -> x.withColour(colour)));
        if (m.button().equals(page.deleteAddress())) {
            page.macro().ifPresent(x -> delete.send(new DeleteMacro(x.id())));
        } else if (m.button().equals(page.doneAddress())) {
            windows.send(WindowCommand.hide(MacroPage.KEY));
        }
    }
}
