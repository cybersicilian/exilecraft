package com.cybersicilian.exile_core.multiblock.service;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Optional controller hook for provider-specific formation and permission checks. */
public interface RouteStation {
    boolean exile$allowsRoute(ServerPlayer operator);

    /** A bare frame is never an active portal. Keep these checks out of ordinary transfer logic. */
    static ResourceLocation inside(BlockState rim) {
        if (rim.is(net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME))
            return ResourceLocation.parse("minecraft:end_portal");
        if (rim.is(net.minecraft.tags.BlockTags.DIRT) || rim.is(net.minecraft.world.level.block.Blocks.FARMLAND)
                || rim.is(net.minecraft.world.level.block.Blocks.DIRT_PATH))
            return ResourceLocation.parse("twilightforest:twilight_portal");
        return null;
    }

    static boolean ready(ResourceLocation host, BlockState state) {
        // Inspect actual state, never an item model's appearance. Other hosts use their service face.
        for (var property : state.getProperties()) {
            String key = property.getName();
            boolean necessary = switch (host.getNamespace()) {
                case "oritech" -> key.equals("machine_assembled");
                case "tconstruct" -> key.equals("in_structure");
                case "ae2" -> key.equals("formed");
                case "extendedae" -> key.equals("powered");
                default -> false;
            };
            if (necessary && !Boolean.TRUE.equals(state.getValue(property))) return false;
            if (key.equals("state") && host.toString().equals("ae2:controller")
                    && !"online".equalsIgnoreCase(state.getValue(property).toString())) return false;
            if (key.equals("assembled") && host.toString().equals("complicated_bees:mellarium_controller")
                    && "none".equalsIgnoreCase(state.getValue(property).toString())) return false;
        }
        return true;
    }
}
