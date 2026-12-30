package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.lang.invoke.MethodHandle;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tree tonics reach Dynamic Trees (#809), against the real mod (run with {@code -PwithDynamicTrees}): a depletion tonic
 * splashed on an oak's trunk spends its rooty soil; Core's own four (#1128, {@link TreeWork}) thin, graft, stunt and
 * strip it. Registered by {@link ExileCompat} only when Dynamic Trees is
 * loaded (no {@code @GameTestHolder}, as {@code BeeRoomGameTest}).
 */
@PrefixGameTestTemplate(false)
public final class TreeTonicsGameTest {
    private static final BlockPos ROOT = new BlockPos(1, 1, 1);
    private static final GameProfile POURER =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-000000000809"), "tree_tonic_test");

    private TreeTonicsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 100)
    public static void aDepletionTonicSpendsTheSoil(GameTestHelper h) {
        Block rooty = block("rooty_dirt"), branch = block("oak_branch");
        BlockState soil = rooty.defaultBlockState();
        Property<?> p = soil.getBlock().getStateDefinition().getProperty("fertility");
        if (!(p instanceof IntegerProperty fertility)) { h.fail("Dynamic Trees' rooty dirt has no fertility"); return; }
        h.setBlock(ROOT, soil.setValue(fertility, 15));
        for (int y = 1; y <= 3; y++) h.setBlock(ROOT.above(y), branch);
        int took = TreeTonics.splash(h.getLevel(), h.absolutePos(ROOT.above(3)), 2, "tree_deplete",
                FakePlayerFactory.get(h.getLevel(), POURER));
        int left = h.getBlockState(ROOT).getOptionalValue(fertility).orElse(15);
        if (took != 1) h.fail("The tonic should reach the one tree, reached " + took);
        else if (left >= 15) h.fail("The depleted soil should be less fertile, is " + left);
        else h.succeed();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, id));
    }

    /** An oak on rooty dirt at {@code ROOT}: a trunk of the given radius three high, and a thin tip on top. */
    private static void oak(GameTestHelper h, int radius) {
        Block rooty = block("rooty_dirt"), branch = block("oak_branch");
        h.setBlock(ROOT, rooty.defaultBlockState());
        IntegerProperty r = (IntegerProperty) branch.getStateDefinition().getProperty("radius");
        for (int y = 1; y <= 3; y++) h.setBlock(ROOT.above(y), branch.defaultBlockState().setValue(r, radius));
        h.setBlock(ROOT.above(4), branch.defaultBlockState().setValue(r, 1));
    }

    private static int splash(GameTestHelper h, String action, ServerPlayer by) {
        return TreeTonics.splash(h.getLevel(), h.absolutePos(ROOT.above(3)), 2, action, by);
    }

    private static final MethodHandle UPDATE_TREE = ByName.method("com.dtteam.dynamictrees.block.soil.SoilBlock", "updateTree",
            false, void.class, BlockState.class, Level.class, BlockPos.class, RandomSource.class, boolean.class);

    /** Runs Dynamic Trees' soil update (its random-tick growth step) on the root at {@code at}. */
    private static void update(GameTestHelper h, BlockPos at) {
        BlockState s = h.getLevel().getBlockState(at);
        try {
            UPDATE_TREE.invoke((Object) s.getBlock(), s, (Level) h.getLevel(), at, h.getLevel().getRandom(), true);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private static int radius(GameTestHelper h, BlockPos at) {
        BlockState s = h.getBlockState(at);
        return s.getBlock().getStateDefinition().getProperty("radius") instanceof IntegerProperty r ? s.getValue(r) : 0;
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 100)
    public static void aDwarfingTonicTakesTheTreeDownASize(GameTestHelper h) {
        oak(h, 3);
        h.assertTrue(splash(h, "tree_shrink", FakePlayerFactory.get(h.getLevel(), POURER)) == 1, "the tonic reaches the oak");
        h.assertTrue(radius(h, ROOT.above()) == 2, "the trunk thins by one: " + radius(h, ROOT.above()));
        h.assertTrue(h.getBlockState(ROOT.above(4)).isAir(), "the thinnest tip falls away");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 100)
    public static void aDebarkingTonicStripsTheBranches(GameTestHelper h) {
        oak(h, 3);
        splash(h, "tree_strip", FakePlayerFactory.get(h.getLevel(), POURER));
        Block now = h.getBlockState(ROOT.above()).getBlock();
        h.assertTrue(now != block("oak_branch") && BuiltInRegistries.BLOCK.getKey(now).getPath().contains("stripped"),
                "the trunk is stripped: " + BuiltInRegistries.BLOCK.getKey(now));
        h.assertTrue(radius(h, ROOT.above()) >= 2, "and keeps (about) its girth");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 100)
    public static void aStuntingTonicStopsTheTree(GameTestHelper h) {
        oak(h, 3);
        h.assertFalse(TreeWork.stopped(h.getLevel(), h.absolutePos(ROOT)), "a fresh oak grows");
        splash(h, "tree_stop", FakePlayerFactory.get(h.getLevel(), POURER));
        h.assertTrue(TreeWork.stopped(h.getLevel(), h.absolutePos(ROOT)), "the stunted oak's root is noted");
        TreeWork.Stopped.of(h.getLevel()).roots.remove(h.absolutePos(ROOT).asLong());
        // Dynamic Trees' soil update skips a stunted root (TreeStopGrowthMixin): a lone root, which the update
        // would turn back to dirt, holds while stunted and goes once it isn't.
        BlockPos lone = h.absolutePos(ROOT.east(3));
        h.getLevel().setBlockAndUpdate(lone, block("rooty_dirt").defaultBlockState());
        h.assertTrue(TreeWork.work(h.getLevel(), lone, "tree_stop", null), "the lone root is stunted");
        update(h, lone);
        h.assertTrue(h.getLevel().getBlockState(lone).is(block("rooty_dirt")), "the stunted root holds");
        TreeWork.Stopped.of(h.getLevel()).roots.remove(lone.asLong());
        update(h, lone);
        h.assertFalse(h.getLevel().getBlockState(lone).is(block("rooty_dirt")), "an unstunted lone root lets go");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 100)
    public static void aGraftingTonicTurnsTheTreeToTheSeedsKind(GameTestHelper h) {
        oak(h, 3);
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), POURER);
        ItemStack seed = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "apple_oak_seed")));
        h.assertTrue(com.cybersicilian.exile_core.skills.FarmPerks.isFruitScion(seed), "Apple oak is a real fruiting graft");
        var birch = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "birch_seed")));
        h.assertFalse(TreeWork.graft(h.getLevel(), h.absolutePos(ROOT), birch), "An oak must reject another family");
        Object apple = TreeWork.seedSpecies(seed);
        h.assertTrue(apple != null, "Dynamic Trees has the apple oak seed");
        h.assertTrue(splash(h, "tree_species", p) == 0, "with nothing in the off hand nothing changes");
        p.setItemInHand(InteractionHand.OFF_HAND, seed);
        h.assertTrue(splash(h, "tree_species", p) == 1, "with a seed of its family the tonic takes");
        h.assertTrue(TreeWork.speciesAt(h.getLevel(), h.absolutePos(ROOT)) == apple, "the oak is an apple oak now");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        h.succeed();
    }
}
