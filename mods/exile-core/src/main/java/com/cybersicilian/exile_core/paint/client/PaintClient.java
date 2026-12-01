package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.wiring.WireReveal;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The paint spike's client side (#1554): a test map of painted positions, redrawn through every path when it changes.
 * No item, storage or sync yet (#1555 brings those and replaces the command and the property with the chunk's data).
 *
 * <ul>
 *   <li>{@code /paintspike <pos> <dye|glow|ghost|clear>}: paint a block a dye's colour, toggle a coat, or clear it.</li>
 *   <li>{@code -Dexile.paintSpike=x,y,z=red;x,y,z=lime+glow;x,y,z=ghost}: the same, applied when a level loads.</li>
 *   <li>{@code /paintspike shaders <true|false>}: Iris shaders on or off, to check paint under a shader pack.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class PaintClient {
    private static final boolean FLYWHEEL = ModList.get().isLoaded("flywheel");

    private PaintClient() {}

    /** Paints {@code pos} (0 clears) and redraws it on every path. */
    public static void paint(BlockPos pos, int paint) {
        PaintView.set(pos, paint);
        redraw(pos);
    }

    /** Re-mesh the block's section (and the neighbours whose faces a Ghost Coat uncovers); refresh its visual. */
    private static void redraw(BlockPos p) {
        Minecraft mc = Minecraft.getInstance();
        mc.levelRenderer.setBlocksDirty(p.getX() - 1, p.getY() - 1, p.getZ() - 1, p.getX() + 1, p.getY() + 1, p.getZ() + 1);
        if (FLYWHEEL && mc.level != null) PaintFlywheel.refresh(mc.level, p);
    }

    /** The Ghost Coat follows the wires' rule: shown while you hold a wrench or wear goggles. */
    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        boolean now = mc.player != null && WireReveal.reveals(mc.player);
        if (now == PaintView.revealed()) return;
        PaintView.setRevealed(now);
        PaintView.forEachGhost(p -> redraw(BlockPos.of(p)));
    }

    @SubscribeEvent
    static void load(LevelEvent.Load e) {
        if (!e.getLevel().isClientSide()) return;
        String spec = System.getProperty("exile.paintSpike", "");
        for (String entry : spec.split(";")) {
            String[] kv = entry.split("=");
            if (kv.length != 2) continue;
            String[] xyz = kv[0].split(",");
            BlockPos pos = new BlockPos(Integer.parseInt(xyz[0].trim()), Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim()));
            int paint = Paint.NONE;
            for (String word : kv[1].split("\\+")) paint = apply(paint, word.trim());
            PaintView.set(pos, paint);
        }
    }

    @SubscribeEvent
    static void unload(LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) PaintView.clear();
    }

    @SubscribeEvent
    static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("paintspike")
                .then(Commands.literal("shaders").then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                    if (ModList.get().isLoaded("iris")) IrisToggle.set(BoolArgumentType.getBool(ctx, "on"));
                    return 1;
                })))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("paint", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (DyeColor d : DyeColor.values()) b.suggest(d.getName());
                                    b.suggest("glow");
                                    b.suggest("ghost");
                                    b.suggest("clear");
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");
                                    String word = StringArgumentType.getString(ctx, "paint");
                                    int paint = apply(PaintView.at(pos), word);
                                    paint(pos, paint);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Paint at " + pos.toShortString() + ": "
                                            + Integer.toHexString(paint)), false);
                                    return 1;
                                }))));
    }

    /** Shaders on or off for the Iris check (only loaded when Iris is). */
    private static final class IrisToggle {
        static void set(boolean on) {
            net.irisshaders.iris.api.v0.IrisApi.getInstance().getConfig().setShadersEnabledAndApply(on);
        }
    }

    /** One word of a paint spec on top of {@code paint}: a dye name sets the colour; glow and ghost toggle a coat. */
    private static int apply(int paint, String word) {
        return switch (word) {
            case "clear" -> Paint.NONE;
            case "glow" -> Paint.withGlow(paint, !Paint.glow(paint));
            case "ghost" -> Paint.withGhost(paint, !Paint.ghost(paint));
            default -> {
                DyeColor dye = DyeColor.byName(word, null);
                yield dye == null ? paint : Paint.recolour(paint, Paint.colour(dye));
            }
        };
    }
}
