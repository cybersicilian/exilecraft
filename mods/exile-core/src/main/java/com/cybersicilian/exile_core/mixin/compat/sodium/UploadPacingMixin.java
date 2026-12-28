package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.client.perf.CompactPacing;
import java.util.ArrayDeque;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.TaskQueueType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Only adjust the time argument. Leave staging bytes, mandatory jobs and actual uploads with Sodium. */
@Mixin(value = RenderSectionManager.class, remap = false)
abstract class UploadPacingMixin {
    @Shadow private Map<TaskQueueType, ArrayDeque<?>> taskLists;

    @ModifyArg(method = "updateChunks(Z)V", index = 0, require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/estimation/LimitedResourceBudget;<init>(JJ)V"))
    private long exile$uploadTime(long nanos) {
        var initial = taskLists.get(TaskQueueType.INITIAL_BUILD);
        var deferred = taskLists.get(TaskQueueType.ALWAYS_DEFER);
        return CompactPacing.uploadBudget(nanos, (initial == null ? 0 : initial.size())
                + (deferred == null ? 0 : deferred.size()));
    }
}
