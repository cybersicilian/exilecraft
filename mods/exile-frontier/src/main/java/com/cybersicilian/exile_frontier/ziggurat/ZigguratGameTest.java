package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.GlyphPanel;
import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun.State;
import com.cybersicilian.exile.rules.ziggurat.ZigguratTrials.Trial;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ziggurat, headless (docs/ziggurat.md): each test raises its own far from spawn, so they run side by side in
 * their own batch. One climbs a floor, clears it and leaves; one dies inside; one checks floors 2 to 4 are built with
 * their seed's trials and that each non-combat trial passes when it is done.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZigguratGameTest {
    private static final int FAR = 160_000;

    private ZigguratGameTest() {
    }

    /** Puts a test player at the gate-side end of floor 1's room. */
    private static TestPlayer enter(GameTestHelper helper, Ziggurat zg, String name) {
        return TestPlayers.spawn(helper, Vec3.atBottomCenterOf(zg.at(0, 1, ZigguratPlan.interiorHalf(1) - 2)), name);
    }

    private static void pressStone(ServerLevel level, BlockPos pos, TestPlayer player) {
        Vec3 spot = Vec3.atBottomCenterOf(pos.south(2));
        player.moveTo(spot.x, spot.y, spot.z, 180, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.499, 0), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
    }

    @GameTest(template = "empty", batch = "ziggurat", timeoutTicks = 3600)
    public static void protectedSealedClearedAndLeft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Ziggurat zg = ZigguratSites.raiseAt(level, FAR, FAR);
        TestPlayer[] who = new TestPlayer[3];
        BlockPos[] wallAt = new BlockPos[1]; // known once the builder has sited the plinth (baseY)
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(zg.built, "the ziggurat was not raised"))
                .thenExecute(() -> {
                    BlockPos wall = wallAt[0] = zg.at(ZigguratPlan.interiorHalf(1) + 1, 2, 0);
                    BlockState before = level.getBlockState(wall);
                    helper.assertFalse(before.isAir(), "floor 1 has no wall at " + wall);
                    who[0] = enter(helper, zg, "zig_climber");
                    who[2] = enter(helper, zg, "zig_companion");
                    helper.assertFalse(who[0].gameMode.destroyBlock(wall), "a player broke the standing ziggurat's wall");
                    level.explode(null, wall.getX() + 0.5, wall.getY() + 0.5, wall.getZ() + 0.5, 4.0F, Level.ExplosionInteraction.TNT);
                    helper.assertTrue(level.getBlockState(wall).equals(before), "an explosion broke the wall");
                    BlockEvent.EntityPlaceEvent place = new BlockEvent.EntityPlaceEvent(
                            BlockSnapshot.create(level.dimension(), level, zg.at(0, 1, 6)), Blocks.SANDSTONE.defaultBlockState(), who[0]);
                    helper.assertTrue(NeoForge.EVENT_BUS.post(place).isCanceled(), "a block could be placed inside");
                })
                .thenWaitUntil(() -> helper.assertTrue(zg.run.state() == State.GATHERING, "stepping in did not open the gathering"))
                .thenWaitUntil(() -> helper.assertTrue(zg.run.state() == State.RUNNING, "the gate never sealed"))
                .thenExecute(() -> {
                    helper.assertTrue(zg.party.contains(who[0].getUUID()), "the climber is not in the party");
                    helper.assertTrue(zg.party.contains(who[2].getUUID()), "the companion missed the gathering");
                    for (BlockPos p : zg.gate()) {
                        helper.assertTrue(level.getBlockState(p).is(ZigguratRegistry.ZIGGURAT_SEAL.get()), "the gate is open at " + p);
                    }
                    helper.assertTrue(ZigguratMonsters.alive(level, zg, 1) > 0, "floor 1 woke with no monsters");
                    helper.assertFalse(level.getBlockState(zg.egress(1)).getValue(EgressStoneBlock.LIT), "stone lit too early");
                    pressStone(level, zg.egress(1), who[0]);
                    helper.assertTrue(zg.run.state() == State.RUNNING, "the party left before clearing the floor");
                    who[1] = enter(helper, zg, "zig_latecomer");
                })
                // Guarded: if a step above failed, who[1] was never set, and an NPE here would crash the server (#2002).
                .thenWaitUntil(() -> helper.assertTrue(who[1] != null && who[1].lastTeleport != null
                        && who[1].lastTeleport.to().distanceTo(Vec3.atBottomCenterOf(zg.foot())) < 40, "a latecomer stayed inside the sealed ziggurat"))
                // Cut down again every tick until the floor clears: the seed's theme can be the Slime Pits or the Ember
                // Court, whose slimes and magma cubes split into marked young when killed, and a grave ward raises more
                // until it falls. One pass of kills left those standing and the floor flakily uncleared (#2002).
                .thenWaitUntil(() -> {
                    for (Mob m : level.getEntitiesOfClass(Mob.class, ZigguratMonsters.bounds(zg),
                            m -> m.isAlive() && ZigguratMonsters.belongs(m, zg, 1))) {
                        m.kill();
                    }
                    for (Ziggurat.WardSpot w : List.copyOf(zg.wards)) {
                        for (int i = 0; i < 8; i++) {
                            ZigguratWards.strike(level, w.pos());
                        }
                    }
                    helper.assertTrue(zg.run.floorCleared(), "floor 1 did not clear");
                })
                .thenExecute(() -> {
                    for (BlockPos p : zg.stairSeal(1)) {
                        helper.assertTrue(level.getBlockState(p).isAir(), "the stair up is still sealed at " + p);
                    }
                    helper.assertTrue(level.getBlockState(zg.egress(1)).getValue(EgressStoneBlock.LIT), "the Egress Stone did not light");
                    helper.assertTrue(level.getBlockEntity(zg.rewardSpot(1)) instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity c
                            && ZigguratRuns.loot(1).equals(c.getLootTable()), "no reward coffer with floor 1's band");
                    pressStone(level, zg.egress(1), who[0]);
                    helper.assertTrue(zg.run.state() == State.ABANDONED, "the lit Egress Stone did not let the party out");
                    for (var member : List.of(who[0], who[2])) {
                        helper.assertTrue(member.lastTeleport != null
                                && member.blockPosition().getX() == zg.foot().getX()
                                && member.blockPosition().getZ() == zg.foot().getZ(), "a party member was left behind");
                    }
                    helper.assertTrue(level.getBlockState(zg.egress(1)).is(Blocks.CHISELED_SANDSTONE),
                            "the spent stone was still usable");
                    helper.assertTrue(level.getBlockEntity(zg.rewardSpot(1)) instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity c
                            && !c.holdsAnything(), "loot was left behind in an abandoned ziggurat");
                    helper.assertFalse(level.getBlockState(zg.gate().get(0)).is(ZigguratRegistry.ZIGGURAT_SEAL.get()), "the gate stayed sealed");
                    helper.assertTrue(who[0].gameMode.destroyBlock(wallAt[0]), "the abandoned ruin can't be quarried");
                    TestPlayers.remove(who[0]);
                    TestPlayers.remove(who[1]);
                    TestPlayers.remove(who[2]);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "ziggurat", timeoutTicks = 3600)
    public static void deathInsideTakesEverythingAndTheZiggurat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Ziggurat zg = ZigguratSites.raiseAt(level, FAR, FAR + 1024);
        TestPlayer[] who = new TestPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(zg.built, "the ziggurat was not raised"))
                .thenExecute(() -> {
                    who[0] = enter(helper, zg, "zig_fallen");
                    who[0].getInventory().add(new ItemStack(Items.IRON_INGOT, 12));
                    who[0].getInventory().armor.set(0, new ItemStack(Items.LEATHER_BOOTS));
                })
                .thenWaitUntil(() -> helper.assertTrue(zg.run.state() == State.RUNNING, "the gate never sealed"))
                .thenExecute(() -> {
                    CommonHooks.onLivingDeath(who[0], level.damageSources().generic()); // what ServerPlayer.die fires
                    helper.assertTrue(who[0].getInventory().isEmpty(), "the fallen kept their things");
                    helper.assertTrue(zg.run.state() == State.COLLAPSED, "a death inside did not collapse it");
                    TestPlayers.remove(who[0]);
                })
                .thenWaitUntil(() -> helper.assertTrue(zg.razed, "the collapsed ziggurat still stands"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(zg.egress(1)).isAir(), "floor 1's Egress Stone survived the collapse");
                    helper.assertTrue(level.getBlockState(zg.at(0, ZigguratPlan.roofY(), 0)).isAir(), "the roof survived the collapse");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "ziggurat", timeoutTicks = 3600)
    public static void trialsBuiltFromTheSeedAndJudged(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Ziggurat zg = ZigguratSites.raiseAt(level, FAR, FAR + 2048);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(zg.built, "the ziggurat was not raised"))
                .thenExecute(() -> {
                    // All in one tick, so the run loop never sees the trier: each floor is put in play by hand.
                    TestPlayer who = enter(helper, zg, "zig_trier");
                    zg.party.add(who.getUUID());
                    for (int f = 2; f <= 4; f++) {
                        List<Trial> trials = TrialRooms.trials(zg, f);
                        parkour(helper, level, zg, who, f, trials.contains(Trial.PARKOUR));
                        glyphs(helper, level, zg, who, f, trials.contains(Trial.GLYPHS));
                    }
                    zg.run = new ZigguratRun();
                    zg.party.clear();
                    zg.trialsDone = 0;
                    TestPlayers.remove(who);
                })
                .thenSucceed();
    }

    private static void parkour(GameTestHelper helper, ServerLevel level, Ziggurat zg, TestPlayer who, int f, boolean expected) {
        int y = ZigguratPlan.floorY(f), h = ZigguratPlan.interiorHalf(f), sand = 0;
        BlockPos plate = null;
        for (int dx = -h; dx <= h; dx++) {
            for (int dz = -h; dz <= h; dz++) {
                sand += level.getBlockState(zg.at(dx, y, dz)).is(ZigguratRegistry.SINKING_SAND.get()) ? 1 : 0;
                for (int k = 1; k <= 2; k++) {
                    if (level.getBlockState(zg.at(dx, y + k, dz)).is(ZigguratRegistry.TRIAL_PLATE.get())) {
                        plate = zg.at(dx, y + k, dz);
                    }
                }
            }
        }
        if (!expected) {
            helper.assertTrue(sand == 0 && plate == null, "floor " + f + " has parkour blocks but no parkour trial");
            return;
        }
        helper.assertTrue(sand > 0 && plate != null, "floor " + f + "'s parkour has no sinking sand or no plate");
        zg.run = new ZigguratRun(State.RUNNING, f, f - 1);
        zg.trialsDone = 0;
        who.setPos(plate.getX() + 0.5, plate.getY() + 0.0625, plate.getZ() + 0.5);
        helper.assertTrue(TrialRooms.progress(level, zg, f, 1), "standing on floor " + f + "'s plate did not pass it");
        for (int dx = -h; dx <= h; dx++) {
            for (int dz = -h; dz <= h; dz++) {
                helper.assertFalse(level.getBlockState(zg.at(dx, y, dz)).is(ZigguratRegistry.SINKING_SAND.get()),
                        "floor " + f + "'s sinking sand did not settle");
            }
        }
    }

    private static void glyphs(GameTestHelper helper, ServerLevel level, Ziggurat zg, TestPlayer who, int f, boolean expected) {
        if (!expected) {
            helper.assertFalse(level.getBlockState(TrialRooms.glyph(zg, f, 0, 0)).is(ZigguratRegistry.GLYPH_TILE.get()),
                    "floor " + f + " has a glyph panel but no glyph trial");
            return;
        }
        GlyphPanel seeded = GlyphPanel.scrambled(zg.seed, f);
        int n = seeded.size(), m = n / 2;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                BlockState s = level.getBlockState(TrialRooms.glyph(zg, f, r, c));
                helper.assertTrue(s.is(ZigguratRegistry.GLYPH_TILE.get()) && s.getValue(TrialBlocks.GlyphTile.LIT) == seeded.lit(r, c),
                        "floor " + f + "'s glyph " + r + "," + c + " is not the seed's");
            }
        }
        // Set the panel one press from solved (every glyph lit but the centre's cross), then press the centre.
        zg.run = new ZigguratRun(State.RUNNING, f, f - 1);
        zg.trialsDone = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                boolean cross = Math.abs(r - m) + Math.abs(c - m) <= 1;
                BlockPos p = TrialRooms.glyph(zg, f, r, c);
                level.setBlockAndUpdate(p, level.getBlockState(p).setValue(TrialBlocks.GlyphTile.LIT, !cross));
            }
        }
        TrialRooms.press(level, who, TrialRooms.glyph(zg, f, m, m));
        helper.assertTrue(TrialRooms.solved(level, zg, f), "pressing the centre glyph did not light floor " + f + "'s panel");
        helper.assertTrue(TrialRooms.progress(level, zg, f, 1), "a lit panel did not pass floor " + f + "'s glyphs");
    }
}
