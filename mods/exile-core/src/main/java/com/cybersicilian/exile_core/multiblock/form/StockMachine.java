package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** A processor whose input and finished goods use the same stock in the panel and in the world. */
public interface StockMachine extends FormedBehaviour, MachinePanelSource {
    StockPort ports(FormedMachine machine);
    float progress(FormedMachine machine);

    @Override default List<MachineSettings.Def> settings() { return List.of(MachineSettings.RUN, MachineSettings.REDSTONE); }
    @Override default MachinePanel.Flow flow(FormedMachine m) { return ports(m).flow(progress(m)); }
    @Override default boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return ports(m).act(player, action, arg, value);
    }
}
