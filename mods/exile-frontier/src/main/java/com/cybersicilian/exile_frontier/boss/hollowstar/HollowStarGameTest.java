package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Hollow Star's hoard (docs/bosses/20-hollow-star.md § Build plan; #3200): a star carried to the Homeward Ring
 * lowers the bar a fortieth, one it takes back regrows its plate, the Underdraw lifts a faller back to the Landing,
 * and an empty arena reseals it whole. Each test hangs a Star in the air with its ground switched off
 * ({@link DarkRealmArena#off}), so nothing is laid beside the other tests; its players are never ticked, so they
 * stand where they are put.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HollowStarGameTest {
    private HollowStarGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hollow_delivery")
    public static void deliveredStarLowersTheBar(GameTestHelper helper) {
        Field field = Field.open(helper);
        HollowStarEntity star = field.star();
        HoardStarEntity[] loose = new HoardStarEntity[1];
        TestPlayers.TestPlayer[] carrier = new TestPlayers.TestPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(field.awake(), "the Star never woke"))
                .thenExecute(() -> {
                    star.arena().start();
                    loose[0] = star.hoard().freeForTest(field.level());
                })
                .thenWaitUntil(() -> helper.assertTrue(loose[0].state() == HoardStarEntity.State.HANG, "the star never hung"))
                .thenExecute(() -> carrier[0] = TestPlayers.spawn(helper, loose[0].position().add(0.0, -1.0, 0.0), "hollow_carrier"))
                .thenWaitUntil(() -> helper.assertTrue(star.hoard().laden(carrier[0]), "the star was never taken up"))
                .thenExecute(() -> {
                    Vec3 ring = star.landing();
                    carrier[0].moveTo(ring.x, ring.y, ring.z, 0.0F, 0.0F);
                })
                .thenWaitUntil(() -> helper.assertTrue(star.hoard().delivered() == 1, "the star never went home"))
                .thenWaitUntil(() -> helper.assertTrue(
                        Math.abs(star.getHealth() - star.getMaxHealth() * 39.0F / 40.0F) < 0.5F,
                        "one star home, yet the bar reads " + star.getHealth() + " of " + star.getMaxHealth()))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "hollow_taken_back")
    public static void takenBackStarRegrowsItsPlate(GameTestHelper helper) {
        Field field = Field.open(helper);
        HollowStarEntity star = field.star();
        String[] plate = new String[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(field.awake(), "the Star never woke"))
                .thenExecute(() -> {
                    star.arena().start();
                    plate[0] = star.awake().plate(0);
                    star.hoard().freeForTest(field.level());
                    helper.assertTrue(star.gone(plate[0]), "the freed star's plate still stands");
                })
                .thenWaitUntil(() -> helper.assertTrue(star.hoard().takenBack() == 1, "it never took its star back"))
                .thenExecute(() -> {
                    helper.assertFalse(star.gone(plate[0]), "the star went back, yet its plate never regrew");
                    helper.assertTrue(star.hoard().delivered() == 0, "a star taken back counted as delivered");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "hollow_underdraw")
    public static void underdrawLiftsAFallerToTheLanding(GameTestHelper helper) {
        Field field = Field.open(helper);
        HollowStarEntity star = field.star();
        TestPlayers.TestPlayer[] faller = new TestPlayers.TestPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(field.awake(), "the Star never woke"))
                .thenExecute(() -> {
                    Vec3 l = star.landing();
                    faller[0] = TestPlayers.spawn(helper, new Vec3(l.x + 20.0, l.y - HollowDraw.UNDER - 6.0, l.z + 20.0), "hollow_faller");
                })
                .thenWaitUntil(() -> helper.assertTrue(faller[0].lastTeleport != null, "the Underdraw never lifted the faller"))
                .thenExecute(() -> {
                    Vec3 l = star.landing(), to = faller[0].lastTeleport.to();
                    helper.assertTrue(Math.abs(to.x - l.x) < 1.0 && Math.abs(to.z - l.z) < 1.0 && to.y >= l.y,
                            "the faller was set down at " + to + ", not on the Landing at " + l);
                    helper.assertFalse(faller[0].hits.isEmpty(), "the Underdraw cost the faller nothing");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "hollow_reseal")
    public static void emptyArenaResealsItWhole(GameTestHelper helper) {
        Field field = Field.open(helper);
        HollowStarEntity star = field.star();
        String[] plate = new String[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(field.awake(), "the Star never woke"))
                .thenExecute(() -> {
                    star.arena().start();
                    plate[0] = star.awake().plate(0);
                    star.hoard().freeForTest(field.level());
                    helper.assertTrue(star.gone(plate[0]), "the freed star's plate still stands");
                    star.aloneForTest(HollowStarEntity.RESEAL - 5);
                })
                .thenWaitUntil(() -> helper.assertFalse(star.gone(plate[0]), "it never resealed"))
                .thenExecute(() -> {
                    helper.assertFalse(star.arena().started(), "resealed, yet the fight still runs");
                    helper.assertTrue(star.phase() == 1, "resealed in phase " + star.phase());
                    helper.assertTrue(star.hoard().loose() == 0, "resealed with a star still loose");
                    helper.assertTrue(star.getHealth() >= star.getMaxHealth() - 0.5F, "resealed, yet not whole");
                })
                .thenSucceed();
    }

    /** A Star hung 40 blocks over the test, its ground off, with every chunk of its arena held until the test ends. */
    private record Field(GameTestHelper helper, ServerLevel level, HollowStarEntity star) {
        static Field open(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1)).above(40);
            Vec3 pos = Vec3.atBottomCenterOf(at);
            // The Landing lies 68 blocks north of the Star: hold the chunks round the halfway point.
            ChunkHold.around(level, new ChunkPos(at.north(34)), 6).untilEnd(helper);
            HollowStarEntity star = FrontierRegistries.HOLLOW_STAR.get().create(level);
            helper.assertTrue(star != null, "no Hollow Star made");
            star.arena().off();
            star.moveTo(pos.x, pos.y, pos.z, HollowStarEntity.YAW, 0.0F);
            level.addFreshEntity(star);
            AABB around = new AABB(pos, pos).inflate(140.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(HollowStarEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(HoardStarEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(HollowMoteEntity.class, around).forEach(Entity::discard);
            });
            return new Field(helper, level, star);
        }

        /** Its first server step has run: it knows where it stands, and no reveal holds it. */
        boolean awake() {
            return star.tickCount > 5 && !star.revealing();
        }
    }
}
