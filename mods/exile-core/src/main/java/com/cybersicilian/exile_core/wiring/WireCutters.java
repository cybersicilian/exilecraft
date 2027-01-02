package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.EngineeringWavePerks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The wire cutters' verb (#2690; docs/progression/processing-ladders.md § The craft tools): cut a strand out of a wire
 * tile. Aim at a strand and use the cutters ({@code #exile_core:tools/wire_cutters}, the Tinkers wire cutters): that
 * colour leaves the tile and its wire comes back to you whole; the last strand takes the tile with it. A facade over
 * the strands keeps them out of reach until a wrench takes it off. The cutters wear by one a strand. This was the
 * wrench's sneak-click; the wrench now only turns modes and lifts facades, so no tool has a sneak mode for strands.
 * Used on a block with an actuator set in (#3388), they take the actuator back out.
 */
public final class WireCutters {
    public static final TagKey<Item> CUTTERS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tools/wire_cutters"));

    private WireCutters() {}

    static void onUse(PlayerInteractEvent.RightClickBlock e) {
        ItemStack held = e.getItemStack();
        if (!held.is(CUTTERS)) return;
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        if (level instanceof ServerLevel sl0 && !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity)
                && Actuators.get(sl0).remove(pos)) {
            // the cutters take an actuator back out of its block (#3388)
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (level.getBlockEntity(pos) instanceof ActuatedBlockEntity ghost) level.setBlock(pos, ghost.held(), 3);
            if (e.getEntity() instanceof ServerPlayer player) {
                Worker who = Worker.of(player);
                if (who.spends()) who.receive(new ItemStack(Wiring.ACTUATOR.get()));
                Beats.beat(who, WorkBeat.SHEAR, "mechanical");
                who.use(held);
            }
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.6f, 1.2f);
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(level instanceof ServerLevel sl) || !(e.getEntity() instanceof ServerPlayer player)) return;
        if (be.look().hasFacade()) {
            Cue.no(player, pos, Why.WRONG_TOOL);   // the facade comes off with a wrench first
            return;
        }
        Vec3 px = e.getHitVec().getLocation().subtract(Vec3.atLowerCornerOf(pos)).scale(16);
        WireGeometry.Part part = WireGeometry.aimed(be.look(), px);
        if (part == null) return;
        ItemStack spare = player.getOffhandItem();
        Worker who = Worker.of(player);
        if (!be.isSignal() && player.isSecondaryUseActive() && spare.getItem() instanceof WireItem wire
                && !wire.signal && ExileSkills.has(player, EngineeringWavePerks.HOT_WORK)) {
            if (!sl.mayInteract(player, pos) || !player.mayUseItemAt(pos, e.getFace(), spare)
                    || !be.splice(part.colour(), wire.colour)) return;
            if (who.spends()) {
                spare.shrink(1);
                who.receive(new ItemStack(Wiring.wire(part.colour())));
            }
            Beats.beat(who, WorkBeat.SHEAR, "mechanical");
            who.use(held);
            be.pluck();
            WireBundleBlock.click(level, pos);
        } else cut(sl, pos, be, part.colour(), who, held);
        com.cybersicilian.exile_core.event.HandActs.wireTurned(player);   // Engineering (#2145), as the wrench's turn
    }

    /** Cuts {@code colour}'s strand out of the tile and hands its wire to {@code who}; the cutters wear by one. */
    static void cut(ServerLevel level, BlockPos pos, WireBundleBlockEntity be, WireColour colour, Worker who, ItemStack cutters) {
        be.pluck();
        be.remove(colour);
        if (who.spends()) who.receive(new ItemStack(Wiring.wire(colour, be.isSignal())));
        Beats.beat(who, WorkBeat.SHEAR, "mechanical");
        who.use(cutters);
        if (be.empty()) level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.6f, 1.5f);
        Vec3 at = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
        WireBundleBlock.click(level, pos);
    }
}
