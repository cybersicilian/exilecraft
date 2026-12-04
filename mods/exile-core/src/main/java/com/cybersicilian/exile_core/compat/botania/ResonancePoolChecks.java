package com.cybersicilian.exile_core.compat.botania;

import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import vazkii.botania.api.mana.ManaPool;
import vazkii.botania.common.block.BotaniaBlocks;

/** The bodies of {@link ResonancePoolGameTest}; only loaded when Botania is. */
final class ResonancePoolChecks {
    private static final BlockPos POOL = new BlockPos(1, 2, 1);
    private static final BlockPos TANK = new BlockPos(3, 2, 1);
    private static final ResourceLocation CREATE_TANK = ResourceLocation.fromNamespaceAndPath("create", "fluid_tank");

    private ResonancePoolChecks() {}

    private static IFluidHandler face(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
    }

    private static ManaPool pool(GameTestHelper helper, Block block) {
        helper.setBlock(POOL, block);
        if (helper.getBlockEntity(POOL) instanceof ManaPool pool) return pool;
        throw new GameTestAssertException("No mana pool at the test spot");
    }

    private static void expect(GameTestHelper helper, long want, long got, String what) {
        if (want != got) throw new GameTestAssertException(what + ": " + got + ", not " + want);
    }

    /** 1000 mB from a Create tank into a pool is 100,000 mana; then the same 1000 mB back out. */
    static void createTankPumpsIntoAPoolAndBack(GameTestHelper helper) {
        ManaPool pool = pool(helper, BotaniaBlocks.MANA_POOL);
        helper.setBlock(TANK, BuiltInRegistries.BLOCK.get(CREATE_TANK));
        // A Create tank finds its controller on its first tick; its fluid capability is there after that.
        helper.runAfterDelay(2, () -> {
            IFluidHandler tank = face(helper, TANK);
            IFluidHandler face = face(helper, POOL);
            if (tank == null) throw new GameTestAssertException("The Create tank has no fluid capability");
            if (face == null) throw new GameTestAssertException("The mana pool has no Liquid Resonance face");
            expect(helper, 1000, tank.fill(LiquidResonance.stack(1000), FluidAction.EXECUTE), "mB into the Create tank");

            FluidStack in = FluidUtil.tryFluidTransfer(face, tank, 1000, true);
            expect(helper, 1000, in.getAmount(), "mB pumped into the pool");
            expect(helper, 100_000, pool.getCurrentMana(), "Mana in the pool");
            expect(helper, 1000, face.getFluidInTank(0).getAmount(), "mB the pool shows");
            expect(helper, 10_000, face.getTankCapacity(0), "The pool's capacity in mB");

            FluidStack out = FluidUtil.tryFluidTransfer(tank, face, 1000, true);
            expect(helper, 1000, out.getAmount(), "mB pumped back out");
            expect(helper, 0, pool.getCurrentMana(), "Mana left in the pool");
            expect(helper, 1000, tank.getFluidInTank(0).getAmount(), "mB back in the Create tank");
            helper.succeed();
        });
    }

    /** 250 mana gives 2 mB to a pipe; the last 50 stay for the spreaders. */
    static void onlyWholeMbLeaveAPool(GameTestHelper helper) {
        ManaPool pool = pool(helper, BotaniaBlocks.MANA_POOL);
        pool.receiveMana(250);
        IFluidHandler face = face(helper, POOL);
        FluidStack out = face.drain(1000, FluidAction.EXECUTE);
        expect(helper, 2, out.getAmount(), "mB drained from 250 mana");
        expect(helper, 50, pool.getCurrentMana(), "Mana left behind");
        helper.succeed();
    }

    /** A diluted pool holds 100 mB; a full bucket offered fills it and the rest is refused. */
    static void aFullPoolRefusesTheRest(GameTestHelper helper) {
        ManaPool pool = pool(helper, BotaniaBlocks.DILUTED_MANA_POOL);
        IFluidHandler face = face(helper, POOL);
        expect(helper, 100, face.fill(LiquidResonance.stack(1000), FluidAction.EXECUTE), "mB a diluted pool takes");
        expect(helper, pool.getMaxMana(), pool.getCurrentMana(), "Mana in the full diluted pool");
        expect(helper, 0, face.fill(LiquidResonance.stack(1000), FluidAction.EXECUTE), "mB a full pool takes");
        expect(helper, 0, face.fill(new FluidStack(Fluids.WATER, 1000),
                FluidAction.SIMULATE), "Water a pool takes");
        helper.succeed();
    }

    /** The creative pool always reads full: a face on it would be an endless Resonance tap. */
    static void creativePoolHasNoFace(GameTestHelper helper) {
        pool(helper, BotaniaBlocks.CREATIVE_MANA_POOL);
        if (face(helper, POOL) != null) throw new GameTestAssertException("The creative pool has a fluid face");
        helper.succeed();
    }
}
