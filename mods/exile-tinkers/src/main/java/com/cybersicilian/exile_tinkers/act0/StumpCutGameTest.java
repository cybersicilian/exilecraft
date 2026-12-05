package com.cybersicilian.exile_tinkers.act0;

import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.knapping.HammerWear;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The first bench (docs/act0-first-hour.md): a bare knapped blade used on the top of a log makes that wood's crafting
 * stump, sheds the bark, wears the blade by one cut, and the broken stump drops itself; a log's side, a sneak, or
 * anything but a knife makes nothing; a bare hand still only peels.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class StumpCutGameTest {
    private static final BlockPos LOG = new BlockPos(1, 1, 1);

    private StumpCutGameTest() {
    }

    /** The shared fake player (a mock player can't take Mantle's held-item packets), holding {@code held}. */
    private static ServerPlayer holding(GameTestHelper helper, ItemStack held, boolean sneaking) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(sneaking);
        return player;
    }

    private static ItemStack blade() {
        Item blade = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "small_blade"));
        return new ItemStack(blade);
    }

    /** Bark strips lying around the log (the "empty" template is one block, so GameTest's own item search misses them). */
    private static int strips(GameTestHelper helper) {
        AABB around = new AABB(helper.absolutePos(LOG)).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Act0.BARK_STRIP.get())).size();
    }

    private static void use(GameTestHelper helper, ServerPlayer player, Direction face) {
        BlockPos at = helper.absolutePos(LOG);
        Vec3 hit = Vec3.atCenterOf(at).relative(face, 0.5);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, at, new BlockHitResult(hit, face, at, false));
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        helper.setBlock(LOG, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aKnifeOnTheTopMakesTheStump(GameTestHelper helper) {
        helper.setBlock(LOG, Blocks.OAK_LOG);
        ServerPlayer player = holding(helper, blade(), false);
        use(helper, player, Direction.UP);
        Block stump = CraftingRegistry.STUMPS.get("oak").get();
        helper.assertBlockPresent(stump, LOG);
        helper.assertTrue(helper.getBlockState(LOG).getValue(CraftingStumpBlock.FACING) == player.getDirection().getOpposite(),
                "the grid faces who cut it");
        helper.assertTrue(strips(helper) == 1, "the bark comes off, got " + strips(helper));
        ItemStack worn = player.getMainHandItem();
        helper.assertTrue(worn.getDamageValue() == 1 && worn.getMaxDamage() == HammerWear.BLADE_USES,
                "the blade wears by one cut: " + worn.getDamageValue() + "/" + worn.getMaxDamage());

        use(helper, player, Direction.UP);   // the same use, still held
        helper.assertTrue(player.getMainHandItem() == worn, "a held use doesn't lay the knife on the grid");

        List<ItemStack> drops = Block.getDrops(helper.getBlockState(LOG), helper.getLevel(), helper.absolutePos(LOG),
                helper.getLevel().getBlockEntity(helper.absolutePos(LOG)));
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(stump.asItem()), "broken, it drops its stump, got " + drops);
        done(helper, player);
    }

    @GameTest(template = "empty")
    public static void aStrippedLogShedsNothing(GameTestHelper helper) {
        helper.setBlock(LOG, Blocks.STRIPPED_SPRUCE_LOG);
        ServerPlayer player = holding(helper, blade(), false);
        use(helper, player, Direction.UP);
        helper.assertBlockPresent(CraftingRegistry.STUMPS.get("spruce").get(), LOG);
        helper.assertTrue(strips(helper) == 0, "no bark left to shed, got " + strips(helper));
        done(helper, player);
    }

    @GameTest(template = "empty")
    public static void onlyAKnifeOnTheTopAndNotSneaking(GameTestHelper helper) {
        helper.setBlock(LOG, Blocks.BIRCH_LOG);
        use(helper, holding(helper, blade(), false), Direction.NORTH);
        helper.assertBlockPresent(Blocks.BIRCH_LOG, LOG);
        use(helper, holding(helper, blade(), true), Direction.UP);
        helper.assertBlockPresent(Blocks.BIRCH_LOG, LOG);
        ServerPlayer player = holding(helper, new ItemStack(Items.STICK), false);
        use(helper, player, Direction.UP);
        helper.assertBlockPresent(Blocks.BIRCH_LOG, LOG);
        helper.assertTrue(strips(helper) == 0, "no bark strip, got " + strips(helper));
        done(helper, player);
    }

    @GameTest(template = "empty")
    public static void aBareHandOnlyPeels(GameTestHelper helper) {
        helper.setBlock(LOG, Blocks.OAK_LOG);
        ServerPlayer player = holding(helper, ItemStack.EMPTY, true);
        use(helper, player, Direction.UP);
        helper.assertBlockPresent(Blocks.OAK_LOG, LOG);
        player.setShiftKeyDown(false);
        use(helper, player, Direction.UP);
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, LOG);
        helper.assertTrue(strips(helper) == 1, "one bark strip shed, got " + strips(helper));
        done(helper, player);
    }
}
