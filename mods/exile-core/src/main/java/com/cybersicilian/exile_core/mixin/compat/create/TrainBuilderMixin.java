package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.event.TrainBuilders;
import com.simibubi.create.content.trains.GlobalRailwayManager;
import com.simibubi.create.content.trains.entity.Train;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembers which character assembled each Create train ({@link TrainBuilders}, #1676). Create adds a train to its
 * railway manager only from a station's {@code assemble}, on the server thread of the player who pressed it, and
 * removes it when it is disassembled or destroyed. Only the server's manager counts: the client's has no server.
 * {@code require = 0}: a Create update that renames these leaves trains crediting their owner account, nothing else.
 */
@Mixin(value = GlobalRailwayManager.class, remap = false)
abstract class TrainBuilderMixin {
    @Inject(method = "addTrain", at = @At("HEAD"), require = 0)
    private void exile$built(Train train, CallbackInfo ci) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) TrainBuilders.built(server, train.id, train.owner);
    }

    @Inject(method = "removeTrain", at = @At("HEAD"), require = 0)
    private void exile$removed(UUID id, CallbackInfo ci) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) TrainBuilders.removed(server, id);
    }
}
