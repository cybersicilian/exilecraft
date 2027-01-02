package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.world.capture.CaptureBlockEntity;
import com.cybersicilian.exile_core.world.capture.CaptureKind;
import com.cybersicilian.exile_core.world.irrigation.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import static com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Route player-made runs through the same capture stores and finite water draw as shovel ditches. */
final class Hydrology {
    private Hydrology() {}
    private record Run(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level, BlockPos last, int slot) {}
    private static final Map<ServerPlayer, Run> digging = new WeakHashMap<>();

    /** Use the bank face touching the channel, or the only adjacent channel when aiming from above. */
    static boolean line(PerkAction c, boolean apply) {
        if (!c.h.is(PotteryRegistry.CLAY) || !c.edit() || !ClayLining.bank(c.s)) return false;
        Direction side = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var at = c.b.relative(d);
            if (!c.l.hasChunkAt(at) || !(c.l.getBlockState(at).getBlock() instanceof DitchBlock)) continue;
            if (d == c.face) { side = d; break; }
            if (!c.face.getAxis().isHorizontal() && side != null) return false;
            side = d;
        }
        if (side == null || (c.face.getAxis().isHorizontal() && side != c.face)) return false;
        var at = c.b.relative(side);
        var ditch = c.l.getBlockState(at);
        var bank = side.getOpposite();
        if (!ClayLining.open(ditch, bank) || !allowed(c.p, at) || Locks.keepsOut(c.l, at, c.p)) return false;
        if (!apply) return true;
        if (!c.l.setBlockAndUpdate(at, ClayLining.seal(ditch, bank))) return false;
        c.h.consume(1, c.p);
        Cue.done(c.l, at);
        return true;
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Hydrology::placed);
        ServerPerkTicks.add(e -> walk((ServerPlayer)e.getEntity()));
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel() == p.level()) well(p, e.getPos());
    }

    private static boolean well(ServerPlayer p, BlockPos pos) {
        if (!(p.level().getBlockEntity(pos) instanceof CaptureBlockEntity tank)
                || tank.kind() != CaptureKind.WELL || !has(p, OASIS)
                || p.level().getBiome(pos).value().getModifiedClimateSettings().downfall() >= .3
                || !FieldSites.mark(p, pos, "oasis")) return false;
        FieldMarks.get(p.serverLevel()).wells.add(pos.immutable());
        Cue.done(p.serverLevel(), pos);
        ExileXp.awardFirst(p, Skill.named("hydrology"), 6.0, "oasis:" + pos.asLong());
        return true;
    }

    static boolean use(ServerPlayer p, BlockPos pos, PlayerInteractEvent.RightClickBlock e) {
        var l = p.serverLevel();
        var state = l.getBlockState(pos);
        if (p.getMainHandItem().is(ItemTags.HOES) && has(p, CUT_A_DITCH)) {
            if (digging.remove(p) == null) {
                if (!cut(p, pos)) return false;
                digging.put(p, new Run(l.dimension(),p.getOnPos().immutable(),p.getInventory().selected));
            }
        } else if (state.is(BlockTags.FENCE_GATES) && l.getBlockState(pos.below()).getBlock() instanceof DitchBlock
                && has(p, SLUICE) && allowed(p,pos) && !Locks.keepsOut(l,pos,p)) {
            if (!FieldMarks.markedAt(l,pos,"sluice") && !FieldSites.mark(p,pos,"sluice")) return false;
            var gate = state.cycle(BlockStateProperties.OPEN);
            if (!l.setBlockAndUpdate(pos, gate)) return false;
            l.playSound(null, pos, gate.getValue(BlockStateProperties.OPEN)
                    ? net.minecraft.sounds.SoundEvents.FENCE_GATE_OPEN : net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
            ExileXp.awardFirst(p, Skill.named("hydrology"), 4.0, "sluice");
        } else if (!well(p, pos)) return false;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        return true;
    }

    private static void walk(ServerPlayer p) {
        var run = digging.get(p);
        if (run == null) return;
        var b = p.getOnPos();
        if (!p.isAlive() || p.isPassenger() || p.isSpectator() || p.isSprinting() || p.level().dimension() != run.level
                || p.getInventory().selected != run.slot || !p.getMainHandItem().is(ItemTags.HOES)
                || !has(p, CUT_A_DITCH) || !b.closerThan(run.last, 3)) {
            digging.remove(p);
            return;
        }
        if (!p.onGround() || b.equals(run.last)) return;
        if (!(p.level().getBlockState(run.last).getBlock() instanceof DitchBlock) && !cut(p,run.last)) {
            digging.remove(p);
            return;
        }
        digging.put(p,new Run(run.level, b.immutable(), run.slot));
    }

    private static boolean cut(ServerPlayer p, BlockPos b) {
        var l = p.serverLevel();
        var s = l.getBlockState(b);
        if (!(s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT_PATH))
                || !allowed(p,b) || Locks.keepsOut(l,b,p) || !l.isEmptyBlock(b.above())) return false;
        if (!l.setBlockAndUpdate(b,Irrigators.DITCH.get().defaultBlockState())) return false;
        Beats.beat(p, WorkBeat.TILL, "farm");
        if (!p.getAbilities().instabuild) p.getMainHandItem().hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
        if (has(p,BOTH_BANKS) && Ditches.waterBanks(l,b))
            ExileXp.awardFirst(p, Skill.named("hydrology"), 5.0, "both_banks");
        Cue.done(l,b);
        ExileXp.awardFirst(p, Skill.named("hydrology"), 4.0, "cut_a_ditch:" + b.asLong());
        return true;
    }
}
