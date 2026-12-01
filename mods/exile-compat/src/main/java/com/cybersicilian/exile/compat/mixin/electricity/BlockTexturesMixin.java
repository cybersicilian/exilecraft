package com.cybersicilian.exile.compat.mixin.electricity;

import com.cybersicilian.exile.compat.electricity.CameraTextures;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.BlockTextures;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Advanced Electricity's camera texture table fills lazily ({@code electricity.CameraTextures}, #1265): a lookup that
 * finds nothing asks for that block, and an upload merges into the table instead of being taken once and replacing it.
 * Redirects, not injects: {@code of} runs for every camera ray, and a redirect allocates nothing.
 */
@Mixin(value = BlockTextures.class, remap = false)
public abstract class BlockTexturesMixin {
    @Shadow
    private static volatile Map<Integer, int[]> table;

    @Redirect(method = "of", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object exile_compat$askOnMiss(Map<Integer, int[]> map, Object blockId) {
        int[] tex = map.get(blockId);
        if (tex == null) CameraTextures.miss((Integer) blockId);
        return tex;
    }

    /** Uploads keep coming after the first: each brings the blocks asked for since. */
    @Redirect(method = "receive", at = @At(value = "INVOKE", target = "Lde/nightstudio/light_bulb_addon_create_crafts_and__addions/computer/BlockTextures;ready()Z"))
    private static boolean exile_compat$alwaysTake() {
        return false;
    }

    @Redirect(method = "receive", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTSTATIC,
            target = "Lde/nightstudio/light_bulb_addon_create_crafts_and__addions/computer/BlockTextures;table:Ljava/util/Map;"))
    private static void exile_compat$merge(Map<Integer, int[]> upload) {
        table = CameraTextures.merge(table, upload);
    }
}
