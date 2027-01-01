package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.mojang.authlib.GameProfile;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MaterialGameTest {
    private static Material sample(String block) {
        return MakeupData.material(ResourceLocation.parse(block)).orElseThrow();
    }

    @GameTest(template="empty",batch="material_interactions")
    public static void compositionAndRoleControls(GameTestHelper h) {
        Material crystal=sample("minecraft:quartz_block");
        Material glass=sample("minecraft:glass");
        Material stone=sample("minecraft:sandstone");
        h.assertTrue(crystal.makeup().elements().equals(glass.makeup().elements())
                && glass.makeup().elements().equals(stone.makeup().elements()),"silica controls");
        h.assertTrue(crystal.affinity()>glass.affinity() && stone.sorption()>glass.sorption(),"form matters");
        Material copper=sample("minecraft:copper_block");
        Material patina=sample("minecraft:oxidized_copper");
        h.assertTrue(copper.conductivity()>patina.conductivity(),"patina impedes contact");
        if (MaterialBlocks.ENABLED) {
            var silver=sample("chemlib:silver_metal_block");
            h.assertTrue(copper.conductivity()==silver.conductivity(),"matched electrical controls");
            Material lining=sample("tconstruct:seared_bricks");
            h.assertTrue(lining.canLine(.7,.3) && lining.insulation()>sample("minecraft:bricks").insulation(),
                    "high-performance lining");
            var core=BlockMatcher.parse("ae2:quartz_block");
            h.assertTrue(core.matches(BlockInfo.of("ae2:quartz_block")) && !core.matches(BlockInfo.of(lining.id())),
                    "an eligible lining cannot satisfy an exact core slot");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="material_interactions")
    public static void copyArchiveAndProtectResearch(GameTestHelper h) {
        var level=h.getLevel();
        var a=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"ObserverA"));
        var b=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"ObserverB"));
        var archive=new MaterialArchive(new CompoundTag());
        archive.record(a,"private trial");
        var t=sample("minecraft:copper_block").contact(sample("minecraft:quartz_pillar"),true,18,50).orElseThrow();
        archive.research().observe(t,true,(q,json,schema)->CompletableFuture.completedFuture(
                Optional.of(Map.of("response","COUPLE"))),Runnable::run);
        var data=archive.save(new CompoundTag(),level.registryAccess());
        var copy=new MaterialArchive(data.copy());
        h.assertTrue(copy.note(a,0).equals("private trial") && copy.note(b,0).isEmpty(),"only the observer remembers");
        h.assertTrue(Material.pulse(copy.research().read(t)).coupled()==40,"shared world outcome");
        h.assertTrue(copy.research().rollback() && archive.research().revision()==1,"independent copy");
        h.succeed();
    }
}
