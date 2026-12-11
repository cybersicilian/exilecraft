package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_core.survey.SurveySync;
import com.cybersicilian.exile_wilderness.world.atlas.SurveyReadings;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The theodolite's and the star chart's layers on the open atlas (#1790), from {@link SurveyReadings}: with the
 * theodolite's layer each chunk is washed faintly in its country rock's own map colour, and the plate's foot reads the
 * ground under the cursor ("Granite: tin, gold. Levels 200 to 360"); with the star chart's, each charted Starfall
 * crater is a mark. Only the open atlas asks; the minimap shows the craters it already holds, not the washes.
 */
final class SurveyReadingLayer implements MapLayers.Layer {
    private static final int WASH_ALPHA = 0x38;
    private static final int STAR_INK = 0xFF34427A;
    private static final int INK = 0xFF3A2A18;
    private static final int SAMPLES = 2 * SurveyReadings.MOST;
    private static final long EVERY_MS = 1000;
    private static final long REFRESH_MS = 5000;
    private static final ResourceLocation SKY_STONE = ResourceLocation.fromNamespaceAndPath("ae2", "sky_stone_block");

    private static volatile SurveyReadings.Answer held;
    private static volatile ResourceKey<Level> heldIn;
    private long askedAt;
    private String asked = "";

    SurveyReadingLayer() {
        SurveyReadings.onAnswer = a -> {
            Minecraft mc = Minecraft.getInstance();
            held = a;
            heldIn = mc.level == null ? null : mc.level.dimension();
        };
    }

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        ask(view);
        SurveyReadings.Answer a = current(view.dimension());
        if (a == null || a.craters().isEmpty() || !SurveySync.client().contains(Layer.SKY)) return List.of();
        List<MapLayers.Mark> out = new ArrayList<>();
        ItemStack icon = icon();
        for (long c : a.craters()) {
            double x = ChunkPos.getX(c) * 16 + 8, z = ChunkPos.getZ(c) * 16 + 8;
            if (view.contains(x, z)) {
                out.add(new MapLayers.Mark(x, z, STAR_INK, icon, Component.translatableWithFallback(
                        "screen.exile_wilderness.atlas.crater", "Starfall crater (charted from the stars)")));
            }
        }
        return out;
    }

    @Override
    public int tint(MapLayers.View view, int chunkX, int chunkZ) {
        if (!view.full() || !SurveySync.client().contains(Layer.ORES_AND_LEVELS)) return 0;
        SurveyReadings.Answer a = current(view.dimension());
        SurveyReadings.Ground g = a == null ? null : a.groundAt(chunkX * 16 + 8, chunkZ * 16 + 8);
        if (g == null) return 0;
        return WASH_ALPHA << 24 | BuiltInRegistries.BLOCK.get(g.block()).defaultMapColor().col;
    }

    /** The ground and levels under block ({@code x, z}), or null without the theodolite's layer or a reading there. */
    static Component reading(ResourceKey<Level> dim, double x, double z) {
        if (!SurveySync.client().contains(Layer.ORES_AND_LEVELS)) return null;
        SurveyReadings.Answer a = current(dim);
        if (a == null) return null;
        SurveyReadings.Ground g = a.groundAt(x, z);
        SurveyReadings.Band b = a.bandAt(x, z);
        if (g == null && b == null) return null;
        MutableComponent out = Component.empty();
        if (g != null) {
            out.append(BuiltInRegistries.BLOCK.get(g.block()).getName());
            out.append(g.ores().isEmpty() ? ": no rich deposits" : ": " + String.join(", ", g.ores().stream().map(SurveyReadingLayer::ore).toList()));
            if (b != null) out.append(". ");
        }
        if (b != null) out.append("Levels " + b.from() + " to " + b.to());
        return out;
    }

    /** The reading under the cursor, lettered small at the plate's foot, inside the neatline. */
    static void drawReading(GuiGraphics g, Font font, int[] p, Component text) {
        if (text == null) return;
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(p[0] + 4, p[3] - 9, 45);
        pose.scale(0.75f, 0.75f, 1);
        int w = font.width(text);
        g.fill(-2, -2, w + 2, 9, 0xC0E9DDBA);
        g.drawString(font, text, 0, 0, INK, false);
        pose.popPose();
    }

    private static String ore(String id) {
        return Component.translatableWithFallback("ore.exile_wilderness." + id,
                id.replace('_', ' ').toLowerCase(Locale.ROOT)).getString();
    }

    private static SurveyReadings.Answer current(ResourceKey<Level> dim) {
        return dim.equals(heldIn) ? held : null;
    }

    private static ItemStack icon() {
        var item = BuiltInRegistries.ITEM.get(SKY_STONE);
        return new ItemStack(item == Items.AIR ? Items.FIRE_CHARGE : item);
    }

    /** The open atlas asks for the ground round the plate's middle when it moves, and every few seconds anyway. */
    private void ask(MapLayers.View view) {
        if (!view.full() || Minecraft.getInstance().getConnection() == null) return;
        Set<Layer> layers = SurveySync.client();
        if (!layers.contains(Layer.ORES_AND_LEVELS) && !layers.contains(Layer.SKY)) return;
        double span = Math.max(view.x1() - view.x0(), view.z1() - view.z0());
        int step = SurveyReadings.FINEST;
        while (step < SurveyReadings.COARSEST && step * SAMPLES < span) step *= 2;
        int x = Math.round((float) ((view.x0() + view.x1()) / 2 / step)) * step;
        int z = Math.round((float) ((view.z0() + view.z1()) / 2 / step)) * step;
        String key = view.dimension().location() + "|" + x + "|" + z + "|" + step;
        long now = System.currentTimeMillis();
        if (now - askedAt < EVERY_MS || key.equals(asked) && now - askedAt < REFRESH_MS) return;
        askedAt = now;
        asked = key;
        PacketDistributor.sendToServer(new SurveyReadings.Ask(x, z, step));
    }
}
