package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.shop.ShopValues;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.trading.Merchant;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** The timing and target rules for makeshift weapons, improvised guards and witnessed brawls. */
final class Makeshift {
    private static final String LID = "improvised_armour.pot_lid", UP = "lidRaised", TAP = "lidCounter";
    private static final String SPLASH = "splashed", WHO = "splashedBy";
    private Makeshift() {}

    static void init() {
        OffhandUse.register("exile_core.ledger.offhand.lid", Makeshift::lid);
        NeoForge.EVENT_BUS.addListener(Makeshift::target);
    }

    static boolean bowl(ItemStack s) {
        return s.is(Items.BOWL) && !s.has(DataComponents.FOOD);
    }

    static boolean lid(ItemStack s) { return bowl(s) || is(s,"lid|.*_lid"); }

    private static boolean holding(ServerPlayer p) {
        return p.isShiftKeyDown() && (lid(p.getMainHandItem()) || lid(p.getOffhandItem())) && has(p,LID);
    }

    static void raise(ServerPlayer p) {
        var data = state(p);
        if (!holding(p)) {
            data.remove(UP);
            data.remove(TAP);
        } else if (!data.getBoolean(UP)) {
            data.putBoolean(UP,true);
            start(p,TAP,10);
        }
    }

    /** A pan still takes the whole blow. A freshly raised lid can push the attacker out of reach. */
    static void guard(LivingIncomingDamageEvent e, ServerPlayer p, boolean pan) {
        if (!holding(p)) return;
        if (!pan) e.setAmount(e.getAmount()*.4f);
        if (!(e.getSource().getDirectEntity() instanceof Mob m) || m != e.getSource().getEntity()
                || !active(p,TAP) || !MishapPerks.foe(p,m) || p.distanceToSqr(m)>16 || !ready(p,"lidBash",40)) return;
        state(p).remove(TAP);
        m.knockback(1.1,p.getX()-m.getX(),p.getZ()-m.getZ());
        sound(p,SoundEvents.SHIELD_BLOCK,1.25f);
    }

    static boolean chair(ItemStack s) {
        if (!(s.getItem() instanceof BlockItem item) || !is(s,".*_chair")
                || ShopPrice.marked(s) || ShopValues.holdsContents(s)) return false;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        return id.getNamespace().equals("handcrafted") || id.getNamespace().equals("everycomp") && id.getPath().startsWith("hc/")
                || item.getBlock().defaultBlockState().ignitedByLava();
    }

    static ItemStack club() {
        var leg = named(Items.WOODEN_SWORD,"Chair Leg");
        var blow = new AttributeModifier(ResourceLocation.fromNamespaceAndPath("exile_core","chair_leg"),
                1, AttributeModifier.Operation.ADD_VALUE);
        leg.set(DataComponents.ATTRIBUTE_MODIFIERS,leg.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .withModifierAdded(Attributes.ATTACK_KNOCKBACK,blow,EquipmentSlotGroup.MAINHAND));
        return leg;
    }

    static boolean canSplash(PerkAction c) {
        return (c.h.is(Items.POTION) || c.h.is(Items.HONEY_BOTTLE)) && !ShopPrice.marked(c.h)
                && c.mob != null && !c.town() && MishapPerks.foe(c.p,c.mob) && !active(c.mob,SPLASH)
                && !active(c.p,"flungDrink") && (c.mob.getTarget()==null || c.mob.getTarget()==c.p);
    }

    static boolean splash(PerkAction c) {
        var foe = c.mob;
        foe.setTarget(null);
        if (foe.getTarget()!=null) return false;
        foe.getNavigation().stop();
        start(c.p,"flungDrink",200);
        start(foe,SPLASH,60);
        state(foe).putUUID(WHO,Characters.id(c.p));
        fx(foe,MobEffects.BLINDNESS,60);
        Cue.motes(c.l,foe.getEyePosition(),ParticleTypes.SPLASH,15,.2);
        return c.make(new ItemStack(Items.GLASS_BOTTLE));
    }

    private static void target(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Mob m && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p
                && active(m,SPLASH) && state(m).hasUUID(WHO) && Characters.is(p,state(m).getUUID(WHO)))
            e.setCanceled(true);
    }

    static boolean witness(ServerPlayer p, LivingEntity other, Mob guest, Buildings.Venue room) {
        return guest!=other && guest instanceof Merchant && town(guest) && !guest.isSleeping() && !guest.isBaby()
                && guest.getTarget()==null && room.inside().test(guest.blockPosition())
                && guest.hasLineOfSight(p) && guest.hasLineOfSight(other);
    }

    static boolean brawl(ServerPlayer p, LivingEntity other) {
        if (!Haymaker.foe(p,other)) return false;
        var room = Buildings.venue(p,"tavern").orElse(null);
        if (room == null || !room.inside().test(other.blockPosition())) return false;
        for (var guest : near(p,Mob.class,12)) {
            if (!witness(p,other,guest,room)) continue;
            guest.getLookControl().setLookAt(p);
            if (ready(guest,"brawlCheer",20)) sound(guest,SoundEvents.VILLAGER_CELEBRATE,1);
            ExileBody.knit(p,2);
            return true;
        }
        return false;
    }
}
