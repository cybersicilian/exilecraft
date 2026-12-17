package com.cybersicilian.exile_core.workshop.client;

import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.client.Arrivals;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.client.Moving;
import com.cybersicilian.exile_core.part.client.Moving.Drive;
import com.cybersicilian.exile_core.part.client.Moving.Linkage;
import com.cybersicilian.exile_core.part.client.Moving.Look;
import com.cybersicilian.exile_core.part.client.Moving.Motion;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import com.cybersicilian.exile_core.workshop.Workshops;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The lab's appliances at work (docs/workshops-in-the-world.md, #3558): the parts each moves
 * (tools/textures/works_lab.py), and the charge, then what came of it, lying in the tub, the dish or the cupel.
 */
public final class ApplianceRenderer implements BlockEntityRenderer<ApplianceBlockEntity> {
    /** Products drawn at most. */
    private static final int PRODUCTS = 3;
    private static final int FIRE = ApplianceBlockEntity.FIRE, LEVEL = ApplianceBlockEntity.LEVEL, STROKE = ApplianceBlockEntity.STROKE;
    /** A fire takes a second and a half to draw up or die; what the work uses up or makes moves as slowly as it does. */
    private static final Drive LIT = Drive.ease(30), DONE = Drive.ease(60);

    /** An appliance's parts, and the height its charge lies at as the work starts and once it is done (texels). */
    private record Bench(List<Moving> parts, float charge, float product) {}

    private static final Bench PLAIN = new Bench(List.of(), 14, 14);
    private static final Map<Supplier<? extends Block>, Bench> BENCHES = Map.of(
            Workshops.LEACHING_TUB, new Bench(List.of(
                    part("leaching_tub", "liquor", LEVEL, DONE, Motion.raise(0, -4)),
                    part("leaching_tub", "paddle", STROKE, Drive.spin(0.45f), Motion.turn(0, 1, 0, 8, 0, 8, 0, 360))), 8.25f, 4.25f),
            Workshops.ROASTING_HEARTH, new Bench(List.of(
                    part("roasting_hearth", "fire", FIRE, LIT, Motion.unroll(6).unlessNone()),
                    part("roasting_hearth", "rake", STROKE, Drive.pulse(4, 1, 6), Motion.slide(0, 0, -5))), 7.25f, 7.25f),
            Workshops.RETORT, new Bench(List.of(
                    part("retort", "fire", FIRE, LIT, Motion.grow(8, 1, 5).unlessNone()),
                    part("retort", "charge", LEVEL, whileLit(DONE.through(Linkage.BACK)), Motion.unroll(4).unlessNone()),
                    part("retort", "distillate", LEVEL, DONE, Motion.unroll(0.5f).unlessNone()),
                    part("retort", "cap", STROKE, Drive.pulse(2, 1, 4), Motion.slide(0, 0.75f, 0))), 7.5f, 12.25f),
            Workshops.CUPEL_HEARTH, new Bench(List.of(
                    part("cupel_hearth", "fire", FIRE, LIT, Motion.unroll(6).unlessNone()),
                    part("cupel_hearth", "lead", LEVEL, whileLit(DONE.through(s -> 1 - 0.6f * s)), Motion.grow(8, 7, 8).unlessNone()),
                    part("cupel_hearth", "poker", STROKE, Drive.pulse(3, 1, 5), Motion.slide(0, 0, -4))), 7.75f, 7.25f),
            Workshops.ELECTROLYSIS_CELL, new Bench(List.of(
                    part("electrolysis_cell", "rods", FIRE, LIT, Motion.raise(0, -3)),
                    part("electrolysis_cell", "collars", FIRE, LIT, Motion.still()).look(Look.heat(0x8A4A22, 0xC2521C, 0xFFB45A))),
                    10.25f, 10.25f));

    private static Moving part(String block, String name, int part, Drive drive, Motion motion) {
        return Moving.of(ExileCore.MODID, block, name, part, drive, motion);
    }

    /** {@code drive} while the appliance works, nothing while it stands cold. */
    private static Drive whileLit(Drive drive) {
        return (be, p, now) -> {
            float lit = LIT.at(be, FIRE, now);
            return lit * drive.at(be, p, now);
        };
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(Workshops.APPLIANCE_BE.get(), ctx -> new ApplianceRenderer()));
        PartRenderer.load(modBus, BENCHES.values().stream().flatMap(b -> b.parts().stream()).toList());
    }

    private final Map<Block, Bench> benches = new java.util.IdentityHashMap<>();

    private ApplianceRenderer() { BENCHES.forEach((block, bench) -> benches.put(block.get(), bench)); }

    @Override
    public void render(ApplianceBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        Bench bench = benches.getOrDefault(be.getBlockState().getBlock(), PLAIN);
        PartRenderer.moving(be, bench.parts(), partialTick, pose, buffers, light);
        if (!PartRenderer.near(be)) return;
        double now = be.getLevel().getGameTime() + (double) partialTick;
        List<ItemStack> done = be.shownDone();
        Arrivals.Seats seats = Arrivals.seats(be, PRODUCTS + 1, now);
        Arrivals.Seat[] laid = new Arrivals.Seat[PRODUCTS];
        int shown = 0;
        for (int i = 0; i < PRODUCTS; i++) {
            laid[i] = seats.at(i, i < done.size() ? done.get(i) : ItemStack.EMPTY);
            if (!laid[i].empty()) shown = i + 1;
        }
        for (int i = 0; i < shown; i++) {
            if (laid[i].empty()) continue;
            lay(pose, buffers, light, laid[i], 8 + (i - (shown - 1) / 2f) * 3.5f, bench.product() + i * 0.1f, 25 - 40 * i);
        }
        // the charge lies in it from when it is brought over until the work has used it up
        boolean charged = done.isEmpty() && be.batch() != null && !be.batch().carrying();
        Arrivals.Seat charge = seats.at(PRODUCTS, charged ? be.shownWorking() : ItemStack.EMPTY);
        if (charged && !charge.empty()) {
            PartState parts = ((Moves) be).parts();
            float sunk = parts.ease(LEVEL, parts.target(LEVEL), 60, false, now) * (bench.charge() - bench.product());
            lay(pose, buffers, light, charge, 8, bench.charge() - sunk, 25 + 4 * (float) Math.sin(now / 20));
        }
    }

    /** Lays an item flat at a height (texels), turned a little. */
    private static void lay(PoseStack pose, MultiBufferSource buffers, int light, Arrivals.Seat seat, float x, float y, float turn) {
        pose.pushPose();
        pose.translate(x / 16, y / 16 + seat.above(), 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        float scale = 0.3f * seat.size();
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(seat.stack(), ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
        pose.popPose();
    }
}
