package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.delve.WaysDown;
import com.cybersicilian.exile_command.role.growth.HubLift;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_core.hints.HintPlaces;
import com.cybersicilian.exile_commons.world.TownLedgerBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hub's lift to the seam (#2757, docs/cavern-towns.md § The way in) where the rest of the game looks for it: a way
 * down the delve guides know ({@link WaysDown}, kind {@code hub_lift}, at the spot outside its gate at the hall), and a
 * line on the town's page in the Town Ledger with its drop and where to board, and a place for Core's how-to cards
 * ({@link HintPlaces}, {@code place:exile_command:hub_lift}, #2780): look at any part of the lift's top at the hall and
 * its card stands by the pulley, once. A made way, so the guides sell it over the bare seam under the hall (#2779).
 * Only called once {@code ModList} says Commons is loaded.
 */
public final class HubLifts {
    static final String KIND = "hub_lift";
    /** The place name its how-to card matches ({@code place:exile_command:hub_lift}). */
    static final String PLACE = "exile_command:" + KIND;
    /** Create's elevator pulley, named by id (Exile Command does not compile against Create). */
    static final ResourceLocation PULLEY = ResourceLocation.parse("create:elevator_pulley");

    private HubLifts() {
    }

    public static void install() {
        WaysDown.register(HubLifts::near);
        TownLedgerBlock.LINES.add(HubLifts::line);
        HintPlaces.register(HubLifts::place);
    }

    /** The lift whose top at the hall holds {@code pos}, as a place whose card stands by its pulley; a few towns compared. */
    static Optional<HintPlaces.Place> place(ServerLevel level, BlockPos pos, BlockState state) {
        for (TownBuilds.Town t : TownBuilds.get(level).towns().values()) {
            BlockPos l = t.lift;
            if (l == null || !HubLift.atTop(l.getX(), l.getY(), l.getZ(), pos.getX(), pos.getY(), pos.getZ())) continue;
            int[] p = HubLift.pulleyFrom(l.getX(), l.getY(), l.getZ());
            BlockPos pulley = new BlockPos(p[0], p[1], p[2]);
            // Only a lift with its pulley standing: without Create the shaft has a ladder and nothing to teach.
            if (!PULLEY.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pulley).getBlock()))) return Optional.empty();
            return Optional.of(new HintPlaces.Place(PLACE, pulley));
        }
        return Optional.empty();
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
