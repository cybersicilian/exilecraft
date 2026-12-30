package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.fire.FuelTable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A campfire's fuel store (Design tab, By hand: Fire; Ian, 2026-11-29: "campfires should burn out in the rain or
 * unless you provide fuel"). Vanilla's {@link CampfireBlockEntity} carries it through {@code CampfireFuelMixin},
 * which implements this interface, saves it with the block entity ({@code exile_fuel}, {@code exile_burning}) and
 * sends it in the update tag so the client can size the flames.
 *
 * <p>Energy is the same unit as the pit kiln's ({@link FireRules}: one furnace burn tick). Lighting it gives a small
 * store (about two minutes); using anything that burns on it adds its burn value up to a cap; while lit it spends one
 * unit every {@code ticks_per_unit} ticks, and at zero it goes out, a cold campfire again. Rain still douses it
 * ({@code CampfireRainMixin}); the fuel left stays laid for the next light.
 */
public interface CampfireFuel {
    boolean exile$vented();

    void exile$setVented(boolean value);

    int exile$fuel();

    void exile$setFuel(int fuel);

    /** Whether this fire has had its lighting store (cleared each tick it sits unlit). */
    boolean exile$burning();

    void exile$setBurning(boolean burning);

    /** Game time this fire was doused (rain or water), for the steam; 0 when it never was. Saved and synced. */
    long exile$dousedAt();

    void exile$setDousedAt(long gameTime);

    static CampfireFuel of(CampfireBlockEntity be) { return (CampfireFuel) (Object) be; }

    /**
     * One server tick of a lit campfire: the first tick after lighting adds the light's store, then the fire spends
     * fuel and goes out at zero. Returns true when it went out (the caller skips the rest of the tick).
     */
    static boolean burnTick(Level level, BlockPos pos, BlockState state, CampfireBlockEntity be) {
        CampfireFuel f = of(be);
        int fuel = f.exile$fuel();
        if (!f.exile$burning()) {
            f.exile$setBurning(true);
            fuel = FireRules.add(fuel, FuelTable.campfireLightEnergy(), FuelTable.campfireMaxEnergy());
        }
        if (level.getGameTime() % FuelTable.campfireTicksPerUnit() == 0) fuel = Math.max(0, fuel - 1);
        if (fuel != f.exile$fuel()) {
            f.exile$setFuel(fuel);
            be.setChanged();
        }
        if (fuel <= 0) {
            goOut(level, pos, state, be);
            return true;
        }
        CampfireStage.set(level, pos, state, FireRules.litStage(fuel));
        return false;
    }

    /** Burnt down: unlit, still a campfire, nothing left to burn; charred logs on ash ({@link CampfireStage}). */
    static void goOut(Level level, BlockPos pos, BlockState state, CampfireBlockEntity be) {
        CampfireFuel f = of(be);
        f.exile$setFuel(0);
        f.exile$setBurning(false);
        CampfireBlock.dowse(null, level, pos, state);
        level.setBlock(pos, CampfireStage.with(state.setValue(CampfireBlock.LIT, false), FireRules.STAGE_OUT), Block.UPDATE_ALL);
        level.getChunkSource().getLightEngine().checkBlock(pos);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.4f);
        be.setChanged();
    }

    /**
     * Doused by rain or water: unlit, the fuel left stays laid, and the logs show soaked and steaming
     * ({@link CampfireStage}). The douse time goes in before the block changes, so the update carries it.
     */
    static void douse(Level level, BlockPos pos, BlockState state, CampfireBlockEntity be) {
        CampfireFuel f = of(be);
        f.exile$setDousedAt(level.getGameTime());
        f.exile$setBurning(false);
        be.setChanged();
        CampfireBlock.dowse(null, level, pos, state);
        level.setBlock(pos, CampfireStage.with(state.setValue(CampfireBlock.LIT, false), FireRules.STAGE_DOUSED), Block.UPDATE_ALL);
        level.getChunkSource().getLightEngine().checkBlock(pos);
    }

    /**
     * One server tick of an unlit campfire: a fire put out by something else (a shovel, water poured on it) still
     * carries a lit stage, so it becomes out, or doused when it sits in water.
     */
    static void coldTick(Level level, BlockPos pos, BlockState state, CampfireBlockEntity be) {
        int stored = CampfireStage.of(state);
        if (stored < 0 || !FireRules.isLitStage(stored)) return;
        int stage = FireRules.unlitStage(stored, CampfireStage.waterlogged(state));
        if (stage == FireRules.STAGE_DOUSED) {
            of(be).exile$setDousedAt(level.getGameTime());
            be.setChanged();
        }
        CampfireStage.set(level, pos, state, stage);
    }

    /** Sends the store to watching clients. */
    static void sync(Level level, BlockPos pos, BlockState state) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null) be.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }
}
