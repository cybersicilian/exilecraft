package com.li64.tide.registries.items;

import com.li64.tide.compat.CatchGates;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class DepthMeterItem extends AbstractInformationalItem {
    public DepthMeterItem(Properties properties) {
        super(properties, Component.translatable("item.tide.depth_meter.desc"));
    }

    // Friendsgiving fork (FORK.md, change 12): the reading carries a depth hazard's band, "depth;band", when one is there.
    @Override
    public String getResult(ServerLevel level, ServerPlayer player) {
        String depth = Integer.toString(level.getSeaLevel() - player.blockPosition().getY());
        int band = CatchGates.depthBand(player);
        return band > 0 ? depth + ";" + band : depth;
    }

    @Override
    public Component parseResult(String result) {
        String[] parts = result.split(";", 2);
        int depth = Integer.parseInt(parts[0]);
        char addition = depth > 0 ? '-' : '+';
        Component reading = Component.literal(addition + parts[0].replace("-", "") + " m");
        return parts.length < 2 ? reading : Component.translatable("item.tide.depth_meter.band", reading, parts[1]);
    }

    @Override
    public int updatePeriod() {
        return 5;
    }
}
