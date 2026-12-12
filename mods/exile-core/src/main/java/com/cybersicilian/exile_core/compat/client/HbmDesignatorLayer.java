package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.compat.hbm.HbmDesignatorMap;
import com.cybersicilian.exile_core.map.MapLayers;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The atlas's half of the missile designator (#3413): while a player holds the port's target designator, a right-click
 * on the open atlas marks that column on it ({@link HbmDesignatorMap.Pick}), and the mark it holds shows on the atlas
 * and minimap as the designator ringed in red.
 */
public final class HbmDesignatorLayer implements MapLayers.Layer {
    static final int RING = 0xFFE03020;

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.level().dimension() != view.dimension()) return List.of();
        ItemStack s = HbmDesignatorMap.held(p);
        BlockPos t = s.isEmpty() ? null : HbmDesignatorMap.target(s);
        if (t == null || !view.contains(t.getX() + 0.5, t.getZ() + 0.5)) return List.of();
        return List.of(new MapLayers.Mark(t.getX() + 0.5, t.getZ() + 0.5, RING, s.copyWithCount(1),
                Component.translatable("hbm.designator.target", t.getX(), t.getY(), t.getZ())));
    }

    @Override
    public boolean order(MapLayers.View view, int x, int z, boolean add) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !view.full() || HbmDesignatorMap.held(p).isEmpty()) return false;
        PacketDistributor.sendToServer(new HbmDesignatorMap.Pick(x, z));
        return true;
    }
}
