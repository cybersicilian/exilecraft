package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.Set;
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
 * own and breaks alone, a gap in the gimbal is still air in line with it, and a gap in a track derails its planet.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrreryRingsGameTest {
    private OrreryRingsGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "orrery_rings")
    public static void everySegmentIsItsOwnPart(GameTestHelper helper) {
        GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 2, 3));
        // A sequence, not two runAtTickTime calls: a test that starts late runs those in one tick, in either order.
        helper.startSequence().thenExecuteAfter(3, () -> {
            Set<String> bones = orrery.parts().hitboxes().stream().map(BossPartEntity::bone).collect(Collectors.toSet());
            helper.assertTrue(bones.containsAll(OrreryRings.ALL), "ring segments without a hitbox: "
                    + OrreryRings.ALL.stream().filter(b -> !bones.contains(b)).toList());
            orrery.parts().shatter("gimbal_3", true);
            orrery.parts().shatter("orbit_b_1", true);
            List<String> broken = OrreryRings.ALL.stream().filter(orrery.parts()::broken).toList();
            helper.assertTrue(broken.equals(List.of("gimbal_3", "orbit_b_1")), "broken together: " + broken);
        }).thenExecuteAfter(2, () -> {
            Set<String> bones = orrery.parts().hitboxes().stream().map(BossPartEntity::bone).collect(Collectors.toSet());
            helper.assertFalse(bones.contains("gimbal_3"), "a broken gimbal segment keeps its hitbox");
            helper.assertTrue(bones.contains("gimbal_2") && bones.contains("gimbal_4"), "its neighbours lost theirs");
            orrery.discard();
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "orrery_rings")
    public static void gimbalGapIsStillAir(GameTestHelper helper) {
        GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 2, 3));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.runAtTickTime(3, () -> {
            orrery.parts().shatter("gimbal_0", true);
            Vec3 gap = OrreryRings.at(orrery, "gimbal_0", 0);
            helper.assertTrue(gap != null, "no pose for the gimbal segment");
            Vec3 way = new Vec3(gap.x - orrery.getX(), 0.0, gap.z - orrery.getZ()).normalize();
            player.setPos(orrery.position().add(way.scale(8.0)).add(0.0, -6.0, 0.0));
            helper.assertTrue(OrreryRings.inCalm(orrery, player, 0), "in line with the gap but not in still air");
            player.setPos(orrery.position().subtract(way.scale(8.0)));
            helper.assertFalse(OrreryRings.inCalm(orrery, player, 0), "still air on the far side from the gap");
            player.setPos(orrery.position().add(way.yRot((float) Math.PI / 2.0F).scale(8.0)));
            helper.assertFalse(OrreryRings.inCalm(orrery, player, 0), "still air a quarter turn from the gap");
            orrery.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "orrery_rings")
    public static void trackGapDerailsItsPlanet(GameTestHelper helper) {
        GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 2, 3));
        helper.runAtTickTime(3, () -> {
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
            helper.succeed();
        });
    }
}
