package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HatTricksGameTest {
    private HatTricksGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aWornTypeCanBeConjuredWithoutDuplicatingComponents(GameTestHelper h) {
        var p = MockPlayers.join(h,"hat_magic");
        try {
            MockPlayers.trained(p,h.absolutePos(new BlockPos(2,1,2)),Skill.named("hats"),99,OddJobsWaveFourPerks.MAD_HATTER);
            var cap = new ItemStack(Items.IRON_HELMET);
            cap.set(DataComponents.CUSTOM_NAME,Component.literal("Unique"));
            HatTricks.remember(p,cap);
            var context = new PerkAction(p);
            var options = HatTricks.options(context,new ArrayList<>(),new HashSet<>());
            var entry = options.entrySet().iterator().next();
            h.assertTrue(HatTricks.recall(context,entry.getKey(),entry.getValue()),"A past hat needs no chest");
            h.assertTrue(ItemStack.matches(p.getMainHandItem(),new ItemStack(Items.IRON_HELMET)),"Base type only");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            h.assertFalse(HatTricks.recall(new PerkAction(p),entry.getKey(),entry.getValue()),"One draw per day");
        } finally { MockPlayers.leave(p); }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aFamiliarHatMovesOnceAndKeepsItsWear(GameTestHelper h) {
        var p = MockPlayers.join(h,"hat_owner");
        try {
            MockPlayers.trained(p,h.absolutePos(new BlockPos(2,1,2)),Skill.named("hats"),99,OddJobsWaveFourPerks.MAD_HATTER);
            var box = p.getEnderChestInventory();
            var cap = new ItemStack(Items.LEATHER_HELMET);
            cap.set(DataComponents.CUSTOM_NAME,Component.literal("Blue Sky"));
            cap.setDamageValue(6);
            box.setItem(1,cap);
            box.setItem(3,new ItemStack(Items.IRON_HELMET));
            var context = new PerkAction(p);
            var rows = new ArrayList<String>();
            var ids = new HashSet<String>();
            h.assertTrue(HatTricks.options(context,rows,ids).isEmpty(),"cannot draw a hat you never wore");
            HatTricks.remember(p,cap);
            var choices = HatTricks.options(context,rows,ids);
            String key = OddJobsWaveFourPerks.MAD_HATTER + ".1";
            h.assertTrue(choices.size() == 2 && choices.containsKey(key),"only familiar hats are offered");
            var shown = choices.get(key);
            cap.setDamageValue(7);
            h.assertTrue(!HatTricks.recall(context,key,shown),"a changed item is not the offer");
            cap.setDamageValue(6);
            h.assertTrue(HatTricks.recall(context,key,shown) && ItemStack.matches(p.getMainHandItem(),shown)
                    && box.getItem(1).isEmpty() && box.getItem(3).is(Items.IRON_HELMET),"take one actual named and worn hat");
            box.setItem(1,p.getMainHandItem());
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            h.assertTrue(!HatTricks.recall(new PerkAction(p),key,shown),"no same-day replay");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aBrimDoesNotFollowAnotherCharacterAndARefundRequiresConsumption(GameTestHelper h) {
        var p = MockPlayers.join(h,"hat_maker");
        var data = p.getData(Characters.DATA);
        var saved = data.serializeNBT(p.registryAccess());
        try {
            MockPlayers.trained(p,h.absolutePos(new BlockPos(2,1,2)),Skill.named("hats"),99,OddJobsWaveFourPerks.THINKING_CAP);
            var ball = new Snowball(p.level(),p);
            ball.getPersistentData().putUUID("exile_brim",Characters.id(p));
            h.assertTrue(TrickPerks.thrower(ball) == p,"live thrower");
            var other = saved.copy();
            other.putUUID("id",UUID.randomUUID());
            data.deserializeNBT(p.registryAccess(),other);
            h.assertTrue(TrickPerks.thrower(ball) == null,"do not deliver a thrown item to another character");
            data.deserializeNBT(p.registryAccess(),saved);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
            var out = new ItemStack(Items.CRAFTING_TABLE);
            var plank = new ItemStack(Items.OAK_PLANKS);
            h.assertTrue(!HatTricks.spare(p,out,List.of(plank)) && !HatTricks.spare(p,out,
                    List.of(new ItemStack(Items.MILK_BUCKET),new ItemStack(Items.SHEARS))),"skip single inputs, tools and remainders");
            int had = p.getInventory().countItem(Items.OAK_PLANKS);
            h.assertTrue(HatTricks.spare(p,out,List.of(plank.copyWithCount(4))) && p.getInventory().countItem(Items.OAK_PLANKS) == had+1
                    && !HatTricks.spare(p,out,List.of(plank.copyWithCount(4))),"one refund only");
        } finally {
            data.deserializeNBT(p.registryAccess(),saved);
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aHatCatchesOneDeliberateToss(GameTestHelper h) {
        var p = MockPlayers.join(h,"hat_catcher");
        var friend = MockPlayers.join(h,"hat_tosser");
        try {
            MockPlayers.trained(p,h.absolutePos(new BlockPos(2,1,2)),Skill.named("hats"),99,"hats.hat_trick");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LEATHER_HELMET));
            var tossed = new ItemEntity(p.level(),p.getX()+1,p.getEyeY(),p.getZ(),new ItemStack(Items.SNOWBALL));
            tossed.setDeltaMovement(-.3,0,0);
            p.level().addFreshEntity(tossed);
            PerkAction.start(p,"catchHat",80);
            h.assertTrue(!HatTricks.catchOne(p),"a loose item is not a throw");
            HatTricks.tossed(new ItemTossEvent(tossed,friend));
            tossed.setTarget(friend.getUUID());
            h.assertTrue(!HatTricks.catchOne(p),"respect a reserved pickup");
            tossed.setTarget(null);
            h.assertTrue(HatTricks.catchOne(p) && !tossed.isAlive() && !PerkAction.active(p,"catchHat"),"one real catch");
        } finally {
            MockPlayers.leave(friend);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
