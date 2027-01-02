package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises actual tier tank capabilities and the physical reserve item. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TierServiceReserveGameTest {
    private TierServiceReserveGameTest() {}

    @GameTest(template="empty", templateNamespace="exile_core", batch="tier_service_reserve")
    public static void reinforcedPartialRecovery(GameTestHelper h) {
        recovery(h, TankTiers.REINFORCED);
    }

    @GameTest(template="empty", templateNamespace="exile_core", batch="tier_service_reserve")
    public static void laminatedPartialRecovery(GameTestHelper h) {
        recovery(h, TankTiers.LAMINATED);
    }

    private static void recovery(GameTestHelper h, TankTiers grade) {
        var relative = new BlockPos(1, 1, 1);
        h.setBlock(relative, grade.block());
        h.runAfterDelay(8, () -> {
            var level = h.getLevel();
            var at = h.absolutePos(relative);
            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
            h.assertTrue(tank != null, "native tier tank has no fluid capability");
            int capacity = tank.getTankCapacity(0);
            h.assertTrue(capacity > 1000, "tier tank capacity is too small for fixture");
            h.assertTrue(tank.fill(new FluidStack(Fluids.WATER, capacity - 400), FluidAction.EXECUTE)
                    == capacity - 400, "could not prepare partial tank");
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_core:service_reserve"));
            h.assertTrue(item instanceof ServiceReserve, "reserve item is not registered");
            var receipt = new ItemStack(item);
            var tag = new CompoundTag();
            tag.putString("source", "exile_core:test");
            tag.putBoolean("return_to_tank", true);
            tag.put("contents", new FluidStack(Fluids.WATER, 1000).save(level.registryAccess()));
            receipt.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            var actor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "TierReserveTester"));
            actor.setPos(at.above().getBottomCenter());
            actor.setItemInHand(InteractionHand.MAIN_HAND, receipt);
            var hit = new BlockHitResult(at.getCenter().add(0, .5, 0), Direction.UP, at, false);
            var context = new UseOnContext(actor, InteractionHand.MAIN_HAND, hit);
            var reserve = (ServiceReserve) item;
            h.assertTrue(reserve.onItemUseFirst(receipt, context) == InteractionResult.CONSUME,
                    "partial recovery was rejected");
            var remaining = receipt.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            h.assertTrue(tank.getFluidInTank(0).getAmount() == capacity
                    && FluidStack.parseOptional(level.registryAccess(), remaining.getCompound("contents")).getAmount() == 600,
                    "partial recovery did not conserve the remainder");
            h.assertTrue(tank.drain(600, FluidAction.EXECUTE).getAmount() == 600, "could not make room");
            h.assertTrue(reserve.onItemUseFirst(receipt, context) == InteractionResult.CONSUME
                    && receipt.isEmpty() && tank.getFluidInTank(0).getAmount() == capacity,
                    "remainder was not recovered once");
            h.assertTrue(reserve.onItemUseFirst(receipt, context) == InteractionResult.FAIL
                    && tank.getFluidInTank(0).getAmount() == capacity, "spent claim replayed");
            h.succeed();
        });
    }
}
