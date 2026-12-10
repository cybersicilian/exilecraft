package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.EdgeWalk;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.post.Defences;
import com.cybersicilian.exile_core.defense.ListeningDrums;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionMuster;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The raids' view of the Command Post (#1908, #1922), called only once {@link #loaded} says it is there. It tells the
 * post what the raiders read of a town ({@link #survey}: the eight stretches as {@link WallSurvey} reads them, the side
 * and roles a herald or the night's invasion brings, where each role aims, the turrets, the stores a thief would take
 * from and the roofs a fire-thrower would light, and the shore, ground and stand-offs {@link OffWall} reads), who counts
 * as an invader, and moves the town's alarm with the invasion: a herald sets alert, each wave battle, the end peace; a
 * listening drum that hears a sapper rings the nearest bell ({@link #dug}); a bell a player rings lures the next wave
 * to its side ({@link #lure}).
 */
public final class CommandDefence {
    /** How far round the town's middle the post counts roofs that burn. */
    static final int ROOFS = 32;

    private CommandDefence() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("exile_command");
    }

    /** Puts the survey and the invader test into the post's hook (at setup, by {@link DefenceHooks}). */
    static void install() {
        Defences.install(CommandDefence::survey, e -> InvasionManager.invader(e) || RaidManager.inBand(e) || RaiderRoles.marching(e));
        Defences.installLure(CommandDefence::lure);
    }

    /** A bell rung as a lure in {@code town} (#1912): the town's invasion under way sends its next wave to the bell's side. */
    static void lure(ServerLevel level, BlockPos bell, UUID town) {
        InvasionData data = InvasionData.get(level.getServer());
        InvasionData.Active a = data.active;
        if (a == null || !a.town.equals(town) || !level.dimension().location().toString().equals(a.dimension)) return;
        InvasionMuster.lure(a, bell);
        data.setDirty();
    }

    /** A herald named the town ({@code standing}), or its word lapsed. */
    public static void herald(ServerLevel level, UUID town, boolean standing) {
        Alarms.herald(level, town, standing);
    }

    /** A wave came in on the town. */
    public static void wave(ServerLevel level, UUID town) {
        Alarms.cause(level, town, Alarm.Cause.WAVE);
    }

    /** The invasion on the town ended, however it ended. */
    public static void over(ServerLevel level, UUID town) {
        Alarms.herald(level, town, false);
        Alarms.cause(level, town, Alarm.Cause.OVER);
    }

    static Optional<Defences.Survey> survey(ServerLevel level, BlockPos center, UUID town) {
        InvasionData data = InvasionData.get(level.getServer());
        double first = 0;
        int side = -1;
        BlockPos goal = center;
        Set<RaidRole> named = Set.of();
        boolean heralded = false;
        if (data.active != null && data.active.town.equals(town)) {
            first = data.active.firstAngle;
            side = data.active.lastSide;
            named = roles(data.active.named);
            goal = new BlockPos(data.active.targetX, data.active.targetY, data.active.targetZ);
        } else if (data.herald != null && data.herald.town().equals(town)) {
            first = data.herald.angle();
            side = 0; // the first wave comes from the herald's side
            named = roles(data.herald.roles());
            heralded = true;
        } else {
            // A nightly band at the town (#1946): its muster bearing is the side, its roles the ones named.
            RaidData.Active band = RaidData.get(level.getServer()).active;
            if (band != null && band.town.equals(town) && !Double.isNaN(band.musterAngle)) {
                first = band.musterAngle;
                side = 0;
                named = BandMuster.roles(band);
            }
        }
        List<BlockPos> turrets = WallSurvey.turrets(level, center);
        List<BlockPos> guns = WallSurvey.armed(level, turrets); // a dry turret holds nobody off (#1924)
        List<Front> fronts = new ArrayList<>(Approach.SIDES);
        List<Integer> barriers = new ArrayList<>(Approach.SIDES);
        for (int s = 0; s < Approach.SIDES; s++) {
            EdgeWalk.Reach r = WallSurvey.reach(level, center, Approach.angle(first, s), guns);
            fronts.add(r.front());
            barriers.add(r.at());
        }
        Map<RaidRole, BlockPos> aims = new EnumMap<>(RaidRole.class);
        if (side >= 0) {
            Set<RaidRole> coming = named;
            RaiderRoles.aims(level, center, Approach.angle(first, side)).forEach((r, p) -> {
                if (coming.isEmpty() || coming.contains(r)) aims.put(r, p);
            });
        }
        return Optional.of(new Defences.Survey(first, List.copyOf(fronts), List.copyOf(barriers), side, named, heralded, aims,
                turrets, openStores(level, center), burningRoofs(level, center), OffWall.landings(level, center),
                OffWall.bareGround(level, goal, center), OffWall.outranged(level, center, first, guns)));
    }

    /**
     * A sapper dug where a listening drum hears it (#1946): the alarm bell nearest the first drum that heard rings,
     * calling the town to battle with its guards at the bell, unless the town is at battle already (so a sapper at work
     * doesn't toll the bell at every block).
     */
    public static void dug(ServerLevel level, BlockPos at) {
        for (BlockPos drum : ListeningDrums.hearing(level, at)) {
            Optional<BlockPos> bell = Alarms.nearestBell(level, drum, Alarms.BELL_REACH);
            if (bell.isEmpty()) continue;
            if (Alarms.state(level, Alarms.town(level, bell.get())) != Alarm.State.BATTLE) Alarms.ring(level, bell.get());
            return;
        }
    }

    private static Set<RaidRole> roles(List<RaidRole> roles) {
        return roles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(roles));
    }

    /** Stores round the town with anything in them that aren't strongboxes: what a thief goes for ({@code ThiefGoal}). */
    static int openStores(ServerLevel level, BlockPos center) {
        int n = 0, cx = center.getX() >> 4, cz = center.getZ() >> 4, r = RaidManager.AIR_RADIUS;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos p : List.copyOf(chunk.getBlockEntities().keySet())) {
                    if (!chunk.getBlockState(p).is(RaiderRoles.STRONGBOXES) && stocked(level, p)) n++;
                }
            }
        }
        return n;
    }

    private static boolean stocked(ServerLevel level, BlockPos p) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        if (h == null) return false;
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    /**
     * Tops within {@link #ROOFS} blocks of the middle that burn with air over them, as a fire-thrower picks its marks
     * ({@code ArsonGoal}); trees are not roofs. Loaded ground only.
     */
    static int burningRoofs(ServerLevel level, BlockPos center) {
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -ROOFS; dx <= ROOFS; dx++) {
            for (int dz = -ROOFS; dz <= ROOFS; dz++) {
                if (dx * dx + dz * dz > ROOFS * ROOFS) continue;
                int x = center.getX() + dx, z = center.getZ() + dz;
                if (!level.isLoaded(p.set(x, center.getY(), z))) continue;
                p.setY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && s.isFlammable(level, p, Direction.UP)) n++;
            }
        }
        return n;
    }
}
