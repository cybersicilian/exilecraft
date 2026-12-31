package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneMaterials.*;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import java.util.*;
import static com.cybersicilian.exile.rules.units.PhysicalUnits.duration;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base.*;

/** The caster and inspector share the same price and the same list of eligible effects. */
final class RuneBenefits {
    private RuneBenefits(){}
    private static final Set<String> TENDING=Set.of("glyph_harvest","glyph_grow","glyph_heal","glyph_regeneration",
            "glyph_restore","glyph_cure","glyph_bloom");
    static boolean restorative(Spell spell){
        if(spell==null)return false;
        // Reject mixed harm/heal as a discounted attack. Shape, augments and targeting filters are fine.
        boolean effect=false;
        for(var part:spell.unsafeList()){
            if(!(part instanceof com.hollingsworth.arsnouveau.api.spell.AbstractEffect)
                    || part instanceof com.hollingsworth.arsnouveau.api.spell.IFilter)continue;
            var id=part.getRegistryName();
            if(!id.getNamespace().equals("ars_nouveau") || !TENDING.contains(id.getPath()))return false;
            effect=true;
        }
        return effect;
    }
    static void afterHarvest(ServerLevel level,BlockPos crop,BlockState planted,int percent){
        if(percent==0 || crop==null || !(planted.getBlock() instanceof CropBlock plant) || !plant.isMaxAge(planted))return;
        var regrown=level.getBlockState(crop);
        // The spell must have replaced that very crop with an immature plant. Use the normal growth hooks once.
        if(regrown.is(plant) && !plant.isMaxAge(regrown) && level.random.nextInt(100)<percent
                && CommonHooks.canCropGrow(level,crop,regrown,true) && level.getBlockState(crop)==regrown){
            level.setBlockAndUpdate(crop,plant.getStateForAge(plant.getAge(regrown)+1));
            CommonHooks.fireCropGrowPost(level,crop,regrown);
        }
    }
    static String interval(Surface s){
        double seconds=1000d/s.upkeep();
        return s.upkeep()==100?"10":String.format(Locale.ROOT,"%.1f",seconds);
    }
    static List<Component> details(Surface s,Component substrate,List<Component> standard,boolean restorative,int price){
        if(s.equals(Surface.PLAIN) && substrate==null)return standard;
        var rows=new ArrayList<>(standard);
        var base=Component.literal("◇ ");
        if(substrate!=null)base.append(substrate).append(" → ");
        rows.add(base.append(s.local().name));
        var paths=new ArrayList<String>();
        for(int i=0;i<4;i++)if(s.links().containsKey(i))
            paths.add("↓←↑→".charAt(i)+" "+s.along(i).name);
        for(int i=0;i<paths.size();i+=2)
            rows.add(Component.literal(String.join(" · ",paths.subList(i,Math.min(i+2,paths.size())))));
        for(var ring:s.circles())rows.add(Component.literal("◎ "+ring.base().circle+" "+ring.percent()+"%"));
        var values=new ArrayList<String>();
        if(s.upkeep()!=100)values.add("Idle −"+(100-s.upkeep())+"%");
        if(s.queue(-1)>8 || s.links().containsValue(IRON))
            values.add("Queue "+s.queue(-1)+(s.links().containsValue(IRON)?" · Iron +2":""));
        int cu=s.links().entrySet().stream().filter(e->e.getValue()==COPPER).mapToInt(Map.Entry::getKey).findFirst().orElse(-1);
        if(s.delay(-1)!=8 || cu>=0)values.add("Step "+duration(s.delay(-1))+(cu<0?"":" · Copper "+duration(s.delay(cu))));
        if(price>0 && s.payPercent(restorative)<100)values.add("Cast "+price+" → "+s.charge(price,restorative));
        if(s.range(4)>4)values.add("Sense +"+Math.round(25*(s.range(4)-4))+"%");
        if(s.intake()!=20)values.add("Intake "+s.intake()+"/s");
        if(s.growth()>0)values.add("Regrow "+s.growth()+"%");
        // Four status rows, local, two path rows, two rings and up to seven effects.
        for(var text:values)rows.add(Component.literal(text));
        return List.copyOf(rows);
    }
}
