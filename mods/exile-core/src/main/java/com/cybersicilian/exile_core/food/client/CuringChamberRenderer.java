package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile_core.part.client.Arrivals;
import com.cybersicilian.exile_core.ui.client.machine.HookPose;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.larder.ChamberRacks;
import com.cybersicilian.exile_core.food.larder.CuringChamber;
import com.cybersicilian.exile_core.food.larder.CuringRack;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.client.FormedDressings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The cuts in a formed curing chamber (#2374): four round each chain, in the chain's cell, each facing out, drawn as
 * the larder draws its hooks ({@link LarderRenderer#hang}): a cut still curing turns in the draught, a cured one and a
 * wheel hang still. The chains are read from the machine's synced data once per sync, not every frame.
 */
public final class CuringChamberRenderer implements FormedDressings.Dressing {
    /** How far out from the chain a cut hangs, and how far down the chain's cell its hook is. */
    private static final float OUT = 0.22f, HOOK_Y = 0.45f;

    private record Read(CompoundTag data, ChamberRacks racks) {}

    private final Map<FormedMasterBlockEntity, Read> read = new WeakHashMap<>();

    private CuringChamberRenderer() {}

    /** Registers itself on the client's mod bus, so {@code FoodClient} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) { FormedDressings.register(CuringChamber.ID, new CuringChamberRenderer()); }
    }

    @Override
    public void draw(FormedMasterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        ChamberRacks racks = racks(be, level);
        ItemRenderer items = Minecraft.getInstance().getItemRenderer();
        float t = level.getGameTime() + partial;
        BlockPos origin = be.getBlockPos();
        HookPose state = HookPose.read(be, level.getGameTime());
        for (Map.Entry<BlockPos, CuringRack> chain : racks.all().entrySet()) {
            BlockPos o = chain.getKey();
            if (state != null && !state.present(o)) continue;
            CuringRack rack = chain.getValue();
            float air = state == null ? 0 : state.air(o);
            float tug = state == null ? 0 : state.tug(o, partial);
            int lit = LevelRenderer.getLightColor(level, origin.offset(o));
            int seed = (int) origin.offset(o).asLong();
            for (int i = 0; i < rack.size(); i++) {
                Arrivals.Seat seat = state == null ? new Arrivals.Seat(rack.cut(i), 0, 1)
                        : state.at(o, rack, i, partial);
                if (seat.empty()) continue;
                pose.pushPose();
                pose.translate(o.getX() + 0.5f, o.getY() + 1f, o.getZ() + 0.5f);
                if (tug != 0) pose.mulPose(Axis.XP.rotationDegrees(tug));
                pose.translate(0f, HOOK_Y - 1, 0f);
                pose.mulPose(Axis.YP.rotationDegrees(90f * i));
                pose.translate(0f, 0f, OUT);
                LarderRenderer.hang(items, seat, rack, i, t, pose, buffers, lit, overlay, level, seed + i,
                        air, rack.cure(i));
                pose.popPose();
            }
        }
    }

    /** The chains as last synced: the data tag is replaced on every sync, so its identity says when to read again. */
    private ChamberRacks racks(FormedMasterBlockEntity be, Level level) {
        Read r = read.get(be);
        if (r == null || r.data() != be.data()) {
            r = new Read(be.data(), ChamberRacks.read(be.data(), level.registryAccess()));
            read.put(be, r);
        }
        return r.racks();
    }
}
