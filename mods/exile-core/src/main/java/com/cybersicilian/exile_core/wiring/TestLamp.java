package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.skills.EngineeringPerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Test Lamp ({@code engineering.test_lamp}, #2421): a light bulb touched to a power wire reads the line it is held to. The
 * strand aimed at (with a little more leeway for a trained hand) is walked like {@link WireGrid#walk}, and every battery or source
 * feeding it in is weighed: the lamp's glow over the wire is how full they are together. A live line sparks and chimes;
 * a dead one (nothing feeding it, or a redstone signal cutting it) gives a wisp of smoke. No text (docs/feedback.md).
 * Only on wires, so placing a lamp against anything else is untouched.
 */
public final class TestLamp {
    private TestLamp() {}

    /** The line's reading: FE stored in what feeds it, the most it could hold, and whether a signal cuts it. */
    public record Reading(long stored, long capacity, boolean cut, long flow) {
        boolean live() { return stored > 0 && !cut; }

        double share() { return capacity <= 0 || cut ? 0 : (double) stored / capacity; }
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        // Sneak with a bulb to probe. A normal click still places it. Keep old test lamps usable.
        var held = e.getItemStack();
        if (!held.is(Items.REDSTONE_LAMP) && !(e.getEntity().isSecondaryUseActive()
                && DuskLamps.BULB.equals(BuiltInRegistries.ITEM.getKey(held.getItem())))) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof WireBundleBlockEntity be) || be.isSignal()) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) {
            if (e.getLevel().isClientSide) {   // the server reads the actual hit
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        Vec3 px = e.getHitVec().getLocation().subtract(Vec3.atLowerCornerOf(e.getPos())).scale(16);
        var part = probe(be.look(), px, ExileSkills.has(p, EngineeringPerks.TEST_LAMP));
        if (part == null) {
            Cue.no(p, e.getPos(), Why.PLACE);
            return;
        }
        WireColour c = part.colour();
        Reading r = read(level, e.getPos(), c);
        Vec3 at = e.getHitVec().getLocation();
        Cue.glance(p, at, Cue.Gauge.FUEL, r.share(), held.copyWithCount(1));
        if (r.live()) Cue.burst(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.8f + 0.8f * (float) r.share(), ParticleTypes.ELECTRIC_SPARK, 2 + (int) (6 * r.share()));
        else Cue.burst(level, at, SoundEvents.CANDLE_EXTINGUISH, 0.5f, 0.8f, ParticleTypes.SMOKE, 3);
        p.swing(e.getHand(), true);
    }

    /** Prefer the actual hit even when an adjacent plate falls within the extra margin. */
    static @Nullable WireGeometry.Part probe(WireLook look, Vec3 px, boolean practiced) {
        var hit = WireGeometry.aimed(look, px);
        return hit != null || !practiced ? hit : WireGeometry.aimed(look, px, 0.5F);
    }

    /** Walks colour {@code c}'s network through {@code from}, weighing what gives energy into it. */
    public static Reading read(ServerLevel level, BlockPos from, WireColour c) {
        long stored = 0, capacity = 0, flow = 0;
        long tick = level.getGameTime() - 1;
        Set<BlockPos> counted = new HashSet<>();
        boolean cut = false;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(from);
        seen.add(from);
        while (!todo.isEmpty() && seen.size() <= WireGrid.MAX_TILES) {
            BlockPos at = todo.poll();
            if (!(level.getBlockEntity(at) instanceof WireBundleBlockEntity be)) continue;
            flow += be.transferred(tick, c);
            BlockPos remote = Substations.peer(level, be, c);
            if (remote != null && seen.add(remote)) todo.add(remote);
            WireLook look = be.look();
            boolean feeds = false;
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (look.toBlock(c, d) && be.mode(c, d).extracts() && level.isLoaded(n)) {
                    IEnergyStorage src = level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite());
                    if (src != null && src.canExtract()) {
                        // Multiple sockets can see the same battery.
                        if (counted.add(n)) {
                            stored += src.getEnergyStored();
                            capacity += src.getMaxEnergyStored();
                        }
                        feeds = true;
                    }
                }
                if (look.toWire(c, d) && level.isLoaded(n) && seen.add(n)) todo.add(n);
            }
            if (feeds && level.hasNeighborSignal(at)) cut = true;
        }
        return new Reading(stored, capacity, cut, flow);
    }
}
