package io.github.stainlessstasis.satiscraftory.building.demolition;

import com.mojang.authlib.GameProfile;
import io.github.stainlessstasis.manifold.multiblock.MultiblockPlacement;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.SatiscraftoryConfig;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlocks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Satiscraftory.MODID)
@PrefixGameTestTemplate(false)
public final class ConstructionGameTests {
    private ConstructionGameTests() {}

    @GameTest(templateNamespace = "manifold", template = "empty_5x6x5")
    public static void fillerPaysOnlyTheConfiguredRefund(GameTestHelper h) {
        var level = h.getLevel();
        var pole = SCBlocks.POWER_POLE_MK1.get();
        var origin = h.absolutePos(new BlockPos(2, 1, 2));
        var user = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "pole_recovery"));
        var state = pole.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlockAndUpdate(origin, state);
        pole.setPlacedBy(level, origin, state, user, new ItemStack(pole));
        h.startSequence().thenIdle(2).thenExecute(() -> {
            int expected = SatiscraftoryConfig.BUILDING_COSTS.getAsBoolean()
                    ? SatiscraftoryConfig.scaleForDemolishRefund(1) : 0;
            h.assertTrue(BuildGunDemolition.tryDemolish(user, level, origin.above(), false), "filler refused");
            h.assertTrue(!BuildGunDemolition.tryDemolish(user, level, origin, false), "second refund");
            h.assertTrue(user.getInventory().countItem(pole.asItem()) == expected, "wrong return");
            for (int y = 0; y < 4; y++) h.assertTrue(level.isEmptyBlock(origin.above(y)), "left pole part");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(1),
                    drop -> drop.getItem().is(pole.asItem())).isEmpty(), "extra controller loot");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = "manifold", template = "empty_5x6x5")
    public static void burnerReservesItsVoidsAndRejectsStaleOffers(GameTestHelper h) {
        var level = h.getLevel();
        var block = SCBlocks.BIOMASS_BURNER.get();
        var body = io.github.stainlessstasis.satiscraftory.factory_component.biomass_burner.BiomassBurnerBlock.MULTIBLOCK_SHAPE;
        var at = h.absolutePos(new BlockPos(2, 1, 2));
        for (Direction face : Direction.Plane.HORIZONTAL) {
            var occupied = at.relative(face.getOpposite(), 2).above(2);
            level.setBlockAndUpdate(occupied, Blocks.STONE.defaultBlockState());
            h.assertTrue(!MultiblockPlacement.canPlaceMultiblock(level, body, at, face), "occupied void accepted");
            level.removeBlock(occupied, false);
            h.assertTrue(MultiblockPlacement.canPlaceMultiblock(level, body, at, face), "clear footprint refused");
        }
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlockAndUpdate(at, state);
        block.setPlacedBy(level, at, state, null, new ItemStack(block));
        h.startSequence().thenIdle(2).thenExecute(() -> {
            var port = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.NORTH);
            if (port == null) { h.fail("missing burner fuel port"); return; }
            var sticks = new ItemStack(Items.STICK, 3);
            h.assertTrue(port.insertItem(0, sticks, true).isEmpty() && port.getStackInSlot(0).isEmpty(), "fuel quote");
            h.assertTrue(port.insertItem(0, sticks, false).isEmpty(), "fuel insertion");
            h.assertTrue(port.getStackInSlot(0).getCount() == 2, "first stick should be burning");
            level.removeBlock(at, false);
            h.assertTrue(port.insertItem(0, sticks, false).getCount() == 3, "stale handler accepted fuel");
            int returned = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1),
                    e -> e.getItem().is(Items.STICK)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(returned == 2, "lost unburned stock or refunded spent fuel");
        }).thenSucceed();
    }
}
