package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cork oak bark stripping and regrowth (#3269): an axe on a mature {@code exile_core:cork_oak_branch} swaps it to
 * {@code exile_core:stripped_cork_oak_branch}, drops {@link RingBlocks#CORK}, and schedules bark regrowth. Skips
 * cleanly when Dynamic Trees / Exile Core are absent.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class CorkStrippingGameTest {
    private CorkStrippingGameTest() {}

    @GameTest(template = "empty")
    public static void axeStripsCorkOakAndBarkRegrows(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_core") || !ModList.get().isLoaded("dynamictrees")) {
            helper.succeed();
            return;
        }
        Block branch = BuiltInRegistries.BLOCK.getOptional(CorkStripping.CORK_OAK_BRANCH).orElse(null);
        Block stripped = BuiltInRegistries.BLOCK.getOptional(CorkStripping.STRIPPED_CORK_OAK_BRANCH).orElse(null);
        helper.assertTrue(branch != null && stripped != null, "cork_oak_branch and stripped_cork_oak_branch registered");
        IntegerProperty radius = (IntegerProperty) branch.getStateDefinition().getProperty("radius");
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(at, branch.defaultBlockState().setValue(radius, 6), Block.UPDATE_CLIENTS);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        CorkStripping.onRightClickBlock(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, at,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));

        BlockState after = helper.getLevel().getBlockState(at);
        helper.assertTrue(after.is(stripped), "branch became stripped_cork_oak_branch");
        IntegerProperty strippedRadius = (IntegerProperty) stripped.getStateDefinition().getProperty("radius");
        helper.assertTrue(after.getValue(strippedRadius) == 6, "stripped branch kept radius 6");
        int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2))
                .stream().filter(e -> e.getItem().is(RingBlocks.CORK.get()))
                .mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(dropped == 2, "thick cork trunk dropped 2 cork (got " + dropped + ")");

        long due = helper.getLevel().getGameTime() + CorkStripping.REGROW_TICKS;
        int regrown = CorkStripping.regrow(helper.getLevel(), due);
        helper.assertTrue(regrown >= 1, "stripped cork branch regrew when due");
        BlockState restored = helper.getLevel().getBlockState(at);
        helper.assertTrue(restored.is(branch) && restored.getValue(radius) == 6, "cork bark restored with radius 6");
        helper.succeed();
    }
}
