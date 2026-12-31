package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HitchhikingGameTest {
    private HitchhikingGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void followRealRailsAndPushOnce(GameTestHelper h) {
        var p = MockPlayers.join(h,"rail_reader");
        try {
            var at = new BlockPos(1,1,3);
            var level = h.getLevel();
            for (int i = 0; i < 5; i++) {
                h.setBlock(at.offset(i,-1,0),Blocks.STONE);
                h.setBlock(at.offset(i,0,0),Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,RailShape.EAST_WEST));
            }
            var cart = h.spawn(EntityType.MINECART,at);
            var first = h.absolutePos(at);
            MockPlayers.trained(p,first,Skill.require("hitchhiking"),99,OddJobsWaveSevenPerks.BACKSEAT,
                    OddJobsWaveSevenPerks.ARE_WE_THERE_YET);
            h.assertTrue(p.startRiding(cart,true),"riding");
            p.setYRot(-90);
            p.setXRot(0);
            Hitchhiking.tick(p);
            var east = new Vec3(1,0,0);
            h.assertTrue(h.absolutePos(at.offset(4,0,0)).equals(RailJourney.stop(level,cart,first,east)),
                    "actual end of track");
            h.assertTrue(RailJourney.toward(RailShape.SOUTH_WEST,Direction.WEST,east) == Direction.SOUTH,
                    "follow a bend");
            h.assertTrue(Hitchhiking.kick(p) && cart.getDeltaMovement().x > 0,"push east");
            cart.setDeltaMovement(Vec3.ZERO);
            h.assertFalse(Hitchhiking.kick(p),"still the same seat");
            h.assertTrue(Hitchhiking.ahead(east,east.scale(32)) && !Hitchhiking.ahead(east,east.scale(-4))
                    && !Hitchhiking.ahead(east,east.scale(33)),"ahead and within range");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void oneNudgePerPassengerLeg(GameTestHelper h) {
        var p = MockPlayers.join(h,"storyteller");
        var q = MockPlayers.join(h,"boat_buddy");
        try {
            var at = new BlockPos(2,1,2);
            var boat = h.spawn(EntityType.BOAT,at);
            MockPlayers.trained(p,h.absolutePos(at),Skill.require("hitchhiking"),99,"hitchhiking.backseat");
            q.moveTo(boat.position());
            h.assertTrue(q.startRiding(boat,true) && p.startRiding(boat,true),"two on board");
            h.assertTrue(Hitchhiking.passenger(p) && !Hitchhiking.passenger(q),"only the other rider is a passenger");
            CompanyGameTest.party(p,q);
            try {
                Hitchhiking.tick(p);
                p.setYRot(boat.getYRot()+90);
                float initial=boat.getYRot();
                h.assertTrue(Hitchhiking.nudge(p) && boat.getYRot()==initial+15 && !Hitchhiking.nudge(p),
                        "one nudge per leg, with a party pilot");
            } finally {
                CompanyGameTest.part(p,q);
            }
        } finally {
            MockPlayers.leave(q);
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void transferHoldsTheSeatOnFailure(GameTestHelper h) {
        var p = MockPlayers.join(h,"transfer");
        try {
            var from = h.spawn(EntityType.MINECART,new BlockPos(1,1,2));
            var to = h.spawn(EntityType.MINECART,new BlockPos(5,1,2));
            MockPlayers.trained(p,from.blockPosition(),Skill.require("hitchhiking"),99,OddJobsWaveSevenPerks.ROOF_RIDER);
            h.assertTrue(p.startRiding(from,true),"seat");
            from.setDeltaMovement(.3,0,0);
            to.xo = to.getX();
            to.yo = to.getY();
            to.zo = to.getZ();
            var next = Hitchhiking.Target.of(to);
            h.assertTrue(!Hitchhiking.transfer(p,next) && p.getVehicle() == from,"stalled target preserves the first seat");
            to.setDeltaMovement(.3,0,0);
            h.assertTrue(Hitchhiking.transfer(p,next) && p.getVehicle() == to,"move between live seats");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
