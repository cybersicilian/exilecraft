package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.pottery.KilnRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A built kiln (docs/progression/vanilla-rework.md, section 1): a 3x3x3 chamber of brick behind a Kiln Hatch takes a
 * whole stack of pieces, is packed with fuel and kindling, and fires them all; a gap in the wall stops it forming;
 * a pit refuses what only a built kiln fires; ore is turned away to the blast furnace. A brass (Act 1) speed upgrade
 * standing against the wall shortens the firing (#2405, #2404); a bronze (Act 3) one, above the kiln's grade, does not.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KilnGameTest {
    private static final GameProfile POTTER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000c072"), "kiln_test");
    /** The hatch, in the north wall of a 5x5x5 brick box whose 3x3x3 inside runs from (1,2,1) to (3,4,3). */
    private static final BlockPos HATCH = new BlockPos(2, 3, 0);

    private KilnGameTest() {}

    private static ServerPlayer potter(GameTestHelper helper) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), POTTER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        return p;
    }

    private static KilnHatchBlockEntity build(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 0; z <= 4; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 2 && y <= 4 && z >= 1 && z <= 3;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : PotteryRegistry.KILN_BRICKS.get());
                }
        helper.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
        return (KilnHatchBlockEntity) helper.getBlockEntity(HATCH);
    }

    @GameTest(template = "room7")
    public static void aBuiltKilnFiresAWholeBatch(GameTestHelper helper) {
        KilnHatchBlockEntity kiln = build(helper);
        ServerPlayer p = potter(helper);
        if (kiln.scan() == null || kiln.box() == null || kiln.box().volume() != 27) {
            helper.fail("A 3x3x3 chamber behind the hatch didn't form: " + kiln.scan());
            return;
        }
        ItemStack sand = new ItemStack(Items.SAND, 64);
        if (!kiln.addPiece(p, sand) || !sand.isEmpty()) {
            helper.fail("One use should set the whole stack of 64 sand in; " + sand.getCount() + " left");
            return;
        }
        ItemStack ore = new ItemStack(Items.RAW_IRON, 4);
        if (kiln.addPiece(p, ore) || ore.getCount() != 4) {
            helper.fail("A kiln took raw iron, which belongs to the blast furnace");
            return;
        }
        kiln.addFuel(p, new ItemStack(Items.CHARCOAL, 64));
        kiln.addFuel(p, new ItemStack(Items.WHEAT, 8));
        if (!kiln.light(p) || !kiln.lit()) {
            helper.fail("A packed kiln didn't light: energy " + kiln.energy() + " of " + kiln.need() + ", kindling " + kiln.kindling());
            return;
        }
        kiln.fire();
        int glass = kiln.pieces().stream().filter(s -> s.is(Items.GLASS)).mapToInt(ItemStack::getCount).sum();
        if (!kiln.fired() || glass != 64) {
            helper.fail("Expected 64 glass from the firing, found " + glass);
            return;
        }
        p.setShiftKeyDown(true);
        kiln.handUse(p);
        if (p.getInventory().countItem(Items.GLASS) != 64 || !kiln.pieces().isEmpty()) {
            helper.fail("A sneaking empty hand should take every fired piece out");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void aGapInTheWallStopsTheKiln(GameTestHelper helper) {
        KilnHatchBlockEntity kiln = build(helper);
        helper.setBlock(new BlockPos(4, 3, 2), Blocks.BRICKS);
        ItemStack sand = new ItemStack(Items.SAND, 8);
        kiln.addPiece(potter(helper), sand);
        if (kiln.box() != null || sand.getCount() != 8) {
            helper.fail("A chamber with ordinary bricks in its wall formed and took the sand");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void firebricksNeedABuiltKiln(GameTestHelper helper) {
        var input = new ItemStack(PotteryRegistry.KILN_BRICKS_ITEM.get());
        helper.assertTrue(KilnRecipes.firing(helper.getLevel(), input, false) == null, "Pit fired a furnace lining");
        var fired = KilnRecipes.firing(helper.getLevel(), input, true);
        helper.assertTrue(fired != null && fired.result().equals(PotteryRegistry.FIREBRICKS_ITEM.getId()),
                "Built kiln did not vitrify the lining");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void glazesFireOnlyInABuiltKiln(GameTestHelper helper) {
        ItemStack terracotta = new ItemStack(Items.WHITE_TERRACOTTA);
        if (KilnRecipes.firing(helper.getLevel(), terracotta, false) != null) {
            helper.fail("A pit kiln would fire a glaze");
            return;
        }
        if (KilnRecipes.firing(helper.getLevel(), terracotta, true) == null) {
            helper.fail("A built kiln won't fire white terracotta into its glaze");
            return;
        }
        helper.succeed();
    }

    /**
     * Machine upgrades (#2405, #2404): a bronze speed upgrade (Act 3) against the east wall is above an Act 1 kiln's grade
     * and counts for nothing; a brass one (Act 1) beside it is read when the kiln lights, and the firing is shorter than
     * the same load's firing with none.
     */
    @GameTest(template = "room7")
    public static void aSpeedUpgradeFiresTheKilnFaster(GameTestHelper helper) {
        KilnHatchBlockEntity kiln = build(helper);
        ServerPlayer p = potter(helper);
        kiln.scan();
        if (kiln.upgrades().count() != 0) {
            helper.fail("A bare kiln read " + kiln.upgrades().count() + " upgrades");
            return;
        }
        BlockPos bronzeAt = new BlockPos(5, 3, 2);
        helper.setBlock(bronzeAt, upgrade("bronze_speed_upgrade"));
        kiln.scan();
        if (kiln.upgrades().count() != 0 || helper.getBlockState(bronzeAt).getValue(UpgradeBlocks.ADDON_USED)) {
            helper.fail("An Act 1 kiln took an Act 3 speed upgrade (" + kiln.upgrades().count() + " read)");
            return;
        }
        kiln.addPiece(p, new ItemStack(Items.SAND, 8));
        PotteryTables.Firing f = KilnRecipes.firing(helper.getLevel(), new ItemStack(Items.SAND), true);
        int bare = KilnRules.ticks(f != null && f.ticks() > 0 ? f.ticks() : PitKilnBlockEntity.DEFAULT_TICKS);
        BlockPos brassAt = new BlockPos(5, 3, 3);
        helper.setBlock(brassAt, upgrade("brass_speed_upgrade"));
        kiln.addFuel(p, new ItemStack(Items.CHARCOAL, 64));
        kiln.addFuel(p, new ItemStack(Items.WHEAT, 8));
        if (!kiln.light(p)) {
            helper.fail("A packed kiln with an upgrade didn't light");
            return;
        }
        if (kiln.upgrades().count() != 1 || kiln.burnLeft() >= bare) {
            helper.fail("A brass speed upgrade on the wall left the firing at " + kiln.burnLeft() + " ticks of " + bare
                    + " (" + kiln.upgrades().count() + " upgrades read)");
            return;
        }
        if (!helper.getBlockState(brassAt).getValue(UpgradeBlocks.ADDON_USED)) {
            helper.fail("The brass speed upgrade counts but didn't light");
            return;
        }
        helper.succeed();
    }

    /** One of the pack's upgrade blocks by id ({@link UpgradeBlocks}); shared with {@code SmeltingGameTest}. */
    public static net.minecraft.world.level.block.state.BlockState upgrade(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, id)).defaultBlockState();
    }
}
