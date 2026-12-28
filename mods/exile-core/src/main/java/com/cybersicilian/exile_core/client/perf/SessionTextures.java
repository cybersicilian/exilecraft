package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Track only lazy vanilla misses. Leave dynamic textures, overlays with their own lifetime and external registrations alone. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class SessionTextures {
    public interface Owner {
        void exile$releaseSessionTextures();
    }

    private final Map<ResourceLocation, WeakReference<SimpleTexture>> observed = new HashMap<>();

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (RenderSystem.isOnRenderThread() && Minecraft.getInstance().getTextureManager() instanceof Owner owner)
            owner.exile$releaseSessionTextures();
    }

    static boolean eligible(ResourceLocation id) {
        String path = id.getPath();
        if (!path.endsWith(".png") || path.endsWith("_n.png") || path.endsWith("_s.png") || path.endsWith("_e.png")) return false;
        return switch (id.getNamespace()) {
            case "superbwarfare" -> path.startsWith("textures/overlay/") || path.startsWith("textures/crosshair/");
            case "exile_frontier" -> path.startsWith("textures/entity/") && !path.endsWith("_cracks.png")
                    && !path.endsWith("_glowmask.png");
            default -> false;
        };
    }

    public void observe(ResourceLocation id, SimpleTexture texture) {
        if (texture.getClass() == SimpleTexture.class && eligible(id) && observed.size() < 256)
            observed.put(id, new WeakReference<>(texture));
    }

    public static boolean bundled(ResourceManager resources, ResourceLocation id) {
        try {
            var file = resources.getResource(id).orElse(null);
            return file != null && file.source() != null && file.sourcePackId().equals("mod/" + id.getNamespace())
                    && file.metadata() == ResourceMetadata.EMPTY;
        } catch (IOException | RuntimeException unavailable) {
            return false;
        }
    }

    public int retire(Map<ResourceLocation, AbstractTexture> live, Predicate<ResourceLocation> allowed,
                      Consumer<ResourceLocation> release) {
        if (observed.isEmpty()) return 0;
        var owners = new IdentityHashMap<AbstractTexture, Integer>();
        for (var ref : observed.values()) {
            var value = ref.get();
            if (value != null) owners.put(value, 0);
        }
        for (var value : live.values()) {
            Integer uses = owners.get(value);
            if (uses != null) owners.put(value, uses + 1);
        }
        int retired = 0;
        for (var entry : observed.entrySet()) {
            var id = entry.getKey();
            var value = entry.getValue().get();
            if (value != null && owners.getOrDefault(value, 0) == 1 && live.get(id) == value && allowed.test(id)) {
                release.accept(id);
                retired++;
            }
        }
        observed.clear();
        return retired;
    }
}
