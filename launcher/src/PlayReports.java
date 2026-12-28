package exile;

import com.cybersicilian.exile_core.client.perf.PlayRequest;
import java.awt.Component;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.*;
import java.util.zip.ZipFile;
import javax.swing.JOptionPane;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

final class PlayReports {
    private PlayReports() {}

    static boolean supported(Instances.Installed item) {
        if (item == null || item.archived()) return false;
        try (var jar = new ZipFile(item.game().resolve("mods/exile_core.jar").toFile())) {
            return jar.getEntry(PlayRequest.MARKER) != null;
        } catch (IOException unavailable) { return false; }
    }

    static boolean choose(Component owner, Instances.Installed item, Reports reports) {
        boolean ready = supported(item);
        Object[] actions = {ready ? "Record & play" : "Close", "Open reports", "Log settings", "Cancel"};
        String text = (ready ? "Record one game for up to 30 minutes. Start within 15 minutes."
                : "Select an installed version with performance recording to record a game.")
                + "\nIncludes build, settings, memory, CPU, graphics, frame times and render stack samples."
                + "\nExcludes chat, names, paths, servers and raw logs. This file stays on your computer."
                + "\nAfter quitting, send the newest Exilecraft report as saved. No need to unzip it.";
        int choice = JOptionPane.showOptionDialog(owner, text, "Performance recording",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, actions, actions[0]);
        if (choice == 2) reports.settings(owner);
        if (choice == 1 && (item == null || item.archived() || !open(item.game())))
            JOptionPane.showMessageDialog(owner, "No reports available. Select the recorded instance and try again.");
        return ready && choice == 0;
    }

    static void clear(Path game) {
        try { PlayRequest.cancel(game); }
        catch (IOException | RuntimeException unavailable) { /* A failed cleanup must not prevent Play. */ }
    }

    static boolean open(Path game) {
        try {
            Path folder = PlayRequest.folder(game);
            if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return false;
            Desktop.getDesktop().open(folder.toFile());
            return true;
        } catch (IOException | RuntimeException ignored) { return false; }
    }

    // Only export booleans from known keys of a fresh, matching managed registration.
    static String flags(Instances.Installed item, Target.Registration status) {
        if (status != Target.Registration.MANAGED) return "";
        var path = item.game().resolveSibling(".exilecraft-optimizations.json");
        try {
            var data = Release.parse(Files.newInputStream(path, NOFOLLOW_LINKS), 65536);
            if (!data.get("managed").getAsBoolean() || !item.hash().equals(data.get("buildSha256").getAsString()))
                return "";
            var options = data.getAsJsonObject("options");
            var result = new StringBuilder();
            for (var option : Optimization.values())
                result.append(options.getAsJsonObject(option.key).get("enabled").getAsBoolean() ? '1' : '0');
            return result.toString();
        } catch (IOException | RuntimeException unavailable) { return ""; }
    }
}
