package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tree tonics reach Dynamic Trees (#809), against the real mod (run with {@code -PwithDynamicTrees}): a depletion tonic
 * splashed on an oak's trunk spends its rooty soil. Registered by {@link ExileCompat} only when Dynamic Trees is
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
}
