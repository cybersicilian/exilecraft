package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FriendsAndFoesGameTest {
    private FriendsAndFoesGameTest() {}

    private static void stand(ServerPlayer p, BlockPos at) {
        p.moveTo(at.getBottomCenter());
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        p.setOnGround(true);
        p.setDeltaMovement(0,0,0);
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void onlyTwoWillingFriendsCanCatchEachOther(GameTestHelper h) {
        var a = MockPlayers.join(h,"surefoot");
        var b = MockPlayers.join(h,"tenderfoot");
        boolean joined = false;
        try {
            h.setBlock(2,3,2,Blocks.STONE);
            h.setBlock(4,3,2,Blocks.STONE);
            var left = h.absolutePos(new BlockPos(2,4,2));
            var right = h.absolutePos(new BlockPos(4,4,2));
            MockPlayers.trained(a,left,Skill.named("hugging"),99,OddJobsWaveThreePerks.DONT_LET_GO);
            stand(a,left);
            stand(b,right);
            Handholds.take(a,b);
            Handholds.take(b,a);
            h.assertFalse(Handholds.holding(a,b),"a nearby stranger cannot catch");
            CompanyGameTest.party(a,b);
            joined = true;
            Handholds.take(a,b);
            Handholds.take(a,b);
            h.assertFalse(Handholds.holding(a,b),"one player cannot accept for the other");
            Handholds.take(b,a);
            h.assertTrue(Handholds.holding(a,b),"friends took hands");
            Handholds.take(a,b);
            h.assertFalse(Handholds.holding(a,b),"either friend can release");
            for (var falling : java.util.List.of(a,b)) {
                var safe = falling == a ? b : a;
                stand(safe,left);
                stand(falling,right);
                Handholds.take(safe,falling);
                Handholds.take(falling,safe);
                h.assertTrue(Handholds.holding(safe,falling),"two hands required");
                falling.moveTo(right.west().getBottomCenter().add(0,-1.5,0));
                falling.setOnGround(false);
                falling.fallDistance = 1.5F;
                falling.setDeltaMovement(0,-0.4,0);
                Handholds.tick(falling);
                h.assertTrue(falling.distanceToSqr(safe) < 0.001 && falling.fallDistance == 0
                        && falling.getDeltaMovement().y == 0 && !Handholds.holding(safe,falling),
                        "one catch before impact, in either direction");
            }
            stand(a,left);
            stand(b,right);
            Handholds.take(a,b);
            Handholds.take(b,a);
            b.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));
            Handholds.tick(a);
            h.assertFalse(Handholds.holding(a,b),"a busy hand cannot keep a grip");
        } finally {
            if (joined) CompanyGameTest.part(a,b);
            MockPlayers.leave(a);
            MockPlayers.leave(b);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void onlyTheLandedChargedToolBlowDisarms(GameTestHelper h) {
        var p = MockPlayers.join(h,"hurler");
        var q = MockPlayers.join(h,"friend");
        boolean joined = false;
        try {
            var here = new BlockPos(3,1,3);
            var z = h.spawn(EntityType.ZOMBIE,here);
            z.setNoAi(true);
            var exact = new ItemStack(Items.STICK,3);
            exact.set(DataComponents.CUSTOM_NAME,Component.literal("Haymaker witness"));
            z.setItemInHand(InteractionHand.MAIN_HAND,exact.copy());
            MockPlayers.trained(p,h.absolutePos(here.west()),Skill.named("improvised_weapons"),99,GritPerks.HAYMAKER);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
            h.assertFalse(Haymaker.prepare(p,z,0.5F),"a quick tap cannot disarm");
            h.assertFalse(Haymaker.foe(p,h.spawn(EntityType.COW,here.south())),"not a foe");
            h.assertTrue(Haymaker.prepare(p,z,1) && ItemStack.matches(z.getMainHandItem(),exact),
                    "a charged swing itself cannot move equipment");
            z.hurt(p.damageSources().playerAttack(p),4);
            var loose = p.serverLevel().getEntitiesOfClass(ItemEntity.class,z.getBoundingBox().inflate(1),
                    item -> ItemStack.matches(exact,item.getItem()));
            h.assertTrue(z.getMainHandItem().isEmpty() && loose.size() == 1,"move the exact stack once");
            loose.forEach(ItemEntity::discard);
            z.setItemInHand(InteractionHand.OFF_HAND,exact.copy());
            h.assertTrue(Haymaker.prepare(p,z,1),"use the other hand when the first is empty");
            z.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.BONE));
            z.invulnerableTime = 0;
            z.hurt(p.damageSources().playerAttack(p),3);
            h.assertTrue(z.getOffhandItem().is(Items.BONE),"a switched item must stay put");
            q.moveTo(h.absolutePos(here.east()).getBottomCenter());
            q.setItemInHand(InteractionHand.MAIN_HAND,exact.copy());
            h.assertTrue(Haymaker.foe(p,q) == (p.server.isPvpAllowed() && p.canHarmPlayer(q)),
                    "player protection follows server and team rules");
            CompanyGameTest.party(p,q);
            joined = true;
            h.assertFalse(Haymaker.prepare(p,q,1),"never disarm a party member");
        } finally {
            if (joined) CompanyGameTest.part(p,q);
            MockPlayers.leave(p);
            MockPlayers.leave(q);
        }
        h.succeed();
    }
}
