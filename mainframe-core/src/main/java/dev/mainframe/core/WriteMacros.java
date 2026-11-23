package dev.mainframe.core;

import dev.mainframe.core.Messages.MacrosSaved;
import dev.vexelray.framework.api.Job;
import dev.vexelray.gui.core.app.Settings;
import sibarum.probe.Log;

import java.io.IOException;

/**
 * Every macro, written to {@code macros.csv} beside the settings ({@link MacroStore}). A job, because it writes the
 * disk; stateless, since the frame keeps one save in flight and sends the latest when it answers, as it does for the
 * settings (docs/settings.md, *As built*).
 */
@Job
public final class WriteMacros {

    private static final Log LOG = Log.of("mainframe.macros");

    private final Settings settings;

    public WriteMacros(Settings settings) {
        this.settings = settings;
    }

    public MacrosSaved run(Messages.SaveMacros s) {
        try {
            MacroStore.write(MacroStore.file(settings), s.all());
            return new MacrosSaved(s.seq(), "");
        } catch (IOException | RuntimeException e) {
            LOG.warn("cannot write the macros", e);
            return new MacrosSaved(s.seq(), "Could not save the macros to " + MacroStore.file(settings) + ": "
                    + e.getMessage());
        }
    }
}
