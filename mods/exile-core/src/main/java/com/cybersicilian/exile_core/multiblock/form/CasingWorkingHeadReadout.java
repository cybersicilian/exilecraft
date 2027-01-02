package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.create.CreateReadout;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Local observation only for the reviewed working-head registration candidates. */
final class CasingWorkingHeadReadout {
    private static final Set<String> MATERIALS = Set.of("brass", "copper", "creative", "industrial_iron",
            "railway", "refined_radiance", "shadow_steel", "weathered_iron", "zinc");
    private static final Set<String> HEADS = Set.of("press", "mixer", "mechanical_saw", "mechanical_drill", "deployer");

    private CasingWorkingHeadReadout() {}

    static boolean supports(ResourceLocation id) {
        if (!id.getNamespace().equals("createcasing")) return false;
        for (String material : MATERIALS)
            for (String head : HEADS)
                if (id.getPath().equals(material + "_" + head)) return true;
        return false;
    }

    static boolean nativeType(ResourceLocation id, BlockEntity owner) {
        if (!supports(id)) return false;
        String path = id.getPath();
        if (path.endsWith("_press")) return owner instanceof MechanicalPressBlockEntity;
        if (path.endsWith("_mixer")) return owner instanceof MechanicalMixerBlockEntity;
        if (path.endsWith("_mechanical_saw")) return owner instanceof SawBlockEntity;
        if (path.endsWith("_mechanical_drill")) return owner instanceof DrillBlockEntity;
        if (path.endsWith("_deployer")) return owner instanceof DeployerBlockEntity;
        return false;
    }

    static String read(ServerLevel level, BlockPos pos, ResourceLocation id, BlockEntity owner) {
        if (!nativeType(id, owner) || !level.hasChunkAt(pos)
                || !id.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))) return null;
        return CreateReadout.instrument(level, pos, owner);
    }
}
