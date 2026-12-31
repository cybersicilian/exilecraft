package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;

/** Runs with only the game's classpath, without a world. Pass the service data file. */
public final class ServiceBookTest {
    private static ResourceLocation id(String s) { return ResourceLocation.parse(s); }
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] args) throws Exception {
        var core = BlockPos.ZERO;
        var sources = ServiceTransfer.SOURCE_FACES.stream().map(face -> core.relative(face.getOpposite(), 2)).toList();
        check(sources.equals(List.of(core.north(2), core.west(2))), "north and west feed south and east");
        var file = JsonParser.parseString(Files.readString(Path.of(args[0])));
        var table = ServiceBook.parse(Map.of(id("test:main"), file));
        check(table.bridges().contains(id("create:chute")), "chute bridge");
        check(table.caps().size() == 6, "six shared caps");
        var host = id("exile_core:machine_shop");
        var bay = id("create:brass_casing");
        var fan = id("create:encased_fan");
        var processor = id("oritech:centrifuge_block");
        check(table.match(host, bay) != null && table.match(processor, bay) == null, "no shadow Oritech chambers");
        check(table.match(id("exile_core:heartblood_circle"), fan) == null, "ritual has no generic bonus");
        check(table.match(processor, fan) != null, "fan fits Oritech");
        check(table.match(id("exile_core:gravel_riddle"), fan) != null, "fan fits hand machine");
        check(table.match(id("oritech:refinery_block"), id("create:fluid_tank")) != null, "refinery condenser");
        var speed = table.match(host, fan).upgrade();
        var jobs = table.match(host, bay).upgrade();
        var bronze = table.tier(id("exile_core:bronze_machine_core"));
        var cobalt = table.tier(id("exile_core:cobalt_machine_core"));
        check(table.tier(id("exile_core:brass_machine_core")).equals(ServiceBook.Tier.BASE)
                && bronze.units() == 2 && cobalt.units() == 3, "service tier order");
        var extension = new ServiceYards.Installed(true,2,2,false,.5,3,null);
        for (var testTier : List.of(ServiceBook.Tier.BASE, bronze, cobalt)) {
            var actual = ServiceLink.effectiveTier(testTier,extension,false);
            var active = table.match(host,bay).at(actual).effect();
            var stats = UpgradeStats.of(List.of(active));
            check(stats.jobs()==5 && actual.units()==4 && actual.totalUnits()==testTier.units()+3, "chamber limit");
            check(stats.ticks(100)==List.of(100,91,83).get(testTier.units()-1), "surplus chamber cadence");
            check(ServiceWork.rapid(active,5)==(testTier.units()>1) && ServiceWork.rapid(active,10), "fast sample");
            check(ServiceLink.effectiveTier(testTier,ServiceYards.Installed.NONE,false).equals(testTier), "removed yard");
        }
        var high = new ServiceYards.Installed(true,2,2,true,1.25,1,null);
        var lease = ServiceLink.effectiveTier(cobalt,high,true);
        check(lease.scale()==4 && lease.totalScale()==4.25, "graded lease");
        check(UpgradeStats.of(List.of(table.match(host,fan).at(lease).effect())).ticks(600)==324, "leased cycle");
        check(ServiceWork.responseTicks(3)==20 && ServiceWork.responseTicks(4)==10
                && ServiceWork.responseTicks(5)==5, "secondary sample clock");
        check(ServiceWork.channelReduction(.5)==0 && ServiceWork.channelReduction(.625)==10
                && ServiceWork.channelReduction(.75)==20, "channel speed");
        for (var module : table.caps().values()) {
            var a0 = module.upgrade().effect();
            var a1 = module.at(bronze).effect();
            var a2 = module.at(cobalt).effect();
            check(!a0.equals(a1) && !a1.equals(a2), "each grade changes " + module.name());
        }
        check(table.match(id("exile_core:observatory"), bay).at(cobalt).effect().chambers() == 3, "night output");
        check(table.match(id("exile_core:great_cauldron"), bay).at(bronze).effect().chambers() == 2, "batch");
        check(table.match(id("hbm:rbmk"), bay) != null, "existing reactor grid adapter");
        var vault = id("create:item_vault");
        for (String name : List.of("grand_assembly", "heartblood_circle"))
            check(table.match(id("exile_core:" + name), vault).at(cobalt).effect().capacity() == .5, name);
        for (String name : List.of("exile_core:greenhouse", "exile_core:fusion_reactor", "exile_frontier:rift_stabilizer", "hbm:rbmk")) {
            var cost = table.match(id(name), id("minecraft:copper_grate")).at(cobalt).effect();
            check(Math.round(250 * UpgradeStats.of(List.of(cost)).fuel()) == 192, name);
        }
        for (String name : List.of("factory_hall", "curing_chamber"))
            check(table.match(id("exile_core:" + name), fan).at(cobalt).effect().speed() == .4, name);
        check(table.match(id("exile_core:spring_house"), id("create:fluid_tank")).at(cobalt).effect().speed() == .4, "spring");
        check(table.match(processor, fan).at(cobalt).effect().speed() == .4, "Oritech tier");
        for (int invalid : new int[]{0, 5}) {
            var broken = file.deepCopy();
            broken.getAsJsonObject().getAsJsonObject("tiers").getAsJsonObject("exile_core:cobalt_machine_core").addProperty("units", invalid);
            try {
                ServiceBook.parse(Map.of(id("test:broken"), broken));
                throw new AssertionError("Invalid tier accepted");
            } catch (IllegalArgumentException expected) {}
        }
        var center = new UpgradeSearch.Pos(0,0,0);
        var a = new UpgradeSearch.Pos(1,0,0);
        var b = new UpgradeSearch.Pos(-1,0,0);
        var both = Map.of(a,speed,b,jobs);
        var found = UpgradeSearch.search(Set.of(center), 2, 1, 0, both::get);
        check(found.stats().jobs() == 2 && found.stats().ticks(120) == 100, "two effects, one budget");
        check(UpgradeSearch.search(Set.of(center), 1, 1, 0, both::get).found().size() == 1, "slot limit");
        check(UpgradeSearch.search(Set.of(center), 2, 1, 0, p -> null).stats().equals(UpgradeStats.NONE), "no leftover effects");
        for (var m : table.caps().values()) {
            check(m.hosts().size() >= 2, "reused " + m.name());
            var stats = UpgradeStats.of(List.of(m.upgrade().effect()));
            check(stats.workTime() < 1 || stats.fuel() < 1 || stats.capacity() > 1 || stats.jobs() > 1 || stats.yield() > 0,
                    "a real effect " + m.name());
        }
        for (String bad : List.of("0", "2", "-1")) {
            var broken = file.deepCopy();
            broken.getAsJsonObject().getAsJsonObject("assemblies").getAsJsonObject("air_handler").addProperty("value", Integer.parseInt(bad));
            try {
                ServiceBook.parse(Map.of(id("test:broken"), broken));
                throw new AssertionError("Invalid value accepted " + bad);
            } catch (IllegalArgumentException expected) {}
        }
        try {
            ServiceBook.parse(Map.of(id("test:a"), file, id("test:b"), file));
            throw new AssertionError("Ambiguous caps accepted");
        } catch (IllegalArgumentException expected) {}
        System.out.println("OK: " + table.hosts().size() + " hosts, " + table.caps().size() + " assemblies, three grades, eleven specialist families, shared/per-host effects, budgets, invalid data");
    }
}
