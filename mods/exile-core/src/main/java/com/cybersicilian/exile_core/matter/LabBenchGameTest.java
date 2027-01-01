package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.workshop.*;
import com.mojang.authlib.GameProfile;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LabBenchGameTest {
    @GameTest(template="empty",batch="material_interactions")
    public static void specimenReplicationAndDisclosure(GameTestHelper h) {
        if (!MaterialBlocks.ENABLED) { h.succeed(); return; }
        var level=h.getLevel();
        var a=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Chemist"));
        var b=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Apprentice"));
        var first=Characters.id(a);
        var second=Characters.id(b);
        var pos=new BlockPos(1,1,1);
        h.setBlock(pos,Workshops.CHEMISTS_BENCH.get());
        var table=(WorkshopTableBlockEntity)h.getBlockEntity(pos);
        table.shelf().setItem(0,new ItemStack(Items.SPYGLASS));
        table.shelf().setItem(1,new ItemStack(Items.PISTON));
        var rig=LabApparatus.at(a,table);
        h.assertTrue(rig.lens() && rig.press(),"real shelf instruments");
        var run=new Run(LabApparatus.lot(level,new ItemStack(Items.IRON_INGOT)).orElseThrow(),1,
                LabApparatus.lot(level,new ItemStack(Items.BRICK)).orElseThrow(),2,rig.setup(Method.PRESS,1));
        var archive=new MaterialArchive(new CompoundTag());
        var trial=run.trial();
        JudgeService fixture=(q,s,m)->CompletableFuture.completedFuture(Optional.of(Map.of(
                "response","STABLE","finding","INVENTION")));
        archive.research().observe(trial,true,fixture,Runnable::run);
        h.assertTrue(archive.specimens.confirm(archive.research(),run,first,1).isEmpty(),"no premature manufacture");
        archive.research().observe(trial,true,fixture,Runnable::run);
        var id=archive.specimens.confirm(archive.research(),run,first,2).orElseThrow();
        archive.record(a,run.procedure());
        var edition=archive.publish(a,0).orElseThrow();
        var saved=archive.save(new CompoundTag(),level.registryAccess());
        var copy=new MaterialArchive(saved.copy());
        h.assertTrue(copy.specimens.confirm(copy.research(),run,second,3).orElseThrow().equals(id),"one shared identity");
        h.assertTrue(copy.note(b,0).isEmpty() && copy.readEdition(edition).contains(run.procedure()),"opt-in disclosure");
        var stack=SpecimenBlock.stack(id,Phase.BLOCK);
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        h.assertTrue(data.getAllKeys().equals(Set.of("sample","phase")),"no process, author or composition on stack");
        h.assertTrue(SpecimenBlock.read(level,stack).isEmpty(),"unrelated world register");
        h.assertTrue(copy.research().rollback() && copy.specimens.confirm(copy.research(),run,first,4).isEmpty(),
                "rollback withdraws manufacture");
        h.assertTrue(copy.specimens.find(id).orElseThrow().equals(run.proposal()),"old goods remain");
        h.succeed();
    }
}
