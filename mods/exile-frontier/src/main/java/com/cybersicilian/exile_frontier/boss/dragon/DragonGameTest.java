package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Ender Dragon rework's rules (docs/bosses/11-ender-dragon.md § GameTests; #2295): the haul meter (two chains
 * fill it, one stops at half, a lone player's one chain fills it, a Thrash takes 25 from a held crank and 8 from a
 * loose one), the footprint that is the hitbox, and the layer on vanilla's dragon (it flies in the Seal's phase, a
 * hit on the coiled dragon wakes it without hurting it, and it takes nothing while it wakes).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DragonGameTest {
    private DragonGameTest() {
    }

    @GameTest(template = "empty", batch = "dragon")
    public static void twoChainsFillTheHaulAndOneStopsAtHalf(GameTestHelper helper) {
        Haul one = new Haul();
        for (int i = 0; i < 400; i++) helper.assertTrue(!one.crank(2, 1, false, 100), "one chain brought it down");
        helper.assertTrue(one.value() == 50.0F, "one chain did not stop at 50");
        Haul two = new Haul();
        int ticks = 0;
        while (!two.crank(2, 2, false, 100)) ticks++;
        helper.assertTrue(ticks == 99, "two chains and a hand on each did not fill it in 100 ticks");
        Haul alone = new Haul();
        boolean down = false;
        for (int i = 0; i < 130 && !down; i++) down = alone.crank(1, 1, true, 100);
        helper.assertTrue(down, "a lone player's one chain did not ground it");
        helper.assertTrue(!new Haul().crank(4, 0, false, 100), "it was hauled with no chain on it");
        helper.assertTrue(Haul.target(4, 1) == 100 && Haul.target(8, 2) == 160 && Haul.target(4, 3) == 140, "the haul's targets are wrong");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "dragon")
    public static void aThrashTakesMoreFromAHeldCrank(GameTestHelper helper) {
        Haul haul = new Haul();
        haul.set(60.0F);
        haul.thrash(true);
        helper.assertTrue(haul.value() == 35.0F, "a held crank did not lose 25");
        haul.thrash(false);
        helper.assertTrue(haul.value() == 27.0F, "a released crank did not lose 8");
        haul.thrash(true);
        haul.thrash(true);
        helper.assertTrue(haul.value() == 0.0F, "the haul went under nothing");
        helper.succeed();
    }

    /**
     * The winch is 3 by 3 and 3 tall with a shaft into its drum's back face (Ian, 2026-12-13, #3485; not compiled or
     * run): a turning shaft is one of a winch's two hands and never a third, the crank faces the portal, the drum runs
     * through to the back, the launcher is on top, and the shaft stands against the back face's middle.
     */
    @GameTest(template = "empty", batch = "dragon")
    public static void aWinchIsThreeCoursesAndAShaftIsOneOfItsTwoHands(GameTestHelper helper) {
        helper.assertTrue(Haul.hands(0, true) == 1 && Haul.hands(1, true) == 2 && Haul.hands(2, true) == 2 && Haul.hands(3, false) == 2
                && Haul.hands(0, false) == 0, "a shaft is not one cranker of two");
        DragonSeal.Winch w = new DragonSeal.Winch();
        w.pos = new net.minecraft.core.BlockPos(10, 60, -38);
        w.inner = net.minecraft.core.Direction.SOUTH;
        helper.assertTrue(DragonSeal.part(w, w.pos.above(2)) == SealWinchBlock.Part.LAUNCHER, "no launcher on top");
        helper.assertTrue(DragonSeal.part(w, w.pos.above().south()) == SealWinchBlock.Part.CRANK, "no crank toward the portal");
        helper.assertTrue(DragonSeal.part(w, w.pos.above()) == SealWinchBlock.Part.DRUM
                && DragonSeal.part(w, w.pos.above().north()) == SealWinchBlock.Part.DRUM, "the drum does not run to the back face");
        helper.assertTrue(DragonSeal.part(w, w.pos.above().east()) == SealWinchBlock.Part.FRAME
                && DragonSeal.part(w, w.pos) == SealWinchBlock.Part.FRAME, "the frame is not frame");
        helper.assertTrue(w.shaft().equals(w.pos.above().north(2)), "the shaft does not stand against the back face");
        helper.assertTrue(w.holds(w.pos.offset(1, 2, -1)) && !w.holds(w.pos.above(3)) && !w.holds(w.shaft()) && !w.holds(w.pos.below()),
                "the winch is not 3 by 3 and 3 tall");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "dragon")
    public static void theShadowIsTheHitbox(GameTestHelper helper) {
        GroundLane shadow = new GroundLane(new Vec3(0, 0, 0), new Vec3(15, 0, 0), 3.0, ParticleTypes.END_ROD);
        helper.assertTrue(DragonSeal.inLane(shadow, new Vec3(7, 0, 2.9)), "a player in the footprint is not in it");
        helper.assertTrue(!DragonSeal.inLane(shadow, new Vec3(7, 0, 3.2)), "three blocks sideways did not clear the footprint");
        helper.assertTrue(!DragonSeal.inLane(shadow, new Vec3(16, 0, 0)) && !DragonSeal.inLane(shadow, new Vec3(-1, 0, 0)),
                "the footprint runs past its ends");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "dragon")
    public static void theSealsDragonIsALayerOnVanillas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 6, 1));
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(dragon);
        DragonSeal fight = DragonSeal.begin(level, dragon);
        helper.assertTrue(LayerFights.of(dragon, DragonSeal.class) == fight, "the fight is not kept by its dragon");
        helper.assertTrue(!fight.live(), "it did not start coiled");
        fight.seal(dragon);
        helper.assertTrue(dragon.getPhaseManager().getCurrentPhase().getPhase() == DragonRegistry.SEAL_PHASE, "it does not fly in the Seal's phase");
        helper.assertTrue(fight.bossHurt(level, dragon, level.damageSources().generic(), 10.0F) == 0.0F, "the coiled dragon was hurt");
        helper.assertTrue(fight.live(), "a hit did not wake it");
        helper.assertTrue(fight.bossHurt(level, dragon, level.damageSources().generic(), 10.0F) == 0.0F, "it was hurt while it woke");
        LayerFights.of(level).end(level, fight.boss);
        dragon.discard();
        helper.succeed();
    }
}
