package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Gale Orrery's ring segments (#1991, {@link OrreryRings}): each gimbal segment and track quarter is a hitbox of its
 * own and breaks alone, a gap in the gimbal is still air in line with it, a gap in a track derails its planet, and
 * the gimbal's hoop turns in the ring that carries it (#2043).
 *
 * <p>Each test is a batch of its own: a test that passes discards every entity within a block of its small "empty"
 * structure, and the Orrery is big enough to reach into its neighbours'. Each spawns the Orrery only once every chunk
 * round it ticks entities ({@link Arena#whenLoaded}: the 1-block template forces only its own chunk, so in a run whose
 * origin falls near a chunk's edge the Orrery stood in an unforced chunk and never posed, #2090), then waits for its
 * first tick, which builds its hitboxes and poses.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrreryRingsGameTest {
    private OrreryRingsGameTest() {
    }

    /** How far round the Orrery its rings and loose planets reach, in blocks, for the chunks forced under it. */
    private static final int SPAN = 10;

    /** The Orrery at (3, 2, 3) for {@code body}, once every chunk within its span of it ticks entities. */
    private static void orrery(GameTestHelper helper, Consumer<GaleOrreryEntity> body) {
        Arena.whenLoaded(helper, new BlockPos(3 - SPAN, 0, 3 - SPAN), new BlockPos(3 + SPAN, 0, 3 + SPAN),
                () -> body.accept(helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 2, 3))));
    }

    private static Set<String> hitboxBones(GaleOrreryEntity orrery) {
        return orrery.parts().hitboxes().stream().map(BossPartEntity::bone).collect(Collectors.toSet());
    }

    @GameTest(template = "empty", timeoutTicks = 140, batch = "orrery_rings_parts")
    public static void everySegmentIsItsOwnPart(GameTestHelper helper) {
        orrery(helper, orrery -> everySegmentIsItsOwnPartWith(helper, orrery));
    }

    private static void everySegmentIsItsOwnPartWith(GameTestHelper helper, GaleOrreryEntity orrery) {
        helper.startSequence().thenWaitUntil(() -> {
            Set<String> bones = hitboxBones(orrery);
            helper.assertTrue(bones.containsAll(OrreryRings.ALL), "ring segments without a hitbox: "
                    + OrreryRings.ALL.stream().filter(b -> !bones.contains(b)).toList());
        }).thenExecute(() -> {
            orrery.parts().shatter("gimbal_3", true);
            orrery.parts().shatter("orbit_b_1", true);
            List<String> broken = OrreryRings.ALL.stream().filter(orrery.parts()::broken).toList();
            helper.assertTrue(broken.equals(List.of("gimbal_3", "orbit_b_1")), "broken together: " + broken);
        }).thenExecuteAfter(2, () -> {
            Set<String> bones = hitboxBones(orrery);
            helper.assertFalse(bones.contains("gimbal_3"), "a broken gimbal segment keeps its hitbox");
            helper.assertTrue(bones.contains("gimbal_2") && bones.contains("gimbal_4"), "its neighbours lost theirs");
            orrery.discard();
        }).thenSucceed();
    }

    /** Seen from above, the bearing (degrees) of {@code bone} from the Orrery, {@code ahead} ticks from now. */
    private static double bearing(GaleOrreryEntity orrery, String bone, int ahead) {
        Vec3 at = OrreryRings.at(orrery, bone, ahead);
        return Math.toDegrees(Math.atan2(at.z - orrery.getZ(), at.x - orrery.getX()));
    }

    /**
     * The gimbal's hoop turns through its pins (#2043): over six seconds a segment moves round the gale ring that carries
     * it by about a quarter turn, where a hoop that only rocked would keep within a few degrees of the same slab.
     */
    @GameTest(template = "empty", timeoutTicks = 140, batch = "orrery_rings_turn")
    public static void gimbalHoopTurnsInTheRing(GameTestHelper helper) {
        orrery(helper, orrery -> gimbalHoopTurnsInTheRingWith(helper, orrery));
    }

    private static void gimbalHoopTurnsInTheRingWith(GameTestHelper helper, GaleOrreryEntity orrery) {
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(OrreryRings.at(orrery, "gimbal_0", 0) != null,
                "no pose for the gimbal segment")).thenExecute(() -> {
            double now = bearing(orrery, "gimbal_0", 0) - bearing(orrery, "segment_0", 0);
            double later = bearing(orrery, "gimbal_0", 120) - bearing(orrery, "segment_0", 120);
            double moved = Math.abs(net.minecraft.util.Mth.wrapDegrees(later - now));
            helper.assertTrue(moved > 45.0 && moved < 135.0, "the hoop moved " + moved + " degrees round its ring in 6 s");
            orrery.discard();
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 140, batch = "orrery_rings_calm")
    public static void gimbalGapIsStillAir(GameTestHelper helper) {
        orrery(helper, orrery -> gimbalGapIsStillAirWith(helper, orrery));
    }

    private static void gimbalGapIsStillAirWith(GameTestHelper helper, GaleOrreryEntity orrery) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(OrreryRings.at(orrery, "gimbal_0", 0) != null,
                "no pose for the gimbal segment")).thenExecute(() -> {
            orrery.parts().shatter("gimbal_0", true);
            Vec3 gap = OrreryRings.at(orrery, "gimbal_0", 0);
            Vec3 way = new Vec3(gap.x - orrery.getX(), 0.0, gap.z - orrery.getZ()).normalize();
            player.setPos(orrery.position().add(way.scale(8.0)).add(0.0, -6.0, 0.0));
            helper.assertTrue(OrreryRings.inCalm(orrery, player, 0), "in line with the gap but not in still air");
            player.setPos(orrery.position().subtract(way.scale(8.0)));
            helper.assertFalse(OrreryRings.inCalm(orrery, player, 0), "still air on the far side from the gap");
            player.setPos(orrery.position().add(way.yRot((float) Math.PI / 2.0F).scale(8.0)));
            helper.assertFalse(OrreryRings.inCalm(orrery, player, 0), "still air a quarter turn from the gap");
            orrery.discard();
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 140, batch = "orrery_rings_derail")
    public static void trackGapDerailsItsPlanet(GameTestHelper helper) {
        orrery(helper, orrery -> trackGapDerailsItsPlanetWith(helper, orrery));
    }

    private static void trackGapDerailsItsPlanetWith(GameTestHelper helper, GaleOrreryEntity orrery) {
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(OrreryRings.at(orrery, "planet_a", 0) != null,
                "no pose for planet A")).thenExecute(() -> {
            orrery.derail(helper.getLevel());
            helper.assertFalse(orrery.parts().broken("planet_a"), "a planet derailed off a whole track");
            for (String quarter : OrreryRings.TRACKS.get(0)) orrery.parts().shatter(quarter, true);
            orrery.derail(helper.getLevel()); // A's track is all gap, so wherever A rides it runs onto one
            helper.assertTrue(orrery.parts().broken("planet_a"), "planet A stayed on its arm over a broken track");
            helper.assertFalse(orrery.parts().broken("planet_b"), "planet B came off with A's track");
            List<OrreryPlanetEntity> loose = helper.getLevel().getEntitiesOfClass(OrreryPlanetEntity.class,
                    orrery.getBoundingBox().inflate(16.0), p -> p.look() == 0);
            helper.assertTrue(loose.size() == 1, "planet A flew loose " + loose.size() + " times");
            loose.forEach(OrreryPlanetEntity::discard);
            orrery.discard();
        }).thenSucceed();
    }
}
