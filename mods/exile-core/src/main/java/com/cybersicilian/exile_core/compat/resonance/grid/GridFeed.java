package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.spellcraft.ResonanceSources;
import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.*;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.power.GeothermalVents;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Transactional hand feed. A pending salvage choice never survives a reload or changes to the held stack. */
final class GridFeed {
    private record Offer(UUID who,ItemStack actual,ItemStack contents,Direction face,long tick){}
    private Offer pending;

    static Conditions sample(ServerLevel level,BlockPos pos){
        boolean sky=level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime()
                && level.getHeight(Heightmap.Types.WORLD_SURFACE,pos.getX(),pos.getZ())==pos.getY()+1;
        var below=level.getBlockState(pos.below());
        return new Conditions(sky,sky && LocalSky.dayAt(level,pos),sky && LocalSky.nightAt(level,pos),
                !level.isRaining() && !level.isThundering(),level.getMoonPhase(),
                below.is(GeothermalVents.VENTS),below.is(Blocks.BUDDING_AMETHYST));
    }
    static int levels(ItemStack held){
        if(held.getCount()!=1 || !held.isDamageableItem() || held.is(ResonanceWorks.PHIAL.get())
                || held.has(DataComponents.CONTAINER) || held.has(DataComponents.BUNDLE_CONTENTS)
                || held.has(DataComponents.BLOCK_ENTITY_DATA) || held.has(DataComponents.CHARGED_PROJECTILES)
                || held.getCapability(Capabilities.ItemHandler.ITEM)!=null)return 0;
        var list=EnchantmentHelper.getEnchantmentsForCrafting(held);
        int levels=0;
        for(var enchantment:list.keySet())if(!enchantment.is(EnchantmentTags.CURSE))
            levels=Math.min(8,levels+list.getLevel(enchantment));
        return levels;
    }
    static boolean matches(Kind kind,ItemStack held){
        if(kind==Kind.SOUL){
            var id=held.get(CraftingRegistry.BOUND_SOUL.get());
            return held.is(ResonanceWorks.PHIAL.get()) && held.getCount()==1 && id!=null
                    && BuiltInRegistries.ENTITY_TYPE.containsKey(id);
        }
        if(!held.getComponentsPatch().isEmpty())return false;
        return switch(kind){
            case SOLAR -> held.is(Items.GLASS);
            case LUNAR,LEYLINE -> held.is(Items.AMETHYST_SHARD);
            case LIGHTNING -> held.is(Items.COPPER_INGOT);
            case GEOTHERMAL -> held.is(Items.WATER_BUCKET);
            default -> false;
        };
    }

    /** Returns null when a warning or confirmation was shown. No change or consumption then. */
    Tank load(ServerPlayer p,ItemStack hand,Direction side,Kind kind,Tank before){
        var prior=pending;
        pending=null;
        if(hand.isEmpty())return before;
        if(kind==Kind.RECLAIMER){
            int levels=levels(hand);
            if(levels==0)return before;
            var after=before.reclaimGear(levels);
            if(after==before){
                Cue.no(p,Why.FULL);
                return null;
            }
            long now=p.level().getGameTime();
            if(prior==null || now<prior.tick || now>prior.tick+120 || !prior.who.equals(p.getUUID())
                    || prior.actual!=hand || !ItemStack.matches(prior.contents,hand)){
                pending=new Offer(p.getUUID(),hand,hand.copy(),side,now);
                Cue.read(p,java.util.List.of(Component.translatable("exile_core.grid.confirm",hand.getHoverName(),
                        ResonanceSources.reclaim(levels))));
                return null;
            }
            // Holding use down repeatedly sends the same input. Confirmation must be a distinct action.
            if(prior.face==side || now<prior.tick+5){
                pending=prior;
                Cue.read(p,java.util.List.of(Component.translatable("exile_core.grid.confirm",hand.getHoverName(),
                        ResonanceSources.reclaim(levels))));
                return null;
            }
            hand.shrink(1);
            return after;
        }
        if(!matches(kind,hand))return before;
        var after=before.load(kind);
        if(after==before)return before;
        if(kind==Kind.SOUL)hand.remove(CraftingRegistry.BOUND_SOUL.get());
        else {
            hand.shrink(1);
            if(kind==Kind.GEOTHERMAL)p.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET));
        }
        return after;
    }
}
