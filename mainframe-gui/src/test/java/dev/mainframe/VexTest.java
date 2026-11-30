package dev.mainframe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Finding VexelRay IDE under its name, and under the one it had before its rename. */
class VexTest {

    @TempDir
    Path dir;

    private static Function<String, Optional<Path>> records(Map<String, Path> byId) {
        return id -> Optional.ofNullable(byId.get(id));
    }

    private Path exe(String folder, String name) throws Exception {
        Path f = dir.resolve(folder).resolve(name + ".exe");
        Files.createDirectories(f.getParent());
        Files.createFile(f);
        return f;
    }

    @Test
    void theRecordUnderTheNewNameWinsOverTheOldOne() {
        Path now = dir.resolve("now.exe");
        Path was = dir.resolve("was.exe");
        assertEquals(Optional.of(now), Vex.find(records(Map.of("vexelray-ide", now, "text-editor", was)), null));
    }

    @Test
    void anInstallNotYetUpdatedIsFoundUnderItsOldName() {
        Path was = dir.resolve("was.exe");
        assertEquals(Optional.of(was), Vex.find(records(Map.of("text-editor", was)), null));
    }

    @Test
    void aRecordOfEitherNameWinsOverThePath() throws Exception {
        Path was = dir.resolve("was.exe");
        String path = exe("bin", "vexelray-ide").getParent().toString();
        assertEquals(Optional.of(was), Vex.find(records(Map.of("text-editor", was)), path));
    }

    @Test
    void onThePathTheNewNameIsLookedForFirstInEveryFolder() throws Exception {
        Path old = exe("a", "text-editor");
        Path now = exe("b", "vexelray-ide");
        String path = old.getParent() + File.pathSeparator + now.getParent();
        assertEquals(Optional.of(now), Vex.find(records(Map.of()), path));
        assertEquals(Optional.of(old), Vex.find(records(Map.of()), old.getParent().toString()));
    }

    @Test
    void nothingAnywhereIsNotInstalled() {
        assertEquals(Optional.empty(), Vex.find(records(Map.of()), dir + File.pathSeparator + " "));
    }
}
