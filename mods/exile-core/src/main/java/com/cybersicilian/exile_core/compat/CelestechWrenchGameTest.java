package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create's wrench works on CelesTech (#944): it sets a pipe's side as CelesTech's own wrench did (the pipe answers it,
 * {@code PipeWrenchMixin}), and sneaking it dismantles a machine ({@code #create:wrench_pickup}). CelesTech and Create
 * are in Core's dev run only with {@code -PwithCelestech -PwithMagic}; without them this passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CelestechWrenchGameTest {
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private CelestechWrenchGameTest() {}

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }

    private static ServerPlayer wrenching(GameTestHelper helper, String name) {
        ServerPlayer p = MockPlayers.join(helper, name);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("create:wrench")));
        return p;
    }

    private static BlockHitResult hit(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(AT);
        return new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
    }

    @GameTest(template = "empty")
    public static void createsWrenchSetsACelestechPipe(GameTestHelper helper) {
        if (!ModList.get().isLoaded("celestech") || !ModList.get().isLoaded(ExileCompat.CREATE)) {
            helper.succeed();
            return;
        }
        helper.setBlock(AT, block("celestech:iron_pipe"));
        ServerPlayer p = wrenching(helper, "ct_pipe");
        // Sneaking cycles the side's mode; unsneaked, a lone pipe has no neighbour to connect and passes on any wrench.
        p.setShiftKeyDown(true);
        BlockState pipe = helper.getBlockState(AT);
        ItemInteractionResult r = pipe.useItemOn(p.getMainHandItem(), helper.getLevel(), p, InteractionHand.MAIN_HAND, hit(helper));
        MockPlayers.leave(p);
        helper.assertTrue(r != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, "the pipe ignored Create's wrench: " + r);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void createsWrenchDismantlesACelestechMachine(GameTestHelper helper) {
        if (!ModList.get().isLoaded("celestech") || !ModList.get().isLoaded(ExileCompat.CREATE)) {
            helper.succeed();
            return;
        }
        helper.setBlock(AT, block("celestech:cryogenizer"));
        ServerPlayer p = wrenching(helper, "ct_machine");
        p.setShiftKeyDown(true);
        p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(helper)));
        boolean gotIt = p.getInventory().contains(new ItemStack(item("celestech:cryogenizer")));
        MockPlayers.leave(p);
        helper.assertTrue(helper.getBlockState(AT).isAir(), "the cryogenizer is still there");
        helper.assertTrue(gotIt, "the wrench took the cryogenizer but gave nothing back");
        helper.succeed();
    }
}
