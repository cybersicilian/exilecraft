package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Moon fauna's verbs (#2654), one test each, headless: each beast's own goals are stilled and its verb driven tick
 * by tick against a survival mock player. The Dustskipper's tell lasts its crouch and it lands on its mark, striking;
 * the Shardskipper lands short and blinds; the Moonram's charge butts and launches; the Ringhorn's stamp lifts whoever
 * is in its ring into a slow fall and leaves whoever is outside it alone. Slice 2: the Airleech hums, latches and
 * drinks its host's breath until struck off; the Tidewraith gathers, then pulls; the Mare Lurker, untouchable under
 * the dust, trembles under a still player and bursts up through the ring.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MoonFaunaGameTest {
    private MoonFaunaGameTest() {
    }

    /** The rung's least tell for a mob's heavy blow, in ticks. */
    private static final int LEAST_TELL = 15;
    /** A newly placed player can't be hurt for 60 ticks (ServerPlayer's spawn grace); the verbs start after it. */
    private static final int SPAWN_GRACE = 61;

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_dustskipper")
    public static void dustskipperPouncesOnItsMark(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        SkipperEntity skipper = ground.beast(MoonFauna.DUSTSKIPPER.get());
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 8.0));
        float health = prey.getHealth();
        SkipperPounce pounce = skipper.pounce();
        int[] crouched = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> pounce.aim(prey.position()))
                .thenWaitUntil(drive(helper, () -> {
                    if (pounce.crouching()) crouched[0]++;
                    pounce.tick();
                    return pounce.done();
                }, "it never landed"))
                .thenExecute(() -> {
                    helper.assertTrue(crouched[0] >= LEAST_TELL, "its crouch lasted " + crouched[0] + " ticks");
                    Vec3 mark = pounce.mark() == null ? prey.position() : pounce.mark();
                    double off = Math.hypot(skipper.getX() - mark.x, skipper.getZ() - mark.z);
                    helper.assertTrue(off < 2.0, "it landed " + off + " from its mark");
                    helper.assertTrue(prey.getHealth() < health, "its landing struck nobody");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_shardskipper")
    public static void shardskipperBlindsFromShort(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        SkipperEntity skipper = ground.beast(MoonFauna.SHARDSKIPPER.get());
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 7.0));
        SkipperPounce pounce = skipper.pounce();
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> pounce.aim(prey.position()))
                .thenWaitUntil(drive(helper, () -> {
                    pounce.tick();
                    return pounce.done();
                }, "it never landed"))
                .thenExecute(() -> {
                    double gap = skipper.position().distanceTo(prey.position());
                    helper.assertTrue(gap > 1.5, "it landed on its prey (" + gap + "), not short");
                    helper.assertTrue(prey.hasEffect(MobEffects.BLINDNESS), "its cloud did not blind the prey " + gap + " away");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_moonram")
    public static void moonramChargeLaunches(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        RamEntity ram = ground.beast(MoonFauna.MOONRAM.get());
        ServerPlayer prey = ground.player(new Vec3(0.0, 0.0, 6.0));
        float health = prey.getHealth();
        RamCharge charge = (RamCharge) ram.verb();
        int[] lowered = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> charge.aim(prey.position()))
                .thenWaitUntil(drive(helper, () -> {
                    if (charge.lowered()) lowered[0]++;
                    charge.tick();
                    return charge.over();
                }, "its charge never ended"))
                .thenExecute(() -> {
                    helper.assertTrue(lowered[0] >= RamCharge.LOWER, "its head was down " + lowered[0] + " ticks");
                    helper.assertTrue(prey.getHealth() < health, "its charge never met its prey");
                    Vec3 v = prey.getDeltaMovement();
                    double thrown = Math.hypot(v.x, v.z);
                    helper.assertTrue(thrown > 1.5, "its butt threw the prey at " + thrown + " a tick, an ordinary blow");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_ringhorn")
    public static void ringhornStampLifts(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        RamEntity ram = ground.beast(MoonFauna.RINGHORN.get());
        ServerPlayer inside = ground.player(new Vec3(4.0, 0.0, 0.0)), outside = ground.player(new Vec3(-9.0, 0.0, 0.0));
        float health = inside.getHealth(), spared = outside.getHealth();
        RamStamp stamp = (RamStamp) ram.verb();
        int[] reared = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(stamp::rear)
                .thenWaitUntil(drive(helper, () -> {
                    if (stamp.rearing()) reared[0]++;
                    stamp.tick();
                    return !stamp.rearing();
                }, "it never stamped"))
                .thenExecute(() -> {
                    helper.assertTrue(reared[0] >= RamStamp.REAR, "it reared " + reared[0] + " ticks");
                    helper.assertTrue(inside.getHealth() < health, "the stamp missed the player in its ring");
                    helper.assertTrue(inside.hasEffect(MobEffects.SLOW_FALLING), "the stamp did not set its prey floating");
                    helper.assertTrue(inside.getDeltaMovement().y > 0.5, "the stamp did not lift its prey");
                    helper.assertTrue(outside.getHealth() == spared, "the stamp reached past its ring");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_airleech")
    public static void airleechDrinksUntilStruck(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        DrifterEntity leech = ground.beast(MoonFauna.AIRLEECH.get());
        ServerPlayer host = ground.player(new Vec3(2.0, 0.0, 0.0));
        DrifterLatch latch = (DrifterLatch) leech.verb();
        int[] hummed = {0};
        int[] air = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    leech.setTarget(host);
                    air[0] = host.getAirSupply();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (latch.humming()) hummed[0]++;
                    latch.tick();
                    return latch.latched();
                }, "it never latched on"))
                .thenWaitUntil(drive(helper, () -> {
                    latch.tick();
                    return host.getAirSupply() < air[0];
                }, "it latched but drank nothing"))
                .thenExecute(() -> {
                    helper.assertTrue(hummed[0] >= LEAST_TELL, "it hummed " + hummed[0] + " ticks before latching");
                    helper.assertTrue(air[0] - host.getAirSupply() >= DrifterLatch.BREATH, "a sip took less than a breath");
                    helper.assertTrue(leech.hurt(leech.damageSources().generic(), 1.0F), "the blow on it did not land");
                    helper.assertFalse(latch.latched(), "a blow did not knock it off");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_tidewraith")
    public static void tidewraithGathersThenPulls(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        DrifterEntity wraith = ground.beast(MoonFauna.TIDEWRAITH.get());
        ServerPlayer prey = ground.player(new Vec3(3.5, 0.0, 0.0));
        DrifterPull pull = (DrifterPull) wraith.verb();
        int[] gathered = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    wraith.setTarget(prey);
                    prey.setDeltaMovement(Vec3.ZERO);
                    pull.gather();
                })
                .thenWaitUntil(drive(helper, () -> {
                    if (pull.gathering()) gathered[0]++;
                    pull.tick();
                    return pull.pulling() && prey.getDeltaMovement().lengthSqr() > 1.0E-4;
                }, "it never pulled"))
                .thenExecute(() -> {
                    helper.assertTrue(gathered[0] >= DrifterPull.GATHER, "it gathered " + gathered[0] + " ticks");
                    Vec3 toward = wraith.position().subtract(prey.position()).multiply(1.0, 0.0, 1.0);
                    helper.assertTrue(prey.getDeltaMovement().dot(toward) > 0.0, "the pull drew its prey away from it");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "moon_mare_lurker")
    public static void mareLurkerBurstsUnderTheStill(GameTestHelper helper) {
        Ground ground = Ground.lay(helper);
        ServerPlayer prey = ground.player(new Vec3(3.0, 0.0, 0.0));
        float[] health = {0.0F};
        int[] trembled = {0};
        LurkerEntity[] lurker = {null};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> {
                    health[0] = prey.getHealth();
                    lurker[0] = ground.beast(MoonFauna.MARE_LURKER.get());
                    helper.assertTrue(lurker[0].buried(), "it rose unburied");
                    helper.assertFalse(lurker[0].hurt(lurker[0].damageSources().generic(), 5.0F), "buried, it took a blow");
                })
                .thenWaitUntil(() -> {
                    if (lurker[0].ambush().trembling()) trembled[0]++;
                    helper.assertTrue(lurker[0].ambush().up(), "it never burst up under the still player");
                })
                .thenExecute(() -> {
                    helper.assertTrue(trembled[0] >= LurkerAmbush.TREMBLE - 1, "the ring trembled " + trembled[0] + " ticks");
                    helper.assertFalse(lurker[0].buried(), "it burst but stayed buried");
                    helper.assertTrue(prey.getHealth() < health[0], "its burst missed the still player");
                    helper.assertTrue(prey.getDeltaMovement().y > 0.5, "its burst did not toss the player");
                })
                .thenSucceed();
    }

    /** A wait that runs {@code step} each tick until it says it is done. */
    private static Runnable drive(GameTestHelper helper, BooleanSupplier step, String never) {
        return () -> helper.assertTrue(step.getAsBoolean(), never);
    }

    /** A flat stone ground 14 blocks round the test's centre, its chunks held; beasts and mock players on it. */
    private record Ground(GameTestHelper helper, ServerLevel level, BlockPos centre, AABB around) {
        static final int RADIUS = 14;
        /** How far over the floor the air is opened: past the highest a kite hangs or a skink clings. */
        static final int CLEAR = 14;

        static Ground lay(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 1);
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, -1, RADIUS))) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // The runner walls a template in barriers one block out and roofs it: on this 1-block template the roof is
            // the 3 x 3 at the centre's own height, so a beast put on the centre stood inside a barrier and smothered
            // (a blow every ten ticks: the Mender stopped mending, the Gloom Skink swallowed its tongue) and a hive
            // cell there was sealed. Earlier tests' blocks are never cleared either. So the air over the floor is opened.
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, 0, -RADIUS), centre.offset(RADIUS, CLEAR, RADIUS))) {
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            Vec3 at = Vec3.atBottomCenterOf(centre);
            AABB around = new AABB(at, at).inflate(32.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(MoonBeast.class, around).forEach(Entity::discard);
                for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, -1, RADIUS))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                hold.release();
            });
            return new Ground(helper, level, centre.immutable(), around);
        }

        /** A beast of {@code type} on the centre, its own goals stilled. */
        <T extends MoonBeast> T beast(EntityType<T> type) {
            T beast = type.create(level);
            helper.assertTrue(beast != null, "no " + type + " made");
            Vec3 at = Vec3.atBottomCenterOf(centre);
            beast.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(beast);
            beast.quietForTest();
            return beast;
        }

        /**
         * A survival player {@code off} the centre, logged out when the test ends: one of {@link MockPlayers}', a made
         * character who is not in creative. Vanilla's mock player reads as creative whatever its game mode, so every
         * verb that passes creative players over missed it, and as a body still in the creation pod it took no harm.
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
