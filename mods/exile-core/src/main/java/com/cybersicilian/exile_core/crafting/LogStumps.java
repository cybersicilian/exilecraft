package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hints.ExileHints;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A log into that wood's crafting stump, where it stands (Act 0, docs/act0-first-hour.md; Ian 2026-12-02: knap a knife
 * and strip the top of a log). The stump has no recipe: this is where it comes from, and breaking it drops the stump to
 * carry. The knife's side of it is Exile Tinkers' {@code act0/StumpCut}; which logs are which wood's is data
 * ({@link #logs}).
 */
public final class LogStumps {
    private LogStumps() {}

    /**
     * The stump wood a log is, or empty for anything else (a plank, a stump, a log of a wood with no stump). The pack
     * woods' tags name their blocks and are asked first, so a mod log that also sits in a vanilla wood's tag keeps its own.
     */
    public static Optional<String> woodOf(BlockState state) {
        return Stream.concat(PackWoodStumps.IDS.stream(), CraftingRegistry.WOODS.stream())
                .filter(wood -> state.is(logs(wood))).findFirst();
    }

    /**
     * Turns the log at {@code pos} into {@code wood}'s stump, its grid facing {@code facing}, with the bark coming off
     * its top; {@code by} (null in tests) gets the place hint and progress step, as if they had set a stump down.
     */
    public static void cut(ServerLevel level, BlockPos pos, String wood, Direction facing, @Nullable ServerPlayer by) {
        BlockState log = level.getBlockState(pos);
        BlockState stump = CraftingRegistry.STUMPS.get(wood).get().defaultBlockState().setValue(CraftingStumpBlock.FACING, facing);
        level.setBlock(pos, stump, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity made) made.cutNow();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, log), pos.getX() + 0.5, pos.getY() + 1.0,
                pos.getZ() + 0.5, 16, 0.25, 0.05, 0.25, 0.05);
        level.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 0.8f, 1.0f);
        if (by != null) {
            Beats.beat(by, WorkBeat.CUT, "carpentry");
            ExileHints.fire(by, "place", stump, pos);
        }
    }

    /** {@code exile_core:stump_logs/<wood>}: the logs a knife cuts into that wood's stump (gen_crafting_stumps.py). */
    public static TagKey<Block> logs(String wood) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stump_logs/" + wood));
    }
}
