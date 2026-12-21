package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.wayworks.StructureStarts;
import com.cybersicilian.exile_wilderness.world.sea.SeaDeeps;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureSet.StructureSelectionEntry;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replace only the registry traversal. Keep other injections on createStructures
 * and the game's single-entry callback (references, biome vetoes, persistence). */
@Mixin(ChunkGenerator.class)
public abstract class WayworksStartsMixin {
    @Unique private volatile StructureStarts wayworks$starts;

    @Shadow private boolean tryGenerateStructure(StructureSelectionEntry entry, StructureManager manager,
            RegistryAccess access, RandomState random, StructureTemplateManager templates, long seed,
            ChunkAccess chunk, ChunkPos at, SectionPos section) { throw new AssertionError(); }

    /** Vanilla monuments use their own structure type, outside LandmarkStructure's seabed guard. */
    @Inject(method="tryGenerateStructure", at=@At("HEAD"), cancellable=true)
    private void wayworks$avoidAbyss(StructureSelectionEntry entry, StructureManager manager,
            RegistryAccess access, RandomState random, StructureTemplateManager templates, long seed,
            ChunkAccess chunk, ChunkPos at, SectionPos section, CallbackInfoReturnable<Boolean> result) {
        if (entry.structure().unwrapKey().map(key -> key.location().toString().equals("minecraft:monument")).orElse(false)
                && SeaDeeps.share(at.getMiddleBlockX(), at.getMiddleBlockZ()) > 0) {
            result.setReturnValue(false);
        }
    }

    @WrapOperation(method="createStructures", at=@At(value="INVOKE",
            target="Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"))
    private void wayworks$schedule(List<Holder<StructureSet>> sets, Consumer<Holder<StructureSet>> visit,
            Operation<Void> original, RegistryAccess access, ChunkGeneratorStructureState state,
            StructureManager manager, ChunkAccess chunk, StructureTemplateManager templates) {
        if (!StructureStarts.enabled((ChunkGenerator)(Object)this,templates)) {
            original.call(sets,visit);
            return;
        }
        long seed=state.getLevelSeed();
        var plan=wayworks$starts;
        if (plan==null || !plan.matches(sets,seed)) wayworks$starts=plan=new StructureStarts(sets,seed);
        var section=SectionPos.bottomOf(chunk);
        var pos=chunk.getPos();
        plan.schedule(state,pos,entry->{
            var old=manager.getStartForStructure(section,entry.structure().value(),chunk);
            return old!=null && old.isValid();
        },entry->tryGenerateStructure(entry,manager,access,state.randomState(),templates,seed,chunk,pos,section));
    }
}
