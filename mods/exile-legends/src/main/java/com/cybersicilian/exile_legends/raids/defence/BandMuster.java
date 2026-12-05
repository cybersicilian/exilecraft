package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_legends.raids.RaidData;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The nightly bands and the town's defence (#1911; docs/plans/tower-defence-deepening.md phase 6). A band musters on
 * the side its roles pull hardest toward, as an invasion's later waves do: a biter band (fighters and erupters) where
 * the fewest guns reach, climbers where a wall has no lip. Its horn puts the town's Command Post alarm to battle, and
 * when the band is gone the town stands down (to alert if a herald's word stands, else peace).
 */
public final class BandMuster {
    private BandMuster() {
    }

    /**
     * The spot {@code distance} blocks out from {@code center} on the side the band's {@code roles} pull hardest toward,
     * on the surface; null when the edge chooses nothing (no walls, every side alike) or that side isn't ticking, so the
     * band keeps the side it drew.
     */
    @Nullable
    public static BlockPos weakSide(ServerLevel level, BlockPos center, List<RaidRole> roles, int distance, Random rng) {
        Map<RaidRole, Integer> points = new EnumMap<>(RaidRole.class);
        for (RaidRole r : roles) points.merge(r, 1, Integer::sum);
        double first = rng.nextDouble() * Math.PI * 2;
        int side = Approach.weakest(WallSurvey.read(level, center, first), points);
        if (side < 0) return null;
        double a = Approach.angle(first, side);
        BlockPos p = new BlockPos(center.getX() + (int) Math.round(Math.cos(a) * distance), center.getY(),
                center.getZ() + (int) Math.round(Math.sin(a) * distance));
        if (!level.isPositionEntityTicking(p)) return null;
        return new BlockPos(p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    /**
     * The band's horn sounded at its town: the band keeps its muster bearing and roles for the Command Post's survey
     * (#1946), and the town's posts go to battle.
     */
    public static void arrived(ServerLevel level, RaidData.Active raid, BlockPos center, BlockPos muster, List<RaidRole> roles) {
        raid.musterAngle = Math.atan2(muster.getZ() - center.getZ(), muster.getX() - center.getX());
        for (RaidRole r : roles) if (!raid.roles.contains(r.id())) raid.roles.add(r.id());
        if (CommandDefence.loaded()) Alarms.cause(level, raid.town, Alarm.Cause.WAVE);
    }

    /** The roles a band brought, as the post names them; the line's fighters go without saying, as the herald's do. */
    static Set<RaidRole> roles(RaidData.Active raid) {
        Set<RaidRole> out = EnumSet.noneOf(RaidRole.class);
        for (String id : raid.roles) {
            try {
                RaidRole r = RaidRole.parse(id);
                if (r != RaidRole.FIGHTER) out.add(r);
            } catch (IllegalArgumentException ignored) {
                // a role from a later version reads as nothing
            }
        }
        return out;
    }

    /** The band is gone (its leader slain, escaped, or the band faded): the town stands down. */
    public static void gone(ServerLevel level, UUID town) {
        if (CommandDefence.loaded()) Alarms.cause(level, town, Alarm.Cause.CALM);
    }
}
