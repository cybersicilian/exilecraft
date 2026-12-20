package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.DropFreeBuild;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Regent's Forge (#1594, {@code docs/bosses/07-slag-regent.md}): a round court of Forge stone in the Nether on the
 * polar axis, just under the roof's arrival hollow at (0, 0). Digging down through the Undergarden's floor at the
 * Descent's landing comes out in that hollow (the seams map at x0.5, #1574); a lined tunnel runs west from it to a
 * ladder well that drops to the court's west gate. The great furnace is set into the north wall, its 3x3 mouth cold,
 * and a Kindled Crucible poured into the mouth wakes the Regent. Four flue stacks at (+-9, +-9) carry the dampers it
 * breathes through ({@link RegentFlues}).
 *
 * <p>Built once per world, the first time the server starts with a Nether, its chunks loaded in the background as
 * the Descent's landing is ({@code FoundryWorld}). Older worlds get it on their next start; it sits above their old
 * Nether landing (y 48) and its drop shaft.
 */
public final class RegentCourt {
    /** The {@link FoundryData} flag set once the court is built. */
    static final String FLAG = "regent_forge";
    /** The floor disc's radius; the wall ring is the cells past {@code RADIUS - 0.5}. */
    static final int RADIUS = 15;
    /** Floor to ceiling, so the 11-high furnace and its stacks stand clear. */
    static final int HEADROOM = 14;
    /** The furnace's face (z, north being -z) and the mouth in it, 3 by 3, its sill 2 above the floor. */
    static final int FURNACE_FACE = -11;
    private static final int FURNACE_HALF = 4;
    private static final int FURNACE_HEIGHT = 11;
    private static final int MOUTH_SILL = 2;
    /** Where the flue stacks stand, on the diagonals; each 2x2, its damper on the inner corner. */
    static final int STACK_AT = 9;
    /** The antechamber round the roof's arrival hollow reaches this far from the axis, inside its lining. */
    private static final int ANTECHAMBER = 5;
    /** How near the mouth a player must stand to pour. */
    static final double POUR_REACH = 5.0;
    /** The court's chunks: -1 to 1 on each axis. */
    private static final int CHUNKS = 1;
    private static final ChunkPos CENTRE = new ChunkPos(0, 0);
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("exile_frontier_regent_forge", Comparator.comparingLong(ChunkPos::toLong));
    /** Main thread only: the court's chunks are held and it waits to be built. */
    private static boolean pending;

    private RegentCourt() {
    }

    // ---- where it is -------------------------------------------------------------------------------------------

