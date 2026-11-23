package dev.mainframe;

import dev.mainframe.core.MacroScript;
import dev.mainframe.core.Messages.EditMacroScript;
import dev.mainframe.core.Messages.MacroScriptOpened;
import dev.vexelray.framework.api.Job;
import dev.vexelray.gui.core.app.Settings;
import sibarum.probe.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A script macro's script, opened in VexelRay IDE (docs/action-bar.md, slice 4): <i>New script</i> makes it first, in
 * the macros' folder beside the settings ({@code ~/.mainframe/macros/}), named from the macro's label and written in
 * the language of the shell new tabs run, saying in comments how it is run; <i>Edit</i> opens one already chosen. As
 * {@link OpenScript} does for an environment script, and for the same reason here rather than in {@code -core}: finding
 * the editor is the suite's install record.
 *
 * <p>What stops it is answered as a dialog would say it, with the script's path once it is made, so the macro still
 * runs it and it can be edited some other way. A run that may start no other program ({@code -Dmainframe.launch=off},
 * every test run) makes the script and says so (FN-15).
 */
@Job
public final class OpenMacroScript {

    private static final Log LOG = Log.of("mainframe.macros");

    private final Settings settings;

    public OpenMacroScript(Settings settings) {
        this.settings = settings;
    }

    public MacroScriptOpened run(EditMacroScript e) {
        Path script;
        if (e.script().isBlank()) {
            try {
                script = make(settings.path().toAbsolutePath().getParent().resolve("macros"), e.label(), e.shell());
            } catch (IOException | RuntimeException x) {
                LOG.warn("cannot make a macro's script", x);
                return new MacroScriptOpened(e.macro(), "", "Could not make the script", String.valueOf(x.getMessage()));
            }
        } else {
            script = Path.of(e.script());
            if (!Files.isRegularFile(script)) {
                return new MacroScriptOpened(e.macro(), e.script(), "The script is not there",
                        e.script() + " is not a file. Choose another in the Macro window, or make a new one.");
            }
        }
        String made = script.toString();
        if ("off".equals(System.getProperty("mainframe.launch"))) {
            return new MacroScriptOpened(e.macro(), made, "VexelRay IDE was not started",
                    "Starting other programs is off for this run (-Dmainframe.launch=off). The script is " + made + ".");
        }
        try {
            if (!Vex.edit(script)) {
                return new MacroScriptOpened(e.macro(), made, "VexelRay IDE is not installed",
                        "MainFrame opens macros' scripts in VexelRay IDE, which is not installed. The script is "
                                + made + ".");
            }
            return new MacroScriptOpened(e.macro(), made, "", "");
        } catch (IOException | RuntimeException x) {
            LOG.warn("cannot start VexelRay IDE on {}", script, x);
            return new MacroScriptOpened(e.macro(), made, "Could not start VexelRay IDE",
                    x.getMessage() + "\nThe script is " + made + ".");
        }
    }

    /**
     * A new script in {@code dir}, named from {@code label} ({@code build.ps1}, then {@code build-2.ps1} and on when
     * that is taken), holding {@code shell}'s starter. Never one that is there already: made with CREATE_NEW.
     */
    static Path make(Path dir, String label, MacroScript.Shell shell) throws IOException {
        Files.createDirectories(dir);
        String base = MacroScript.fileName(label);
        for (int n = 1; ; n++) {
            Path file = dir.resolve((n == 1 ? base : base + "-" + n) + shell.extension);
            try {
                Files.writeString(file, shell.starter(label, file.toString()), StandardCharsets.UTF_8,
                        java.nio.file.StandardOpenOption.CREATE_NEW);
                return file;
            } catch (java.nio.file.FileAlreadyExistsException taken) {
                // the next number
            }
        }
    }
}
