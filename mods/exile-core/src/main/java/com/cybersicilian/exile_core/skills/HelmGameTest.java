package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HelmGameTest {
    private HelmGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void onlyTheCurrentPilotCanBrakeOrReverse(GameTestHelper h) {
        var p = MockPlayers.join(h,"helmsman");
        var crew = MockPlayers.join(h,"oarsman");
        try {
            var here = new BlockPos(2,1,2);
            var boat = h.spawn(EntityType.BOAT,here);
            for (var rider : java.util.List.of(p,crew))
                MockPlayers.trained(rider,h.absolutePos(here),Skill.named("helm"),99,
                        "helm.heave_to",HelmPerks.HARD_ABOUT,HelmPerks.STEADY_DECK);
            h.assertTrue(p.startRiding(boat,true) && crew.startRiding(boat,true),"two seats");
            boat.setYRot(0);
            boat.setDeltaMovement(.3,.125,-.4);
            HelmPerks.carveIce(boat);
            h.assertTrue(Math.abs(boat.getDeltaMovement().z + .5) < 1e-6 && boat.getDeltaMovement().y == .125,
                    "reverse travel and vertical speed survive the turn");
            h.assertFalse(HelmPerks.manoeuvre(crew,true),"a passenger cannot turn the boat");
            h.assertTrue(HelmPerks.manoeuvre(p,true) && Math.abs(boat.getYRot()) == 180
                    && boat.getDeltaMovement().horizontalDistanceSqr() == 0,"turn in place");
            h.assertTrue(HelmPerks.manoeuvre(p,false) && HelmPerks.braking(p),"pilot braking");
            crew.addEffect(new MobEffectInstance(MobEffects.CONFUSION,120));
            h.assertFalse(crew.hasEffect(MobEffects.CONFUSION),"no sickness on deck");
            crew.addEffect(new MobEffectInstance(MobEffects.POISON,120));
            h.assertTrue(crew.hasEffect(MobEffects.POISON),"unrelated effects remain");
            p.stopRiding();
            h.assertFalse(HelmPerks.braking(crew) || HelmPerks.braking(p),"crew change clears brake authority");
            var next = h.spawn(EntityType.BOAT,new BlockPos(5,1,5));
            h.assertTrue(p.startRiding(next,true) && !HelmPerks.braking(p),"the brake cannot move to another boat");
            h.assertTrue(HelmPerks.lit(new ItemStack(Items.TORCH)) && !HelmPerks.lit(new ItemStack(Items.STICK)),
                    "a lit torch gives the crew away");
        } finally {
            MockPlayers.leave(crew);
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    private static String choice(ServerPlayer p) {
        var ids = new HashSet<String>();
        RescueLine.options(new PerkAction(p),new ArrayList<>(),ids);
        return ids.size() == 1 ? ids.iterator().next() : "";
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void theSwimmerTakesALineOnlyOnce(GameTestHelper h) {
        var p = MockPlayers.join(h,"line_crew");
        var to = MockPlayers.join(h,"swimmer");
        try {
            var from = new BlockPos(1,1,1);
            var shore = new BlockPos(5,1,5);
            h.setBlock(shore,Blocks.WATER);
            MockPlayers.trained(p,h.absolutePos(from),Skill.named("helm"),99,HelmPerks.MAN_OVERBOARD);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LEAD));
            var boat = h.spawn(EntityType.BOAT,from);
            h.assertTrue(p.startRiding(boat,true),"ready to cast");
            to.moveTo(h.absolutePos(shore).getBottomCenter());
            to.baseTick();
            h.assertTrue(to.isInWater() && p.distanceToSqr(to) > 16 && choice(p).isEmpty(),"a stranger beyond reach");
            String revoked;
            CompanyGameTest.party(p,to);
            try {
                h.assertTrue(RescueLine.pick(p,choice(p)) && !to.isPassenger(),"a cast is only an offer");
                revoked = choice(to);
            } finally {
                CompanyGameTest.part(p,to);
            }
            h.assertTrue(!revoked.isEmpty() && !RescueLine.pick(to,revoked),"leaving the party revokes a cast");
            CompanyGameTest.party(p,to);
            try {
                PerkAction.state(p).remove("castLine");
                h.assertTrue(RescueLine.pick(p,choice(p)),"new party can throw another line");
                String old = choice(to);
                h.assertFalse(old.isEmpty(),"party swimmer can take a line");
                p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                h.assertFalse(RescueLine.pick(to,old),"stowing the lead revokes the offer");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LEAD));
                PerkAction.state(p).remove("castLine");
                h.assertTrue(RescueLine.pick(p,choice(p)) && !RescueLine.pick(to,old),"a fresh invitation has its own identity");
                String live = choice(to);
                h.assertTrue(RescueLine.pick(to,live) && to.getVehicle() == boat && !RescueLine.pick(to,live),
                        "only one willing passenger can board");
            } finally {
                CompanyGameTest.part(p,to);
            }
        } finally {
            MockPlayers.leave(to);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
