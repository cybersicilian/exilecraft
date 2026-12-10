package com.cybersicilian.exile.compat.aether;

import com.cybersicilian.exile.rules.boss.Compactor;
import com.cybersicilian.exile.rules.boss.Compactor.Side;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Slider's Compactor (#732; {@code docs/bosses/aether-side-bosses.md} § The memorable moment): from a quarter
 * health the bronze hall closes in, one wall a block at a time on {@link Compactor}'s schedule, to 11 by 13.
 *
 * <ul>
 *   <li><b>Tell</b> ({@link Compactor#TELL} ticks): dust along the wall's foot, its mortar lines lighting, a deep
 *       grind.</li>
 *   <li><b>Move:</b> the row of floor in front of the wall, floor to ceiling, becomes the wall's own stone (locked
 *       carved stone where the wall isn't a plain full block); pillar clusters in the way are swallowed. Anyone in the
 *       row is pushed ahead of it, never crushed; pinned between the wall and the Slider (or with nowhere to go) they
 *       take {@link #PINNED} of their health and pop up on top of it. The Slider itself is shoved along.</li>
 *   <li><b>Restore:</b> every block it changed is noted with what stood there, saved in the Slider's data after each
 *       move so a reload keeps it, and put back when the fight ends (win, reset, or a Slider found out of its fight).</li>
 * </ul>
 * The room comes from the jar's tracker bounds and a scan at the Slider's column: the floor under it, the open height
 * above, and each wall's inner face on its row at shin height. A room it can't read (no tracker, under 5 or over 48
 * blocks across) has no Compactor. Not built yet: the ceiling coming down 3 blocks, and the tracker's interior
 * shrinking with the walls (players can't be outside them anyway: they are pushed in).
 */
final class SliderWalls {
    static final float PINNED = 0.2f;
    private static final String KEY = "exile_compat.slider_walls";
    private static final ResourceLocation LOCKED = ResourceLocation.fromNamespaceAndPath("aether", "locked_carved_stone");
    private static final DustParticleOptions MORTAR = new DustParticleOptions(new Vector3f(1f, 0.5f, 0.18f), 0.9f);

    private int minX, maxX, minZ, maxZ;
    private final int bottom, top;
    private final Compactor compactor;
    private final List<BlockPos> changed = new ArrayList<>();
    private final List<BlockState> was = new ArrayList<>();

    private SliderWalls(int minX, int maxX, int minZ, int maxZ, int bottom, int top, Compactor compactor) {
        this.minX = minX;
        this.maxX = maxX;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.bottom = bottom;
        this.top = top;
        this.compactor = compactor;
    }

    /** The room's walls for a fight: as saved (a reload mid-fight), else read from the room, else null. */
    static SliderWalls open(ServerLevel level, Mob s, AABB room) {
        CompoundTag saved = s.getPersistentData().getCompound(KEY);
        if (saved.contains("box")) {
            SliderWalls w = load(saved);
            if (w != null) return w;
        }
        SliderWalls w = room == null ? null : scan(level, s, room);
        if (w != null) w.save(s);
        return w;
    }

    private static SliderWalls scan(ServerLevel level, Mob s, AABB room) {
        int x0 = Mth.floor(room.minX) + 1, x1 = Mth.ceil(room.maxX) - 2;
        int z0 = Mth.floor(room.minZ) + 1, z1 = Mth.ceil(room.maxZ) - 2;
        int y0 = Mth.floor(room.minY), y1 = Mth.ceil(room.maxY) - 1;
        int cx = Mth.clamp(s.getBlockX(), x0, x1), cz = Mth.clamp(s.getBlockZ(), z0, z1);
        int bottom = Mth.clamp(s.getBlockY(), y0, y1);
        while (bottom > y0 && open(level, cx, bottom - 1, cz)) bottom--;
        int top = bottom;
        while (top < y1 && top - bottom < 32 && open(level, cx, top + 1, cz)) top++;
        int shin = Math.min(bottom + 1, top);
        int minX = x0, maxX = x1, minZ = z0, maxZ = z1;
        while (minX < cx && !open(level, minX, shin, cz)) minX++;
        while (maxX > cx && !open(level, maxX, shin, cz)) maxX--;
        while (minZ < cz && !open(level, cx, shin, minZ)) minZ++;
        while (maxZ > cz && !open(level, cx, shin, maxZ)) maxZ--;
        int width = maxX - minX + 1, depth = maxZ - minZ + 1;
        if (width < 5 || depth < 5 || width > 48 || depth > 48 || top - bottom < 2) return null;
        return new SliderWalls(minX, maxX, minZ, maxZ, bottom, top,
                new Compactor(width, depth, Compactor.SHORT, Compactor.LONG, Compactor.EVERY));
    }

    private static boolean open(ServerLevel level, int x, int y, int z) {
        BlockPos p = new BlockPos(x, y, z);
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** The Compactor starts (or, after a reload, starts again from where it was). */
    void begin(long now) {
        compactor.begin(now);
    }

    /** Whether a lane toward {@code dir} is banned now: that wall is about to move. */
    boolean bans(Direction dir, long now) {
        return dir.getAxis().isHorizontal() && compactor.bans(Side.valueOf(dir.name()), now);
    }

    /** How far from the Slider's face along {@code dir} to the wall. */
    double reach(Mob s, Direction dir) {
        AABB b = s.getBoundingBox();
        double r = switch (dir) {
            case EAST -> maxX + 1 - b.maxX;
            case WEST -> b.minX - minX;
            case SOUTH -> maxZ + 1 - b.maxZ;
            default -> b.minZ - minZ;
        };
        return Mth.clamp(r, 1, 48);
    }

    void tick(ServerLevel level, Mob s, long now, boolean sliding, long landedAt) {
        Side side = compactor.side();
        if (side != null && compactor.telling(now) && now % 5 == 0) tell(level, Direction.valueOf(side.name()), now % 10 == 0);
        Side moved = compactor.step(now, sliding, landedAt);
        if (moved != null) {
            move(level, s, Direction.valueOf(moved.name()));
            save(s);
        }
    }

    /** The interior row of floor in front of the wall facing out toward {@code d}, floor to ceiling. */
    private BoundingBox row(Direction d) {
        return switch (d) {
            case NORTH -> new BoundingBox(minX, bottom, minZ, maxX, top, minZ);
            case SOUTH -> new BoundingBox(minX, bottom, maxZ, maxX, top, maxZ);
            case WEST -> new BoundingBox(minX, bottom, minZ, minX, top, maxZ);
            default -> new BoundingBox(maxX, bottom, minZ, maxX, top, maxZ);
        };
    }

    private void tell(ServerLevel level, Direction d, boolean grind) {
        BoundingBox r = row(d);
        boolean alongX = d == Direction.NORTH || d == Direction.SOUTH;
        double face = switch (d) {
            case NORTH -> minZ + 0.05;
            case SOUTH -> maxZ + 0.95;
            case WEST -> minX + 0.05;
            default -> maxX + 0.95;
        };
        BlockPos mid = new BlockPos((r.minX() + r.maxX()) / 2, bottom, (r.minZ() + r.maxZ()) / 2).relative(d);
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(mid));
        int from = alongX ? r.minX() : r.minZ(), to = alongX ? r.maxX() : r.maxZ();
        for (int i = from; i <= to; i++) {
            double x = alongX ? i + 0.5 : face, z = alongX ? face : i + 0.5;
            level.sendParticles(dust, x, bottom + 0.1, z, 1, 0.2, 0.05, 0.2, 0);
            if ((i & 1) == 0) for (int y = bottom + 1; y <= top; y += 2) level.sendParticles(MORTAR, x, y, z, 1, 0.3, 0, 0.3, 0);
        }
        if (grind) SliderCues.wallGrind(level, Vec3.atCenterOf(mid));
    }

    private void move(ServerLevel level, Mob s, Direction d) {
        BoundingBox r = row(d);
        BlockState fallback = BuiltInRegistries.BLOCK.getOptional(LOCKED).map(Block::defaultBlockState)
                .orElse(Blocks.STONE_BRICKS.defaultBlockState());
        for (BlockPos p : BlockPos.betweenClosed(r.minX(), r.minY(), r.minZ(), r.maxX(), r.maxY(), r.maxZ())) {
            BlockPos behind = p.relative(d);
            BlockState wall = level.getBlockState(behind);
            if (!wall.isCollisionShapeFullBlock(level, behind) || level.getBlockEntity(behind) != null) wall = fallback;
            BlockState old = level.getBlockState(p);
            if (old.equals(wall) || level.getBlockEntity(p) != null) continue;
            changed.add(p.immutable());
            was.add(old);
            level.setBlock(p, wall, Block.UPDATE_CLIENTS);
        }
        AABB box = new AABB(r.minX(), r.minY(), r.minZ(), r.maxX() + 1, r.maxY() + 1, r.maxZ() + 1);
        if (s.getBoundingBox().intersects(box)) {
            Vec3 by = shift(s.getBoundingBox(), box, d);
            s.setPos(s.getX() + by.x, s.getY(), s.getZ() + by.z);
        }
        for (Entity e : level.getEntities(s, box, e -> e.isAlive() && !e.isSpectator())) shove(level, s, e, box, d);
        switch (d) {
            case NORTH -> minZ++;
            case SOUTH -> maxZ--;
            case WEST -> minX++;
            default -> maxX--;
        }
        SliderCues.wallMoved(level, box.getCenter());
    }

    /** Pushes {@code e} out of the new row, ahead of the wall; pinned, it takes a share and pops up on the Slider. */
    private static void shove(ServerLevel level, Mob s, Entity e, AABB row, Direction d) {
        Vec3 by = shift(e.getBoundingBox(), row, d);
        AABB to = e.getBoundingBox().move(by);
        if (!to.intersects(s.getBoundingBox())) {
            for (int up = 0; up <= 2; up++) {
                if (level.noCollision(e, to.move(0, up, 0))) {
                    e.teleportTo(e.getX() + by.x, e.getY() + up, e.getZ() + by.z);
                    return;
                }
            }
        }
        if (e instanceof LivingEntity le) le.hurt(s.damageSources().mobAttack(s), le.getMaxHealth() * PINNED);
        AABB b = s.getBoundingBox();
        e.teleportTo(b.getCenter().x, b.maxY + 0.01, b.getCenter().z);
        SliderCues.pinned(level, e);
    }

    /** How far, inward from the wall facing {@code d}, {@code box} must move to clear {@code row}. */
    private static Vec3 shift(AABB box, AABB row, Direction d) {
        double need = switch (d) {
            case NORTH -> row.maxZ - box.minZ;
            case SOUTH -> box.maxZ - row.minZ;
            case WEST -> row.maxX - box.minX;
            default -> box.maxX - row.minX;
        };
        Direction in = d.getOpposite();
        return new Vec3(in.getStepX(), 0, in.getStepZ()).scale(Math.max(0, need) + 0.01);
    }

    private void save(Mob s) {
        CompoundTag t = new CompoundTag();
        t.putIntArray("box", new int[] {minX, maxX, minZ, maxZ, bottom, top, compactor.targetWidth(), compactor.targetDepth(),
                compactor.turn()});
        Map<BlockState, Integer> ids = new LinkedHashMap<>();
        ListTag palette = new ListTag();
        long[] pos = new long[changed.size()];
        int[] idx = new int[changed.size()];
        for (int i = 0; i < pos.length; i++) {
            pos[i] = changed.get(i).asLong();
            idx[i] = ids.computeIfAbsent(was.get(i), st -> {
                palette.add(NbtUtils.writeBlockState(st));
                return palette.size() - 1;
            });
        }
        t.put("palette", palette);
        t.putLongArray("pos", pos);
        t.putIntArray("idx", idx);
        s.getPersistentData().put(KEY, t);
    }

    private static SliderWalls load(CompoundTag t) {
        int[] b = t.getIntArray("box");
        if (b.length < 9) return null;
        SliderWalls w = new SliderWalls(b[0], b[1], b[2], b[3], b[4], b[5],
                new Compactor(b[1] - b[0] + 1, b[3] - b[2] + 1, b[6], b[7], b[8], Compactor.EVERY));
        BlockState[] states = palette(t);
        long[] pos = t.getLongArray("pos");
        int[] idx = t.getIntArray("idx");
        for (int i = 0; i < Math.min(pos.length, idx.length); i++) {
            if (idx[i] < 0 || idx[i] >= states.length) continue;
            w.changed.add(BlockPos.of(pos[i]));
            w.was.add(states[idx[i]]);
        }
        return w;
    }

    /** Puts back every block a Compactor changed for this Slider, if any, and forgets the record. */
    static void restoreSaved(ServerLevel level, Mob s) {
        CompoundTag data = s.getPersistentData();
        if (!data.contains(KEY)) return;
        CompoundTag t = data.getCompound(KEY);
        BlockState[] states = palette(t);
        long[] pos = t.getLongArray("pos");
        int[] idx = t.getIntArray("idx");
        for (int i = Math.min(pos.length, idx.length) - 1; i >= 0; i--) {
            if (idx[i] >= 0 && idx[i] < states.length) level.setBlock(BlockPos.of(pos[i]), states[idx[i]], Block.UPDATE_CLIENTS);
        }
        data.remove(KEY);
    }

    private static BlockState[] palette(CompoundTag t) {
        ListTag list = t.getList("palette", Tag.TAG_COMPOUND);
        HolderGetter<Block> blocks = BuiltInRegistries.BLOCK.asLookup();
        BlockState[] out = new BlockState[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = NbtUtils.readBlockState(blocks, list.getCompound(i));
        return out;
    }
}
