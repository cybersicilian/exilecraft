package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The room card's machine lines (#2454, docs/houses.md § The room you stand in): each machine in the room that has a
 * panel (a station's slate, the Cook's Table, a workshop table, the carpenter's table, the smithy's anvil, a formed or IE
 * machine, #2589) says what it is doing now, in its own State band's words, so the card tells what the room's machines
 * are up to and the plate on each is where to act on it. The card reads; the panels control. Hosts are found by
 * {@link MachinePanels#host} on the blocks the room's air touches (a host the room only touches counts: a wall
 * machine), one line per host, at most {@value #MOST}. The card is read again every few seconds while you stay
 * ({@link RoomCards}), so a line is at most that old.
 */
final class PanelRoomFacts {
    /** Most machine lines on one card: the card stays a glance. */
    static final int MOST = 4;

    private PanelRoomFacts() {}

    static void add(RoomFacts.Here h, List<RoomCard.Fact> out) {
        ServerLevel level = h.level();
        Map<BlockPos, MachineHost> hosts = new LinkedHashMap<>();
        Set<BlockPos> seen = new HashSet<>();
        for (Pos p : h.room().interior()) {
            BlockPos cell = new BlockPos(p.x(), p.y(), p.z());
            for (Direction d : Direction.values()) {
                BlockPos at = cell.relative(d);
                if (!seen.add(at) || !level.isLoaded(at)) continue;
                BlockState s = level.getBlockState(at);
                if (s.isAir()) continue;
                MachinePanels.host(level, at).ifPresent(host -> hosts.putIfAbsent(host.controllerPos(), host));
                if (hosts.size() >= MOST) break;
            }
            if (hosts.size() >= MOST) break;
        }
        for (MachineHost host : hosts.values()) out.add(fact(level, host));
    }

    /** One machine's line: its block's icon and its State band's why, toned by the kind. */
    private static RoomCard.Fact fact(ServerLevel level, MachineHost host) {
        MachinePanel.State state = host.state();
        Item icon = level.getBlockState(host.controllerPos()).getBlock().asItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(icon == Items.AIR ? Items.REDSTONE_TORCH : icon);
        Component line = Component.translatable("exile_core.room_card.machine", host.name(), state.why());
        return new RoomCard.Fact(id, "", line, tone(state.kind()));
    }

    private static RoomCard.Tone tone(MachinePanel.Kind kind) {
        return switch (kind) {
            case WORKING, HOT -> RoomCard.Tone.GOOD;
            case STARVED, BLOCKED -> RoomCard.Tone.LACK;
            case IDLE -> RoomCard.Tone.PLAIN;
        };
    }
}
