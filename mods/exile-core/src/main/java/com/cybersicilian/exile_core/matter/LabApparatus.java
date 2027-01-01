package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.*;
import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile_core.chemistry.*;
import com.cybersicilian.exile_core.compat.GoggleSight;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.pollution.PollutionData;
import com.cybersicilian.exile_core.skills.Teaching;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.workshop.*;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Only the builder reads the world. A trial never includes a mutable stack, player or machine. */
record LabApparatus(int tier,int skill,int air,int humidity,int heat,String atmosphere,String vessel,
                    int pressure,String catalyst,String school,boolean lens,boolean press,
                    boolean electrode,ApplianceBlockEntity cell) {
    static final Skill CHEMISTRY=Skill.named("chemistry");
    static String key(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }

    static LabApparatus at(ServerPlayer p,WorkshopTableBlockEntity table) {
        var level=p.serverLevel();
        var pos=table.getBlockPos();
        int tier=StationTiers.at(level,pos,BuiltInRegistries.BLOCK.getKey(table.getBlockState().getBlock()))
                .map(s->s.usable(p)).orElse(1);
        int skill=Teaching.level(p,CHEMISTRY);
        boolean lens=GoggleSight.sees(p),seal=false,press=false,electrode=false;
        String catalyst="none",school="none",vessel="open";
        var shelf=table.shelf();
        for (int i=0;i<shelf.getContainerSize();i++) {
            var s=shelf.getItem(i);
            if (s.isEmpty()) continue;
            if (s.is(Items.SPYGLASS)) lens=true;
            else if (s.is(Items.HONEYCOMB)) seal=true;
            else if (s.is(Items.GLASS_BOTTLE)) vessel="glass";
            else if (s.is(Items.BRICK)) vessel="ceramic";
            else if (s.is(Items.PISTON)) press=true;
            else if (s.is(Items.LIGHTNING_ROD)) electrode=true;
            else if (ShardBath.school(s).isPresent()) school=ShardBath.school(s).get().id();
            else if (MakeupData.of(s).has(Makeup.Property.CATALYTIC)) catalyst=key(s);
            else if (s.is(SpecimenBlock.ITEM.get())) {
                var sample=SpecimenBlock.read(level,s);
                if (sample.isPresent() && sample.get().product().form()==Material.Form.REFRACTORY
                        && sample.get().product().phase()==Phase.BLOCK) vessel="refractory";
            }
        }
        int pressure=seal && tier>=2 && !vessel.equals("open")?(vessel.equals("refractory")?3:2):1;
        int heat=0;
        ApplianceBlockEntity cell=null;
        for (var dir:Direction.values()) {
            BlockPos at=pos.relative(dir);
            if (!level.isLoaded(at)) continue;
            var state=level.getBlockState(at);
            heat=Math.max(heat,sourceHeat(level,at));
            if (state.is(Workshops.ELECTROLYSIS_CELL.get()) && level.mayInteract(p,at)
                    && level.getBlockEntity(at) instanceof ApplianceBlockEntity be && !be.busy() && be.powered())
                cell=be;
        }
        var climate=RoomClimates.nearby(level,pos.above(),false);
        var pollution=PollutionData.get(level);
        long chunk=ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4);
        var gas=new StringJoiner(",");
        gas.add(level.dimension().location().toString());
        double total=pollution.at(chunk);
        gas.add("air"+Math.round(total*10));
        for (var e:new TreeMap<>(pollution.shares(chunk)).entrySet())
            if (e.getValue()>0) gas.add(e.getKey().id()+Math.round(e.getValue()*100));
        return new LabApparatus(tier,skill,(int)Math.round(climate.tempC()),(int)Math.round(climate.humidity()*100),
                heat,gas.toString(),vessel,pressure,catalyst,school,lens,press,electrode,cell);
    }

    static int sourceHeat(ServerLevel level,BlockPos at) {
        if (!level.isLoaded(at)) return 0;
        var state=level.getBlockState(at);
        if (!WorkshopScanner.burning(level,at,state)) return 0;
        var rung=Heat.at(level,at);
        if (rung.isEmpty() && !(state.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock)
                && !(state.getBlock() instanceof net.minecraft.world.level.block.AbstractFurnaceBlock)) return 0;
        return (int)rung.orElse(HeatLevel.FIRE).celsius();
    }

    static Optional<Lot> lot(ServerLevel level,ItemStack s) {
        if (s.isEmpty()) return Optional.empty();
        if (s.is(SpecimenBlock.ITEM.get())) return SpecimenBlock.read(level,s).map(sample->{
            var p=sample.product();
            return new Lot("sample:"+sample.id(),p.phase(),Makeup.of(List.of(),p.elements()),p.grade(),p.form().name());
        });
        var part=LabBench.part.apply(s);
        if (part.isPresent()) return part;
        String id=key(s);
        var m=MakeupData.of(s);
        for (var e:FantasyElements.DUSTS.entrySet())
            if (s.is(e.getValue().get())) m=Makeup.of(m.parts(),List.of(e.getKey()));
        if (s.is(FantasyElements.STARGLASS_SHARD.get()) && m.isEmpty()) m=Makeup.of(List.of(),List.of("Rs"));
        if (m.isEmpty()) return Optional.empty();
        var doped=ShardBath.of(s);
        String structure=doped.map(d->d.element()+"+"+d.school())
                .orElseGet(()->MakeupData.material(BuiltInRegistries.ITEM.getKey(s.getItem()))
                        .map(v->v.form().name()+"+"+v.oxide()+"+"+v.sealed()).orElse("stock"));
        boolean bucket=s.getItem() instanceof BucketItem || id.endsWith("_bucket");
        Phase phase=bucket?(Set.of("chemlib:oxygen_bucket","chemlib:hydrogen_bucket","chemlib:chlorine_bucket",
                "chemlib:nitrogen_bucket","chemlib:carbon_dioxide_bucket").contains(id)?Phase.GAS:Phase.LIQUID)
                :doped.isPresent() || m.has(Makeup.Property.RESONANT)?Phase.MAGIC
                :s.is(ChemistryPerks.DUSTS) || id.endsWith("_dust")?Phase.POWDER
                :s.getItem() instanceof BlockItem?Phase.BLOCK:Phase.ITEM;
        int grade=phase==Phase.POWDER?ChemistryPerks.powderGrade(s):Math.clamp(ChemistryPerks.assayGrade(s),0,3);
        return Optional.of(new Lot(id,phase,m,grade,structure));
    }

    /** A known hand charge goes to the normal workshop. No alternative output or bypass of its bill. */
    static boolean established(ItemStack a,int n,ItemStack b,int m) {
        var stock=new ItemStackHandler(2);
        stock.setStackInSlot(0,a.copyWithCount(n));
        stock.setStackInSlot(1,b.copyWithCount(m));
        return WorkshopRecipes.WORKSHOPS.all("lab").stream().anyMatch(r->
                r.ingredients().stream().mapToInt(WorkshopRecipes.Ingredient::count).sum()==n+m
                        && WorkshopCraft.has(r,List.of(stock)));
    }
    boolean safeHeat() {
        return heat>0 && heat<=switch(vessel) {
            case "ceramic" -> 1400;
            case "refractory" -> 2200;
            default -> 0;
        };
    }
    String check(Method method,ServerPlayer p) {
        return switch(method) {
            case MIX -> "";
            case PRESS -> !press?"Fit a piston to the shelf for the hand press.":"";
            case FIRE -> !safeHeat()?"Set a brick or refractory vessel on the shelf and a suitable fire beside the bench.":"";
            case PULSE -> tier<3 || cell==null || !electrode?"Use a tier 3 lab with a powered idle cell beside it and a lightning rod on the shelf.":"";
            case INFUSE -> tier<2 || school.equals("none") || !(Spellcraft.body().mana(p)>=5)
                    ?"Use a tier 2 lab, a tuned crystal on the shelf and 5 Resonance.":"";
            case SEPARATE -> tier<3 || cell==null || !electrode || pressure<2 || !lens || skill<45
                    ?"Use a tier 3 lab, Chemistry 45, a lens, a sealed vessel, an electrode and a powered cell.":"";
        };
    }
    Setup setup(Method method,int seconds) {
        int drive=switch(method) { case PRESS -> 1; case SEPARATE,PULSE -> 2; case INFUSE -> 3; default -> 0; };
        return new Setup(method,method==Method.FIRE?heat:air,humidity,pressure,atmosphere,vessel,catalyst,
                method==Method.INFUSE?school:"none",seconds,drive);
    }
}
