package com.cybersicilian.exile_core.compat.botania;

import static com.cybersicilian.exile_core.compat.resonance.ResonanceTestKit.*;

import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import vazkii.botania.api.mana.ManaPool;
import vazkii.botania.common.block.BotaniaBlocks;

/** Mana pool bodies of {@code ResonanceFaceGameTest}; only loaded when Botania is. */
public final class ResonancePoolChecks {
    private ResonancePoolChecks() {}

    private static ManaPool pool(GameTestHelper helper, Block block) {
        helper.setBlock(VESSEL, block);
        if (helper.getBlockEntity(VESSEL) instanceof ManaPool pool) return pool;
        throw new GameTestAssertException("No mana pool at the test spot");
    }

    /** 1000 mB from a Create tank into a pool is 100,000 mana; then the same 1000 mB back out. */
    public static void createTankPumpsIntoAPoolAndBack(GameTestHelper helper) {
        ManaPool pool = pool(helper, BotaniaBlocks.MANA_POOL);
        placeCreateTank(helper);
        helper.runAfterDelay(2, () -> {
            IFluidHandler tank = filledCreateTank(helper, 1000);
            IFluidHandler face = faceOrFail(helper, VESSEL, "The mana pool");

            expect(1000, FluidUtil.tryFluidTransfer(face, tank, 1000, true).getAmount(), "mB pumped into the pool");
            expect(100_000, pool.getCurrentMana(), "Mana in the pool");
            expect(1000, face.getFluidInTank(0).getAmount(), "mB the pool shows");
            expect(10_000, face.getTankCapacity(0), "The pool's capacity in mB");

            expect(1000, FluidUtil.tryFluidTransfer(tank, face, 1000, true).getAmount(), "mB pumped back out");
            expect(0, pool.getCurrentMana(), "Mana left in the pool");
            expect(1000, tank.getFluidInTank(0).getAmount(), "mB back in the Create tank");
            helper.succeed();
        });
    }

    /** 250 mana gives 2 mB to a pipe; the last 50 stay for the spreaders. */
    public static void onlyWholeMbLeaveAPool(GameTestHelper helper) {
        ManaPool pool = pool(helper, BotaniaBlocks.MANA_POOL);
        pool.receiveMana(250);
        FluidStack out = faceOrFail(helper, VESSEL, "The mana pool").drain(1000, FluidAction.EXECUTE);
        expect(2, out.getAmount(), "mB drained from 250 mana");
        expect(50, pool.getCurrentMana(), "Mana left behind");
        helper.succeed();
    }

    /** A diluted pool holds 100 mB; a full bucket offered fills it and the rest is refused. */
    public static void aFullPoolRefusesTheRest(GameTestHelper helper) {
        ManaPool pool = pool(helper, BotaniaBlocks.DILUTED_MANA_POOL);
        IFluidHandler face = faceOrFail(helper, VESSEL, "The diluted pool");
        expect(100, face.fill(LiquidResonance.stack(1000), FluidAction.EXECUTE), "mB a diluted pool takes");
        expect(pool.getMaxMana(), pool.getCurrentMana(), "Mana in the full diluted pool");
        expect(0, face.fill(LiquidResonance.stack(1000), FluidAction.EXECUTE), "mB a full pool takes");
        expect(0, face.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.SIMULATE), "Water a pool takes");
        helper.succeed();
    }

    /** The creative pool always reads full: a face on it would be an endless Resonance tap. */
    public static void creativePoolHasNoFace(GameTestHelper helper) {
        pool(helper, BotaniaBlocks.CREATIVE_MANA_POOL);
        expectTrue(face(helper, VESSEL) == null, "The creative pool has a fluid face");
        helper.succeed();
    }
}
