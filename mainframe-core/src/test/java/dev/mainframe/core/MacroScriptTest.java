package dev.mainframe.core;

import dev.mainframe.core.MacroScript.Press;
import dev.mainframe.core.MacroScript.Shell;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a script macro types in the tab in front to run its script there (docs/action-bar.md, slice 4). */
class MacroScriptTest {

    @Test
    void theShellIsTheLinesProgram() {
        assertEquals(Optional.of(Shell.POWERSHELL), Shell.of("powershell.exe -NoLogo"));
        assertEquals(Optional.of(Shell.POWERSHELL), Shell.of("\"C:\\Program Files\\PowerShell\\7\\pwsh.exe\" -NoExit -Command \". 'x'\""));
        assertEquals(Optional.of(Shell.CMD), Shell.of("C:\\WINDOWS\\system32\\cmd.exe"));
        assertEquals(Optional.of(Shell.SH), Shell.of("/bin/bash -l"));
        assertEquals(Optional.empty(), Shell.of("python -i"));
    }

    @Test
    void powerShellCallsIt() {
        assertEquals(new Press("& 'C:\\Users\\me\\.mainframe\\macros\\build.ps1'{Enter}", ""),
                MacroScript.press("powershell.exe", "C:\\Users\\me\\.mainframe\\macros\\build.ps1"));
        assertEquals("& 'C:\\it''s\\go.cmd'{Enter}", MacroScript.press("pwsh", "C:\\it's\\go.cmd").keys(),
                "a quote written twice");
    }

    @Test
    void commandPromptCallsABatchFileAndHandsPowerShellItsOwn() {
        assertEquals("call \"C:\\s\\go.cmd\"{Enter}", MacroScript.press("cmd.exe", "C:\\s\\go.cmd").keys());
        assertEquals("powershell -NoProfile -File \"C:\\s\\go.ps1\"{Enter}",
                MacroScript.press("cmd.exe", "C:\\s\\go.ps1").keys());
        assertFalse(MacroScript.press("cmd.exe", "C:\\%TEMP%\\go.cmd").ok(), "cmd would expand it");
    }

    @Test
    void shSourcesAShellScriptAndRunsAnythingElse() {
        assertEquals(". '/home/me/go.sh'{Enter}", MacroScript.press("bash", "/home/me/go.sh").keys());
        assertEquals("'/home/me/it'\\''s'{Enter}", MacroScript.press("zsh", "/home/me/it's").keys());
    }

    @Test
    void aBraceIsTypedAsItselfAndTheWholeIsTypedAsKeysWouldBe() {
        Press p = MacroScript.press("powershell.exe", "C:\\{odd}\\go.ps1");
        MacroKeys.Spelled s = MacroKeys.parse(p.keys());
        assertTrue(s.ok(), s.problem());
        assertEquals("& 'C:\\{odd}\\go.ps1'", s.strokes().getFirst().text());
        assertTrue(s.strokes().getLast().enter());
    }

    @Test
    void aProgramMainFrameDoesNotKnowIsSaid() {
        Press p = MacroScript.press("python -i", "go.py");
        assertFalse(p.ok());
        assertTrue(p.problem().contains("python -i"));
    }

    @Test
    void aNewScriptsNameIsItsLabelsWordsAndItSaysHowItIsRun() {
        assertEquals("build-test", MacroScript.fileName("Build & Test!"));
        assertEquals("macro", MacroScript.fileName("\u2192"));
        String starter = Shell.POWERSHELL.starter("Build", "C:\\m\\build.ps1");
        assertTrue(starter.startsWith("# \u201cBuild\u201d is a MainFrame macro."), starter);
        assertTrue(starter.contains("& 'C:\\m\\build.ps1'"), starter);
        assertTrue(Shell.CMD.starter("", "go.cmd").startsWith("@rem This is a MainFrame macro."));
    }
}
