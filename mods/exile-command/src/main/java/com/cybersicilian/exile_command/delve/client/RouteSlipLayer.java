package com.cybersicilian.exile_command.delve.client;

import com.cybersicilian.exile_command.delve.RouteSlip;
import com.cybersicilian.exile_command.delve.WaysDown;
import com.cybersicilian.exile_core.map.MapLayers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The map's mark for each route slip the player carries (#2663): the way's spot, ringed in a guide's ochre, with the
 * slip as its icon and the way's name on hover. Read from the client's own inventory, so it needs no packet; when the
 * slip fades ({@link RouteSlip}) the mark goes with it. Registered only where Exile Core is loaded.
 */
public final class RouteSlipLayer implements MapLayers.Layer {
    static final int OCHRE = 0xFFD8A040;

    public static void register() {
        MapLayers.register(new RouteSlipLayer());
    }

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        var player = Minecraft.getInstance().player;
        if (player == null) return List.of();
        List<MapLayers.Mark> out = new ArrayList<>();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            Optional<WaysDown.Way> way = RouteSlip.way(stack);
            if (way.isEmpty() || !way.get().dimension().equals(view.dimension().location())) continue;
            var at = way.get().at();
            if (view.contains(at.getX() + 0.5, at.getZ() + 0.5)) {
                out.add(new MapLayers.Mark(at.getX() + 0.5, at.getZ() + 0.5, OCHRE, stack.copyWithCount(1), way.get().name()));
            }
        }
        return out;
    }
}
