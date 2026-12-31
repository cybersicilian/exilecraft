package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.DistrictNetwork;
import com.cybersicilian.exile_command.role.work.DistrictPegs;
import com.cybersicilian.exile_command.role.work.DistrictStatus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Shared district actions. The Command Post and Charter now open the same Zones table. */
final class DistrictTable {
    private DistrictTable() {}

    /** Steps a row's peg through its kind's options: forward on a left click, back on a right. */
    static void stepPeg(DistrictTray.Shown d, int step) {
        List<String> options = DistrictPegs.options(d.kind());
        if (options.size() < 2 || Minecraft.getInstance().getConnection() == null) return;
        int at = Math.max(0, options.indexOf(d.view().peg()));
        PacketDistributor.sendToServer(new DistrictNetwork.Peg(d.view().id(), options.get(Math.floorMod(at + step, options.size()))));
    }

    /** "No axe, dry: 12 cells", worded from the lack keys. */
    static String lacks(DistrictStatus.Status s) {
        List<String> words = new ArrayList<>();
        for (String l : s.lacks()) {
            int colon = l.indexOf(':');
            String key = "district_lack.exile_command." + (colon < 0 ? l : l.substring(0, colon));
            words.add(colon < 0 ? Component.translatable(key).getString() : Component.translatable(key, l.substring(colon + 1)).getString());
        }
        return String.join(", ", words);
    }
}
