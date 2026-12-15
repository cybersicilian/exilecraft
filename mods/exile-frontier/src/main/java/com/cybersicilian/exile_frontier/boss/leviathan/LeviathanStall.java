package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossWreck;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Stall (docs/bosses/13-sapper-leviathan.md § Summon and arena, #2999): the Leviathan's hangar under the Stonewood
 * Barrens, built by {@code tools/structures/leviathan_stall.py} as the jigsaw structure
 * {@code exile_frontier:leviathan_stall}. This class mirrors its plan (change both together) and, once found from its
 * feed chute ({@link #at}), answers for the fight what the hangar is: where the anchor is set, who stands in the vault,
 * where the yard's spoil lies.
 *
 * <p>Plan frame: blocks from the west wall's inner corner, +x east toward the anchor, +z south, y from the template's
 * floor. The chute stands at ({@code 0, CHUTE_Y, MID}) and faces east, so its facing is the hangar's turn.
 *
 * <p>The spoil is the worm's water. Whatever opens it (a player's shovel, the Undermine's churned square, a breach's
 * crater, the trench that slumps behind the body) is a hole, and every hole is filled again {@link #REFILL} ticks
 * after it is seen ({@link #tick}); the plate under it and the walls are Foundry stone and never give. A slump cracks
 * with dust for {@link #CRACK} ticks first and never crosses the gouge ring or the chain's present reach, so the reach
 * line always reads. The anchor scene's wall slab is {@link FightBlocks}: the wall round the anchor is taken away and
 * laid flat in its marked footprint, and both are given back when the fight ends ({@link #settle}).
 */
final class LeviathanStall {
    /** The plan's figures, as {@code leviathan_stall.py} has them. */
    static final int LONG = 64, WIDE = 41, HIGH = 18, WALK = 5, MID = 21, YARD = 3, CHUTE_Y = 4, ROOF = YARD + HIGH;
    /** The gouge ring's radius from the anchor: the chain and the head before a link pops. */
    static final double GOUGE = LeviathanChain.CHAIN + LeviathanChain.HEAD;
    /** The slab's footprint in the yard (blocks out from the wall, and across), and the wall it tears from (high). */
    static final int SLAB_LONG = 9, SLAB_WIDE = 5, SLAB_HIGH = 9;
    /** Ticks a hole stands before the spoil fills it, and a slump cracks with dust before it gives. */
    static final int REFILL = 300, CRACK = 10;
    /** Anyone this far over the yard for {@link #PILLAR_TICKS} ticks draws a rearing lunge. */
    static final double PILLAR = 8.0;
    static final int PILLAR_TICKS = 40;
    /** The crew room off the gallery's north end, where the Pilot is found once the worm falls (plan cell). */
    static final int CREW_X = -4, CREW_Y = YARD + 7, CREW_Z = 6;

    private static final BlockState SPOIL = Blocks.COARSE_DIRT.defaultBlockState(),
            RUT = Blocks.DIRT_PATH.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState();

    private final BlockPos chute;
    private final Direction east, south;
    /** Holes in the spoil and the game time each fills; spoil cracking toward a slump and when it gives. */
    private final Map<BlockPos, Long> holes = new LinkedHashMap<>(), cracking = new LinkedHashMap<>();
    private final Map<UUID, Integer> aloft = new HashMap<>();
    private @Nullable FightBlocks wall, fallen;
    private int strip;

    private LeviathanStall(BlockPos chute, Direction east) {
        this.chute = chute.immutable();
        this.east = east;
        this.south = east.getClockWise();
    }

    /** The Stall whose feed chute stands at {@code chute}, or null when that block is no chute. */
    static @Nullable LeviathanStall at(Level level, BlockPos chute) {
        BlockState state = level.getBlockState(chute);
        if (!state.is(LeviathanRegistry.FEED_CHUTE.get())) return null;
        return new LeviathanStall(chute, state.getValue(FeedChuteBlock.FACING));
    }

    // ---- its frame ----

    /** A plan cell, turned and placed. */
    BlockPos cell(int x, int y, int z) {
        return chute.relative(east, x).above(y - CHUTE_Y).relative(south, z - MID);
    }

    /** A plan point, turned and placed (the chute's block spans x 0 to 1, z {@link #MID} to {@code MID + 1}). */
    Vec3 point(double x, double y, double z) {
        return new Vec3(chute.getX() + 0.5, chute.getY(), chute.getZ() + 0.5)
                .add(east.getStepX() * (x - 0.5), y - CHUTE_Y, east.getStepZ() * (x - 0.5))
                .add(south.getStepX() * (z - MID - 0.5), 0.0, south.getStepZ() * (z - MID - 0.5));
    }

    /** Where {@code at} lies in the plan: x east, y up, z south. */
    Vec3 plan(Vec3 at) {
        double dx = at.x - (chute.getX() + 0.5), dz = at.z - (chute.getZ() + 0.5);
        return new Vec3(dx * east.getStepX() + dz * east.getStepZ() + 0.5, at.y - chute.getY() + CHUTE_Y,
                dx * south.getStepX() + dz * south.getStepZ() + MID + 0.5);
    }

    private int[] plan(BlockPos pos) {
        int dx = pos.getX() - chute.getX(), dz = pos.getZ() - chute.getZ();
        return new int[]{dx * east.getStepX() + dz * east.getStepZ(), pos.getY() - chute.getY() + CHUTE_Y,
                dx * south.getStepX() + dz * south.getStepZ() + MID};
    }

    /** The anchor: on the east wall's inner face, at the yard's floor, in the middle. */
    Vec3 anchor() {
        return point(LONG + 1, YARD, MID + 0.5);
    }

    /** The way the yard lies from the anchor: west. */
    Vec3 yardward() {
        return new Vec3(-east.getStepX(), 0.0, -east.getStepZ());
    }

    /** Whether {@code at} is in the vault (its walls and gallery too): who the fight counts and whose blows land. */
    boolean inVault(Vec3 at) {
        Vec3 p = plan(at);
        return p.x >= 0.0 && p.x <= LONG + 2.0 && p.z >= 0.0 && p.z <= WIDE + 2.0 && p.y >= 0.0 && p.y <= ROOF + 1.0;
    }

    /** The vault as a box, for finding who is in it. */
    AABB vault() {
        BlockPos a = cell(0, 0, 0), b = cell(LONG + 1, ROOF, WIDE + 1);
        return new AABB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1.0, b.getY() + 1.0, Math.max(a.getZ(), b.getZ()) + 1.0);
    }

    /** Whether plan column ({@code x}, {@code z}) is the sunken yard, inside the walkway. */
    static boolean yard(int x, int z) {
        return x > WALK && x <= LONG - WALK && z > WALK && z <= WIDE - WALK;
    }

    /** Whether plan column ({@code x}, {@code z}) lies on the gouge ring. */
    static boolean gouged(int x, int z) {
        return Math.abs(Math.hypot(LONG + 1 - (x + 0.5), MID + 0.5 - (z + 0.5)) - GOUGE) <= 0.6;
    }

    /** What the spoil is at a yard cell as the hangar was built: a worn rut on the ring's top layer, else packed spoil. */
    private static BlockState spoilAt(int x, int y, int z) {
        return y == YARD - 1 && gouged(x, z) ? RUT : SPOIL;
    }

    private boolean spoil(int[] p) {
        return yard(p[0], p[2]) && p[1] >= 1 && p[1] < YARD;
    }

    // ---- the spoil ----

    /**
     * Server, every tick of the fight: one strip of the yard is looked over for holes nobody noted (a shovel's), spoil
     * cracking toward a slump gives, holes whose time has come fill (not under someone's feet), and who stands high over
     * the yard is counted.
     */
    void tick(ServerLevel level, SapperLeviathanEntity worm) {
        long now = level.getGameTime();
        int x = WALK + 1 + strip++ % (LONG - 2 * WALK);
        for (int z = WALK + 1; z <= WIDE - WALK; z++) {
            for (int y = 1; y < YARD; y++) {
                BlockPos p = cell(x, y, z);
                if (!holes.containsKey(p) && level.getBlockState(p) != spoilAt(x, y, z)) holes.put(p, now + REFILL);
            }
        }
        Iterator<Map.Entry<BlockPos, Long>> giving = cracking.entrySet().iterator();
        while (giving.hasNext()) {
            Map.Entry<BlockPos, Long> e = giving.next();
            if (e.getValue() > now) continue;
            giving.remove();
            dig(level, e.getKey(), now);
        }
        Iterator<Map.Entry<BlockPos, Long>> filling = holes.entrySet().iterator();
        while (filling.hasNext()) {
            Map.Entry<BlockPos, Long> e = filling.next();
            if (e.getValue() > now) continue;
            BlockPos p = e.getKey();
            if (!level.getEntitiesOfClass(Player.class, new AABB(p)).isEmpty()) {
                e.setValue(now + 20); // someone stands in it: it waits
                continue;
            }
            filling.remove();
            fill(level, p);
        }
        aloft.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
        for (Player p : worm.players()) {
            Vec3 at = plan(p.position());
            boolean high = yard(Mth.floor(at.x), Mth.floor(at.z)) && at.y - YARD > PILLAR;
            if (high) aloft.merge(p.getUUID(), 1, Integer::sum);
            else aloft.remove(p.getUUID());
        }
    }

    /** The player who has stood more than {@link #PILLAR} over the yard for {@link #PILLAR_TICKS}: a taller target. */
    @Nullable Player pillared(ServerLevel level) {
        for (Map.Entry<UUID, Integer> e : aloft.entrySet()) {
            if (e.getValue() >= PILLAR_TICKS && level.getPlayerByUUID(e.getKey()) instanceof Player p && p.isAlive()) return p;
        }
        return null;
    }

    private void dig(ServerLevel level, BlockPos p, long now) {
        if (!spoil(plan(p))) return;
        if (!level.getBlockState(p).isAir()) level.setBlock(p, AIR, Block.UPDATE_CLIENTS);
        holes.put(p.immutable(), now + REFILL);
    }

    private void fill(ServerLevel level, BlockPos p) {
        int[] c = plan(p);
        if (!spoil(c)) return;
        BlockState was = level.getBlockState(p), is = spoilAt(c[0], c[1], c[2]);
        if (was == is) return;
        if (!was.isAir() && !was.is(Blocks.COARSE_DIRT) && !was.is(Blocks.DIRT_PATH)) level.destroyBlock(p, true);
        level.setBlock(p, is, Block.UPDATE_CLIENTS);
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_DUST), p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.0);
    }

    /**
     * It bursts up through the yard at {@code at}: the spoil within {@code radius} is churned to a hole {@code deep}
     * layers down, which fills in {@link #REFILL} ticks. Off the yard nothing gives.
     */
    void churn(ServerLevel level, Vec3 at, double radius, int deep) {
        Vec3 c = plan(at);
        long now = level.getGameTime();
        int r = Mth.ceil(radius);
        for (int x = Mth.floor(c.x) - r; x <= Mth.floor(c.x) + r; x++) {
            for (int z = Mth.floor(c.z) - r; z <= Mth.floor(c.z) + r; z++) {
                if (!yard(x, z) || Math.max(Math.abs(x + 0.5 - c.x), Math.abs(z + 0.5 - c.z)) > radius) continue;
                for (int y = YARD - 1; y >= Math.max(1, YARD - deep); y--) dig(level, cell(x, y, z), now);
            }
        }
    }

    /**
     * The spoil behind its body at {@code at} cracks with dust and, {@link #CRACK} ticks on, slumps one layer into a
     * trench. Never on the gouge ring, nor on the chain's present {@code reach} line.
     */
    void slump(ServerLevel level, Vec3 at, double reach) {
        Vec3 c = plan(at);
        long now = level.getGameTime();
        for (int dz = -1; dz <= 0; dz++) {
            int x = Mth.floor(c.x), z = Mth.floor(c.z) + dz;
            if (!yard(x, z) || gouged(x, z)) continue;
            if (Math.abs(Math.hypot(LONG + 1 - (x + 0.5), MID + 0.5 - (z + 0.5)) - reach) <= 1.0) continue;
            BlockPos p = cell(x, YARD - 1, z);
            if (holes.containsKey(p) || cracking.containsKey(p) || level.getBlockState(p).isAir()) continue;
            cracking.put(p, now + CRACK);
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_DUST), p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0.01);
        }
    }

    /**
     * Its body breaks any player-placed block it touches, which drops as an item: every block in {@code box} inside the
     * vault's air that is not the hangar's own (Foundry stone, the spoil).
     */
    void breakPlaced(ServerLevel level, AABB box) {
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            int[] c = plan(p);
            if (c[0] < 1 || c[0] > LONG || c[2] < 1 || c[2] > WIDE || c[1] < YARD || c[1] >= ROOF) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.is(BossWreck.BUILT) || s.getDestroySpeed(level, p) < 0.0F) continue;
            if (fallen != null && fallen.box().isInside(p)) continue; // the anchor's slab is the hangar's too
            level.destroyBlock(p, true);
        }
    }

    // ---- the anchor's slab ----

    private BoundingBox wallBox() {
        return BoundingBox.fromCorners(cell(LONG + 1, YARD, MID - 2), cell(LONG + 1, YARD + SLAB_HIGH - 1, MID + 2));
    }

    private BoundingBox fallenBox() {
        return BoundingBox.fromCorners(cell(LONG - SLAB_LONG + 1, YARD, MID - 2), cell(LONG, YARD + 1, MID + 2));
    }

    /** The slab's footprint on the floor, from the wall out: where its fall is marked and whom it crushes. */
    Vec3 slabFrom() {
        return anchor();
    }

    /**
     * The anchor rips free with a slab of hangar plate: the wall round it is taken away, opening the bore behind, and the
     * slab lies flat in its footprint, one layer on whatever floor is there.
     */
    void tear(ServerLevel level) {
        if (wall != null) return;
        wall = new FightBlocks(wallBox());
        wall.take(level);
        wall.clear(level);
        fallen = new FightBlocks(fallenBox());
        fallen.take(level);
        BlockState plate = block("foundry_stone");
        for (int x = LONG - SLAB_LONG + 1; x <= LONG; x++) {
            for (int z = MID - 2; z <= MID + 2; z++) {
                BlockPos p = cell(x, yard(x, z) ? YARD : YARD + 1, z);
                if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, plate, Block.UPDATE_CLIENTS);
            }
        }
        Vec3 mid = point(LONG - SLAB_LONG / 2.0, YARD + 1, MID + 0.5);
        BossImpact.shake(level, mid, 40.0, 0.8F, 30);
    }

    boolean torn() {
        return wall != null;
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.get(ExileFrontier.id(name)).defaultBlockState();
    }

    /** The fight is over (a kill, or a reset that heals it): the wall stands again and the yard lies as it was built. */
    void settle(ServerLevel level) {
        if (fallen != null) fallen.restore(level);
        if (wall != null) wall.restore(level);
        fallen = null;
        wall = null;
        cracking.clear();
        holes.clear();
        aloft.clear();
        for (int x = WALK + 1; x <= LONG - WALK; x++) {
            for (int z = WALK + 1; z <= WIDE - WALK; z++) {
                for (int y = 1; y < YARD; y++) fill(level, cell(x, y, z));
            }
        }
    }

    // ---- saved with the worm ----

    void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putLong("Chute", chute.asLong());
        t.putInt("East", east.get2DDataValue());
        long[] pos = new long[holes.size()], due = new long[holes.size()];
        int i = 0;
        for (Map.Entry<BlockPos, Long> e : holes.entrySet()) {
            pos[i] = e.getKey().asLong();
            due[i++] = e.getValue();
        }
        t.putLongArray("Holes", pos);
        t.putLongArray("Fill", due);
        if (wall != null) t.put("Wall", wall.save());
        if (fallen != null) t.put("Fallen", fallen.save());
        tag.put("Stall", t);
    }

    static @Nullable LeviathanStall load(CompoundTag tag, Level level) {
        if (!tag.contains("Stall")) return null;
        CompoundTag t = tag.getCompound("Stall");
        LeviathanStall stall = new LeviathanStall(BlockPos.of(t.getLong("Chute")), Direction.from2DDataValue(t.getInt("East")));
        long[] pos = t.getLongArray("Holes"), due = t.getLongArray("Fill");
        for (int i = 0; i < Math.min(pos.length, due.length); i++) stall.holes.put(BlockPos.of(pos[i]), due[i]);
        var blocks = level.holderLookup(Registries.BLOCK);
        if (t.contains("Wall")) {
            stall.wall = new FightBlocks(stall.wallBox());
            stall.wall.load(t.getCompound("Wall"), blocks);
        }
        if (t.contains("Fallen")) {
            stall.fallen = new FightBlocks(stall.fallenBox());
            stall.fallen.load(t.getCompound("Fallen"), blocks);
        }
        return stall;
    }
}