    /**
     * The top of the Nether's roof, read as the globe's layers read it ({@code GlobeLayers.roofTop}, Exile
     * Wilderness): the noise settings' height, not the dimension's build height.
     */
    static int roofTop(ServerLevel level) {
        if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise) {
            NoiseSettings settings = noise.generatorSettings().value().noiseSettings();
            return settings.minY() + settings.height() - 1;
        }
        return level.getMaxBuildHeight() - 1;
    }

    /** The arrival hollow's floor under the roof ({@code LayerCrossing.hollow}: roof, less the seam band of 6, less 4). */
    static int hollowBase(ServerLevel nether) {
        return roofTop(nether) - 10;
    }

    /** The court's floor (where feet stand): two blocks of rock between its ceiling and the hollow's floor. */
    static int floorY(ServerLevel nether) {
        return hollowBase(nether) - 2 - HEADROOM;
    }

    /** The court's centre on its floor: the Regent's arena. */
    public static BlockPos centre(ServerLevel nether) {
        return new BlockPos(0, floorY(nether), 0);
    }

    /**
     * Where the Regent stands when it comes out of the furnace: on the floor six blocks before the mouth, clear of
     * whoever poured (it is 3.5 blocks wide).
     */
    static BlockPos emerge(ServerLevel nether) {
        return new BlockPos(0, floorY(nether), FURNACE_FACE + 6);
    }

    /** The middle of the furnace's mouth. */
    static Vec3 mouth(ServerLevel nether) {
        return new Vec3(0.5, floorY(nether) + MOUTH_SILL + 1.5, FURNACE_FACE + 0.5);
    }

    public static boolean built(MinecraftServer server) {
        return FoundryData.get(server).hasFlag(FLAG);
    }

    /** The exposed coal at the back of the mouth or its sill, within reach of the built furnace. */
    static boolean isMouthTarget(ServerLevel level, Player player, BlockPos target) {
        if (level.dimension() != Level.NETHER || !built(level.getServer())
                || player.getEyePosition().distanceToSqr(mouth(level)) > POUR_REACH * POUR_REACH) return false;
        int y = target.getY() - floorY(level);
        if (Math.abs(target.getX()) > 1) return false;
        return (target.getZ() == FURNACE_FACE - 2 && y >= MOUTH_SILL && y < MOUTH_SILL + 3
                && level.getBlockState(target).is(Blocks.COAL_BLOCK))
                || (target.getZ() == FURNACE_FACE && y == MOUTH_SILL - 1
                && level.getBlockState(target).is(FrontierRegistries.CHISELED_FORGE_STONE.get()));
    }

    /** Whether this player stands in the built court (the operators' call wakes the Regent there, not on the spot). */
    static boolean inCourt(ServerLevel level, Player player) {
        if (level.dimension() != Level.NETHER || !built(level.getServer())) {
            return false;
        }
        int f = floorY(level);
        double r = RADIUS + 0.5;
        return player.getX() * player.getX() + player.getZ() * player.getZ() <= r * r
                && player.getY() >= f - 1 && player.getY() <= f + HEADROOM;
    }

    /**
     * The four dampers' cells, in {@link RegentFlues#build}'s order (so the crown reads the same flues): (-,-), (-,+),
     * (+,-), (+,+).
     */
    static List<BlockPos> vents(ServerLevel nether) {
        int f = floorY(nether);
        List<BlockPos> out = new ArrayList<>(4);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                out.add(new BlockPos(sx * STACK_AT, f + RegentFlues.HEIGHT, sz * STACK_AT));
            }
        }
        return out;
    }

    // ---- when it is built ---------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null || built(server)) {
            return;
        }
        pending = true;
        nether.getChunkSource().addRegionTicket(TICKET, CENTRE, CHUNKS, CENTRE);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        if (!pending) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null) {
            pending = false;
            return;
        }
        for (int cx = -CHUNKS; cx <= CHUNKS; cx++) {
            for (int cz = -CHUNKS; cz <= CHUNKS; cz++) {
                if (nether.getChunkSource().getChunkNow(cx, cz) == null) {
                    return;
                }
            }
        }
        if (!built(server)) {
            DropFreeBuild.run(nether, () -> build(nether));
            FoundryData.get(server).setFlag(FLAG);
            ExileFrontier.LOG.info("Built the Regent's Forge at {} in the Nether", centre(nether));
        }
        nether.getChunkSource().removeRegionTicket(TICKET, CENTRE, CHUNKS, CENTRE);
        pending = false;
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        pending = false;
    }

    // ---- its dampers --------------------------------------------------------------------------------------------

    /**
     * While a Regent breathes through a stack its damper is cranked shut by holding use on it, not flipped with a click
     * ({@link RegentCrank}, #3095): the click is taken here, on both sides, and the server counts the hand on the
     * damper. Sneaking passes through, so a block can still be laid on the stack. With no Regent near, a damper is a
     * trapdoor like any other.
     */
    @SubscribeEvent
    public static void cranked(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (event.getEntity().isSecondaryUseActive() || !RegentCrank.damper(level, pos)) {
            return;
        }
        List<SlagRegentEntity> regents = level.getEntitiesOfClass(SlagRegentEntity.class,
                new AABB(pos).inflate(RegentCrank.NEAR), LivingEntity::isAlive);
        if (regents.isEmpty()) {
            return;
        }
        if (level instanceof ServerLevel server) {
            boolean taken = false;
            for (SlagRegentEntity regent : regents) {
                taken |= regent.crank().use(server, event.getEntity(), pos);
            }
            if (!taken) {
                return; // a trapdoor on forge pillar that is none of its flues
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    // ---- the build ----------------------------------------------------------------------------------------------

    /** Carves the court, its furnace and stacks, and the way in from the roof hollow. */
    static void build(ServerLevel nether) {
        int f = floorY(nether);
        court(nether, f);
        furnace(nether, f);
        for (BlockPos vent : vents(nether)) {
            stack(nether, vent);
        }
        wayIn(nether, f, hollowBase(nether));
    }

    /** A disc of floor, a wall ring closed up to a ceiling (so no lava pours in), and four hanging soul lanterns. */
    private static void court(ServerLevel level, int f) {
        double inner = RADIUS - 0.5, outer = RADIUS + 0.5;
        for (int x = -RADIUS - 1; x <= RADIUS + 1; x++) {
            for (int z = -RADIUS - 1; z <= RADIUS + 1; z++) {
                double r2 = x * x + z * z;
                if (r2 > outer * outer) {
                    continue;
                }
                boolean wall = r2 > inner * inner;
                set(level, x, f - 1, z, FrontierRegistries.FORGE_TILES.get().defaultBlockState());
                set(level, x, f + HEADROOM, z, FrontierRegistries.FORGE_BRICKS.get().defaultBlockState());
                for (int y = f; y < f + HEADROOM; y++) {
                    BlockState state = !wall ? Blocks.AIR.defaultBlockState()
                            : y < f + 5 ? FrontierRegistries.FORGE_BRICKS.get().defaultBlockState()
                            : FrontierRegistries.COBBLED_FORGE_STONE.get().defaultBlockState();
                    set(level, x, y, z, state);
                }
            }
        }
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int[] p : new int[][]{{5, 5}, {-5, 5}, {5, -5}, {-5, -5}}) {
            set(level, p[0], f + HEADROOM - 1, p[1], Blocks.CHAIN.defaultBlockState());
            set(level, p[0], f + HEADROOM - 2, p[1], lantern);
        }
    }

    /**
     * The great furnace, 9 wide, 11 tall and 5 deep, set into the north wall: Forge brick with a polished band, the
     * mouth a 3x3 opening two deep onto banked coal, and the tap hole under it at floor level, plugged with iron.
     */
    private static void furnace(ServerLevel level, int f) {
        int back = FURNACE_FACE - 5;
        for (int x = -FURNACE_HALF; x <= FURNACE_HALF; x++) {
            for (int z = back; z <= FURNACE_FACE; z++) {
                for (int y = f; y < f + FURNACE_HEIGHT; y++) {
                    BlockState state = y == f + 6 || y == f + FURNACE_HEIGHT - 1
                            ? FrontierRegistries.POLISHED_FORGE_STONE.get().defaultBlockState()
                            : FrontierRegistries.FORGE_BRICKS.get().defaultBlockState();
                    set(level, x, y, z, state);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int y = f + MOUTH_SILL; y < f + MOUTH_SILL + 3; y++) {
                set(level, x, y, FURNACE_FACE, Blocks.AIR.defaultBlockState());
                set(level, x, y, FURNACE_FACE - 1, Blocks.AIR.defaultBlockState());
                set(level, x, y, FURNACE_FACE - 2, Blocks.COAL_BLOCK.defaultBlockState());
            }
            set(level, x, f + MOUTH_SILL - 1, FURNACE_FACE, FrontierRegistries.CHISELED_FORGE_STONE.get().defaultBlockState());
        }
        set(level, 0, f, FURNACE_FACE, Blocks.IRON_BLOCK.defaultBlockState()); // the tap hole's plug
    }

    /**
     * A 2x2 stack of forge pillar out from {@code vent} (its inner corner), {@link RegentFlues#HEIGHT} tall under the
     * damper and one taller on its other three cells, so the damper is the only open flue and sits in reach.
     */
    private static void stack(ServerLevel level, BlockPos vent) {
        int sx = Integer.signum(vent.getX()), sz = Integer.signum(vent.getZ());
        int foot = vent.getY() - RegentFlues.HEIGHT;
        BlockState pillar = FrontierRegistries.FORGE_PILLAR.get().defaultBlockState();
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                int x = vent.getX() + sx * dx, z = vent.getZ() + sz * dz;
                boolean flue = dx == 0 && dz == 0;
                for (int y = foot; y < vent.getY() + (flue ? 0 : 1); y++) {
                    set(level, x, y, z, pillar);
                }
            }
        }
        level.setBlock(vent, RegentFlues.damper(true), Block.UPDATE_ALL);
    }

    /**
     * The way in: an antechamber round the roof's arrival hollow, a tunnel west from it above the court's ceiling, a
     * ladder well down outside the wall, and the west gate. A crossing near the axis lands in the antechamber (the
     * lantern at (1, 1) is the crossing's own mark, so one at (0, 0) reuses it) or in its own walled hollow inside it,
     * one block of digging away. Lined in polished blackstone brick, which can be dug, so the Nether's own caves can
     * break into it too.
     */
    private static void wayIn(ServerLevel level, int f, int hollow) {
        BlockState lining = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int ante = ANTECHAMBER;
        for (int x = -ante - 1; x <= ante + 1; x++) {       // the antechamber, floor to ceiling
            for (int z = -ante - 1; z <= ante + 1; z++) {
                for (int y = hollow; y <= hollow + 4; y++) {
                    boolean shell = Math.abs(x) > ante || Math.abs(z) > ante || y == hollow || y == hollow + 4;
                    set(level, x, y, z, shell ? lining : air);
                }
            }
        }
        set(level, 1, hollow + 1, 1, Blocks.LANTERN.defaultBlockState());
        int well = -RADIUS - 2;
        for (int x = well - 1; x < -ante - 1; x++) {         // the tunnel's lining
            for (int z = -1; z <= 1; z++) {
                for (int y = hollow; y <= hollow + 3; y++) {
                    set(level, x, y, z, lining);
                }
            }
        }
        for (int x = well - 1; x <= well + 1; x++) {         // the well's lining, down to the court's floor
            for (int z = -1; z <= 1; z++) {
                for (int y = f - 1; y < hollow; y++) {
                    set(level, x, y, z, lining);
                }
            }
        }
        for (int x = well; x <= -ante - 1; x++) {            // the tunnel, through the antechamber's west wall
            set(level, x, hollow + 1, 0, air);
            set(level, x, hollow + 2, 0, air);
        }
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
        for (int y = f; y <= hollow + 2; y++) {               // the well, its ladder on the west face
            set(level, well, y, 0, y <= hollow + 1 ? ladder : air);
        }
        for (int x = well + 1; x <= -RADIUS; x++) {           // the west gate, through the wall ring
            for (int y = f; y <= f + 2; y++) {
                set(level, x, y, 0, air);
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS);
    }
}
