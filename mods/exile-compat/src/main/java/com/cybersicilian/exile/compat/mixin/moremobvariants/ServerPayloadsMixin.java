package com.cybersicilian.exile.compat.mixin.moremobvariants;

import com.github.nyuppo.MoreMobVariants;
import com.github.nyuppo.networking.ClientRequestVariantPayload;
import com.github.nyuppo.networking.ServerRespondBasicVariantPayload;
import com.github.nyuppo.networking.ServerRespondVariantPayload;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * More Mob Variants: Renewed V1.0.0 hands its two client-bound payloads to method references into
 * {@code MoreMobVariantsClient}, and linking them loads that class, which needs renderer classes a dedicated server
 * doesn't have (#631). On a dedicated server the same three payloads are registered here instead: the variant request
 * goes to the mod's own server handler, and the client-bound two (never received by a server) get empty handlers.
 */
@Mixin(value = MoreMobVariants.class, remap = false)
abstract class ServerPayloadsMixin {
    @Shadow
    private static void handleClientRequest(ClientRequestVariantPayload payload,
            IPayloadContext context) {
        throw new AssertionError();
    }

    @Inject(method = "registerPayloads", at = @At("HEAD"), cancellable = true)
    private void exile_compat$serverSafePayloads(RegisterPayloadHandlersEvent event, CallbackInfo ci) {
        if (!FMLEnvironment.dist.isDedicatedServer()) {
            return;
        }
        PayloadRegistrar registrar = event.registrar(MoreMobVariants.MOD_ID);
        registrar.playToServer(ClientRequestVariantPayload.TYPE, ClientRequestVariantPayload.STREAM_CODEC,
                (payload, context) -> handleClientRequest(payload, context));
        registrar.playToClient(ServerRespondBasicVariantPayload.TYPE, ServerRespondBasicVariantPayload.STREAM_CODEC,
                (payload, context) -> { });
        registrar.playToClient(ServerRespondVariantPayload.TYPE, ServerRespondVariantPayload.STREAM_CODEC,
                (payload, context) -> { });
        ci.cancel();
    }
}
