package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.multiblock.upgrade.Upgrade;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile.rules.pottery.KilnRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeTable;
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
 * a pit refuses what only a built kiln fires; ore is turned away to the blast furnace. A speed upgrade standing against
 * the wall shortens the firing (#2405).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KilnGameTest {
    private static final GameProfile POTTER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000c072"), "kiln_test");
    /** The hatch, in the north wall of a 5x5x5 brick box whose 3x3x3 inside runs from (1,2,1) to (3,4,3). */
    private static final BlockPos HATCH = new BlockPos(2, 3, 0);
    /**
     * A stand-in Act 1 speed upgrade (#2405): no Act 1 grade block exists yet (#2404), so a lapis block counts as one
     * for the test ({@link UpgradeTable#standIn}). Shared with {@code SmeltingGameTest}.
     */
    public static final Upgrade TEST_SPEED = new Upgrade("speed", 1, new UpgradeEffect(0.5, 0, 0, 0, 0, false));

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
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : Blocks.BRICKS);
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
        helper.setBlock(new BlockPos(4, 3, 2), Blocks.STONE);
        ItemStack sand = new ItemStack(Items.SAND, 8);
        kiln.addPiece(potter(helper), sand);
        if (kiln.box() != null || sand.getCount() != 8) {
            helper.fail("A chamber with stone in its wall formed and took the sand");
            return;
        }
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
     * Machine upgrades (#2405): a speed upgrade against the east wall is read when the kiln lights, and the firing is
     * shorter than the same load's firing with none.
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
        kiln.addPiece(p, new ItemStack(Items.SAND, 8));
        PotteryTables.Firing f = KilnRecipes.firing(helper.getLevel(), new ItemStack(Items.SAND), true);
        int bare = KilnRules.ticks(f != null && f.ticks() > 0 ? f.ticks() : PitKilnBlockEntity.DEFAULT_TICKS);
        Runnable undo = UpgradeTable.INSTANCE.standIn(Blocks.LAPIS_BLOCK, TEST_SPEED);
        try {
            helper.setBlock(new BlockPos(5, 3, 2), Blocks.LAPIS_BLOCK);
            kiln.addFuel(p, new ItemStack(Items.CHARCOAL, 64));
            kiln.addFuel(p, new ItemStack(Items.WHEAT, 8));
            if (!kiln.light(p)) {
                helper.fail("A packed kiln with an upgrade didn't light");
                return;
            }
            if (kiln.upgrades().count() != 1 || kiln.burnLeft() >= bare) {
                helper.fail("A speed upgrade on the wall left the firing at " + kiln.burnLeft() + " ticks of " + bare
                        + " (" + kiln.upgrades().count() + " upgrades read)");
                return;
            }
            helper.succeed();
        } finally {
            undo.run();
        }
    }
}
