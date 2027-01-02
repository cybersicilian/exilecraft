package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile_frontier.reach.ReachWorks.*;

/** One ordered set of paid outlets, one shared tick budget. Only accepted FE leaves the bank. */
final class StormLines {
    private StormLines() {}

    static ListTag lines(FormedMasterBlockEntity ground) {
        return state(ground).getList("lines", Tag.TAG_COMPOUND);
    }

    static void distribute(FormedMasterBlockEntity ground, ServerLevel level) {
        var data = state(ground);
        int stored = data.getInt("fe");
        var lines = lines(ground);
        if (stored <= 0 || lines.isEmpty()) return;
        int tier = GROUND.tier(ground);
        int remaining = tier * StormBank.OUTPUT;
        for (boolean priority : new boolean[]{true, false}) {
            int start = Math.floorMod(data.getInt("cursor"), lines.size());
            for (int i = 0; i < lines.size() && remaining > 0; i++) {
                var line = lines.getCompound((i + start) % lines.size());
                if (line.getBoolean("priority") != priority) continue;
                int offer = Math.min(remaining, StormBank.allowance(stored, tier, priority));
                if (offer == 0) break;
                int sent = deliver(level, line, offer);
                if (sent == 0) continue;
                remaining -= sent;
                stored -= sent;
                data.putInt("fe", stored);
                data.putInt("cursor", (i + start + 1) % lines.size());
                ground.setChanged();
            }
        }
    }

    private static int deliver(ServerLevel level, CompoundTag line, int offer) {
        if (line.hasUUID("id")) {
            var target = resolve(level.getServer(), line);
            if (!active(target) || kind(target) == GROUND || kind(target) == VEIL) return 0;
            return charge(target, offer);
        }
        var at = location(line, "at");
        if (!ready(level, at) || !at.dimension().equals(level.dimension())) return 0;
        var pos = at.pos();
        if (FormedParts.isFormed(level.getBlockState(pos)) || !line.getString("block").equals(
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString()))
            return 0;
        var side = Direction.byName(line.getString("side"));
        if (side == null) return 0;
        var device = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        if (device == null || !device.canReceive()) return 0;
        int accepted = Math.clamp(device.receiveEnergy(offer, true), 0, offer);
        return accepted == 0 ? 0 : Math.clamp(device.receiveEnergy(accepted, false), 0, accepted);
    }

    static FormedMasterBlockEntity station(FormedMasterBlockEntity ground, ReachWorks works) {
        var lines = lines(ground);
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.getCompound(i);
            if (!line.getString("station").equals(works.name())) continue;
            var master = resolve(((ServerLevel) ground.level()).getServer(), line);
            if (master != null && works.matches(master)) return master;
        }
        return null;
    }
}
