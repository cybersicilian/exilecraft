package com.cybersicilian.exile.compat.filters;

import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** A programmed sample is a predicate. Ordinary samples keep each host's native comparison. */
public final class ItemRules {
    private static final boolean ARS = ModList.get().isLoaded("ars_nouveau");

    private ItemRules() {}

    public static boolean configured(ItemStack sample) {
        if (sample.isEmpty()) return false;
        if (FilterMode.supported(sample)) return FilterMode.of(sample).configured(sample);
        if (sample.getItem() instanceof FilterItem filter) return sample.has(filter.getComponentType());
        return ARS && ScrollRules.configured(sample);
    }

    public static FilterItemStack compile(ItemStack sample) {
        // Create trims components during construction. Never hand it a live ghost slot or an ME key.
        return FilterItemStack.of(sample.copyWithCount(1));
    }

    public static boolean matches(ItemStack sample, ItemStack candidate) {
        return !candidate.isEmpty() && compile(sample).test(context(), candidate);
    }

    // Some third-party selectors have only stacks. Recipe and tag attributes still need a loaded level.
    public static Level context() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) return server.overworld();
        if (FMLEnvironment.dist == Dist.CLIENT) return Client.level();
        return server == null ? null : server.overworld();
    }

    private static final class Client {
        static Level level() {
            return net.minecraft.client.Minecraft.getInstance().level;
        }
    }
}
