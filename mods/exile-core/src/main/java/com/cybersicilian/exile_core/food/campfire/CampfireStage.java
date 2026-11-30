package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile.rules.FireRules;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * The campfire's burn stage, shown in the world (Ian, 2026-11-29: "campfires should have visual cues of burn state").
 * {@code CampfireStageMixin} adds {@link #BURN} to vanilla's {@link CampfireBlock} (soul campfires and any subclass
 * that calls super get it too); the stage values and thresholds are {@link FireRules}'s {@code STAGE_*}:
 * 0 laid, 1 out, 2 doused, 3 dying, 4 low embers, 5 steady, 6 roaring. The blockstate
 * ({@code assets/minecraft/blockstates/campfire.json}) picks a model per stage, the light follows
 * {@link FireRules#stageLight}, and {@code CampfireFlamesMixin} and {@code CampfireSmokeMixin} (client) shape the
 * particles. The server sets it: from the fuel left on each lit tick ({@link CampfireFuel#burnTick}), to out when it
 * burns down, to doused when rain puts it out, and to out or doused when anything else puts it out.
 *
 * <p>The default (the first value) is laid, so placed and generated campfires start as fresh logs.
 */
public final class CampfireStage {
    private CampfireStage() {}

    public static final IntegerProperty BURN = IntegerProperty.create("burn", FireRules.STAGE_LAID, FireRules.STAGE_MAX);

    /** The stored stage, or -1 on a campfire block without the property (a subclass that didn't call super). */
    public static int of(BlockState state) {
        return state.hasProperty(BURN) ? state.getValue(BURN) : -1;
    }

    /** The stage this fire shows now: lit by its fuel, unlit as stored (a stale lit stage reads as out or doused). */
    public static int current(BlockState state, int fuel) {
        if (state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT)) return FireRules.litStage(fuel);
        int stored = Math.max(FireRules.STAGE_LAID, of(state));
        return FireRules.unlitStage(stored, waterlogged(state));
    }

    public static boolean waterlogged(BlockState state) {
        return state.hasProperty(CampfireBlock.WATERLOGGED) && state.getValue(CampfireBlock.WATERLOGGED);
    }

    /** {@code state} with this stage, when the block has the property. */
    public static BlockState with(BlockState state, int stage) {
        return state.hasProperty(BURN) ? state.setValue(BURN, stage) : state;
    }

    /**
     * Sets the stage on the block when it changed (server side), and re-checks the light, since the light follows
     * the stage. Returns the state now in the world.
     */
    public static BlockState set(Level level, BlockPos pos, BlockState state, int stage) {
        if (!state.hasProperty(BURN) || state.getValue(BURN) == stage) return state;
        BlockState next = state.setValue(BURN, stage);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        level.getChunkSource().getLightEngine().checkBlock(pos);
        return next;
    }

    /** The stage's name for the action bar ("Low embers"). */
    public static Component name(int stage) {
        String key = switch (stage) {
            case FireRules.STAGE_OUT -> "out";
            case FireRules.STAGE_DOUSED -> "doused";
            case FireRules.STAGE_DYING -> "dying";
            case FireRules.STAGE_LOW -> "low";
            case FireRules.STAGE_STEADY -> "steady";
            case FireRules.STAGE_ROARING -> "roaring";
            default -> "laid";
        };
        return Component.translatable("exile_core.campfire.stage." + key);
    }
}
