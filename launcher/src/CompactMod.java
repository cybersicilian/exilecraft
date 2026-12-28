package exile;

import java.io.IOException;
import java.nio.file.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Exclude only a verified, pack-owned optional client mod. The parked copy stays with its instance. */
record CompactMod(String name, String sha512) {
    CompactMod {
        if (!name.matches("[A-Za-z0-9_.+\\-]+\\.jar") || !sha512.matches("[0-9a-f]{128}"))
            throw new IllegalArgumentException("Invalid optional mod pin");
    }
    static CompactMod pinned() throws IOException {
        var in=CompactMod.class.getResourceAsStream("/compact-mod.json");
        if(in==null) throw new IOException("Missing launcher configuration for Compact mode");
        var pin=Release.parse(in,2048);
        return new CompactMod(pin.get("name").getAsString(),pin.get("sha512").getAsString());
    }
    Path parked(Path game) { return game.resolveSibling(".exilecraft-compact-"+name+".disabled"); }
    interface Register { Target.Registration run() throws IOException; }

    Target.Registration configure(Target target, Path game, boolean compact, Register register) throws IOException {
        Path folder=game.resolve("mods"), active=folder.resolve(name), saved=parked(game);
        Path source=compact?active:saved, destination=compact?saved:active;
        if(!Files.exists(source,NOFOLLOW_LINKS)) return register.run();
        if(!Files.isDirectory(game,NOFOLLOW_LINKS) || !Files.isDirectory(folder,NOFOLLOW_LINKS)
                || !Files.isRegularFile(source,NOFOLLOW_LINKS) || Files.exists(destination,NOFOLLOW_LINKS)
                || !sha512.equals(Release.sha(source,"SHA-512")))
            throw new IOException("Distant Horizons changed or conflicts with a saved copy. Check this instance.");
        target.requireClosed();
        // No replacement: never overwrite another launcher or player edit.
        Files.move(source,destination);
        try {
            var result=register.run();
            if (result==Target.Registration.CUSTOM || result==Target.Registration.UNDETECTED)
                Files.move(destination,source);
            return result;
        } catch (IOException | RuntimeException error) {
            try { Files.move(destination,source); }
            catch (IOException restore) { error.addSuppressed(restore); }
            throw error;
        }
    }
}
