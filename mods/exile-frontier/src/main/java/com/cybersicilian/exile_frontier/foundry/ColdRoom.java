package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.archon.ArchonEntity;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Cold Room, the hatch over it and the Archon's Stair between them (docs/bosses/22-archon.md § Summon and arena;
 * #3221). The Archon's workshop is a round vault of Foundry stone north of the Wake Hall and {@link #DROP} blocks under
 * its floor: the twelfth pod in a copper casing on a plinth in the middle, eleven prototype cryopods in the wall at
 * 30° steps (the twelfth place, six o'clock, is the door), a lane of ice-glass from each pod to the plinth and twelve
 * relay lamps on chains. It is built with the Foundry, sealed, and an older world gets it on its next start.
 *
 * <p><b>The hatch.</b> Once the Hollow Star has fallen ({@code boss/hollow_star}) and someone stands in the hall, a
 * patch of the hall's floor in front of the north wall's middle pod frosts into glass, then drops away onto the stair
 * ({@link #HATCH}). <b>The wake.</b> When the first player crosses the room's door the twelfth pod runs the cycle every
 * player knows from their own deaths, and the Archon steps out of it. He wakes again each time someone comes down while
 * he has not fallen and is not there (a wipe that let him go).
 *
 * <p><b>Digging in.</b> No block of the stair's shell may be broken before the hatch opens, nor any of the room's own
 * (walls, floor, dome, plinth, casing, pods) before he falls; after that it is ordinary Foundry stone. What players
 * place inside they may take down again.
 *
 * <p>The numbers differ from the plan's where its own did not meet: a stair that drops {@link #DROP} blocks going north
 * from the hatch ends 28 blocks north of it, so the room's centre lies at z {@link #CENTRE_Z}, not 34 north of the
 * hall; and the hatch is three cells long, not two, so that the third step clears the hall's floor.
 */
public final class ColdRoom {
    /** Set once the room is built, so a world is fitted only once. */
    public static final String BUILT = "wake_hall/cold_room";
    /** Set once the hatch has dropped away. */
    public static final String HATCH = "wake_hall/hatch";

    /** The room's interior radius, how far its floor lies under the hall's, its wall height and its dome's crown. */
    public static final int R = 20, DROP = 28, WALL_H = 16, DOME_H = 20;
    /** The hatch: x -1..1, z {@link #HATCH_Z} down to {@code HATCH_Z - HATCH_LEN + 1}, in the hall's floor. */
    static final int HATCH_Z = -5, HATCH_LEN = 3;
    /** The door's outer cell and the room's centre, on the hall's north-south axis. */
    public static final int DOOR_Z = HATCH_Z - DROP - 1, CENTRE_Z = DOOR_Z - R - 1;
    /** The wall's twelve places by the clock, twelve o'clock to the north; six is the door. */
    public static final int PLACES = 12, DOOR = 6;
    /** A lane's half width, and where it ends at the plinth. */
    public static final double LANE_HALF = 1.5, LANE_FROM = 2.5;
    private static final double INNER2 = (R + 0.5) * (R + 0.5), OUTER2 = (R + 2.5) * (R + 2.5);

    /** Ticks the hatch stands frosted before it drops away. */
    static final int FROST_TICKS = 100;
    private static final int STEP = 10;
    /** Server only, not saved: a hatch that was frosting when the server stopped frosts again. */
    private static int frosting = -1;
    private static int waking = -1;

    private ColdRoom() {
    }

    // ---- where things are --------------------------------------------------------------------------------------

    /** The Wake Hall's floor height, or {@link Integer#MIN_VALUE} before the hall is built. */
    public static int hallFloor(MinecraftServer server) {
        List<CryoData.Pod> pods = CryoData.get(server).pods();
        return pods.isEmpty() ? Integer.MIN_VALUE : pods.get(0).at().getY() - 1; // a sleeper stands one above the floor
    }

    /** The room's floor block at its centre, under the plinth; null before the room is built. */
    public static @Nullable BlockPos centre(MinecraftServer server) {
        int hall = hallFloor(server);
        return hall == Integer.MIN_VALUE || !FoundryData.get(server).hasFlag(BUILT) ? null
                : new BlockPos(0, hall - DROP, CENTRE_Z);
    }

    /** The unit vector from the centre to place {@code i} of the clock: {x, z}. */
    public static double[] toward(int i) {
        double a = Math.toRadians(30.0 * i);
        return new double[] {Math.sin(a), -Math.cos(a)};
    }

    /** Place {@code i}'s cell in the wall ring, as an offset from the centre: {x, z}. */
    static int[] place(int i) {
        double[] u = toward(i);
        return new int[] {(int) Math.round((R + 1) * u[0]), (int) Math.round((R + 1) * u[1])};
    }

    /** The way a pod at place {@code i} faces: the cardinal nearest the centre. */
    static Direction facing(int i) {
        double[] u = toward(i);
        if (Math.abs(u[0]) > Math.abs(u[1])) return u[0] > 0 ? Direction.WEST : Direction.EAST;
        return u[1] > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /** The lower block of the prototype pod at place {@code i} (never {@link #DOOR}). */
    public static BlockPos pod(BlockPos centre, int i) {
        int[] p = place(i);
        return centre.offset(p[0], 1, p[1]);
    }

    /** The lower block of the twelfth pod, in its casing on the plinth. */
    public static BlockPos twelfth(BlockPos centre) {
        return centre.above(2);
    }

    /** Where the Archon steps out to: the plinth's lip in front of the casing, facing the door. */
    public static Vec3 threshold(BlockPos centre) {
        return new Vec3(centre.getX() + 0.5, centre.getY() + 2.0, centre.getZ() + 2.5);
    }

    /**
     * The lane a spot on the floor lies in, by its offset from the centre: the place of its pod, or -1 for a wedge
     * between lanes. Inside the plinth's reach the lanes meet, and the nearest is given.
     */
    public static int lane(double dx, double dz) {
        int best = -1;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < PLACES; i++) {
            if (i == DOOR) continue;
            double[] u = toward(i);
            double along = dx * u[0] + dz * u[1];
            double off = Math.abs(dz * u[0] - dx * u[1]);
            if (along >= LANE_FROM && off <= LANE_HALF && off < least) {
                least = off;
                best = i;
            }
        }
        return best;
    }

    /** How high the open room stands over its floor at this offset: the wall's height, rising to the dome's crown. */
    static int ceiling(double d2) {
        return WALL_H + (int) Math.round((DOME_H - WALL_H) * Math.sqrt(Math.max(0.0, 1.0 - d2 / (double) (R * R))));
    }

    /** Whether an offset from the centre ({@code h} blocks over the floor block) is the room's open inside. */
    static boolean open(int dx, int h, int dz) {
        double d2 = dx * dx + dz * dz;
        return d2 <= INNER2 && h >= 1 && h <= ceiling(d2);
    }

    /** Whether an offset is the plinth or the casing on it. */
    private static boolean casing(int dx, int h, int dz) {
        return h >= 1 && (h == 1 ? Math.abs(dx) <= 2 && Math.abs(dz) <= 2 : h <= 5 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1);
    }

    /** Whether a block is one of the room's own: its walls, floor and dome, the plinth and the casing. */
    static boolean fabric(BlockPos pos, int hall) {
        int dx = pos.getX(), h = pos.getY() - (hall - DROP), dz = pos.getZ() - CENTRE_Z;
        double d2 = dx * dx + dz * dz;
        if (d2 > OUTER2 || h < -1 || h > ceiling(d2) + 2) return false;
        return !open(dx, h, dz) || casing(dx, h, dz);
    }

    /** Whether a block is in the stair's shell or the hatch over it. */
    static boolean stair(BlockPos pos, int hall) {
        if (Math.abs(pos.getX()) > 2) return false;
        int k = HATCH_Z - pos.getZ();
        if (k < 0 || k >= DROP) return false;
        if (pos.getY() == hall) return k < HATCH_LEN && Math.abs(pos.getX()) <= 1;
        return pos.getY() >= hall - k - 1 && pos.getY() <= Math.min(hall - k + 4, hall - 1);
    }

    /** Whether a spot is inside the room: for the fight, the music and the Foundry's guardians, which stay out. */
    public static boolean inside(MinecraftServer server, Vec3 at) {
        BlockPos c = centre(server);
        if (c == null) return false;
        double dx = at.x - (c.getX() + 0.5), dz = at.z - (c.getZ() + 0.5);
        return dx * dx + dz * dz <= INNER2 && at.y >= c.getY() && at.y <= c.getY() + DOME_H + 2;
    }

    /** The eleven prototype pods' lower blocks, by the clock from twelve. */
    public static List<BlockPos> pods(BlockPos centre) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < PLACES; i++) {
            if (i != DOOR) out.add(pod(centre, i));
        }
        return out;
    }

    // ---- building it -------------------------------------------------------------------------------------------

    /** Builds the room, the stair and the sealed hatch under a hall whose floor is at {@code hall}. */
    static void build(FoundryBuilder b, int hall) {
        int floor = hall - DROP;
        vault(b, floor);
        stairs(b, hall);
        for (int x = -1; x <= 1; x++) { // the door: three wide and three high through the wall
            for (int z = DOOR_Z; z <= DOOR_Z + 1; z++) {
                b.set(x, floor, z, FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
                for (int h = 1; h <= 3; h++) b.set(x, floor + h, z, Blocks.AIR);
            }
        }
        furnish(b, floor);
    }

    private static void vault(FoundryBuilder b, int floor) {
        Block brick = FrontierRegistries.FOUNDRY_BRICKS.get(), tile = FrontierRegistries.FOUNDRY_TILES.get();
        Block polished = FrontierRegistries.POLISHED_FOUNDRY_STONE.get(), band = FrontierRegistries.CHISELED_FOUNDRY_STONE.get();
        Block trim = FoundryPalette.copperTrim(0.2);
        for (int dx = -R - 2; dx <= R + 2; dx++) {
            for (int dz = -R - 2; dz <= R + 2; dz++) {
                double d2 = dx * dx + dz * dz;
                if (d2 > OUTER2) continue;
                int top = ceiling(d2) + 2, z = CENTRE_Z + dz;
                for (int h = -1; h <= top; h++) {
                    int y = floor + h;
                    if (open(dx, h, dz)) {
                        b.set(dx, y, z, Blocks.AIR);
                    } else if (h == 0 && d2 <= INNER2) {
                        int ring = (int) Math.round(Math.sqrt(d2));
                        boolean lane = lane(dx, dz) >= 0;
                        if (lane) b.set(dx, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS); // ice-glass (a stand-in; ice would slide)
                        else if (ring == 5 || ring == 14) b.set(dx, y, z, trim); // where the lanes meet; how far the cold comes in
                        else b.set(dx, y, z, ((dx + dz) & 1) == 0 ? tile : polished);
                    } else if (h == -1 && d2 <= INNER2 && lane(dx, dz) >= 0 && Math.floorMod(dx + dz, 3) == 0) {
                        b.set(dx, y, z, FrontierRegistries.LIT_RESONANCE_CRYSTAL.get()); // a cold glow up through the glass
                    } else if (h > WALL_H) {
                        b.set(dx, y, z, polished);
                    } else {
                        b.set(dx, y, z, h > 0 && h % 4 == 0 ? band : brick);
                    }
                }
            }
        }
    }

    /** The Archon's Stair: three wide, a step a block, north and down from under the hatch to the door. */
    private static void stairs(FoundryBuilder b, int hall) {
        Block brick = FrontierRegistries.FOUNDRY_BRICKS.get();
        BlockState step = FoundryBuilder.stair(FoundryPalette.shape("polished_foundry_stone_stairs"), Direction.SOUTH, false);
        for (int k = 0; k < DROP; k++) {
            int z = HATCH_Z - k, tread = hall - k;
            for (int y = tread - 1; y <= Math.min(tread + 4, hall - 1); y++) {
                for (int x = -2; x <= 2; x++) {
                    if (Math.abs(x) == 2 || y == tread - 1 || y == tread + 4) b.set(x, y, z, brick);
                    else if (y == tread) b.set(x, y, z, step);
                    else b.set(x, y, z, Blocks.AIR);
                }
            }
            if (k >= 5 && k % 5 == 0) b.set(0, tread + 3, z, FoundryBuilder.hanging(Blocks.SOUL_LANTERN));
        }
    }

    private static void furnish(FoundryBuilder b, int floor) {
        Block polished = FrontierRegistries.POLISHED_FOUNDRY_STONE.get(), copper = FoundryPalette.copperTrim(0.0);
        // The plinth and the twelfth pod's casing: copper on three sides and over, the pod's own glass to the door.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) b.set(dx, floor + 1, CENTRE_Z + dz, polished);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int h = 2; h <= 5; h++) {
                    boolean front = dx == 0 && dz == 1 && h <= 3;
                    if (dx == 0 && dz == 0 && h <= 4 || front) continue;
                    b.set(dx, floor + h, CENTRE_Z + dz, copper);
                }
            }
        }
        pod(b, new BlockPos(0, floor + 2, CENTRE_Z), Direction.SOUTH);
        b.set(0, floor + 4, CENTRE_Z, FoundryBuilder.LAMP);
        // The eleven prototypes in the wall, each facing in, a cold flame over it and its mouth clear.
        for (int i = 0; i < PLACES; i++) {
            if (i == DOOR) continue;
            int[] p = place(i);
            Direction facing = facing(i);
            int x = p[0], z = CENTRE_Z + p[1];
            b.set(x, floor, z, copper);
            pod(b, new BlockPos(x, floor + 1, z), facing);
            b.set(x, floor + 3, z, FrontierRegistries.CHISELED_FOUNDRY_STONE.get());
            for (int h = 1; h <= 2; h++) b.set(x + facing.getStepX(), floor + h, z + facing.getStepZ(), Blocks.AIR);
        }
        // Twelve relay lamps on chains, between the lanes.
        for (int i = 0; i < PLACES; i++) {
            double a = Math.toRadians(30.0 * i + 15.0);
            int dx = (int) Math.round(12.0 * Math.sin(a)), dz = (int) Math.round(-12.0 * Math.cos(a));
            int top = ceiling(dx * dx + dz * dz);
            for (int h = 10; h <= top; h++) b.set(dx, floor + h, CENTRE_Z + dz, Blocks.CHAIN);
            b.set(dx, floor + 9, CENTRE_Z + dz, FoundryBuilder.hanging(Blocks.SOUL_LANTERN));
        }
    }

    private static void pod(FoundryBuilder b, BlockPos lower, Direction facing) {
        BlockState state = FrontierRegistries.CRYOPOD.get().defaultBlockState().setValue(CryopodBlock.FACING, facing);
        b.set(lower.getX(), lower.getY(), lower.getZ(), state.setValue(CryopodBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(lower.getX(), lower.getY() + 1, lower.getZ(), state.setValue(CryopodBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Marks a freshly built Foundry as having its Cold Room. */
    static void built(FoundryData town) {
        town.setFlag(BUILT);
    }

    /** Fits a world whose Foundry was built before the Cold Room, once. */
    static void retrofit(MinecraftServer server, FoundryData town) {
        if (!town.foundryBuilt() || town.hasFlag(BUILT)) return;
        int hall = hallFloor(server);
        if (hall == Integer.MIN_VALUE) return;
        ServerLevel level = server.overworld();
        com.cybersicilian.exile_core.world.DropFreeBuild.run(level, () -> build(new FoundryBuilder(level), hall));
        town.setFlag(BUILT);
        ExileFrontier.LOG.info("Built the Cold Room under the Wake Hall, {} blocks down", DROP);
    }

    // ---- the hatch ---------------------------------------------------------------------------------------------

    private static List<BlockPos> hatch(int hall) {
        List<BlockPos> cells = new ArrayList<>();
        for (int k = 0; k < HATCH_LEN; k++) {
            for (int x = -1; x <= 1; x++) cells.add(new BlockPos(x, hall, HATCH_Z - k));
        }
        return cells;
    }

    /** The hatch frosts into glass: the first beat of its opening. */
    static void frost(ServerLevel level, int hall) {
        for (BlockPos p : hatch(hall)) {
            if (!level.getBlockState(p.above()).isAir()) level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(p, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos mid = new BlockPos(0, hall, HATCH_Z - 1);
        level.playSound(null, mid, FrontierRegistries.CRYOPOD_HISS.get(), SoundSource.BLOCKS, 2.0F, 0.7F);
    }

    /** The hatch drops away onto the stair, whose top step takes its first row's place. */
    static void open(ServerLevel level, int hall) {
        BlockState step = FoundryBuilder.stair(FoundryPalette.shape("polished_foundry_stone_stairs"), Direction.SOUTH, false);
        for (BlockPos p : hatch(hall)) {
            level.setBlock(p, p.getZ() == HATCH_Z ? step : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.05);
        }
        BlockPos mid = new BlockPos(0, hall, HATCH_Z - 1);
        level.playSound(null, mid, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.6F);
        level.playSound(null, mid, FrontierRegistries.CRYOPOD_UNSEAL.get(), SoundSource.BLOCKS, 2.0F, 0.8F);
        FoundryData.get(level.getServer()).setFlag(HATCH);
        ExileFrontier.LOG.info("The hatch in the Wake Hall's floor has opened onto the Archon's Stair");
    }

    /** Shuts the hatch again as the hall's floor (tests; an operator mending a world). */
    static void shut(ServerLevel level, int hall) {
        for (BlockPos p : hatch(hall)) level.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_ALL);
        FoundryData.get(level.getServer()).clearFlag(HATCH);
        frosting = -1;
    }

    // ---- the wake ----------------------------------------------------------------------------------------------

    /** The Archon, if he stands in his room. */
    public static @Nullable ArchonEntity archon(ServerLevel level, BlockPos centre) {
        List<ArchonEntity> there = level.getEntitiesOfClass(ArchonEntity.class,
                new AABB(centre).inflate(R + 4, DOME_H + 4, R + 4), ArchonEntity::isAlive);
        return there.isEmpty() ? null : there.get(0);
    }

    /** The twelfth pod opens and he steps out of it, facing the door, on whoever came down. */
    public static @Nullable ArchonEntity wake(ServerLevel level, BlockPos centre, @Nullable ServerPlayer first) {
        ArchonEntity archon = FrontierRegistries.ARCHON.get().create(level);
        if (archon == null) return null;
        Vec3 at = threshold(centre);
        archon.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        archon.setRoom(centre);
        if (first != null) archon.setTarget(first);
        level.addFreshEntity(archon);
        archon.reveal(); // S6 The Twelfth Pod, cut to his wake clip
        return archon;
    }

    /** Starts the twelfth pod's cycle with nobody in it; false when it is missing or already running. */
    static boolean cycle(ServerLevel level, BlockPos lower, String name, int iteration) {
        if (!(level.getBlockEntity(lower) instanceof CryopodBlockEntity pod) || pod.busy()) return false;
        pod.cycleEmpty(name, iteration);
        return true;
    }

    /** Runs the cycle of the prototype pod at place {@code i} (a vent): hiss, frost, unseal. False if it is busy. */
    public static boolean ventPod(ServerLevel level, BlockPos centre, int i) {
        if (i == DOOR) return false;
        // The name its panel bears (namePods) stays through the vent.
        CryopodBlockEntity pod = level.getBlockEntity(pod(centre, i)) instanceof CryopodBlockEntity p ? p : null;
        return cycle(level, pod(centre, i), pod == null ? "" : pod.sleeperName(), pod == null ? 0 : pod.iteration());
    }

    /**
     * The Archon's second phase: each prototype pod lights its panel with a sleeper's name from the Wake Hall ledger
     * ({@link CryoData#sleepers}), in the ledger's order from the pod by the door round the clock, the names coming
     * round again when there are fewer than eleven. Gives the places named as a mask (bit {@code i} for place
     * {@code i}); 0 when the ledger is empty or the pods are gone.
     */
    public static int namePods(ServerLevel level, BlockPos centre) {
        List<CryoData.Sleeper> sleepers = new ArrayList<>();
        for (CryoData.Sleeper s : CryoData.get(level.getServer()).sleepers()) {
            if (!s.name().isEmpty()) sleepers.add(s);
        }
        if (sleepers.isEmpty()) return 0;
        int mask = 0, n = 0;
        for (int step = 1; step < PLACES; step++) {
            int i = (DOOR + step) % PLACES;
            if (!(level.getBlockEntity(pod(centre, i)) instanceof CryopodBlockEntity pod)) continue;
            CryoData.Sleeper s = sleepers.get(n++ % sleepers.size());
            pod.label(s.name(), Math.max(1, s.iteration()));
            mask |= 1 << i;
        }
        return mask;
    }

    /** Shuts the prototype pod at place {@code i} again once its vent ends. */
    public static void sealPod(ServerLevel level, BlockPos centre, int i) {
        if (i != DOOR) CryopodBlock.setOpen(level, pod(centre, i), false);
    }

    /**
     * Wakes a player in the prototype pod at place {@code i}, with no new Iteration (the Recurrence's last rung, whose
     * group wakes in the Cold Room). False if the pod is missing or busy.
     */
    public static boolean wakeIn(ServerPlayer player, BlockPos centre, int i) {
        ServerLevel level = player.server.overworld();
        if (i == DOOR || !(level.getBlockEntity(pod(centre, i)) instanceof CryopodBlockEntity pod) || pod.busy()) return false;
        int iteration = CryoData.get(player.server).iteration(com.cybersicilian.exile_core.character.Characters.id(player));
        pod.wake(player, Math.max(1, iteration), false);
        return true;
    }

    // ---- events ------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % STEP != 0) return;
        FoundryData town = FoundryData.get(server);
        if (!town.hasFlag(BUILT) || town.hasFlag(ArchonEntity.FLAG)) return;
        int hall = hallFloor(server);
        if (hall == Integer.MIN_VALUE) return;
        ServerLevel level = server.overworld();
        if (!town.hasFlag(HATCH)) {
            if (town.hasFlag(HollowStarEntity.FLAG)) tickHatch(level, hall);
            return;
        }
        tickWake(level, new BlockPos(0, hall - DROP, CENTRE_Z));
    }

    private static void tickHatch(ServerLevel level, int hall) {
        Vec3 mid = new Vec3(0.5, hall + 1.0, HATCH_Z - 0.5);
        if (frosting < 0) {
            // It waits to be seen: someone in the hall, awake.
            boolean seen = !level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(mid) < 12.0 * 12.0).isEmpty();
            if (!seen) return;
            frosting = 0;
            frost(level, hall);
            return;
        }
        frosting += STEP;
        level.sendParticles(ParticleTypes.SNOWFLAKE, mid.x, mid.y + 0.1, mid.z, 10, 1.2, 0.1, 1.2, 0.01);
        if (frosting == FROST_TICKS / 2) {
            level.playSound(null, BlockPos.containing(mid), FrontierRegistries.CRYOPOD_VENT.get(), SoundSource.BLOCKS, 2.0F, 0.8F);
        }
        if (frosting >= FROST_TICKS) {
            frosting = -1;
            open(level, hall);
        }
    }

    private static void tickWake(ServerLevel level, BlockPos centre) {
        if (waking < 0) {
            if (!level.isLoaded(centre) || archon(level, centre) != null) return;
            if (firstIn(level) == null) return;
            // Shut it first, in case he has stepped out of it before: then the cycle every player knows.
            CryopodBlock.setOpen(level, twelfth(centre), false);
            if (cycle(level, twelfth(centre), "", 0)) waking = 0;
            return;
        }
        waking += STEP;
        if (waking < CryopodBlockEntity.DONE) return;
        waking = -1;
        if (archon(level, centre) == null) wake(level, centre, firstIn(level));
    }

    /** The nearest player to the casing who has crossed the door. */
    private static @Nullable ServerPlayer firstIn(ServerLevel level) {
        MinecraftServer server = level.getServer();
        BlockPos c = centre(server);
        if (c == null) return null;
        ServerPlayer best = null;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || !inside(server, p.position())) continue;
            if (best == null || p.distanceToSqr(Vec3.atCenterOf(c)) < best.distanceToSqr(Vec3.atCenterOf(c))) best = p;
        }
        return best;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || event.getPlayer().isCreative()) {
            return;
        }
        FoundryData town = FoundryData.get(level.getServer());
        if (!town.hasFlag(BUILT)) return;
        int hall = hallFloor(level.getServer());
        if (hall == Integer.MIN_VALUE) return;
        BlockPos pos = event.getPos();
        boolean held = !town.hasFlag(HATCH) && stair(pos, hall) || !town.hasFlag(ArchonEntity.FLAG) && fabric(pos, hall);
        if (!held) return;
        event.setCanceled(true);
        level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.5F);
        if (event.getPlayer() instanceof ServerPlayer sp) Cue.no(sp, pos, Why.OWNED);
    }
}
