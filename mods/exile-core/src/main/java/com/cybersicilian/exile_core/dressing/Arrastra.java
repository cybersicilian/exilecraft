package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.HandStationBlockEntity;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3f;

/** A walk-around mill. Check the actual floor and sweep at each push. Only the centre holds stock. */
public final class Arrastra {
    public static final int SWEEP = 1;
    private static final String SLOT = "arrastra";
    private Arrastra() {}

    public static boolean built(Level level, BlockPos pos) {
        if (!level.getBlockState(pos.above()).is(BlockTags.WOODEN_FENCES)
                || !level.getBlockState(pos).is(DressingRegistry.SPALLING_STONE.get())) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos cell = pos.offset(x, 0, z);
            if (!level.hasChunkAt(cell)) return false;
            var floor = level.getBlockState(cell.below());
            if (!floor.is(Blocks.STONE) && !floor.is(Tags.Blocks.COBBLESTONES)) return false;
            if ((x != 0 || z != 0) && !level.isEmptyBlock(cell)) return false;
        }
        return true;
    }

    static boolean loaded(ServerLevel level, BlockPos pos) {
        return !Worktop.get(level, pos, SLOT).isEmpty();
    }

    static boolean load(ServerLevel level, BlockPos pos, ItemStack raw, Worker who) {
        if (!built(level, pos) || !Worktop.items(level, pos).isEmpty() || !OreDressing.breaks(level, raw)) return false;
        var batch = raw.copyWithCount(Math.min(raw.getCount(), Dressing.ARRASTRA.batch()));
        Worktop.place(level, pos, SLOT, batch, new Vector3f(.29f, -.36f, .12f), Worktop.flat(), .38f);
        if (!loaded(level, pos)) return false;
        if (who.spends()) raw.shrink(batch.getCount());
        HandStationBlockEntity.set(level, pos, SWEEP, 0);
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, .9f, .85f);
        who.cue(p -> guide(level, pos, 0, p));
        return true;
    }

    private static Direction side(Level level, BlockPos pos, int steps) {
        Direction direction = Turned.facing(level.getBlockState(pos));
        for (int i = 0; i < steps % 4; i++) direction = direction.getClockWise();
        return direction;
    }

    private static void guide(ServerLevel level, BlockPos pos, int steps, ServerPlayer player) {
        Cue.glance(player, pos.relative(side(level, pos, steps)), Cue.Gauge.PROGRESS,
                Dressing.ARRASTRA.progress(steps), Worktop.get(level, pos, SLOT));
        player.displayClientMessage(Component.translatable("exile_core.arrastra.push", steps, Dressing.ARRASTRA.strokes()), true);
    }

    static ItemStack unload(ServerLevel level, BlockPos pos, Entity taker) {
        var batch = Worktop.take(level, pos, SLOT, taker);
        if (!batch.isEmpty()) HandStationBlockEntity.set(level, pos, SWEEP, 0);
        return batch;
    }

    static boolean use(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (!loaded(level, pos)) return false;
        if (!NicheActs.real(player) || player.isSpectator()) return true;
        if (!player.getMainHandItem().isEmpty()) return false;
        if (player.isShiftKeyDown()) {
            player.getInventory().placeItemBackInInventory(unload(level, pos, player));
            Cue.took(level, pos);
        } else if (!built(level, pos)) {
            player.displayClientMessage(Component.translatable("exile_core.arrastra.blocked"), true);
        } else {
            push(level, pos, player.getX() - pos.getX() - .5, player.getZ() - pos.getZ() - .5, Worker.of(player));
        }
        return true;
    }

    /** Require the next quadrant relative to the pivot, independent of where the player is looking. */
    static boolean push(ServerLevel level, BlockPos pos, double x, double z, Worker who) {
        var batch = Worktop.get(level, pos, SLOT);
        if (batch.isEmpty() || batch.getCount() > Dressing.ARRASTRA.batch() || !built(level, pos)) return false;
        var product = OreDressing.broken(level, batch, Dressing.ARRASTRA);
        if (product.isEmpty() || product.getCount() * batch.getCount() > product.getMaxStackSize()) return false;
        int done = Worktop.worked(level, pos, SLOT);
        Direction direction = side(level, pos, done);
        double along = x * direction.getStepX() + z * direction.getStepZ();
        double across = x * direction.getStepZ() - z * direction.getStepX();
        if (along < .8 || along <= Math.abs(across)) {
            who.cue(p -> guide(level, pos, done, p));
            return false;
        }
        int n = batch.getCount();
        boolean last = done + 1 == Dressing.ARRASTRA.strokes();
        var player = who.asPlayer();
        if (last && who.spends() && player.isPresent()
                && !ExileXp.of(player.get()).calories().trySpend(n * SpallingStoneBlock.CALORIES)) {
            Cue.spent(player.get());
            return false;
        }
        if (last) {
            if (Worktop.take(level, pos, SLOT).isEmpty()) return false;
        } else Worktop.work(level, pos, SLOT, 1);
        HandStationBlockEntity.set(level, pos, SWEEP, last ? 0 : (done + 1) / 4f);
        var at = pos.relative(direction);
        level.playSound(null, at, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .8f, .65f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(at.below())),
                at.getX() + .5, at.getY() + .1, at.getZ() + .5, 9, .18, .05, .18, .02);
        if (!last) {
            who.cue(p -> guide(level, pos, done + 1, p));
            return true;
        }
        var made = List.of(product.copyWithCount(n * product.getCount()), OreDressing.gangue(n * Dressing.ARRASTRA.byproducts()));
        Cue.made(level, pos, made);
        Cue.done(level, pos);
        if (player.isPresent()) {
            for (var stack : made) Block.popResource(level, at, stack);
            ExileXp.award(player.get(), Skill.MINING, n * SpallingStoneBlock.XP);
        } else made.forEach(who::receive);
        return true;
    }

    static Tell tell(ServerLevel level, BlockPos pos) {
        var batch = Worktop.get(level, pos, SLOT);
        var out = OreDressing.broken(level, batch, Dressing.ARRASTRA);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Dressing.ARRASTRA.progress(Worktop.worked(level, pos, SLOT)),
                out.copyWithCount(batch.getCount() * out.getCount())));
    }
}
