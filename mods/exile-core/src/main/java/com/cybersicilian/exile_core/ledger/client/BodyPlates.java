package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The anatomical plates the Body page draws, one per species (Ian, 2026-12-02: the body changes with the species): a row
 * of cells, each part's wash in {@link BodyPart} order and then the ink over them all. Written by
 * {@code tools/gui/body_plates.py} with {@code body_plates.json}, each part's box and the point its label points at.
 */
final class BodyPlates {
    static final int W = 112, H = 192;
    private static final int CELLS = BodyPart.values().length + 1;
    private static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "body_plates.json");
    /** The plate of a body whose species has none (or that has no species yet). */
    private static final String PLAIN = "human";
    private static Map<String, Plate> plates = Map.of();

    /** Where a part is on its plate: its box, and the point inside it a label's line ends on. */
    record Spot(int x, int y, int w, int h, int px, int py) {
        static final Spot NONE = new Spot(0, 0, 0, 0, W / 2, H / 2);
    }

    /** One species' plate. */
    record Plate(ResourceLocation texture, Map<BodyPart, Spot> spots) {
        Spot spot(BodyPart p) { return spots.getOrDefault(p, Spot.NONE); }

        /** A part's wash, tinted. */
        void wash(GuiGraphics g, BodyPart p, int x, int y, int rgb) {
            g.setColor((rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f, 1f);
            cell(g, p.ordinal(), x, y);
            g.setColor(1f, 1f, 1f, 1f);
        }

        void ink(GuiGraphics g, int x, int y) { cell(g, CELLS - 1, x, y); }

        private void cell(GuiGraphics g, int i, int x, int y) {
            RenderSystem.enableBlend();
            g.blit(texture, x, y, i * W, 0, W, H, CELLS * W, H);
        }
    }

    private BodyPlates() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) BodyPlates::load));
    }

    /** A species' plate; the plain one for a species that has none. */
    static Plate of(String species) {
        Plate p = plates.getOrDefault(species, plates.get(PLAIN));
        return p != null ? p : new Plate(texture(PLAIN), Map.of());
    }

    private static ResourceLocation texture(String species) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/ledger/body/" + species + ".png");
    }

    private static void load(ResourceManager rm) {
        Map<String, Plate> read = new HashMap<>();
        rm.getResource(TABLE).ifPresent(res -> {
            try (Reader r = res.openAsReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                for (String species : root.keySet()) read.put(species, new Plate(texture(species), spots(root.getAsJsonObject(species))));
            } catch (Exception ex) {   // a broken table should cost the figure, not the game
                ExileCore.LOGGER.warn("Could not read {}: {}", TABLE, ex.getMessage());
            }
        });
        plates = read;
    }

    private static Map<BodyPart, Spot> spots(JsonObject o) {
        Map<BodyPart, Spot> out = new EnumMap<>(BodyPart.class);
        for (BodyPart p : BodyPart.values()) {
            if (!o.has(p.id())) continue;
            JsonArray a = o.getAsJsonArray(p.id());
            out.put(p, new Spot(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt(),
                    a.get(4).getAsInt(), a.get(5).getAsInt()));
        }
        return out;
    }
}
