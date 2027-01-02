package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.alchemy.*;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class ResonantWeave {
    private ResonantWeave() {}
    private static final TagKey<Item> DUST=TagKey.create(Registries.ITEM,ResourceLocation.parse("c:dusts/resonium"));

    static boolean stack(ServerPlayer p,ItemStackedOnOtherEvent event,ItemStack target,ItemStack source) {
        if (target.getCount()!=1) return false;
        if (target.is(Items.STRING) && source.is(DUST) && !marked(target,"thread")) {
            mark(target,"thread","resonium");
            sign(target,"Resonium Thread");
            HandCosts.reagent(p, source, TailoringPerks.RESONANT_WEAVE);
        } else {
            if (!TextileWork.clothGear(target))return false;
            String weave=read(target,"weave");
            if (weave.isEmpty() && source.is(Items.STRING) && marked(source,"thread")) {
                mark(target,"weave","open");
            } else if (weave.equals("open") && source.getItem() instanceof BrewItem) {
                var brew=BrewItem.brew(source);
                if (brew==null || target.has(AlchemyRegistry.BREW.get()))return false;
                target.set(AlchemyRegistry.BREW.get(),brew.withCharges(1));
                mark(target,"weave","coating");
            } else if (weave.equals("open") && source.is(Items.ENCHANTED_BOOK) && threadRune(p,event,target,source)) {
                mark(target,"weave","rune");
            } else return false;
            if (!source.is(Items.ENCHANTED_BOOK)) source.consume(1, p);
        }
        event.getSlot().setChanged();
        event.setCanceled(true);
        sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.25f);
        ExileXp.awardFirst(p,Skill.TAILORING,6,"resonant_weave:"+name(target));
        return true;
    }

    /** Take one compatible rune at its actual level. Leave the other pages on the cursor. */
    private static boolean threadRune(ServerPlayer p,ItemStackedOnOtherEvent event,ItemStack target,ItemStack source) {
        if (source.getCount()!=1) return false;
        var pages=EnchantmentHelper.getEnchantmentsForCrafting(source);
        var worn=EnchantmentHelper.getEnchantmentsForCrafting(target);
        for (var rune:pages.keySet()) {
            if (rune.is(EnchantmentTags.CURSE) || !rune.value().canEnchant(target)
                    || worn.getLevel(rune)>=pages.getLevel(rune)) continue;
            var others=new ArrayList<>(worn.keySet());
            others.remove(rune);
            if (!EnchantmentHelper.isEnchantmentCompatible(others,rune))continue;
            EnchantmentHelper.updateEnchantments(target,m -> m.set(rune,pages.getLevel(rune)));
            if (!p.getAbilities().instabuild) {
                var left=EnchantmentHelper.updateEnchantments(source,m -> m.removeIf(rune::equals));
                if (left.isEmpty())event.getCarriedSlotAccess().set(new ItemStack(Items.BOOK));
            }
            return true;
        }
        return false;
    }

    static void trigger(ServerPlayer p,ItemStack piece,String slot) {
        if (piece.isEmpty())return;
        var brew=piece.get(AlchemyRegistry.BREW.get());
        if (brew==null || !com.cybersicilian.exile_core.event.NicheActs.rationed(p,"resonant_weave_"+slot,200))return;
        AlchemyEffects.apply(p,brew,true);
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                p.getX(),p.getY()+1,p.getZ(),6,.3,.4,.3,.02);
    }
}
