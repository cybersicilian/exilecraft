package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.CreatureFeatVerbsGameTest;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PeerBoonGameTest {
    private PeerBoonGameTest() {}

    /** Keep the same connection, feats and position. Only the awake character changes. */
    private static CompoundTag sibling(CompoundTag first) {
        var next = first.copy();
        next.putUUID("id", UUID.randomUUID());
        return next;
    }

    private static boolean offer(ServerPlayer host, ServerPlayer guest, String feat) {
        host.lookAt(Anchor.EYES,guest.getEyePosition());
        var c = new PerkAction(host);
        var action = PerkAction.actions.get("feat." + feat);
        return c.target == guest && action != null && action.matches().test(c) && action.run().test(c);
    }

    private static boolean protectedFrom(ServerPlayer host, ServerPlayer guest) {
        var hit = new LivingIncomingDamageEvent(host,new DamageContainer(host.damageSources().playerAttack(guest),1));
        FeatMeals.hurt(hit);
        return hit.isCanceled();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void mealsRememberBothGuestsEvenInTheSameParty(GameTestHelper h) {
        var a = CreatureFeatVerbsGameTest.player(h,"meal_host",new BlockPos(1,1,2),"grace","shared_crust");
        var b = CreatureFeatVerbsGameTest.player(h,"meal_guest",new BlockPos(3,1,2));
        MockPlayers.check(h,List.of(a,b),() -> {
            var host = a.getData(Characters.DATA);
            var guest = b.getData(Characters.DATA);
            var first = host.serializeNBT(a.registryAccess());
            var second = guest.serializeNBT(b.registryAccess());
            a.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BREAD,2));
            CompanyGameTest.party(a,b);
            try {
                if (!offer(a,b,"grace") || !offer(a,b,"shared_crust") || !protectedFrom(a,b)) return "Missing meal or truce";
                CompanyGameTest.part(a,b);
                host.deserializeNBT(a.registryAccess(),sibling(first));
                CompanyGameTest.party(a,b);
                if (FeatMeals.share(b,1,0).calories()!=1) return "Another host honoured the dinner";
                CompanyGameTest.part(a,b);
                host.deserializeNBT(a.registryAccess(),first);
                CompanyGameTest.party(a,b);
                if (FeatMeals.share(b,1,0).calories()<=1 || FeatMeals.share(b,1,0).calories()!=1)
                    return "The original guest should receive one serving";
                guest.deserializeNBT(b.registryAccess(),sibling(second));
                if (protectedFrom(a,b)) return "Someone else inherited a truce";
                guest.deserializeNBT(b.registryAccess(),second);
                return protectedFrom(a,b) ? null : "The original truce was lost";
            } finally {
                guest.deserializeNBT(b.registryAccess(),second);
                CompanyGameTest.part(a,b);
                host.deserializeNBT(a.registryAccess(),first);
            }
        });
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aSiblingCannotClaimTheRideOrTheDelivery(GameTestHelper h) {
        var p = CreatureFeatVerbsGameTest.player(h,"animal_friend",new BlockPos(1,2,3),"horse_whisper","allay_friend");
        var horse = h.spawn(EntityType.HORSE,new BlockPos(2,2,1));
        var helper = h.spawn(EntityType.ALLAY,new BlockPos(5,2,3));
        horse.setNoAi(true);
        helper.setNoAi(true);
        MockPlayers.check(h,List.of(p),() -> {
            var data = p.getData(Characters.DATA);
            var first = data.serializeNBT(p.registryAccess());
            int age = p.tickCount;
            try {
                p.tickCount = 20;
                p.getInventory().clearContent();
                var item = new ItemEntity(p.level(),helper.getX(),helper.getY(),helper.getZ(),new ItemStack(Items.EMERALD));
                item.setNoPickUpDelay();
                p.serverLevel().addFreshEntity(item);
                FeatAnimals.drop(new ItemTossEvent(item,p));
                if (!PerkAction.active(item,"retrieve")) return "No witness";
                FeatAnimals.ride(new EntityMountEvent(p,horse,p.level(),false));
                var mounting = new EntityMountEvent(p,horse,p.level(),true);
                data.deserializeNBT(p.registryAccess(),sibling(first));
                FeatAnimals.ride(mounting);
                FeatAnimals.tick(p);
                if (horse.isTamed() || !item.isAlive() || item.distanceToSqr(p)<4) return "Sibling took ride or delivery";
                data.deserializeNBT(p.registryAccess(),first);
                var spot = helper.position();
                helper.moveTo(spot.add(-4,0,0));
                h.spawn(EntityType.ALLAY,new BlockPos(5,2,3));
                FeatAnimals.tick(p);
                if (item.distanceToSqr(p)<4) return "Another allay completed the delivery";
                helper.moveTo(spot);
                FeatAnimals.tick(p);
                FeatAnimals.ride(mounting);
                if (p.getInventory().countItem(Items.EMERALD)!=1 || item.isAlive()) return "Missing delivery";
                return horse.isTamed() ? null : "Original rider forgotten";
            } finally {
                p.tickCount = age;
                data.deserializeNBT(p.registryAccess(),first);
            }
        });
    }
}
