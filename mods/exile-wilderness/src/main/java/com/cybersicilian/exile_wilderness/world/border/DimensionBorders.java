package com.cybersicilian.exile_wilderness.world.border;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Every dimension's border, scaled from the overworld's (Ian, 2026-12-01: "Appropriately scale the other
 * dimensions"); with the Boundary Seas, from the overworld's sphere (twice the pole's distance, docs/globe.md: each
 * layer below is a smaller sphere mapped the same way), since its own border then stands past the pole. Vanilla copies the overworld's border to every dimension unscaled; this listens after vanilla's copy
 * and sets each dimension to the overworld's size times its scale from data/exile_wilderness/rings/dimensions.json,
 * as a disc (DiscBorder). The scale of a dimension reached through coordinate-mapped portals is its portal's mapping,
 * so every exit from inside the overworld's disc lands inside its own; one whose content needs more room gets more.
 * Its centre follows the overworld's (vanilla's level border divides the stored centre by the dimension's coordinate
 * scale, so the overworld's own centre is stored), or sits at the origin ("centre": "origin") where the dimension's
 * content is laid out round its own (0, 0). A dimension that maps the border square itself keeps vanilla's square
 * ("shape": "square"). Exempt dimensions (pocket rooms, instances, plots placed far out) get no
 * border at all. Nothing is saved: vanilla keeps only the overworld's border, and every start re-derives.
 */
public final class DimensionBorders {
    static final ResourceLocation CONFIG = ExileWilderness.id("rings/dimensions.json");
    /** Vanilla's own border size, i.e. none. */
    private static final double NO_BORDER = 5.9999968E7;

    /**
     * One dimension's rule: its scale from the overworld, whether it sits at the origin, or exempt, and whether it has
     * the overworld's heights (the Welkin), so its altitude reads from the overworld's sea level.
     */
    record Rule(double scale, boolean exempt, boolean origin, boolean square, boolean overworldHeights) {
        static final Rule SAME = new Rule(1.0, false, false, false, false);
    }

    /** How a dimension's map stands for the overworld's sphere (docs/globe.md § Coordinates). */
    public record OnGlobe(double scale, boolean overworldHeights) {
    }

    private static volatile Map<ResourceLocation, Rule> rules = Map.of();
    private static volatile Rule fallback = Rule.SAME;
    private static volatile MinecraftServer started;

    private DimensionBorders() {
    }

