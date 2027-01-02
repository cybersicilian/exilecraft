package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Any wrench ({@code #c:tools/wrench}, Create's among them) sets wires up. A click on a strand's arm, or on the face
 * of its core toward a side, turns that colour's mode there: toward a block both, insert, extract, off; toward
 * another wire on and off. Sneak-clicking takes the facade off. A strand comes out with the wire cutters
 * ({@link WireCutters}, #2690), not the wrench. Runs before the block and the wrench's own use, so Create's wrench
 * never rotates a wire.
 * A mode is told by its click and sparks at the socket ({@link #modeCue}), never by text (docs/feedback.md), and at rest
 * by the socket itself while wires show: its plates point the energy's way, in brass, copper or steel ({@link WireGeometry#socket}).
 */
final class WireWrench {
    private WireWrench() {}

    static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getItemStack().is(Wiring.WRENCHES)) return;
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        if (!(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        Player player = e.getEntity();
        if (player.isSecondaryUseActive() && be.look().hasFacade()) {
            give(player, be.facadeItem());
            be.setFacade(null, null);
            be.pluck();   // bare again, the strands spring loose
            Beats.beat(player, WorkBeat.CRANK, "mechanical");
            WireBundleBlock.click(level, pos);
            return;
        }
        Vec3 px = e.getHitVec().getLocation().subtract(Vec3.atLowerCornerOf(pos)).scale(16);
        WireGeometry.Part part = WireGeometry.aimed(be.look(), px);
        if (part == null) return;
        WireColour c = part.colour();
        Direction side = part.side() != null ? part.side() : e.getHitVec().getDirection();
        boolean toWire = level.getBlockEntity(pos.relative(side)) instanceof WireBundleBlockEntity;
        WireMode next = toWire ? be.mode(c, side).toggled() : be.mode(c, side).next();
        be.setMode(c, side, next);
        be.pluck();
        modeCue((ServerLevel) level, pos, side, next);
        com.cybersicilian.exile_core.event.HandActs.wireTurned(player);   // Engineering (#2145)
        Beats.beat(player, WorkBeat.CRANK, "mechanical");
        WireBundleBlock.click(level, pos);
    }

    /**
     * What the click set, heard and seen at the socket: a comparator's click high for in, low for out, middling for both,
     * dull for off, with sparks drawn into the block (in), thrown off it (out), both, or a wisp of smoke (off).
     */
    static void modeCue(ServerLevel level, BlockPos pos, Direction side, WireMode m) {
        Vec3 socket = Vec3.atCenterOf(pos).relative(side, 0.45);
        float pitch = switch (m) { case INSERT -> 1.6f; case EXTRACT -> 0.9f; case BOTH -> 1.25f; case OFF -> 0.5f; };
        level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.5f, pitch);
        if (m == WireMode.OFF) Cue.motes(level, socket, ParticleTypes.SMOKE, 2, 0.05);
        if (m.inserts()) spark(level, socket, side.getStepX(), side.getStepY(), side.getStepZ());
        if (m.extracts()) spark(level, socket, -side.getStepX(), -side.getStepY(), -side.getStepZ());
    }

    /** A few sparks moving along (dx, dy, dz) from the socket. */
    private static void spark(ServerLevel level, Vec3 at, int dx, int dy, int dz) {
        for (int i = 0; i < 3; i++) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, dx, dy, dz, 0.15);
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty() || player.getAbilities().instabuild) return;
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
