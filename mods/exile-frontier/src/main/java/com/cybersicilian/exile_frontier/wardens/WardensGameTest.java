package com.cybersicilian.exile_frontier.wardens;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.automata.Automata;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Artificer automata (#3486), headless, as {@code wilds/WildFaunaGameTest} tests the wild fauna: each warden's
 * own goals are stilled and its verb driven tick by tick against survival mock players. The tests hold the family to
 * its rule (a warden stands cold until power, a taken cell, a blow or a Winder wakes it, and every waking is at
 * least {@link #LEAST_TELL} ticks of warning) and each verb to its tell and its answer: the Winder winds the nearest
 * sleeper and runs down when its key breaks; the Watchlamp's count starts over when its lamp is struck or its mark
 * is out of sight, and burns at the end of it; the Usher rings, carries its mark out without a blow, and lets go
 * when its arm is struck; the Doorward's front turns blows, its slam falls only before it, and its cell pulled from
 * behind turns it cold for good.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WardensGameTest {
    private WardensGameTest() {
    }

    /** The rung's least tell for a mob's heavy blow, in ticks. */
    private static final int LEAST_TELL = 15;
    /** The lamp zone's health as a share of the Watchlamp's ({@code WardenParts.WATCHLAMP}). */
    private static final float LAMP_SHARE = 0.25F;
    /** A newly placed player can't be hurt for 60 ticks (ServerPlayer's spawn grace); the verbs start after it. */
    private static final int SPAWN_GRACE = 61;

    @GameTest(template = "empty", timeoutTicks = 300, batch = "warden_power")
    public static void wardensStandColdUntilPowerReachesThem(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity usher = ground.warden(Wardens.USHER.get(), Vec3.ZERO, false);
        WardenEntity winder = ground.warden(Wardens.WINDER.get(), new Vec3(4.0, 0.0, 0.0), false);
        WardenEntity far = ground.warden(Wardens.WATCHLAMP.get(), new Vec3(0.0, 0.0, 13.5), false);
        Vec3 stood = usher.position();
        int[] roused = {0};
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(usher.isCold() && winder.isCold() && far.isCold(), "a warden woke with nothing to wake it");
                    helper.assertTrue(usher.position().distanceTo(stood) < 0.1, "a cold warden moved");
                    ground.level().setBlock(usher.blockPosition().below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                })
                .thenWaitUntil(() -> helper.assertTrue(usher.rousing(), "power under it did not begin to wake it"))
                .thenExecute(() -> {
                    helper.assertTrue(winder.rousing(), "its cluster did not wake with it");
                    helper.assertTrue(usher.isCold(), "it was awake before its tell had run");
                })
                .thenWaitUntil(() -> {
                    roused[0]++;
                    helper.assertFalse(usher.isCold(), "it never finished waking");
                })
                .thenExecute(() -> {
                    helper.assertTrue(roused[0] >= LEAST_TELL, "its waking took only " + roused[0] + " ticks");
                    helper.assertTrue(far.isCold(), "a warden past the cluster's reach woke too");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "warden_blow")
    public static void aBlowWakesTheStruckAndTheWindersOnly(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity usher = ground.warden(Wardens.USHER.get(), Vec3.ZERO, false);
        WardenEntity lamp = ground.warden(Wardens.WATCHLAMP.get(), new Vec3(4.0, 0.0, 0.0), false);
        WardenEntity winder = ground.warden(Wardens.WINDER.get(), new Vec3(-4.0, 0.0, 0.0), false);
        ServerPlayer player = ground.player(new Vec3(0.0, 0.0, 3.0));
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    helper.assertTrue(usher.hurt(usher.damageSources().playerAttack(player), 4.0F), "the blow did not land");
                    helper.assertTrue(usher.rousing(), "the struck warden did not begin to wake");
                    helper.assertTrue(winder.rousing(), "the cluster's Winder did not begin to wake");
                    helper.assertTrue(lamp.sleeping(), "a blow on one warden woke another that is no Winder");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "warden_cell_taken")
    public static void aChargedCellTakenWakesTheCluster(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        List<WardenEntity> cluster = Wardens.stand(ground.level(), ground.centre(), true);
        ServerPlayer player = ground.player(new Vec3(2.0, 0.0, 2.0));
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    helper.assertTrue(cluster.size() == 5, "the cluster stood " + cluster.size() + " wardens, not five");
                    helper.assertTrue(cluster.stream().allMatch(WardenEntity::sleeping), "a newly stood warden was not cold");
                    WardenWakes.opened(player);
                    helper.assertTrue(WardenWakes.closed(player) == 0, "closing a chest with nothing taken woke the hall");
                    ItemStack flat = new ItemStack(Automata.RESONANCE_CELL.get());
                    WardenWakes.opened(player);
                    player.getInventory().add(flat);
                    helper.assertTrue(WardenWakes.closed(player) == 0, "a flat cell taken woke the hall");
                    ItemStack cell = new ItemStack(Automata.RESONANCE_CELL.get());
                    Automata.setCharge(cell, 50);
                    WardenWakes.opened(player);
                    player.getInventory().add(cell);
                    helper.assertTrue(WardenWakes.charged(player) == 1, "it counted " + WardenWakes.charged(player) + " charged cells");
                    helper.assertTrue(WardenWakes.closed(player) == 5, "a charged cell taken did not wake the whole cluster");
                    helper.assertTrue(cluster.stream().allMatch(WardenEntity::rousing), "a warden of the cluster slept on");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "warden_winder")
    public static void winderWindsTheNearestSleeper(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity winder = ground.warden(Wardens.WINDER.get(), Vec3.ZERO, true);
        WardenEntity near = ground.warden(Wardens.USHER.get(), new Vec3(0.0, 0.0, 4.0), false);
        WardenEntity farther = ground.warden(Wardens.WATCHLAMP.get(), new Vec3(0.0, 0.0, -9.0), false);
        WinderWind wind = (WinderWind) winder.verb();
        int[] wound = {0};
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(wind.nearest() == near, "it did not choose the nearest sleeper");
                    wind.seek(near);
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (wind.winding()) wound[0]++;
                    wind.tick();
                    return wind.over();
                }, "it never finished winding"))
                .thenExecute(() -> {
                    helper.assertTrue(wound[0] >= LEAST_TELL, "its key turned only " + wound[0] + " ticks");
                    helper.assertTrue(near.rousing(), "the warden it wound did not begin to wake");
                    helper.assertTrue(farther.sleeping(), "it woke a warden it never reached");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "warden_winder_key")
    public static void winderRunsDownWhenItsKeyBreaks(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity winder = ground.warden(Wardens.WINDER.get(), Vec3.ZERO, true);
        WardenEntity sleeper = ground.warden(Wardens.USHER.get(), new Vec3(0.0, 0.0, 6.0), false);
        WinderWind wind = (WinderWind) winder.verb();
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    wind.seek(sleeper);
                    for (int i = 0; i < 5; i++) wind.tick();
                    helper.assertFalse(wind.over(), "it gave up unstruck");
                    winder.parts().shatter(WardenParts.KEY, false);
                    helper.assertTrue(winder.spent() && winder.isCold(), "its key broke and it did not run down");
                    wind.tick();
                    helper.assertTrue(wind.over(), "it went on winding with no key");
                    winder.wake();
                    helper.assertFalse(winder.rousing(), "a run-down Winder was woken again");
                    helper.assertTrue(wind.nearest() == sleeper && !winder.sleeping(), "a run-down Winder still counted as a sleeper");
                })
                .thenIdle(WinderWind.WIND + 20)
                .thenExecute(() -> helper.assertTrue(sleeper.sleeping(), "the warden it was running for woke anyway"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 500, batch = "warden_watchlamp")
    public static void watchlampCountStartsOverWhenStruckOrBlind(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity lamp = ground.warden(Wardens.WATCHLAMP.get(), Vec3.ZERO, true);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 8.0));
        WatchlampFix fix = (WatchlampFix) lamp.verb();
        float[] health = {0.0F};
        int[] fixed = {0};
        // A failed thenExecute fails the test but the sequence runs on through the same tick, and the last failure's
        // message is the one reported: the last count waits on this, so an earlier step's failure is not written over.
        boolean[] walled = {false};
        BlockPos wall = ground.centre().offset(0, 0, 4);
        java.util.function.Supplier<String> state = () -> " [count " + fix.count() + ", over " + fix.over()
                + "; lamp tick " + lamp.tickCount + ", health " + lamp.getHealth() + ", cold " + lamp.isCold()
                + ", still " + lamp.still() + ", lamp level " + lamp.parts().level(WardenParts.LAMP)
                + ", broken " + lamp.broken(WardenParts.LAMP) + ", sees its mark " + lamp.hasLineOfSight(prey)
                + ", eye " + lamp.getEyePosition() + "; prey alive " + prey.isAlive() + ", health " + prey.getHealth()
                + ", at " + prey.position() + ", level " + (prey.level() == lamp.level())
                + "; chunk ticking " + ground.level().isPositionEntityTicking(lamp.blockPosition())
                + ", test at " + helper.absolutePos(BlockPos.ZERO) + "]";
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    steel(prey);
                    health[0] = prey.getHealth();
                    fix.fix(prey);
                    for (int i = 0; i < 20; i++) fix.tick();
                    helper.assertTrue(fix.count() == 20, "its count stood at " + fix.count() + " after 20 ticks in plain sight");
                    helper.assertTrue(prey.getHealth() >= health[0], "it burned before its count was out");
                    // A blow that cracks the lamp and does not break it: two fifths of the lamp's own health, which is
                    // LAMP_SHARE of the Watchlamp's. The blow was a flat 8, sized for the 80 health it is made with; Exile
                    // Core's MobBudgets sets a hostile mob to its role's budget the tick after it joins (17.2 here in
                    // rerun pass 5), so the lamp had 4.3 and the 8 broke it outright: with its lens broken it cannot
                    // fix, and "behind a wall it gave up on tick 1" was the code doing as it should.
                    float blow = lamp.getMaxHealth() * LAMP_SHARE * 0.4F;
                    helper.assertTrue(lamp.parts().hurtAway(WardenParts.LAMP, lamp.damageSources().playerAttack(prey), blow),
                            "the blow on its lamp did not land (" + blow + " of max health " + lamp.getMaxHealth() + ")");
                    helper.assertTrue(!lamp.broken(WardenParts.LAMP) && lamp.parts().level(WardenParts.LAMP) > 0,
                            "a blow of " + blow + " should crack the lamp and not break it" + state.get());
                })
                .thenIdle(2) // the crack is seen on its next tick
                .thenExecute(() -> {
                    helper.assertTrue(fix.count() == 0 && !fix.over(),
                            "a blow on the lamp left its count at " + fix.count() + state.get());
                    for (int i = 0; i < 4; i++) ground.level().setBlock(wall.above(i), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    for (int i = 0; i < 10; i++) {
                        fix.tick();
                        helper.assertTrue(!fix.over(), "behind a wall it gave up on tick " + (i + 1) + " of 10" + state.get());
                    }
                    helper.assertTrue(fix.count() == 0 && !fix.over(), "it counted through a wall: " + fix.count() + state.get());
                    for (int i = 0; i < 4; i++) ground.level().setBlock(wall.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    walled[0] = true;
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (!walled[0]) return false; // an earlier step failed: its message stands
                    if (!fix.over()) fixed[0]++;
                    fix.tick();
                    return fix.over();
                }, "it never burned"))
                .thenExecute(() -> {
                    helper.assertTrue(fixed[0] >= WatchlampFix.FIX && fixed[0] >= LEAST_TELL, "its last count ran " + fixed[0] + " ticks" + state.get());
                    helper.assertTrue(prey.getHealth() < health[0], "its burn struck nobody");
                    helper.assertTrue(prey.getRemainingFireTicks() > 0, "its burn set nobody alight");
                    lamp.parts().shatter(WardenParts.LAMP, false);
                    fix.fix(prey);
                    fix.tick();
                    helper.assertTrue(fix.over(), "it fixed with a broken lens");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "warden_usher")
    public static void usherCarriesItsMarkOutWithoutABlow(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity usher = ground.warden(Wardens.USHER.get(), Vec3.ZERO, true);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 4.0));
        UsherEject eject = (UsherEject) usher.verb();
        Vec3 post = Vec3.atBottomCenterOf(ground.centre());
        float[] health = {0.0F};
        int[] rung = {0};
        boolean[] held = {false};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    health[0] = prey.getHealth();
                    helper.assertTrue(eject.inRoom(prey), "a player four blocks from its post was not in its room");
                    eject.ring(prey);
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (eject.ringing()) rung[0]++;
                    eject.tick();
                    if (eject.holding()) {
                        held[0] = true;
                        // A mock player has no client to move it: it goes where the Usher's pull sends it.
                        Vec3 to = prey.position().add(prey.getDeltaMovement());
                        prey.moveTo(to.x, to.y, to.z, prey.getYRot(), prey.getXRot());
                    }
                    return eject.over();
                }, "it never set its mark down"))
                .thenExecute(() -> {
                    helper.assertTrue(rung[0] >= LEAST_TELL, "its bell gave " + rung[0] + " ticks of warning");
                    helper.assertTrue(held[0], "it never took hold");
                    double out = Math.hypot(prey.getX() - post.x, prey.getZ() - post.z);
                    helper.assertTrue(out > UsherEject.ROOM - 1.0, "it set its mark down " + out + " blocks from its post, still in the room");
                    helper.assertTrue(prey.getHealth() >= health[0], "the Usher struck its mark");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "warden_usher_arm")
    public static void usherLetsGoWhenItsArmIsStruck(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity usher = ground.warden(Wardens.USHER.get(), Vec3.ZERO, true);
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 4.0));
        UsherEject eject = (UsherEject) usher.verb();
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> eject.ring(prey))
                .thenWaitUntil(drive(helper, () -> {
                    eject.tick();
                    return eject.holding() || eject.over();
                }, "it never took hold"))
                .thenExecute(() -> {
                    helper.assertTrue(eject.holding(), "it gave up before it took hold");
                    helper.assertTrue(usher.parts().hurtAway(WardenParts.ARM, usher.damageSources().playerAttack(prey), 10.0F),
                            "the blow on its arm did not land");
                })
                .thenIdle(2) // the crack is seen on its next tick
                .thenExecute(() -> {
                    helper.assertTrue(eject.over(), "a blow on its arm did not make it let go");
                    usher.parts().shatter(WardenParts.ARM, false);
                    eject.ring(prey);
                    eject.tick();
                    helper.assertTrue(eject.over(), "it reached for its mark with a broken arm");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "warden_doorward")
    public static void doorwardTurnsBlowsAndSlamsOnlyBeforeIt(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity ward = ground.warden(Wardens.DOORWARD.get(), Vec3.ZERO, true);
        ServerPlayer front = ground.player(new Vec3(0.0, 0.0, 3.0)), behind = ground.player(new Vec3(0.0, 0.0, -3.0));
        DoorwardBar bar = (DoorwardBar) ward.verb();
        float[] health = {0.0F, 0.0F, 0.0F};
        int[] shut = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    ward.setYRot(0.0F); // facing +z, at the player in front
                    ward.setYBodyRot(0.0F);
                    steel(front);
                    health[0] = ward.getHealth();
                    health[1] = front.getHealth();
                    health[2] = behind.getHealth();
                    helper.assertTrue(ward.turns(ward.damageSources().playerAttack(front)), "its plates did not cover its front");
                    helper.assertFalse(ward.turns(ward.damageSources().playerAttack(behind)), "its plates covered its back");
                    ward.hurt(ward.damageSources().playerAttack(front), 20.0F);
                    float taken = health[0] - ward.getHealth();
                    helper.assertTrue(taken <= 20.0F * WardenParts.PLATE_LETS + 0.01F, "a blow of 20 on its plates took " + taken);
                    bar.brace();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (bar.grinding()) shut[0]++;
                    ward.setYRot(0.0F);
                    ward.setYBodyRot(0.0F);
                    bar.tick();
                    return bar.over();
                }, "its slam never fell"))
                .thenExecute(() -> {
                    helper.assertTrue(shut[0] >= LEAST_TELL, "its plates ground " + shut[0] + " ticks");
                    helper.assertTrue(front.getHealth() < health[1], "its slam missed whoever stood before it");
                    helper.assertTrue(behind.getHealth() >= health[2], "its slam struck whoever stood behind it");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "warden_doorward_cell")
    public static void doorwardGoesColdForGoodWhenItsCellIsPulled(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        WardenEntity ward = ground.warden(Wardens.DOORWARD.get(), Vec3.ZERO, true);
        WardenEntity broken = ground.warden(Wardens.DOORWARD.get(), new Vec3(8.0, 0.0, 0.0), true);
        ServerPlayer front = ground.player(new Vec3(0.0, 0.0, 3.0)), behind = ground.player(new Vec3(0.0, 0.0, -3.0));
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    ward.setYRot(0.0F);
                    ward.setYBodyRot(0.0F);
                    helper.assertFalse(WardenWakes.pull(ward, front), "its cell came out from the front");
                    helper.assertFalse(ward.isCold(), "a failed pull turned it cold");
                    helper.assertTrue(WardenWakes.pull(ward, behind), "its cell did not come out from behind");
                    helper.assertTrue(ward.isCold() && ward.spent(), "with its cell pulled it was not cold for good");
                    helper.assertTrue(behind.getInventory().countItem(Automata.RESONANCE_CELL.get()) == 1, "the cell did not reach the hand that pulled it");
                    helper.assertFalse(WardenWakes.pull(ward, behind), "it gave a second cell");
                    ward.wake();
                    helper.assertFalse(ward.rousing(), "a Doorward with no cell was woken");
                    helper.assertTrue(WardenWakes.rouse(ground.level(), ward.position(), 2.0, false) == 0, "a waking counted a spent warden");
                    broken.parts().shatter(WardenParts.CELL, false);
                    helper.assertTrue(broken.isCold() && broken.spent(), "with its cell broken it was not cold for good");
                })
                .thenSucceed();
    }

    /** Resistance II for the test's length, so a bruiser's whole blow does not kill a twenty-point mock player on Hard. */
    private static void steel(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 1, false, false));
    }

    /** A wait that runs {@code step} each tick until it says it is done. */
    private static Runnable drive(GameTestHelper helper, BooleanSupplier step, String never) {
        return () -> helper.assertTrue(step.getAsBoolean(), never);
    }

    /** A flat stone ground 14 blocks round the test's centre, its chunks held; wardens and mock players on it. */
    private record Ground(GameTestHelper helper, ServerLevel level, BlockPos centre, AABB around) {
        static final int RADIUS = 14;
        /** How far over the floor the air is opened: past the tallest warden. */
        static final int CLEAR = 6;

        static Ground lay(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 1);
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, -1, RADIUS))) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // The runner walls a template in barriers and roofs it, and earlier tests' blocks are never cleared: the
            // air over the floor is opened, as the wild fauna's ground does (a warden put on the centre would stand
            // inside a barrier and smother).
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, 0, -RADIUS), centre.offset(RADIUS, CLEAR, RADIUS))) {
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            Vec3 at = Vec3.atBottomCenterOf(centre);
            AABB around = new AABB(at, at).inflate(32.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(WardenEntity.class, around).forEach(Entity::discard);
                // The floor, and whatever a test stood on it or let into it (a wall, a redstone block).
                for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, CLEAR, RADIUS))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                hold.release();
            });
            return new Ground(helper, level, centre.immutable(), around);
        }

        /** A warden of {@code type} {@code off} the centre, facing +z, its own goals stilled; cold, or {@code awake}. */
        WardenEntity warden(EntityType<WardenEntity> type, Vec3 off, boolean awake) {
            WardenEntity warden = type.create(level);
            helper.assertTrue(warden != null, "no " + type + " made");
            Vec3 at = Vec3.atBottomCenterOf(centre).add(off);
            warden.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(warden);
            warden.quietForTest();
            if (awake) warden.wakeNow();
            return warden;
        }

        /**
         * A survival player {@code off} the centre, logged out when the test ends: one of {@link MockPlayers}', a made
         * character who is not in creative (vanilla's mock player reads as creative whatever its game mode, so every
         * verb that passes creative players over would miss it).
         */
        ServerPlayer player(Vec3 off) {
            ServerPlayer player = MockPlayers.join(helper, "prey");
            Vec3 at = Vec3.atBottomCenterOf(centre).add(off);
            player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            TestEnd.then(helper, () -> MockPlayers.leave(player));
            return player;
        }
    }
}
