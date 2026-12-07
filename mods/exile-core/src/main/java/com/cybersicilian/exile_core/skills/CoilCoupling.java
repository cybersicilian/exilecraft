package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.power.ResonanceCoil;
import com.cybersicilian.exile_core.power.ResonanceCoilBlockEntity;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Arcana's Resonant Coupling (#2421): right-click one Resonance Coil with an empty hand, then another within
 * {@link #REACH} blocks, and the two are coupled: each second they level their Resonance and their power between them
 * ({@link ResonanceCoilBlockEntity#couple}). Crouch and right-click a coupled coil, empty-handed, to undo it.
 */
final class CoilCoupling {
    static final int REACH = 16;
    /** The coil each player picked first, waiting for its partner. */
    private static final Map<UUID, GlobalPos> FIRST = new ConcurrentHashMap<>();

    private CoilCoupling() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CoilCoupling::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
                || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos().immutable();
        if (!level.getBlockState(pos).is(ResonanceCoil.BLOCK.get()) || !(level.getBlockEntity(pos) instanceof ResonanceCoilBlockEntity coil)
                || !ExileSkills.has(p, ArcanaPerks.RESONANT_COUPLING)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (p.isShiftKeyDown()) {
            uncouple(level, coil);
            FIRST.remove(p.getUUID());
            return;
        }
        GlobalPos here = GlobalPos.of(level.dimension(), pos);
        GlobalPos first = FIRST.remove(p.getUUID());
        if (first == null || !first.dimension().equals(level.dimension()) || first.pos().equals(pos)
                || !first.pos().closerThan(pos, REACH) || !(level.getBlockEntity(first.pos()) instanceof ResonanceCoilBlockEntity other)) {
            FIRST.put(p.getUUID(), here);
            Cue.mark(p, pos);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 0.8F);
            return;
        }
        uncouple(level, coil);
        uncouple(level, other);
        coil.couple(first.pos());
        other.couple(pos);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.2F);
        level.playSound(null, first.pos(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.2F);
    }

    /** Undoes {@code coil}'s coupling at both ends. */
    private static void uncouple(ServerLevel level, ResonanceCoilBlockEntity coil) {
        BlockPos was = coil.partner();
        if (was == null) return;
        coil.couple(null);
        if (level.isLoaded(was) && level.getBlockEntity(was) instanceof ResonanceCoilBlockEntity other
                && coil.getBlockPos().equals(other.partner())) other.couple(null);
        level.playSound(null, coil.getBlockPos(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F);
    }
}
