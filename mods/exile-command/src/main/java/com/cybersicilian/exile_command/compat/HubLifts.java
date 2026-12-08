package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.delve.WaysDown;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_commons.world.TownLedgerBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * A hub's lift to the seam (#2757, docs/cavern-towns.md § The way in) where the rest of the game looks for it: a way
 * down the delve guides know ({@link WaysDown}, kind {@code hub_lift}, at the spot outside its gate at the hall), and a
 * line on the town's page in the Town Ledger with its drop and where to board. Only called once {@code ModList} says
 * Commons is loaded.
 */
public final class HubLifts {
    static final String KIND = "hub_lift";

    private HubLifts() {
    }

    public static void install() {
        WaysDown.register(HubLifts::near);
        TownLedgerBlock.LINES.add(HubLifts::line);
    }

    /** Every hub lift in this level (a layer holds a few hubs; the asker picks the nearest). */
    static List<WaysDown.Way> near(ServerLevel level, BlockPos from) {
        List<WaysDown.Way> out = new ArrayList<>();
        for (TownBuilds.Town t : TownBuilds.get(level).towns().values()) {
            if (t.lift != null) out.add(new WaysDown.Way(KIND, level.dimension().location(), t.lift));
        }
        return out;
    }

    /** "Lift to the seam: 120 blocks down. Board at x, z." */
    static Optional<Component> line(ServerLevel level, com.cybersicilian.exile_commons.world.SettlementData.Town town) {
        return TownBuilds.get(level).existing(town.settlement.id).filter(t -> t.lift != null)
                .map(t -> Component.translatable("exile_command.ledger.lift", t.liftDrop, t.lift.getX(), t.lift.getZ()));
    }
}
