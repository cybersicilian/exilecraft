package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.food.FoodStacks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GiftGameTest {
    private GiftGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void loansAndBearingsEndAtThePartyBoundary(GameTestHelper h) {
        var a = MockPlayers.join(h,"giver");
        var b = MockPlayers.join(h,"wearer");
        try {
            MockPlayers.trained(a,h.absolutePos(new BlockPos(2,1,2)),Skill.named("gift_giving"),99,
                    OddJobsWaveSevenPerks.KEEPSAKE,GiftPerks.TOKEN,MishapPerks.JUMPY);
            b.moveTo(a.position().add(1,0,0));
            var token = new ItemStack(Items.FLINT);
            var hat = new ItemStack(Items.LEATHER_HELMET);
            h.assertTrue(GiftPerks.sign(a,token,false) && GiftPerks.bearing(b,token).isEmpty(), "a stranger has no bearing");
            CompanyGameTest.party(a,b);
            try {
                h.assertTrue(GiftPerks.bearing(b,token).orElseThrow().equals(a.blockPosition()),"party member sees the right character");
                h.assertTrue(GiftPerks.lend(a,b,hat) && !GiftPerks.has(b,MishapPerks.JUMPY), "no loan until worn");
                b.setItemSlot(EquipmentSlot.HEAD,hat);
                h.assertTrue(GiftPerks.has(b,MishapPerks.JUMPY) && !ExileSkills.has(b,MishapPerks.JUMPY),
                        "wearing the hat lends the effect without teaching it");
                b.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
                h.assertTrue(!GiftPerks.has(b,MishapPerks.JUMPY), "removing armour ends the loan");
                b.setItemSlot(EquipmentSlot.HEAD,hat);
            } finally {
                CompanyGameTest.part(a,b);
            }
            h.assertTrue(!GiftPerks.has(b,MishapPerks.JUMPY) && GiftPerks.bearing(b,token).isEmpty(), "no stale grant or direction");
            h.assertTrue(!GiftPerks.sign(b,token,true) && GiftPerks.sign(a,token,true) && GiftPerks.giver(token)==null,
                    "the original giver can revoke the token");
        } finally {
            MockPlayers.leave(b);
            MockPlayers.leave(a);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void petNeedsTheLeadAndTheRecipientsAgreement(GameTestHelper h) {
        var a = MockPlayers.join(h,"pet_giver");
        var b = MockPlayers.join(h,"pet_friend");
        try {
            MockPlayers.trained(a,h.absolutePos(new BlockPos(2,1,2)),Skill.named("gift_giving"),99,
                    OddJobsWaveSevenPerks.GIFT_HORSE);
            b.moveTo(a.position().add(2,0,0));
            var pet = h.spawn(EntityType.WOLF,new BlockPos(3,1,3));
            var other = h.spawn(EntityType.WOLF,new BlockPos(3,1,4));
            pet.tame(a);
            other.tame(a);
            pet.setLeashedTo(a,true);
            h.assertTrue(!GiftHorse.offer(a,b,false),"cannot surprise a stranger");
            CompanyGameTest.party(a,b);
            try {
                h.assertTrue(GiftHorse.offer(a,b,false) && pet.isOwnedBy(a) && !GiftHorse.accept(b,other),"only offer the leashed pet");
                h.assertTrue(GiftHorse.offer(a,b,true) && !GiftHorse.accept(b,pet) && pet.isOwnedBy(a),"a withdrawn offer cannot be accepted");
                h.assertTrue(GiftHorse.offer(a,b,false) && GiftHorse.accept(b,pet)
                        && pet.isOwnedBy(b) && pet.getLeashHolder()==b && other.isOwnedBy(a)
                        && !GiftHorse.accept(b,pet),"one willing transfer");
            } finally {
                CompanyGameTest.part(a,b);
            }
        } finally {
            MockPlayers.leave(b);
            MockPlayers.leave(a);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void bedKeepsAgeAndRibbonFollowsOneParcel(GameTestHelper h) {
        var p = MockPlayers.join(h,"gift_cook");
        var l = h.getLevel();
        try {
            long today = FoodStacks.today(l);
            var meat = new ItemStack(Items.COOKED_BEEF,2);
            var stamp = new FoodStamp(today-8,3,61,3,12,true);
            meat.set(ExileFood.STAMP.get(),stamp);
            p.setItemInHand(InteractionHand.MAIN_HAND,meat);
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(RoleMaterials.PARCHMENT.get(),2));
            h.assertTrue(FieldObjects.wrap(new PerkAction(p)) && p.getOffhandItem().getCount()==1,"one sheet wraps the whole stack");
            var gift = p.getInventory().items.stream().filter(FieldObjects::gift).findFirst().orElseThrow();
            var tag = new CompoundTag();
            tag.putLong("left",today-6);
            tag.put("package",gift.save(l.registryAccess()));
            var restored = GiftDelivery.packageAt(l,tag);
            var item = FieldObjects.unwrap(p,restored);
            h.assertTrue(item.getCount()==2 && new FoodStamp(today-2,3,61,3,12,true).equals(item.get(ExileFood.STAMP.get())),
                    "six days of storage should preserve the two days of age that came before them");
            var sheet = new ItemStack(Items.PAPER);
            sheet.set(DataComponents.CUSTOM_NAME,Component.literal("For the road"));
            h.assertTrue(GiftDelivery.card(sheet) && !GiftDelivery.wraps(sheet),"card stock is never blank");
            var id = UUID.randomUUID();
            CustomData.update(DataComponents.CUSTOM_DATA,restored,d -> d.putUUID("exile_parcel_id",id));
            var pos = h.absolutePos(new BlockPos(3,1,2));
            l.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity)l.getBlockEntity(pos);
            chest.setItem(4,restored);
            h.assertTrue(GiftDelivery.inChest(chest,id) && !GiftDelivery.inChest(chest,UUID.randomUUID()),"one actual marked parcel");
            chest.removeItemNoUpdate(4);
            h.assertTrue(!GiftDelivery.inChest(chest,id),"retrieving the parcel clears the ribbon");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
