package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Ooze Regent's slices 3 and 4, headless (#2650, #2655; docs/bosses/02-ooze-regent.md § GameTests 9-12): the Drink's pit and
 * crater go back as they were, after a save and load too; the Pulse hurts a player on film and spares one on clear
 * floor; a placed block cracks, melts and is owed back; a dug hole Seeps full of gel, which goes at the fight's end; and
 * a per-boss leash is saved, while a save without it keeps the default; and a player at the far rim is in the fight,
 * its curtain round the pool (#2655). Each test is a batch of its own, its floor's
 * chunks held while it runs ({@link OozeGameTest#standUp}).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OozeGroundGameTest {
    private OozeGroundGameTest() {
    }

    private static BlockPos floor(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 1, 1));
    }

    /** Stone under the floor, {@code half} out and {@code deep} down. */
    private static void bedrock(ServerLevel level, BlockPos floor, int half, int deep) {
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                for (int y = 1; y <= deep; y++) level.setBlockAndUpdate(floor.offset(x, -y, z), Blocks.STONE.defaultBlockState());
            }
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "ooze_pit")
    public static void theDrainedPoolComesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 8);
        BlockPos floor = floor(helper);
        bedrock(level, floor, 6, OozeTerrain.POOL_DEEP + 1);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 1; y <= OozeTerrain.POOL_DEEP; y++) level.setBlock(floor.offset(x, -y, z), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        for (int layer = 0; layer < OozeTerrain.POOL_DEEP; layer++) regent.terrain().drain(level, layer);
        helper.assertTrue(level.getFluidState(floor.offset(0, -1, 0)).isEmpty(), "the pool's top layer never drained");
        helper.assertTrue(level.getBlockState(floor.offset(2, -OozeTerrain.POOL_DEEP, 1)).is(OozeRegistry.GEL_FILM.get()),
                "the drained pit's floor is not film");
        helper.assertTrue(level.getBlockState(floor.offset(5, -1, 0)).is(Blocks.STONE), "draining took the island's stone");
        CompoundTag saved = new CompoundTag();
        regent.terrain().save(saved);
        regent.terrain().load(saved); // a reload in between: it still owes the pool
        regent.terrain().restore(level);
        for (int y = 1; y <= OozeTerrain.POOL_DEEP; y++) {
            helper.assertTrue(level.getBlockState(floor.offset(1, -y, -2)).is(Blocks.WATER), "layer " + y + " never came back");
        }
        helper.assertFalse(regent.terrain().changed(), "it still holds the pit after putting it back");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "ooze_crater")
    public static void theCraterComesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 6);
        BlockPos floor = floor(helper);
        bedrock(level, floor, 4, OozeTerrain.CRATER_DEEP + 1);
        Vec3 at = Vec3.atBottomCenterOf(floor.offset(1, 0, 0));
        regent.terrain().crater(level, at);
        helper.assertTrue(level.getBlockState(floor.offset(1, -OozeTerrain.CRATER_DEEP, 2)).isAir(), "no crater under the eruption");
        helper.assertTrue(regent.terrain().dug(floor.offset(1, -1, 0)), "the crater is not one of the fight's holes");
        regent.terrain().restore(level);
        helper.assertTrue(level.getBlockState(floor.offset(1, -OozeTerrain.CRATER_DEEP, 2)).is(Blocks.STONE), "the crater stayed");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "ooze_pulse")
    public static void thePulseHurtsOnlyOnFilm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 10);
        Vec3 centre = Vec3.atBottomCenterOf(floor(helper));
        Vec3 onFilm = centre.add(5.0, 0.0, 0.0), clear = centre.add(-5.0, 0.0, 0.0);
        regent.film().puddle(level, onFilm, 3);
        TestPlayer filmed = TestPlayers.spawn(helper, onFilm, "ooze_pulse_film");
        TestPlayer dry = TestPlayers.spawn(helper, clear, "ooze_pulse_dry");
        OozePulse pulse = new OozePulse(regent);
        pulse.cue(level);
        for (int i = 0; i <= OozePulse.TELL; i++) pulse.tick(level);
        helper.assertTrue(filmed.hits.size() == 1, "the player on film was hit " + filmed.hits.size() + " times");
        helper.assertTrue(dry.hits.isEmpty(), "the player on clear floor was hit");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "ooze_soften")
    public static void aPlacedBlockMeltsAndIsOwedBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 8);
        BlockPos pillar = floor(helper).offset(4, 0, 0);
        TestPlayer builder = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(pillar.offset(1, 0, 0)), "ooze_pillar");
        level.setBlockAndUpdate(pillar, Blocks.COBBLESTONE.defaultBlockState());
        regent.ground().notePlaced(pillar, builder, Blocks.COBBLESTONE.defaultBlockState(), level.getGameTime());
        helper.startSequence()
                .thenExecuteAfter(OozeGround.CRACK_AT + 5, () -> helper.assertTrue(level.getBlockState(pillar).is(Blocks.COBBLESTONE),
                        "the block melted before its time"))
                .thenExecuteAfter(OozeGround.MELT_AT - OozeGround.CRACK_AT + 5, () -> {
                    helper.assertTrue(level.getBlockState(pillar).isAir(), "the placed block never melted");
                    regent.ground().end(level); // a test player is not on the list: it is left at the pool's edge
                    boolean back = level.getEntitiesOfClass(ItemEntity.class, regent.getBoundingBox().inflate(8.0)).stream()
                            .anyMatch(e -> e.getItem().is(Items.COBBLESTONE));
                    helper.assertTrue(back, "the melted block's item was not given back");
                    level.getEntitiesOfClass(ItemEntity.class, regent.getBoundingBox().inflate(8.0)).forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "ooze_seep")
    public static void aDugHoleSeepsFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 8);
        BlockPos floor = floor(helper);
        bedrock(level, floor, 6, 4);
        BlockPos hole = floor.offset(5, -2, 0);
        level.setBlockAndUpdate(hole, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(hole.above(), Blocks.AIR.defaultBlockState());
        TestPlayers.spawn(helper, Vec3.atBottomCenterOf(hole), "ooze_digger");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(hole).is(OozeRegistry.GEL_FILL.get()),
                        "the dug hole never filled"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(hole.above()).is(OozeRegistry.GEL_FILL.get()), "the hole filled only part way");
                    helper.assertTrue(level.getBlockState(floor.offset(5, 0, 0)).isAir(), "the gel rose over the island top");
                    regent.ground().end(level);
                    helper.assertTrue(level.getBlockState(hole).isAir(), "the Seep's gel outlived the fight");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "ooze_leash")
    public static void aLeashOfItsOwnIsSaved(GameTestHelper helper) {
        BossArena arena = new BossArena(20.0);
        arena.setCentre(floor(helper));
        arena.setLeash(24.0);
        CompoundTag tag = new CompoundTag();
        arena.save(tag);
        BossArena back = new BossArena(20.0);
        back.load(tag);
        helper.assertTrue(back.leash() == 24.0, "the leash came back as " + back.leash());
        helper.assertTrue(back.centre().equals(floor(helper)), "the centre came back as " + back.centre());
        CompoundTag old = new CompoundTag();
        old.putLong("Arena", floor(helper).asLong()); // a save from before #2650
        back.load(old);
        helper.assertTrue(back.leash() == 20.0, "an old save's leash came back as " + back.leash());
        helper.succeed();
    }

    /**
     * Targeting counts from the pool's centre, not the Regent (#2655): with the Regent at one side of its pool, a player
     * at the far side is in the fight though farther than {@link OozeRegentEntity#PRESENT} from it, a player past the
     * leash is not, and the Hollow curtain seals round the pool's centre, not round the Regent. The curtain
     * ({@link OozeRegentEntity#SEAL} out) stands only while a player is inside it, and it counts them on the tick it
     * forms here (the Regent has not ticked yet, so its check falls due at once): the far player stands past it, so a
     * third stands on the rim, inside the curtain round the pool and outside one round the Regent.
     */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "ooze_present")
    public static void theFarRimIsInTheFight(GameTestHelper helper) {
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 24);
        Vec3 centre = Vec3.atBottomCenterOf(floor(helper));
        regent.moveTo(centre.x + 16.0, centre.y, centre.z, 0.0F, 0.0F);
        TestPlayer far = TestPlayers.spawn(helper, centre.add(-20.0, 0.0, 0.0), "ooze_far_rim");
        TestPlayer out = TestPlayers.spawn(helper, centre.add(0.0, 0.0, -30.0), "ooze_past_leash");
        TestPlayer rim = TestPlayers.spawn(helper, centre.add(-OozeRegentEntity.RIM, 0.0, 0.0), "ooze_on_rim");
        helper.assertTrue(rim.distanceTo(regent) > regent.seal().radius(), "the rim player would be inside a curtain round the Regent");
        helper.assertTrue(far.distanceTo(regent) > OozeRegentEntity.PRESENT, "the far player stands too near to tell");
        helper.assertTrue(regent.present().contains(far), "a player at the far rim is not in the fight");
        helper.assertTrue(regent.inPlay(far), "the Regent cannot target a player at the far rim");
        helper.assertFalse(regent.present().contains(out), "a player past the leash is in the fight");
        regent.seal().open();
        regent.seal().anchorAt(regent.centre());
        regent.setTarget(far);
        regent.seal().tick(regent, true);
        Vec3 wall = regent.seal().centre();
        helper.assertTrue(wall != null && wall.distanceTo(centre) < 0.01, "the curtain sealed round " + wall);
        regent.seal().open();
        helper.succeed();
    }
}