    /** After RingInstaller has set the overworld's border: read the rules, follow the overworld from now on, apply. */
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        load(server);
        started = server;
        server.overworld().getWorldBorder().addListener(new Follow(server));
        applyAll(server);
    }

    /** A dimension made after the start (by a mod at runtime) gets its border too. */
    public static void onLevelLoad(LevelEvent.Load event) {
        MinecraftServer server = started;
        if (server != null && event.getLevel() instanceof ServerLevel level && level.getServer() == server) {
            apply(server.overworld().getWorldBorder(), level);
        }
    }

    public static void onServerStopped() {
        started = null;
    }

    static void applyAll(MinecraftServer server) {
        WorldBorder overworld = server.overworld().getWorldBorder();
        for (ServerLevel level : server.getAllLevels()) {
            apply(overworld, level);
        }
    }

    private static void apply(WorldBorder overworld, ServerLevel level) {
        Rule rule = rule(level);
        WorldBorder border = level.getWorldBorder();
        BoundarySea sea = RingInstaller.sea();
        if (level.dimension() == Level.OVERWORLD) {
            // With the Boundary Seas the overworld is a sphere's map, crossed over the south pole (SeaWrap), not a disc.
            ((DiscBorder) border).exile$setDisc(!rule.exempt() && !sea.on());
            return;
        }
        if (rule.exempt()) {
            ((DiscBorder) border).exile$setDisc(false);
            border.setCenter(0, 0);
            border.setSize(NO_BORDER);
            return;
        }
        if (rule.origin()) {
            border.setCenter(0, 0);
        } else {
            border.setCenter(overworld.getCenterX(), overworld.getCenterZ());
        }
        // The disc first, so listeners that cache in-bounds answers (Lithium's block entities) re-ask after the resize.
        ((DiscBorder) border).exile$setDisc(!rule.square());
        if (sea.on()) {
            // Scaled from the sphere (the pole's distance), not from vanilla's border, which stands past the pole.
            border.setSize(Math.min(NO_BORDER, 2.0 * sea.pole() * rule.scale()));
        } else if (overworld.getLerpRemainingTime() > 0) {
            border.lerpSizeBetween(overworld.getSize() * rule.scale(), overworld.getLerpTarget() * rule.scale(),
                    overworld.getLerpRemainingTime());
        } else {
            border.setSize(Math.min(NO_BORDER, overworld.getSize() * rule.scale()));
        }
    }

    /**
     * A listed dimension whose disc follows the overworld's centre maps the overworld's sphere at its scale: the
     * layers below, the sky's layers, and the 1:1 worlds whose portals keep x and z. Others (centred on their own
     * origin, square, exempt, or unlisted) are places of their own, off the globe. Read after the server started.
     */
    public static Optional<OnGlobe> onGlobe(ResourceLocation dimension) {
        Rule rule = rules.get(dimension);
        if (rule == null || rule.exempt() || rule.origin() || rule.square()) {
            return Optional.empty();
        }
        return Optional.of(new OnGlobe(rule.scale(), rule.overworldHeights()));
    }

    private static Rule rule(ServerLevel level) {
        return rules.getOrDefault(level.dimension().location(), fallback);
    }

    private static void load(MinecraftServer server) {
        Map<ResourceLocation, Rule> out = new HashMap<>();
        Rule def = Rule.SAME;
        var res = server.getResourceManager().getResource(CONFIG);
        if (res.isPresent()) {
            try (Reader reader = res.get().openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (json.has("default")) {
                    def = parse(json.getAsJsonObject("default"));
                }
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("dimensions").entrySet()) {
                    out.put(ResourceLocation.parse(e.getKey()), parse(e.getValue().getAsJsonObject()));
                }
            } catch (Exception ex) {
                ExileWilderness.LOGGER.error("Can't read {}: every dimension keeps the overworld's border.", CONFIG, ex);
            }
        }
        rules = Map.copyOf(out);
        fallback = def;
    }

    private static Rule parse(JsonObject o) {
        boolean exempt = o.has("exempt") && o.get("exempt").getAsBoolean();
        double scale = o.has("scale") ? o.get("scale").getAsDouble() : 1.0;
        boolean origin = o.has("centre") && "origin".equals(o.get("centre").getAsString());
        boolean square = o.has("shape") && "square".equals(o.get("shape").getAsString());
        boolean overworldHeights = o.has("heights") && "overworld".equals(o.get("heights").getAsString());
        return new Rule(scale, exempt, origin, square, overworldHeights);
    }

    /** Re-applies every dimension after any change to the overworld's border (vanilla's copy runs first). */
    private record Follow(MinecraftServer server) implements BorderChangeListener {
        @Override
        public void onBorderSizeSet(WorldBorder border, double size) {
            applyAll(server);
        }

        @Override
        public void onBorderSizeLerping(WorldBorder border, double from, double to, long time) {
            applyAll(server);
        }

        @Override
        public void onBorderCenterSet(WorldBorder border, double x, double z) {
            applyAll(server);
        }

        @Override
        public void onBorderSetWarningTime(WorldBorder border, int time) {
        }

        @Override
        public void onBorderSetWarningBlocks(WorldBorder border, int blocks) {
        }

        @Override
        public void onBorderSetDamagePerBlock(WorldBorder border, double damage) {
        }

        @Override
        public void onBorderSetDamageSafeZOne(WorldBorder border, double zone) {
        }
    }
}
