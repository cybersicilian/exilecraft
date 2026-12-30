package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.vanity.*;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Item provenance survives the pit and the sewing table. Only clothing that is worn supplies its benefits. */
public final class TextileWork {
    private TextileWork() {}

    static boolean clothing(ItemStack s) {
        return s.getItem() instanceof CloakItem || s.getItem() instanceof ClothesItem || s.is(HandlerPerks.CLOTHES);
    }

    static String cut(ServerPlayer p) {
        var species=Characters.species(p);
        return species==null ? Characters.id(p).toString() : species.id();
    }

    public static boolean fits(ServerPlayer p,ItemStack s) {
        if (!s.has(DataComponents.CUSTOM_DATA)) return true;
        var fit=read(s,"fitted");
        return fit.isEmpty() || matches(fit,cut(p),Characters.id(p).toString());
    }

    static boolean matches(String cut, String body, String legacy) {
        return cut.isEmpty() || cut.equals(body) || cut.equals(legacy);
    }

    static boolean waterproof(ServerPlayer p) {
        for (var s:p.getArmorSlots()) if (marked(s,"waxed") && fits(p,s)) return true;
        var clothes=p.getData(Vanity.ITEMS.get());
        for (var slot:VanityItems.Place.values()) {
            var s=clothes.get(slot);
            if (!s.isEmpty() && marked(s,"waxed") && fits(p,s)) return true;
        }
        return false;
    }

    static boolean clothGear(ItemStack s) {
        return clothing(s) || is(s,".*(leather|cloth|padded|coat|cloak|tunic|dress|shirt|trousers|wool).*");
    }

    static boolean needle(PerkAction c) {
        return c.h.is(Items.BONE) && !marked(c.h,"needle") && c.o.is(Items.SHEARS);
    }

    static boolean canDarn(PerkAction c) {
        if (needle(c)) return true;
        if (!c.h.isDamaged() || !clothGear(c.h) || !c.o.is(Items.STRING)) return false;
        for (var s:c.p.getInventory().items) if (s.is(Items.BONE) && marked(s,"needle")) return true;
        return false;
    }

    static boolean darn(PerkAction c) {
        if (!needle(c)) {
            if(com.cybersicilian.exile_core.gear.BrokenGear.isBroken(c.h)) {
                if(!com.cybersicilian.exile_core.gear.BrokenGear.darn(c.h,ExileSkills.level(c.p,com.cybersicilian.exile.rules.Skill.TAILORING)))return false;
                c.o.shrink(1);
                return true;
            }
            return FieldAnimals.repair(c);
        }
        var tool=named(Items.BONE,"Bone Needle");
        mark(tool,"needle","bone");
        c.o.hurtAndBreak(1,c.p,EquipmentSlot.OFFHAND);
        return c.make(tool);
    }

    static boolean flesh(PerkAction c) {
        var hide=c.h.copyWithCount(1);
        mark(hide,"fleshed","1");
        sound(c.p,SoundEvents.AXE_STRIP,1.2f);
        return c.make(hide);
    }

    static ResourceLocation species(ItemStack s) {
        if (s.is(Items.RABBIT_HIDE)) return ResourceLocation.withDefaultNamespace("rabbit");
        return s.get(Pelts.SPECIES.get());
    }

    static ItemStack tan(ItemStack hide,int skill) {
        int grade=grade(marked(hide,"fleshed"),skill);
        var result=TailoringPerks.makeGradedLeather(grade);
        var source=species(hide);
        if(source!=null) result.set(Pelts.SPECIES.get(),source);
        return result;
    }

    static int grade(boolean clean,int skill) { return clean ? (skill>=65 ? 3 : 2) : 1; }

    public static void sew(ServerPlayer p,ItemStack out,List<ItemStack> spent) {
        if (clothing(out) && !marked(out,"fitted")) mark(out,"fitted",cut(p));
        if (!(out.getItem() instanceof ArmorItem) && !clothing(out)) return;
        for(var material:spent) {
            if(!material.is(Items.LEATHER) || TailoringPerks.tanGrade(material)==0) continue;
            reinforce(out,TailoringPerks.tanGrade(material));
            var origin=species(material);
            if(origin!=null) out.set(Pelts.SPECIES.get(),origin);
            break;
        }
    }

    /** Use the same first tanned hide as the species. Never multiply a previous bonus on a refit. */
    static void reinforce(ItemStack out,int grade) {
        if (!out.isDamageableItem() || grade < 1 || grade > 3) return;
        int base = out.getItem().components().getOrDefault(DataComponents.MAX_DAMAGE, 0);
        if (base <= 0 || base > Integer.MAX_VALUE / 13) return;
        int rated = base + Math.max(1, base * grade / 10);
        if (out.getMaxDamage() < rated) out.set(DataComponents.MAX_DAMAGE, rated);
    }

    static String trait(ItemStack hide) {
        var id=species(hide);
        if(id==null)return "";
        if(id.equals(ResourceLocation.withDefaultNamespace("rabbit")))return "swift";
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if(type==null || !DefaultAttributes.hasSupplier(type))return "";
        if(type.fireImmune())return "ember";
        // Only living types have a default attribute supplier. hasSupplier above guards this narrowing.
        @SuppressWarnings("unchecked")
        var living=(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity>)type;
        var base=DefaultAttributes.getSupplier(living);
        return base.hasAttribute(Attributes.MOVEMENT_SPEED) && base.getValue(Attributes.MOVEMENT_SPEED)>.25
                ? "swift" : "hide";
    }

    static boolean bind(ServerPlayer player,ItemStack target,ItemStack leather) {
        var id=species(leather);
        if(id==null || Bestiary.stage(player,id)<LorePerks.STUDIED || !TailoringPerks.hideboundTrait(target).isEmpty())return false;
        var trait=trait(leather);
        if(trait.isEmpty())return false;
        mark(target,"hidebound_trait",trait);
        target.set(Pelts.SPECIES.get(),id);
        return true;
    }

    static void protect(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_ARMOR))return;
        boolean fire=e.getSource().is(DamageTypeTags.IS_FIRE);
        for (var piece:p.getArmorSlots()) {
            if(piece.isEmpty() || !piece.has(DataComponents.CUSTOM_DATA))continue;
            var trait=TailoringPerks.hideboundTrait(piece);
            if (fire && trait.equals("ember") || !fire && trait.equals("hide")) {
                e.setAmount(e.getAmount()*(fire ? .5f : .9f));
                return;
            }
        }
    }

    static void stride(ServerPlayer p) {
        if(p.tickCount%20!=0 || !p.isSprinting())return;
        for (var piece:p.getArmorSlots()) {
            if(!piece.isEmpty() && piece.has(DataComponents.CUSTOM_DATA) && TailoringPerks.hideboundTrait(piece).equals("swift")){
                com.cybersicilian.exile_core.stamina.Stamina.restore(p,2);
                return;
            }
        }
    }
}
