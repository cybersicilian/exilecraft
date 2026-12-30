package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TidyGameTest {
    private TidyGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void matchingChestsUseOneOrderOrKeepTheirContents(GameTestHelper h) {
        var a = new SimpleContainer(1);
        var b = new SimpleContainer(2);
        ItemStack name = new ItemStack(Items.STICK, 9);
        name.set(DataComponents.CUSTOM_NAME, Component.literal("Test Handle"));
        a.setItem(0, name.copy());
        b.setItem(1, new ItemStack(Items.DIAMOND, 4));
        h.assertTrue(HomeChests.arrange(List.of(a, b)) && a.getItem(0).is(Items.DIAMOND)
                && a.getItem(0).getCount() == 4 && ItemStack.matches(b.getItem(0), name) && b.getItem(1).isEmpty(),
                "row did not keep component-bearing stacks in one order");
        var shut = new SimpleContainer(1) {
            @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
        };
        h.assertFalse(HomeChests.arrange(List.of(shut, b)), "forbidden slot accepted");
        h.assertTrue(shut.isEmpty() && ItemStack.matches(b.getItem(0), name), "failed sort moved items");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void paintingStaysOnItsWall(GameTestHelper h) {
        var at = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(at.north(), Blocks.STONE.defaultBlockState());
        var painting = Painting.create(h.getLevel(), at, Direction.SOUTH).orElseThrow();
        var variant = painting.getVariant();
        var box = painting.getBoundingBox();
        painting.setXRot(12);
        painting.setYRot(19);
        FieldObjects.square(painting);
        h.assertTrue(painting.getXRot() == 0 && painting.getYRot() == Direction.SOUTH.toYRot()
                && painting.getPos().equals(at) && painting.getVariant().equals(variant)
                && painting.getBoundingBox().equals(box) && painting.survives(), "painting, wall or angle changed");
        h.succeed();
    }
}
