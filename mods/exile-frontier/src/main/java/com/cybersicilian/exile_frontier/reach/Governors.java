package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile.rules.units.RotaryDrive;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedService;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import static com.cybersicilian.exile_frontier.reach.ReachWorks.*;

/** One shared beat for the linked shafts. A sleeping or obstructed frame takes no motion. */
final class Governors {
    private static final String SHAFT = "exile_frontier:shaft";
    private Governors() {}

    static boolean connect(ServerPlayer player, FormedMasterBlockEntity mill, FormedMasterBlockEntity target) {
        if (target == null || target.level() != mill.level() || !owned(player, target) || !FormedService.canDrive(target)) {
            tell(player, "Choose a crank-driven production frame in this world.");
            return false;
        }
        var data = state(mill);
        var links = data.getList("governors", Tag.TAG_COMPOUND);
        if (links.size() >= MILL.tier(mill) * 16) {
            tell(player, "Fit another governor axle.");
            return false;
        }
        for (int i = 0; i < links.size(); i++) {
            if (at(target).equals(location(links.getCompound(i), "at"))) {
                tell(player, "Already governed.");
                return false;
            }
        }
        var link = new CompoundTag();
        locate(link, "at", at(target));
        var shaft = UUID.randomUUID();
        link.putUUID("shaft", shaft);
        target.data().putUUID(SHAFT, shaft);
        target.setChanged();
        player.getMainHandItem().consume(1, player);
        links.add(link);
        data.put("governors", links);
        mill.changed();
        return true;
    }

    static void pulse(FormedMasterBlockEntity mill, ServerLevel level) {
        var data = state(mill);
        var links = data.getList("governors", Tag.TAG_COMPOUND);
        int stored = data.getInt("fe");
        int start = Math.floorMod(data.getInt("governor_cursor"), Math.max(1, links.size()));
        for (int i = 0; i < links.size() && stored >= RotaryDrive.REVOLUTION; i++) {
            int index = (i + start) % links.size();
            var link = links.getCompound(index);
            var pos = location(link, "at");
            if (!ready(level, pos) || !level.dimension().equals(pos.dimension()) || !link.hasUUID("shaft")) continue;
            var target = FormedParts.loadedMaster(level, pos.pos()).orElse(null);
            if (target == null || !target.data().hasUUID(SHAFT)
                    || !target.data().getUUID(SHAFT).equals(link.getUUID("shaft"))) continue;
            int used = FormedService.drive(target, RotaryDrive.REVOLUTION);
            if (used <= 0) continue;
            stored -= used;
            data.putInt("fe", stored);
            data.putInt("governor_cursor", index + 1);
            mill.setChanged();
        }
    }
}
