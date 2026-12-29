package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Lamplighter (#3751). The lamp owns its schedule, location and energy. */
public final class DuskLamps {
    private static final String MOD = "light_bulb_addon_create_crafts_and__addions";
    static final ResourceLocation BULB = ResourceLocation.fromNamespaceAndPath(MOD, "light_bulb");
    private static final String KEY = "exile_core:dusk";

    private DuskLamps() {}

    public static boolean supports(BlockState state) {
        return supports(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    static boolean supports(ResourceLocation id) {
        return MOD.equals(id.getNamespace()) && switch (id.getPath()) {
            case "industrial_lamp", "room_lamp" -> true;
            default -> false;
        };
    }

    public static boolean toggle(BlockEntity lamp) {
        boolean on = toggle(lamp.getPersistentData());
        lamp.setChanged();
        return on;
    }

    static boolean toggle(CompoundTag data) {
        boolean on = !scheduled(data);
        if (on) data.putBoolean(KEY, true);
        else data.remove(KEY);
        return on;
    }

    static boolean scheduled(CompoundTag data) { return data.getBoolean(KEY); }

    public static boolean waitingForDusk(BlockEntity lamp) {
        var level = lamp.getLevel();
        return level != null && scheduled(lamp.getPersistentData())
                && !LocalSky.isNightAt(level, lamp.getBlockPos());
    }
}
