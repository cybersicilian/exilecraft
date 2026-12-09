package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Shelf (docs/bosses/26-selenarch.md § Summon and arena): the Starwatch observatory's Moon placement, built by
 * {@code tools/structures/selenarch_shelf.py} as the jigsaw structure {@code exile_frontier:selenarch_shelf}. This
 * class mirrors its plan (change both together) and knows the ram's ground once {@link #bind bound} to a tether stone:
 * where the Lip, the tors, the dome's gimbal and the star are, turned as the jigsaw turned it.
 *
 * <p>Its set pieces go through {@link FightBlocks}, so each is put back block for block when the fight ends (a win, a
 * reset, a discard), and survives a reload with the ram: the First Ring's two southern tors crack and slump
 * ({@link #slump}), and Perigee's landing breaks the centre into a bowl that tilts toward the southern Lip ({@link #bowl}),
 * in which everything slides slowly outward ({@link #slide}).
 *
 * <p>Plan frame: blocks from the tether stone, +z south. The dome stands {@link #DOME_Z} north; its gimbal crowns it
 * {@link #GIMBAL_Y} above the tether, and is how {@link #turnAt} reads the turn.
 */
final class SelenarchShelf {
    /** The mesa's radius (the Lip), the crater's outer radius, and the drop to the crater floor. */
    static final int MESA_R = 28, CRATER_R = 40, DROP = 36;
    /** The dome's centre, north of the tether, and the gimbal's height over the tether. */
    static final int DOME_Z = -20, GIMBAL_Y = 16;
    /** The tors: x, z, height. The first {@link #SOUTHERN} are the southern pair the First Ring slumps. */
    static final int[][] TORS = {{-9, 17, 5}, {9, 17, 6}, {-19, 4, 4}, {19, 4, 5}, {-13, -12, 6}, {13, -12, 4}};
    static final int SOUTHERN = 2;
    /** The star on the crater floor (x, z). */
    static final int STAR_X = -30, STAR_Z = -14;
    /** A slumped tor keeps this many blocks standing: low rubble. */
    static final int SLUMP_TO = 1;
    /** Perigee's bowl: its radius and its depth at the centre. */
    static final int BOWL_R = 10, BOWL_DEPTH = 3;
    /** How fast the bowl slides what stands in it outward, blocks a tick. */
    static final double SLIDE = 0.03;
    /** How far from where the Air Lure is opened a tether stone still counts. */
    static final int FIND = 3;

    private final SelenarchEntity ram;
    private @Nullable BlockPos tether;
    private Rotation turn = Rotation.NONE;
    private final List<FightBlocks> slumped = new ArrayList<>();
    private @Nullable FightBlocks bowl;

    SelenarchShelf(SelenarchEntity ram) {
        this.ram = ram;
    }

    // ---- finding it ----

    /** The tether stone within {@link #FIND} of {@code near} that crowns a Shelf, or null. */
    static @Nullable BlockPos tetherNear(Level level, BlockPos near) {
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-FIND, -FIND, -FIND), near.offset(FIND, FIND, FIND))) {
            if (level.getBlockState(p).is(Blocks.LODESTONE) && turnAt(level, p) != null) return p.immutable();
        }
        return null;
    }

    /** How the Shelf at {@code tether} is turned: the turn that puts its gimbal over the dome, or null if none does. */
    static @Nullable Rotation turnAt(Level level, BlockPos tether) {
        for (Rotation r : Rotation.values()) {
            if (level.getBlockState(tether.offset(new BlockPos(0, GIMBAL_Y, DOME_Z).rotate(r))).is(Blocks.WAXED_CUT_COPPER)) {
                return r;
            }
        }
        return null;
    }

    /** Binds the fight to the Shelf whose tether stone is at {@code at}. False when no Shelf stands there. */
    boolean bind(Level level, BlockPos at) {
        Rotation r = turnAt(level, at);
        if (r == null) return false;
        tether = at.immutable();
        turn = r;
        return true;
    }

    boolean present() {
        return tether != null;
    }

    /** The mesa top's layer (the tether's), or the ram's centre's when it fights off the Shelf. */
    int top() {
        return tether != null ? tether.getY() : Mth.floor(ram.centre().y) - 1;
    }

    /** A plan cell, turned and placed. Only while {@link #present}. */
    BlockPos at(int x, int y, int z) {
        BlockPos t = tether == null ? BlockPos.containing(ram.centre()) : tether;
        return t.offset(new BlockPos(x, y, z).rotate(turn));
    }

    /** A plan direction (x, z), turned. */
    Vec3 dir(double x, double z) {
        return switch (turn) {
            case CLOCKWISE_90 -> new Vec3(-z, 0.0, x);
            case CLOCKWISE_180 -> new Vec3(-x, 0.0, -z);
            case COUNTERCLOCKWISE_90 -> new Vec3(z, 0.0, -x);
            default -> new Vec3(x, 0.0, z);
        };
    }

    /** The southern Lip's way from the centre: where the bowl tilts and the hardest pushes go. */
    Vec3 lipward() {
        return dir(0.0, 1.0);
    }

    /** The gimbal's top, where Perigee stands. */
    Vec3 gimbal() {
        return Vec3.atBottomCenterOf(at(0, GIMBAL_Y + 1, DOME_Z));
    }

    /** The star on the crater floor. */
    Vec3 star() {
        return Vec3.atCenterOf(at(STAR_X, -DROP, STAR_Z));
    }

    /** Whether {@code pos} is the Shelf's own ground: the mesa, the crater, the tors and the dome. */
    boolean holds(BlockPos pos) {
        if (tether == null) return false;
        double dx = pos.getX() - tether.getX(), dz = pos.getZ() - tether.getZ();
        return dx * dx + dz * dz <= (CRATER_R + 1) * (CRATER_R + 1) && pos.getY() >= tether.getY() - DROP
                && pos.getY() <= tether.getY() + GIMBAL_Y + 3;
    }

    /** Whether {@code at} stands on the mesa's top (inside the Lip, within a few blocks of its level). */
    boolean onTop(Vec3 at) {
        Vec3 c = ram.centre();
        double dx = at.x - c.x, dz = at.z - c.z;
        return dx * dx + dz * dz <= MESA_R * MESA_R && at.y >= top() - 1 && at.y <= top() + 12;
    }

    // ---- its set pieces ----

    /** The First Ring: the two southern tors crack and slump to rubble, so the Lip is wider open from then on. */
    void slump(ServerLevel level) {
        if (tether == null || !slumped.isEmpty()) return;
        for (int i = 0; i < SOUTHERN; i++) {
            FightBlocks tor = new FightBlocks(torTop(i));
            tor.take(level);
            tor.clear(level);
            slumped.add(tor);
            Vec3 at = Vec3.atCenterOf(at(TORS[i][0], 1, TORS[i][1]));
            level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), at.x, at.y + 1.0, at.z, 50, 1.2, 1.5, 1.2, 0.12);
            SelenarchRig.sound(level, at, SelenarchRig.S_LAND, 3.0F, 0.7F);
        }
        BossImpact.shake(level, ram.centre(), 40.0, 0.5F, 20);
    }

    /** A southern tor above its rubble, as a box in the world. */
    private BoundingBox torTop(int i) {
        int[] t = TORS[i];
        return BoundingBox.fromCorners(at(t[0] - 1, 1 + SLUMP_TO, t[1] - 1), at(t[0] + 1, t[2], t[1] + 1));
    }

    private BoundingBox bowlBox() {
        return BoundingBox.fromCorners(at(-BOWL_R, -BOWL_DEPTH, -BOWL_R), at(BOWL_R, 0, BOWL_R));
    }

    /**
     * Perigee's landing breaks the centre into a shallow bowl, deepest a little lipward of the middle, so it tilts
     * toward the southern Lip.
     */
    void bowl(ServerLevel level) {
        if (tether == null || bowl != null) return;
        FightBlocks box = new FightBlocks(bowlBox());
        box.take(level);
        bowl = box;
        for (int x = -BOWL_R; x <= BOWL_R; x++) {
            for (int z = -BOWL_R; z <= BOWL_R; z++) {
                double r = Math.sqrt(x * x + (z - 2.0) * (z - 2.0)) / BOWL_R;   // its deepest point 2 lipward
                if (Math.sqrt(x * x + z * z) > BOWL_R) continue;
                int depth = Mth.clamp((int) Math.round(BOWL_DEPTH * (1.0 - r * r)), 0, BOWL_DEPTH);
                if (depth == 0) continue;
                for (int y = 0; y > -depth; y--) level.setBlock(at(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(at(x, -depth, z), Blocks.SMOOTH_BASALT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        Vec3 c = ram.centre();
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), c.x, c.y, c.z, 120, BOWL_R * 0.5, 0.4, BOWL_R * 0.5, 0.2);
    }

    boolean bowled() {
        return bowl != null;
    }

    /** Server, every tick once the bowl is broken: what stands in it slides slowly outward and lipward, the ram too. */
    void slide(ServerLevel level) {
        if (bowl == null) return;
        Vec3 c = ram.centre();
        AABB in = new AABB(c, c).inflate(BOWL_R, 3.0, BOWL_R).move(0.0, -1.0, 0.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, in, e -> e.isAlive() && e.onGround()
                && !(e instanceof Player p && (p.isSpectator() || p.isCreative())))) {
            Vec3 out = new Vec3(e.getX() - c.x, 0.0, e.getZ() - c.z);
            if (out.length() > BOWL_R) continue;
            Vec3 way = (out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize()).add(lipward());
            if (way.lengthSqr() < 1.0E-4) continue;
            Vec3 step = way.normalize().scale(SLIDE);
            e.setDeltaMovement(e.getDeltaMovement().add(step.x, 0.0, step.z)); // the ground moves: no push, no Heft
            e.hurtMarked = true;
        }
    }

    /** The fight is over: the tors stand again and the bowl fills, block for block. */
    void restore(ServerLevel level) {
        for (FightBlocks tor : slumped) tor.restore(level);
        slumped.clear();
        if (bowl != null) bowl.restore(level);
        bowl = null;
    }

    // ---- saved with the ram ----

    void save(CompoundTag tag) {
        if (tether == null) return;
        CompoundTag t = new CompoundTag();
        t.putLong("Tether", tether.asLong());
        t.putInt("Turn", turn.ordinal());
        for (int i = 0; i < slumped.size(); i++) t.put("Tor" + i, slumped.get(i).save());
        if (bowl != null) t.put("Bowl", bowl.save());
        tag.put("Shelf", t);
    }

    void load(CompoundTag tag, Level level) {
        slumped.clear();
        bowl = null;
        tether = null;
        if (!tag.contains("Shelf")) return;
        CompoundTag t = tag.getCompound("Shelf");
        tether = BlockPos.of(t.getLong("Tether"));
        turn = Rotation.values()[Mth.clamp(t.getInt("Turn"), 0, Rotation.values().length - 1)];
        var blocks = level.holderLookup(Registries.BLOCK);
        for (int i = 0; i < SOUTHERN && t.contains("Tor" + i); i++) {
            FightBlocks tor = new FightBlocks(torTop(i));
            tor.load(t.getCompound("Tor" + i), blocks);
            slumped.add(tor);
        }
        if (t.contains("Bowl")) {
            FightBlocks box = new FightBlocks(bowlBox());
            box.load(t.getCompound("Bowl"), blocks);
            bowl = box;
        }
    }
}
