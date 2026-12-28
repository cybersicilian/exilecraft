package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Turrets ({@code docs/ammo-and-turrets.md}). Each in a batch of its own, so a turret's 16-block reach never meets
 * another test's mobs. The targets are spiders: hostile, and they don't burn in daylight, so only a hit can hurt them. Fire
 * control's work on a real cannon mount needs Create Big Cannons, which the dev run lacks; here it is shown to stay
 * idle and unpowered with no mount (the mount path is checked in the pack run).
 *
 * <p>The idle tests claim the turret's reach ({@link Arena#claim}); the shoot tests force only the ground the shot
 * crosses and clear the rest ({@code armed}). The turret, its shots and its target lie outside
 * the template's chunk, which is all the GameTest server keeps ticking, and whether they share it changed with each
 * run's random grid origin, so the shoot test missed about half its runs with its arrows frozen mid-air (#530). The
 * claim also clears mobs earlier tests left in reach (the fire control test's spider stands six blocks off), and a
 * test that armed its turret disarms it when it passes.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TurretGameTest {
    // Off the template's own column: the test framework roofs the 1x1x1 template with barriers, which would blind it.
    private static final BlockPos TURRET = new BlockPos(3, 1, 0), RACK = new BlockPos(4, 1, 0), TARGET = new BlockPos(3, 1, 6);

    /** The turret's reach and a block over: the ground each test claims. */
    private static final int REACH = (int) Turrets.ARROW.range() + 2;

    private TurretGameTest() {}

    private static void claim(GameTestHelper helper) {
        Arena.claim(helper, TURRET, REACH);
    }

    /**
     * Force-loads the chunks the shot crosses (turret, rack and target) and runs the test once they tick entities:
     * an arrow shot into a chunk before then hangs in the air (#785). Only those, not the turret's whole reach: the
     * reach is up to sixteen chunks, each with its ring of neighbours to generate first, which on a loaded machine
     * outlasted the test's 400 ticks ("chunk is still loading", #1031). Mobs earlier tests left within reach, in
     * whatever of it is loaded, are cleared first, as {@link #claim} does.
     */
    private static void armed(GameTestHelper helper, BlockPos target, Runnable test) {
        BlockPos lo = new BlockPos(Math.min(TURRET.getX(), target.getX()), TURRET.getY(), Math.min(TURRET.getZ(), target.getZ()));
        BlockPos hi = new BlockPos(Math.max(RACK.getX(), target.getX()), TURRET.getY(), Math.max(TURRET.getZ(), target.getZ()));
        Arena.whenLoaded(helper, lo, hi, () -> {
            Arena.clear(helper, TURRET, REACH);
            test.run();
        });
    }

    private static Spider target(GameTestHelper helper) {
        return target(helper, TARGET);
    }

    private static Spider target(GameTestHelper helper, BlockPos at) {
        Spider s = helper.spawn(EntityType.SPIDER, at);
        s.setNoAi(true);
        return s;
    }

    private static StorageBoxBlockEntity rack(GameTestHelper helper, int arrows) {
        return rack(helper, new ItemStack(Items.ARROW, arrows));
    }

    private static StorageBoxBlockEntity rack(GameTestHelper helper, ItemStack arrows) {
        helper.setBlock(RACK, StorageRegistry.ARROW_RACK.get());
        StorageBoxBlockEntity rack = (StorageBoxBlockEntity) helper.getBlockEntity(RACK);
        if (!arrows.isEmpty()) rack.setItem(0, arrows);
        return rack;
    }

    @GameTest(template = "empty", batch = "defense_shoot", timeoutTicks = 400)
    public static void arrowTurretShootsAHostileWithArrowsFromItsRack(GameTestHelper helper) {
        armed(helper, TARGET, () -> {
            helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
            StorageBoxBlockEntity rack = rack(helper, 16);
            succeedOnHit(helper, rack, target(helper));
        });
    }

    /** Pitch arrows (#2980) leave the turret alight and set what they hit burning: the Cinder Host's answer. */
    @GameTest(template = "empty", batch = "defense_pitch", timeoutTicks = 400)
    public static void arrowTurretSetsItsTargetAlightWithPitchArrows(GameTestHelper helper) {
        armed(helper, TARGET, () -> {
            helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
            StorageBoxBlockEntity rack = rack(helper, new ItemStack(DefenseRegistry.PITCH_ARROW.get(), 16));
            Spider spider = target(helper);
            helper.succeedWhen(() -> {
                helper.assertTrue(rack.getItem(0).getCount() < 16, "the turret drew no pitch arrow from the rack: "
                        + TurretBlockEntity.explain(helper.getLevel(), helper.absolutePos(TURRET)));
                helper.assertTrue(spider.getRemainingFireTicks() > 0, "the spider was not set alight: " + arrows(helper));
                disarm(helper);
            });
        });
    }

    /**
     * The musket turret (#478) shoots a hostile with an Iron's Arms bullet from the ammo crate beside it. Iron's Arms is
     * compile-only in Exile Core's dev run, so there this passes at once; it runs in the pack run, where the mod is.
     */
    @GameTest(template = "empty", batch = "defense_musket", timeoutTicks = 400)
    public static void musketTurretShootsAHostileWithBulletsFromItsCrate(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        armed(helper, TARGET, () -> {
            helper.setBlock(TURRET, DefenseRegistry.MUSKET_TURRET.get());
            helper.setBlock(RACK, StorageRegistry.AMMO_CRATE.get());
            StorageBoxBlockEntity crate = (StorageBoxBlockEntity) helper.getBlockEntity(RACK);
            crate.setItem(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_artifice", "bullet")), 16));
            succeedOnHit(helper, crate, target(helper));
        });
    }

    /**
     * The musket turret fires from a charge cell in its crate (#3237): the spider is hit, and the cell is still there,
     * one shot lighter. Iron's Arms only, as above.
     */
    @GameTest(template = "empty", batch = "defense_cell", timeoutTicks = 400)
    public static void musketTurretFiresFromAChargeCell(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        armed(helper, TARGET, () -> {
            helper.setBlock(TURRET, DefenseRegistry.MUSKET_TURRET.get());
            helper.setBlock(RACK, StorageRegistry.AMMO_CRATE.get());
            StorageBoxBlockEntity crate = (StorageBoxBlockEntity) helper.getBlockEntity(RACK);
            ItemStack cell = new ItemStack(com.cybersicilian.exile_core.gear.ChargeCells.CELL.get());
            com.cybersicilian.exile_core.gear.ChargeCells.setCharge(cell, com.cybersicilian.exile.rules.ChargeCell.CAPACITY);
            crate.setItem(0, cell);
            Spider spider = target(helper);
            helper.succeedWhen(() -> {
                int left = 0;
                for (int i = 0; i < crate.getContainerSize(); i++) {
                    left += com.cybersicilian.exile_core.gear.ChargeCells.charge(crate.getItem(i));
                }
                helper.assertTrue(left > 0 && left < com.cybersicilian.exile.rules.ChargeCell.CAPACITY,
                        "the cell was not spent and kept: charge " + left + "; "
                                + TurretBlockEntity.explain(helper.getLevel(), helper.absolutePos(TURRET)));
                helper.assertTrue(spider.getHealth() < spider.getMaxHealth() || !spider.isAlive(), "the spider was not hit: "
                        + arrows(helper));
                disarm(helper);
            });
        });
    }

    /**
     * The target stands two blocks into the chunk next to the turret's, nearer border first, so the shot always
     * crosses a chunk border, as many of the shoot test's runs did by chance before #530. It loads a chunk the other
     * tests don't, so it gets twice their time: on a loaded machine 400 ticks ran out with it still loading (#2458).
     */
    @GameTest(template = "empty", batch = "defense_border", timeoutTicks = 800)
    public static void arrowTurretHitsAcrossAChunkBorder(GameTestHelper helper) {
        BlockPos across = acrossBorder(helper);
        armed(helper, across, () -> {
            helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
            StorageBoxBlockEntity rack = rack(helper, 16);
            succeedOnHit(helper, rack, target(helper, across));
        });
    }

    /** {@link #TURRET}'s column moved along z to two blocks past the nearer chunk border. */
    private static BlockPos acrossBorder(GameTestHelper helper) {
        int m = Math.floorMod(helper.absolutePos(TURRET).getZ(), 16);
        int dz = 16 - m <= m + 1 ? 16 - m + 1 : -(m + 1) - 1;
        return TURRET.offset(0, 0, dz);
    }

    private static void succeedOnHit(GameTestHelper helper, StorageBoxBlockEntity rack, Spider spider) {
        helper.succeedWhen(() -> {
            helper.assertTrue(rack.getItem(0).getCount() < 16, "the turret drew no round from its store: "
                    + TurretBlockEntity.explain(helper.getLevel(), helper.absolutePos(TURRET)));
            helper.assertTrue(spider.getHealth() < spider.getMaxHealth() || !spider.isAlive(), "the spider was not hit: "
                    + arrows(helper));
            disarm(helper);
        });
    }

    /**
     * Takes the turret and its rack away once the test has passed. The server never clears a finished test's ground,
     * so a turret left with arrows would go on shooting the mobs of later tests within its reach.
     */
    private static void disarm(GameTestHelper helper) {
        helper.setBlock(RACK, Blocks.AIR);
        helper.setBlock(TURRET, Blocks.AIR);
    }

    /** Where the turret's arrows are, for a miss's message. */
    private static String arrows(GameTestHelper helper) {
        StringBuilder b = new StringBuilder("arrows=");
        AABB around = new AABB(helper.absolutePos(TURRET)).inflate(REACH);
        for (AbstractArrow a : helper.getLevel().getEntitiesOfClass(AbstractArrow.class, around)) {
            b.append(helper.relativeVec(a.position())).append(" ticking=")
                    .append(helper.getLevel().isPositionEntityTicking(a.blockPosition())).append("; ");
        }
        return b.toString();
    }

    @GameTest(template = "empty", batch = "defense_dry", timeoutTicks = 100)
    public static void arrowTurretWithNoAmmoHoldsFire(GameTestHelper helper) {
        claim(helper);
        helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
        rack(helper, 0);
        Spider spider = target(helper);
        helper.runAtTickTime(60, () -> {
            AABB around = new AABB(helper.absolutePos(TURRET)).inflate(16);
            if (!helper.getLevel().getEntitiesOfClass(AbstractArrow.class, around).isEmpty()) helper.fail("an empty turret fired");
            else if (spider.getHealth() < spider.getMaxHealth()) helper.fail("the spider was hurt with no ammo to hand");
            else helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "defense_cannon", timeoutTicks = 100)
    public static void fireControlWithNoCannonMountStaysIdle(GameTestHelper helper) {
        claim(helper);
        helper.setBlock(TURRET, DefenseRegistry.FIRE_CONTROL.get());
        Spider spider = target(helper);
        helper.runAtTickTime(40, () -> {
            if (helper.getBlockState(TURRET).getValue(TurretBlock.POWERED)) helper.fail("fire control powered with no cannon to fire");
            else if (spider.getHealth() < spider.getMaxHealth()) helper.fail("something hurt the spider");
            else helper.succeed();
        });
    }

    /** A spotter's call (#2983) is refused by fire control with no cannon mount, and by the arrow turret outright. */
    @GameTest(template = "empty", batch = "defense_called", timeoutTicks = 60)
    public static void aCalledSpotNeedsACannonOnFireControl(GameTestHelper helper) {
        claim(helper);
        helper.setBlock(TURRET, DefenseRegistry.FIRE_CONTROL.get());
        net.minecraft.world.phys.Vec3 spot = net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(TARGET));
        if (((TurretBlockEntity) helper.getBlockEntity(TURRET)).call(spot, 100)) {
            helper.fail("fire control with no cannon mount took a called spot");
            return;
        }
        helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
        if (((TurretBlockEntity) helper.getBlockEntity(TURRET)).call(spot, 100)) helper.fail("the arrow turret took a called spot");
        else helper.succeed();
        helper.setBlock(TURRET, Blocks.AIR);
    }

    /**
     * A decorative hopper never stands in for a working line. Check the real chute when Create is installed.
     */
    @GameTest(template = "empty", batch = "defense_feed", timeoutTicks = 60)
    public static void haulersSkipATurretWhoseCrateALineFeeds(GameTestHelper helper) {
        claim(helper);
        helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
        rack(helper, 0);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(TURRET);
        if (TurretBlock.feed(level, at).isEmpty()) {
            helper.fail("an empty fed turret with a bare rack asked for no rounds");
            return;
        }
        helper.setBlock(RACK.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        helper.assertTrue(TurretBlock.feed(level, at).isPresent(), "A retired hopper stranded a turret");
        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:chute")).ifPresent(chute -> {
            helper.setBlock(RACK.above(), chute);
            helper.assertTrue(TurretBlock.feed(level, at).isEmpty(), "Haulers duplicated a chute delivery");
        });
        helper.succeed();
    }
}
