package com.cybersicilian.exile_core.client.saves;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * What other mods keep about a singleplayer world outside its save, under the world's name: Particular's waterfall
 * emitters, EMI's discovered recipes, Seamless Loading Screen's last look. A world made again under a name used before
 * inherited all of it (the old world's waterfalls, recipes and loading picture). When a world is deleted from the list,
 * or a brand-new world opens, the files for its folder and its name go, so a reused name starts clean.
 *
 * <p>The places are {@link #PLACES}: paths under the game directory, {@code {name}} the folder or world name as each mod
 * spells it, {@code *} one directory level of any name. A path is only ever removed inside the game directory.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class WorldNameCaches {
    /** A kept place: its path template and how that mod spells a world's name in it. */
    record Place(String template, UnaryOperator<String> spell) {}

    static final List<Place> PLACES = List.of(
            new Place("particular_cache/sp_{name}", n -> n.replace(' ', '_')),
            new Place("moddata/emi_discovery/* - {name}.json", UnaryOperator.identity()),
            new Place("screenshots/worlds/singleplayer/{name}.png", UnaryOperator.identity()),
            new Place("screenshots/*/worlds/screenshots/worlds/singleplayer/{name}.png", UnaryOperator.identity()));

    private WorldNameCaches() {}

    /** Removes what is kept outside the save for a world of this folder and name. */
    public static void forget(String folder, String name) {
        Path game = Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize();
        Set<String> names = new LinkedHashSet<>();
        for (String n : new String[] {folder, name}) {
            if (n != null && !n.isBlank() && !n.contains("/") && !n.contains("\\") && !n.contains("..")) names.add(n);
        }
        int gone = 0;
        for (String n : names) {
            for (Place p : PLACES) {
                for (Path hit : resolve(game, p.template().replace("{name}", glob(p.spell().apply(n))))) {
                    if (hit.startsWith(game) && !hit.equals(game) && delete(hit)) gone++;
                }
            }
        }
        if (gone > 0) ExileCore.LOGGER.info("World name caches: cleared {} kept for '{}'", gone, String.join("' / '", names));
    }

    /** A brand-new world (nothing has run in it yet) starts with nothing kept under its name. */
    @SubscribeEvent
    static void onAboutToStart(ServerAboutToStartEvent e) {
        MinecraftServer server = e.getServer();
        if (server.isDedicatedServer() || server.getWorldData().overworldData().getGameTime() != 0) return;
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        forget(root.getFileName().toString(), server.getWorldData().getLevelName());
    }

    /** Every path matching the template, one directory level per glob segment. */
    static List<Path> resolve(Path game, String template) {
        List<Path> at = List.of(game);
        for (String seg : template.split("/")) {
            List<Path> next = new ArrayList<>();
            for (Path dir : at) {
                if (!hasGlob(seg)) {
                    Path p = dir.resolve(unglob(seg));
                    if (Files.exists(p)) next.add(p);
                    continue;
                }
                if (!Files.isDirectory(dir)) continue;
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, seg)) {
                    ds.forEach(next::add);
                } catch (IOException ex) {
                    ExileCore.LOGGER.debug("World name caches: could not list {}: {}", dir, ex.toString());
                }
            }
            at = next;
        }
        return at;
    }

    private static final String SPECIAL = "*?[]{}\\";

    /** The name with every glob character escaped, so it matches only itself. */
    static String glob(String name) {
        StringBuilder b = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (SPECIAL.indexOf(c) >= 0) b.append('\\');
            b.append(c);
        }
        return b.toString();
    }

    private static boolean hasGlob(String seg) {
        for (int i = 0; i < seg.length(); i++) {
            char c = seg.charAt(i);
            if (c == '\\') i++;
            else if (c == '*' || c == '?' || c == '[' || c == '{') return true;
        }
        return false;
    }

    private static String unglob(String seg) {
        return seg.replaceAll("\\\\(.)", "$1");
    }

    private static boolean delete(Path p) {
        try (Stream<Path> walk = Files.walk(p)) {
            for (Path q : walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(q);
            return true;
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("World name caches: could not remove {}: {}", p, ex.toString().toLowerCase(Locale.ROOT));
            return false;
        }
    }
}
