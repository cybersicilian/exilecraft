package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.role.growth.Blueprint;
import com.cybersicilian.exile_command.role.growth.Blueprints;
import com.cybersicilian.exile_command.role.growth.Commissions;
import com.cybersicilian.exile_command.role.growth.StageSteps;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_command.role.growth.TownTemplates;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A building the town commissioned is that building (docs/commissions.md, #3619): its rooms count as the work room of
 * the trades its kind houses, and a storehouse's as a storehouse, however the planner furnished them. A building the
 * player raises by hand is still read by its furniture alone.
 */
public final class CommonsDeeds {
    /** How far inside the plan's box a room must reach: clear of the eaves and the walls, so a neighbour never counts. */
    private static final int INSET = 2;

    private CommonsDeeds() {
    }

    public static void install() {
        TownRooms.deeds = CommonsDeeds::of;
    }

    static List<TownRooms.Deed> of(ServerLevel level, SettlementData.Town town) {
        Optional<TownBuilds.Town> builds = TownBuilds.get(level).existing(town.settlement.id);
        if (builds.isEmpty()) return List.of();
        TownTemplates kept = TownTemplates.get(level);
        List<TownRooms.Deed> out = new ArrayList<>();
        for (TownBuilds.Site site : builds.get().sites.values()) {
            String id = kept.kind(site.blueprint);
            Optional<Commission.Kind> kind = Commissions.KINDS.stream().filter(k -> k.id().equals(id)).findFirst();
            Optional<Blueprint> plan = Blueprints.INSTANCE.get(site.blueprint);
            if (kind.isEmpty() || plan.isEmpty()) continue;
            Set<RoomType> types = EnumSet.noneOf(RoomType.class);
            for (String trade : kind.get().trades()) {
                Profession job = DailyTick.professions.get(trade);
                if (job != null && job.workRoom() != null) types.add(job.workRoom());
            }
            if (kind.get().store()) types.add(RoomType.STOREHOUSE);
            if (types.isEmpty()) continue;
            BlockPos size = plan.get().variants().get(0).stages().get(0).size();
            BlockPos a = StageSteps.place(site.origin, site.rotation, size, new BlockPos(INSET, 0, INSET));
            BlockPos b = StageSteps.place(site.origin, site.rotation, size, new BlockPos(size.getX() - 1 - INSET, size.getY(), size.getZ() - 1 - INSET));
            out.add(new TownRooms.Deed(BoundingBox.fromCorners(a.below(2), b), types));
        }
        return out;
    }
}
