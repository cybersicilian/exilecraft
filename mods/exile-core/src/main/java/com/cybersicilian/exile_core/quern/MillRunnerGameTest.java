package com.cybersicilian.exile_core.quern;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The literal .10.2 IDs and empty block state must survive repeated serialization. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MillRunnerGameTest {
    private MillRunnerGameTest() {}

    @GameTest(template = "room7")
    public static void legacyRunnerPlacementAndReload(GameTestHelper h) {
        var registry = h.getLevel().registryAccess();
        CompoundTag itemTag = new CompoundTag();
        itemTag.putString("id", "exile_core:mill_runner");
        itemTag.putInt("count", 2);
        ItemStack stack = ItemStack.parseOptional(registry, itemTag);
        h.assertTrue(stack.is(QuernRegistry.MILL_RUNNER_ITEM.get()) && stack.getCount() == 2, "legacy item resolves");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        var hit = new BlockHitResult(Vec3.atCenterOf(at.below()), Direction.UP, at.below(), false);
        QuernRegistry.MILL_RUNNER_ITEM.get().place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, hit));
        var state = h.getLevel().getBlockState(at);
        h.assertTrue(state.is(QuernRegistry.MILL_RUNNER.get()) && stack.getCount() == 1, "legacy item places one runner");
        CompoundTag legacy = new CompoundTag();
        legacy.putString("Name", "exile_core:mill_runner");
        for (int i = 0; i < 2; i++) {
            state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), legacy);
            h.assertTrue(state.is(QuernRegistry.MILL_RUNNER.get()) && state.getValues().isEmpty(), "legacy state reload " + i);
            legacy = NbtUtils.writeBlockState(state);
            stack = ItemStack.parseOptional(registry, stack.saveOptional(registry));
            h.assertTrue(stack.is(QuernRegistry.MILL_RUNNER_ITEM.get()) && stack.getCount() == 1, "item reload " + i);
        }
        h.succeed();
    }
}
