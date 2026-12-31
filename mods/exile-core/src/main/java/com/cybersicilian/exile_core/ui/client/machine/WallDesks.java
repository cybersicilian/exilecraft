package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.multiblock.panel.PanelPages;
import com.cybersicilian.exile_core.multiblock.panel.PanelPages.View;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.multiplayer.ClientLevel;

/** Keep an explicit drawer selection at its physical station. Neighbours can
 * open the same instrument, but never acquire an active drag or network grip. */
final class WallDesks {
    private WallDesks() {}
    private record Position(ResourceLocation dimension,BlockPos origin,ResourceLocation machine,
                            BlockPos offset,Direction face) {}
    // Local to this player's connection. No world, inventory, player or permission references.
    private static final LinkedHashMap<Position,View> choices = new LinkedHashMap<>(64,.75f,true);
    static void clear() { choices.clear(); }
    private static void remember(Position at,View view) {
        choices.put(at,view);
        if (choices.size()>512) choices.pollFirstEntry();
    }

    static void approach(ClientLevel level,BlockPos origin,Plate plate,PlateDesk desk) {
        if (!(level.getBlockEntity(origin) instanceof FormedMasterBlockEntity master)) return;
        var address=new Position(level.dimension().location(),origin.immutable(),master.definition(),
                plate.control().immutable(),plate.face());
        var saved=choices.get(address);
        var defaults=new View(desk.page().name(),0);
        var selected=PanelPages.spread(1,desk.banks(),i->saved==null?defaults:saved).getFirst();
        desk.open(selected,view->remember(address,view));
    }
}
