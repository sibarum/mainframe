package dev.mainframe.core;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A script macro (docs/action-bar.md, slice 4): what is typed in the tab in front to run its script there, and what a
 * new script starts as. Pure functions over values, so the frame may use them in a step and a job in making a file.
 *
 * <h2>It runs in the tab's shell, typed</h2>
 *
 * <p>Ruled 2026-11-21: a script runs in the tab in front, as a command line typed at its prompt, so it sees the tab's
 * folder, its environment and its workspace's script, and what it prints is where the person is looking. So how it is
 * run is the tab's shell's to say: PowerShell calls it ({@code & 'C:\…\build.ps1'}), which runs any script or program
 * PowerShell can; Command Prompt calls a batch file ({@code call "…\build.cmd"}) and hands a PowerShell script to
 * PowerShell; bash and zsh source a shell script ({@code . '…/build.sh'}), so it can change the shell's folder, and
 * run anything else by its path. A program MainFrame does not know (a launch's own command line) is not guessed at.
 */
public final class MacroScript {

    /** The shells a script can be typed into, by what they run a script with, and the file a new one is. */
    public enum Shell {
        POWERSHELL(".ps1", "# ") {
            @Override
            Optional<String> run(String script) {
                return Optional.of("& " + single(script));
            }
        },
        CMD(".cmd", "@rem ") {
            @Override
            Optional<String> run(String script) {
                // cmd expands %…% and, with delayed expansion, !…! even inside quotes: such a path is not typed.
                if (script.indexOf('"') >= 0 || script.indexOf('%') >= 0 || script.indexOf('!') >= 0) {
                    return Optional.empty();
                }
                return Optional.of(script.toLowerCase(Locale.ROOT).endsWith(".ps1")
                        ? "powershell -NoProfile -File \"" + script + "\""
                        : "call \"" + script + "\"");
            }
        },
        SH(".sh", "# ") {
            @Override
            Optional<String> run(String script) {
                String quoted = "'" + script.replace("'", "'\\''") + "'";
                return Optional.of(script.endsWith(".sh") ? ". " + quoted : quoted);
            }
        };

        /** The end of a new script's file name. */
        public final String extension;
        private final String comment;

        Shell(String extension, String comment) {
            this.extension = extension;
            this.comment = comment;
        }

        /** The command line that runs {@code script} at this shell's prompt; empty when it cannot be typed safely. */
        abstract Optional<String> run(String script);

        /**
         * What a new script says before the person writes it: what it is and how it is run, as comments, so the file
         * says on its own why its {@code cd} moves the tab.
         */
        public String starter(String label, String file) {
            String name = label.isBlank() ? "This" : "\u201c" + label + "\u201d";
            return comment + name + " is a MainFrame macro. Clicking it types\n"
                    + comment + "    " + run(file).orElse(file) + "\n"
                    + comment + "in the tab in front, so this runs in that tab's shell, in its folder, as if typed there.\n\n";
        }

        /** The shell a command line runs: by its program's name; empty for one MainFrame does not know. */
        public static Optional<Shell> of(String shellLine) {
            List<String> tokens = EnvScripts.tokens(shellLine);
            String exe = tokens.isEmpty() ? "" : EnvScripts.program(tokens.getFirst());
            return switch (exe) {
                case "powershell", "pwsh" -> Optional.of(POWERSHELL);
                case "cmd" -> Optional.of(CMD);
                case "bash", "zsh", "sh" -> Optional.of(SH);
                default -> Optional.empty();
            };
        }

        /** What a new script is written in when the shell is one MainFrame does not know: the platform's. */
        public static Shell platform() {
            return EnvScripts.Dialect.platform() == EnvScripts.Dialect.POWERSHELL ? POWERSHELL : SH;
        }
    }

    private MacroScript() {
    }

    /** PowerShell's single quotes: nothing inside is expanded, and a quote is written twice. */
    private static String single(String s) {
        return "'" + s.replace("'", "''") + "'";
    }

    /** The keys a script macro presses, spelled as {@link MacroKeys} reads them; or, blank keys, why there are none. */
    public record Press(String keys, String problem) {

        public boolean ok() {
            return problem.isEmpty();
        }
    }

    /**
     * What a macro presses to run {@code script} in a tab running {@code shellLine}: its command line, a brace written
     * {@code {{}} so it is typed as itself, then Enter; or why it cannot.
     */
    public static Press press(String shellLine, String script) {
        Optional<Shell> shell = Shell.of(shellLine);
        if (shell.isEmpty()) {
            return new Press("", "The tab in front runs " + shellLine + ", and MainFrame only knows how to run a "
                    + "script in PowerShell, Command Prompt, bash and zsh.");
        }
        Optional<String> line = shell.get().run(script);
        if (line.isEmpty() || script.chars().anyMatch(c -> c < 0x20 || c == 0x7f)) {
            return new Press("", "MainFrame cannot type " + script + " safely in that tab's shell: a character in it "
                    + "would be read as something else there.");
        }
        return new Press(line.get().replace("{", "{{}") + "{Enter}", "");
    }

    /** A file name for a new script from {@code label}: lower case, letters, digits and dashes; "macro" for none. */
    public static String fileName(String label) {
        String slug = label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return slug.isEmpty() ? "macro" : slug;
    }
}
