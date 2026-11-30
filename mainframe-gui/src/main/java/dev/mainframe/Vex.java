package dev.mainframe;

import dev.vexelray.framework.shell.Apps;
import sibarum.probe.Log;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Opens a file in VexelRay IDE, the suite's editor, as a process of its own: {@code vexelray-ide <file>}, a plain
 * VexelRay IDE window on that one file. VexelRay IDE is installed as {@code vexelray-ide}, its id and its command, and
 * is found as the suite finds any installed application, by its install record ({@link Apps}); failing that, as
 * {@code vexelray-ide} on the {@code PATH}, where the installer also puts it.
 *
 * <p>It was installed as {@code text-editor} before it was renamed, and an install made then keeps that name until it
 * next updates. So each place is asked for the new name first and then for the old one ({@link #IDS}).
 *
 * <p>As with {@code SelfLaunch}, the editor is not this process's child in any way that matters: it outlives it, and
 * its output goes nowhere, since nothing would read it and a full pipe would stall it. VexelRay IDE refuses a file that
 * is not there, so the caller makes it first, and {@link OpenScript} does both.
 */
final class Vex {

    /** VexelRay IDE's install id, which is also its command. */
    static final String ID = "vexelray-ide";

    /** The id it was installed under before its rename (its installer's {@code replaces}). */
    static final String OLD_ID = "text-editor";

    /** The names it is looked for under, in order. */
    static final List<String> IDS = List.of(ID, OLD_ID);

    private static final Log LOG = Log.of("mainframe.vex");

    private Vex() {
    }

    /**
     * Starts VexelRay IDE on {@code file}. Returns false, and says so in the log, when there is no VexelRay IDE to
     * start.
     *
     * @throws IOException if there is one and it could not be started
     */
    static boolean edit(Path file) throws IOException {
        Optional<Path> exe = find();
        if (exe.isEmpty()) {
            LOG.warn("VexelRay IDE is not installed (no install record for {}, and no {}.exe on the PATH); {} was not "
                    + "opened", IDS, IDS, file);
            return false;
        }
        Process p = new ProcessBuilder(command(exe.get(), file)).directory(exe.get().getParent().toFile())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        p.getOutputStream().close();
        return true;
    }

    /** The command line that opens {@code file} in the VexelRay IDE at {@code exe}. */
    static List<String> command(Path exe, Path file) {
        return List.of(exe.toString(), file.toAbsolutePath().toString());
    }

    /** The installed VexelRay IDE, or else the one on the {@code PATH}. */
    static Optional<Path> find() {
        return find(Apps::find, System.getenv("PATH"));
    }

    /**
     * As {@link #find()}, with the install records asked through {@code installed} and {@code path} as the
     * {@code PATH}: a record under either name before an executable of either name, so an install the registry knows
     * wins over a stray copy on the {@code PATH}.
     */
    static Optional<Path> find(Function<String, Optional<Path>> installed, String path) {
        for (String id : IDS) {
            Optional<Path> exe = installed.apply(id);
            if (exe.isPresent()) return exe;
        }
        for (String id : IDS) {
            Optional<Path> exe = onPath(path, id);
            if (exe.isPresent()) return exe;
        }
        return Optional.empty();
    }

    /** {@code <id>.exe} in a folder of {@code path}, the first there is. */
    static Optional<Path> onPath(String path, String id) {
        if (path == null) return Optional.empty();
        for (String dir : path.split(File.pathSeparator)) {
            if (dir.isBlank()) continue;
            try {
                Path exe = Path.of(dir.strip()).resolve(id + ".exe");
                if (Files.isRegularFile(exe)) return Optional.of(exe);
            } catch (RuntimeException e) {
                // a PATH entry that is not a path: the next one
            }
        }
        return Optional.empty();
    }
}
