package dev.mainframe;

import dev.mainframe.core.MacroScript;
import dev.mainframe.core.Messages.EditMacroScript;
import dev.mainframe.core.Messages.MacroScriptOpened;
import dev.vexelray.gui.core.app.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** <i>New script</i> and <i>Edit</i> for a script macro: made in the macros' folder, opened in the IDE (slice 4). */
class OpenMacroScriptTest {

    @TempDir
    Path home;

    private OpenMacroScript job() {
        return new OpenMacroScript(Settings.at(home.resolve("settings.properties")));
    }

    @Test
    void aNewScriptIsMadeBesideTheSettingsNamedForTheMacroAndNeverOverAnother() throws Exception {
        assertEquals("off", System.getProperty("mainframe.launch"), "the test run starts no program");
        MacroScriptOpened first = job().run(new EditMacroScript(4, "", "Build", MacroScript.Shell.POWERSHELL));
        Path made = home.resolve("macros").resolve("build.ps1");
        assertEquals(made.toString(), first.script());
        assertEquals(4, first.macro());
        assertEquals("VexelRay IDE was not started", first.title(), "said, with the script, when no program may start");
        assertTrue(Files.readString(made).contains("& '" + made + "'"), "it says how it is run");

        Files.writeString(made, "Write-Output mine\n");
        MacroScriptOpened second = job().run(new EditMacroScript(5, "", "Build", MacroScript.Shell.CMD));
        assertEquals(home.resolve("macros").resolve("build.cmd").toString(), second.script());
        MacroScriptOpened third = job().run(new EditMacroScript(6, "", "Build", MacroScript.Shell.POWERSHELL));
        assertEquals(home.resolve("macros").resolve("build-2.ps1").toString(), third.script());
        assertEquals("Write-Output mine\n", Files.readString(made), "the first is untouched");
    }

    @Test
    void editingAScriptThatIsNotThereSaysSo() {
        String gone = home.resolve("gone.ps1").toString();
        MacroScriptOpened r = job().run(new EditMacroScript(1, gone, "Gone", MacroScript.Shell.POWERSHELL));
        assertEquals("The script is not there", r.title());
        assertEquals(gone, r.script());
    }
}
