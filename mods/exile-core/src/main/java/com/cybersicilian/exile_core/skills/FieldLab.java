package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.explosive.BlackPowder;
import com.cybersicilian.exile_core.alchemy.*;
import com.cybersicilian.exile_core.food.larder.KegWork;
import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import com.cybersicilian.exile.rules.alchemy.BrewKind;

public final class FieldLab {
    private static AlchemistCauldronBlockEntity pot(PerkAction c) {
        return c.edit() && c.l.getBlockEntity(c.b) instanceof AlchemistCauldronBlockEntity be?be:null;
    }
    private static boolean draught(PerkAction c) {
        var brew=BrewItem.brew(c.h);
        return brew!=null && brew.brewKind()==BrewKind.DRAUGHT && !brew.sludge() && !brew.effects().isEmpty();
    }
    /** Prime the chamber, not the shooter. The charge travels with the gun until firing or unloading. */
    static void prime(net.neoforged.neoforge.event.ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction()!=net.minecraft.world.inventory.ClickAction.SECONDARY
                || !e.getSlot().allowModification(p) || !HandCosts.stock(e.getCarriedItem())
                || !HandCosts.stock(e.getStackedOnItem()) || !marked(e.getCarriedItem(),"corned")) return;
        ItemStack gun=e.getStackedOnItem();
        if(!is(gun,".*flintlock") || !FieldShots.loaded(p,gun) || marked(gun,"grains"))return;
        e.setCanceled(true);
        mark(gun,"grains","1");
        mark(gun,"jam","");
        e.getCarriedItem().shrink(1);
        e.getSlot().setChanged();
        sound(p,SoundEvents.LEVER_CLICK,1.25f);
    }
    static ItemStack sediment(ItemStack input) {
        if (input.is(net.neoforged.neoforge.common.Tags.Items.COBBLESTONES)) return new ItemStack(Items.SAND);
        if (input.is(net.neoforged.neoforge.common.Tags.Items.GRAVELS)) return new ItemStack(Items.CLAY_BALL);
        return ItemStack.EMPTY;
    }

    private static boolean powderSieve(ItemStack stack) {
        String id = PerkAction.name(stack);
        return id.contains("sieve") || id.contains("mesh");
    }

    static void init() {
        OffhandUse.register("exile_core.ledger.offhand.powder", FieldLab::powderSieve);
        ThrownReagents.init();
        NeoForge.EVENT_BUS.addListener(FieldLab::puddle);
        NeoForge.EVENT_BUS.addListener(FieldLab::prime);
        add("alchemy.taste_the_spoon", "a spoon or stick", "Taste the nearest node. Look for the gold dot in the pot.",
                c -> c.hand(".*spoon|stick") && pot(c)!=null, c -> pot(c).chart(true));
        add("alchemy.chalk_mark", "chalk or white dye", "Mark the current position in the pot.",
                c -> c.hand(".*chalk|white_dye") && pot(c)!=null, c -> { if(!pot(c).chart(false)) return false; c.h.shrink(1); return true; });
        add("alchemy.skim_the_scum", "a glass bottle", "Skim the weakest effect before bottling a blend.",
                c -> c.h.is(Items.GLASS_BOTTLE) && pot(c)!=null, c -> pot(c).skim());
        recipe("alchemy.decant", "a timed draught and off-hand glass bottle", "Split it into two half-duration doses.",
                c -> draught(c) && c.o.is(Items.GLASS_BOTTLE), c -> split(c));
        add("alchemy.spill", "a draught", "Pour a single-use puddle on the ground.",
                c -> draught(c) && c.edit() && c.face==Direction.UP, c -> {
            AreaEffectCloud pool=new AreaEffectCloud(c.l,c.b.getX()+.5,c.b.getY()+1,c.b.getZ()+.5);
            pool.setWaitTime(0); pool.setDuration(400); pool.setRadius(.85f); pool.setParticle(ParticleTypes.SPLASH);
            state(pool).put("puddle",c.h.copyWithCount(1).save(c.l.registryAccess()));
            if(!c.l.addFreshEntity(pool)) return false;
            return c.make(new ItemStack(Items.GLASS_BOTTLE));
        });
        recipe("industrialist.tailings", "four cobblestone or gravel and an off-hand bowl by water", "Wash four cobblestone into sand or four gravel into a ball of clay.",
                c -> c.o.is(Items.BOWL) && c.h.getCount() >= 4 && FieldCraft.byWater(c) && !sediment(c.h).isEmpty(),
                c -> {
                    ItemStack result = sediment(c.h);
                    c.h.shrink(4);
                    c.show(result);
                    give(c.p, result);
                    return true;
                });
        add("magic.fine_print", "a brew, potion, scroll or enchanted item", "Read the effects and risks. Hold gear off hand to test enchantments.",
                c -> FinePrint.readable(c.h), FinePrint::inspect);
        add("arcana.hand_tuning", "an empty hand and a powered Resonance Coil", "Draw up to 25 kJ from a coil. Use again on a machine input to deliver it. Any remainder stays in hand.",
                ArcanePages::canTune, ArcanePages::tune);
        add("chemistry.flash_test", "a mortar with a batch in it", "Preview grade and yield without spending the batch. Crouch with loose dust at a flame to test a pinch.",
                c -> BlackPowder.mix(c.h).total() > 0, c -> {
            var mix = BlackPowder.mix(c.h);
            int grade = BlackPowder.predictedGrade(mix, has(c.p, "chemistry.true_ratio"));
            return c.say(grade < 0 ? "Incomplete mix" : "Grade " + grade + " · " + BlackPowder.yieldCount(mix) + " powder");
        });
        recipe("chemistry.second_wash", "spent ash from a leaching tub", "Wash spent ash in a different leaching tub to recover bone meal.",
                c -> c.edit() && c.at("leaching_tub") && marked(c.h,"ash") && !read(c.h,"ash").equals(c.b.toShortString()), c -> c.make(new ItemStack(Items.BONE_MEAL)));
        recipe("chemistry.skim_the_dross", "a rod and a hot crucible", "Skim the slag before pouring.",
                c -> c.edit() && c.hand("stick|.*rod") && c.face == Direction.UP
                        && c.l.getBlockEntity(c.b) instanceof com.cybersicilian.exile_core.pottery.CrucibleBlockEntity pot
                        && pot.dross(), c -> {
            ItemStack slag = item("molten_metals:slag_nugget", "immersiveengineering:slag", "tfmg:slag");
            if (slag.isEmpty() || !(c.l.getBlockEntity(c.b) instanceof com.cybersicilian.exile_core.pottery.CrucibleBlockEntity pot)
                    || !pot.skim()) return false;
            if (has(c.p, "chemistry.skim_the_dross") && c.p.getRandom().nextInt(4) == 0) slag.grow(1);
            give(c.p, slag);
            sound(c.p, SoundEvents.LAVA_EXTINGUISH, 1.6f);
            return true;
        });
        recipe("chemistry.seed_crystal", "an amethyst shard", "Seed a cooling tub after the halfway point.",
                c -> c.edit() && c.at("leaching_tub") && c.h.is(Items.AMETHYST_SHARD), c -> {
            if (!(c.l.getBlockEntity(c.b) instanceof ApplianceBlockEntity be) || !be.seedCrystal()) return false;
            c.h.shrink(1);
            return true;
        });
        recipe("chemistry.banked_fire", "ash", "Bank a hot retort to finish its batch after the fire goes out.",
                c -> c.edit() && c.at("retort") && (c.hand("ash|.*_ash|ashes") || c.h.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                        net.minecraft.resources.ResourceLocation.parse("c:dusts/ash")))), c -> bank(c));
        recipe("chemistry.reclaim_the_lead", "a spent cupel and off-hand water bucket", "Wash the cupel to reclaim lead.",
                c -> marked(c.h,"cupel") && c.o.is(Items.WATER_BUCKET), c -> {
            ItemStack lead=item("create_dd:lead_nugget","immersiveengineering:nugget_lead","exile_core:lead_wire");
            if(lead.isEmpty()) return false;
            c.o.shrink(1); give(c.p,new ItemStack(Items.BUCKET)); return c.make(lead);
        });
        recipe("chemistry.slow_match", "string and off-hand saltpetre", "Light a fire or TNT with the cord. Hold it off hand to ignite a flintlock.",
                c -> c.h.is(Items.STRING) && (c.off(".*(nitre|niter|saltpeter|saltpetre).*") || c.o.is(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.parse("c:dusts/saltpeter")))), c -> {
            c.o.shrink(1);
            return c.make(new ItemStack(com.cybersicilian.exile_core.explosive.Explosives.SLOW_MATCH.get()));
        });
        add("chemistry.coloured_flame", "a metal salt or metal nugget and a lit fire", "Colour a fire for a minute. It outlines monsters in the open within seven blocks.",
                c -> c.edit() && com.cybersicilian.exile_core.chemistry.FlameColour.lit(c.s)
                        && com.cybersicilian.exile_core.chemistry.FlameColour.colour(c.h) != 0, c -> {
            if (!com.cybersicilian.exile_core.chemistry.FlameColour.apply(c.l, c.b, c.h)) return false;
            c.h.shrink(1);
            return true;
        });
        recipe("chemistry.corned_powder", "gunpowder and off-hand sieve or mesh", "Stand in water to press grains. In your pack, right-click a loaded flintlock with the grains to prime it against damp.",
                c -> c.h.is(Items.GUNPOWDER) && !marked(c.h,"corned") && powderSieve(c.o) && c.p.isInWater(), c -> {
            ItemStack grains=c.h.copyWithCount(1); sign(grains,"Corned powder");
            mark(grains,"corned","1"); return c.make(grains);
        });
        CellarActions.init();
        add("fermentation.sniff_the_bung", "a working keg", "Smell the batch to read days remaining.",
                c -> c.block && KegWork.remaining(c.l,c.b)>0, c -> c.say(String.format(Locale.ROOT,"%.2f d",KegWork.remaining(c.l,c.b)/24000.0)));
        recipe("fermentation.top_up", "matching fresh must", "Top up the running keg.",
                c -> c.edit() && !c.h.isEmpty() && KegWork.remaining(c.l,c.b)>0, c -> KegWork.topUp(c.l,c.b,c.h,c.p));
    }

    static ItemStack item(String... ids) {
        for(String id:ids) {
            var i=BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse(id));
            if(i.isPresent()) return new ItemStack(i.get());
        }
        return ItemStack.EMPTY;
    }
    static boolean split(PerkAction c) {
        var brew=BrewItem.brew(c.h);
        if(brew.finishes().contains("decanted")) return false;
        for(var e:brew.effects()) {
            var spec=AlchemyTables.effect(e.id());
            if(spec==null || spec.instant()!=null || spec.seconds()<=0 || spec.heal()>0 || spec.mana()>0) return false;
        }
        var fs=new ArrayList<>(brew.finishes());
        fs.add("decanted");
        var dose=c.h.copyWithCount(1);
        dose.set(AlchemyRegistry.BREW.get(),new AlchemyComponents.Brew(brew.kind(),brew.map(),brew.effects(),false,
                brew.masterwork(),fs,0,0,brew.seed(),brew.lasting(),brew.keepsStrength()));
        c.o.shrink(1); c.h.shrink(1); give(c.p,dose.copy()); give(c.p,dose); return true;
    }
    static void puddle(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if(!(e.getEntity() instanceof AreaEffectCloud i) || !(i.level() instanceof ServerLevel level) || i.tickCount%4!=0
                || !i.getPersistentData().getCompound("exile_actions").contains("puddle")) return;
        var brew=BrewItem.brew(ItemStack.parseOptional(level.registryAccess(),state(i).getCompound("puddle")));
        if(brew==null || i.tickCount>400) { i.discard(); return; }
        Cue.motes(level,i.position(),ParticleTypes.SPLASH,5,.45);
        for(var t:near(i,LivingEntity.class,.85)) { i.discard(); AlchemyEffects.apply(t,brew,true); break; }
    }
    private static boolean bank(PerkAction c) {
        if (!(c.l.getBlockEntity(c.b) instanceof ApplianceBlockEntity be)
                || be.getPersistentData().getBoolean("exile_banked") || !be.hotRetort()) return false;
        be.getPersistentData().putBoolean("exile_banked", true);
        be.setChanged();
        c.h.shrink(1);
        return true;
    }
    public static void finish(ApplianceBlockEntity be,List<ItemStack> made) {
        var data=be.getPersistentData();
        if(data.getBoolean("exile_seed")) made.add(new ItemStack(Items.AMETHYST_CLUSTER));
        if(data.getBoolean("exile_dross")) {
            ItemStack slag = item("molten_metals:slag_nugget", "immersiveengineering:slag", "tfmg:slag");
            if (!slag.isEmpty()) made.add(slag);
        }
        data.remove("exile_seed"); data.remove("exile_dross"); data.remove("exile_banked");
        String type=name(be.getBlockState());
        if(!(be.getLevel() instanceof ServerLevel level) || !type.matches("leaching_tub|cupel_hearth")) return;
        boolean wash=type.equals("leaching_tub");
        // Keep one recoverable residue for an attended batch, irrespective of who watched it.
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.blockPosition().closerThan(be.getBlockPos(), 6)) {
            var residue=named(wash?Items.GRAY_DYE:Items.BRICK,wash?"Spent ash":"Spent cupel");
            mark(residue,wash?"ash":"cupel",be.getBlockPos().toShortString()); made.add(residue); break;
        }
    }
}
