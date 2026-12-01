package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The carpenter's shop (#1187): the room joins by tag around Chipped's carpenter's table (a stump, and storage through
 * it); at a stump in a shop the recipe rack lays a recipe out from a shelf at the far end of the room, past the
 * stump's reach, and without the carpenter's table the same shelf lends nothing. The cases with the table need Chipped
 * ({@code -PwithChipped}); without it they log and pass, and the no-shop case still runs.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CarpenterShopGameTest {
    private CarpenterShopGameTest() {}

    private static final BlockPos STUMP = new BlockPos(1, 1, 1);
    /** Past the stump's reach (4), up a stack of barrels standing on it: up, so no neighbouring test is in the way. */
    private static final int FAR = 5;

    private static Block table() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("chipped", "carpenters_table"));
    }

    @GameTest(template = "empty")
    public static void theShopJoinsByTagAroundTheCarpentersTable(GameTestHelper h) {
        if (table() == Blocks.AIR) {
            ExileCore.LOGGER.info("CarpenterShopGameTest: no carpenter's table without Chipped; run with -PwithChipped");
            h.succeed();
            return;
        }
        h.setBlock(STUMP.north(), table());
        h.setBlock(STUMP, CraftingRegistry.STUMPS.get("oak").get());
        h.setBlock(STUMP.east(), Blocks.BARREL);   // touches the stump, not the table
        Workshop.Layout room = CarpenterShop.room(h.getLevel(), h.absolutePos(STUMP.north()));
        h.assertTrue(room.has(CarpenterShop.GRID), "the stump joins the shop: " + room.kinds());
        h.assertTrue(room.has(WorkshopScanner.STORAGE), "a barrel touching the stump is a shelf: " + room.kinds());
        h.assertTrue(CarpenterShop.room(h.getLevel(), h.absolutePos(STUMP.east())).has(CarpenterShop.BENCH),
                "from the shelf, the shop has its carpenter's table");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aShopsFarShelfFeedsTheStump(GameTestHelper h) {
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "exile_carpenter"));
        Vec3 at = Vec3.atCenterOf(h.absolutePos(STUMP.west()));
        p.moveTo(at.x, at.y, at.z);
        h.setBlock(STUMP, CraftingRegistry.STUMPS.get("oak").get());
        if (!(h.getBlockEntity(STUMP) instanceof CraftingStumpBlockEntity stump)) throw new IllegalStateException("no stump");
        for (int y = 1; y <= FAR; y++) h.setBlock(STUMP.above(y), Blocks.BARREL);
        BlockPos far = STUMP.above(FAR);
        ((Container) h.getBlockEntity(far)).setItem(0, new ItemStack(Items.OAK_PLANKS, 2));
        ResourceLocation stick = ResourceLocation.withDefaultNamespace("stick");

        h.assertTrue(RecipeRack.layOut(p, stump, stick, 1) == 0, "without a carpenter's table, a shelf past reach lends nothing");
        if (table() == Blocks.AIR) {
            ExileCore.LOGGER.info("CarpenterShopGameTest: the shop case needs Chipped; run with -PwithChipped");
            h.succeed();
            return;
        }
        h.setBlock(STUMP.north(), table());
        h.assertTrue(RecipeRack.layOut(p, stump, stick, 1) == 1, "in a shop, the stump lays sticks out from the far shelf");
        h.assertTrue(((Container) h.getBlockEntity(far)).getItem(0).isEmpty(), "the planks came off the far shelf");
        h.assertTrue(stump.result().is(Items.STICK), "the stump offers sticks: " + stump.result());
        h.succeed();
    }
}
