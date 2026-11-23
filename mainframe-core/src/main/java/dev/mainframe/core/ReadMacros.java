package dev.mainframe.core;

import dev.mainframe.core.Messages.MacrosRead;
import dev.mainframe.core.Messages.MacrosWanted;
import dev.vexelray.framework.api.Job;
import dev.vexelray.gui.core.app.Settings;

/**
 * The action bar's macros, read from {@code macros.csv} beside the settings ({@link MacroStore}). A job, because it
 * reads the disk. What is wrong with the file is a field of the reply, never a throw.
 */
@Job
public final class ReadMacros {

    private final Settings settings;

    public ReadMacros(Settings settings) {
        this.settings = settings;
    }

    public MacrosRead run(MacrosWanted w) {
        return MacroStore.read(MacroStore.file(settings));
    }
}
