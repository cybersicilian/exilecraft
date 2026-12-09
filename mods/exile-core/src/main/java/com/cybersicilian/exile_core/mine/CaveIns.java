package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile.rules.world.MineAir;
import com.cybersicilian.exile.rules.world.MineAir.Rules;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cave-ins (#321): mining under a wide roof with nothing holding it up may bring it down as gravel. The roof warns
 * first: dust sifts from it and it groans, and {@link #WARNING} ticks later the gravel falls, unless a timber prop
 * ({@link DeepMine#PROPS}: a log or a post standing up to the roof, within {@code prop_reach}) went in meanwhile.
 * Read only when a block is mined under a roof of rock ({@link DeepMine#ROOFS}) no more than {@link #ROOF_REACH}
 * above the face, so open caverns and the surface never fall, and nothing ticks but the few warned roofs.
 */
public final class CaveIns {
    /** Ticks between the dust and the fall: time to run or set a prop. */
    static final int WARNING = 60;
    /** The highest a roof sits above the face and still counts as the working's roof. */
    static final int ROOF_REACH = 4;
    /** The longest run measured either way: wider than this is wide. */
    static final int MAX_RUN = 16;

    private record Warned(ResourceKey<Level> level, BlockPos face, BlockPos roof, long due) {}

    private static final List<Warned> WARNED = new ArrayList<>();

    private CaveIns() {}

    /** After a block is mined at {@code face}: maybe warn of a fall. */
    static void mined(ServerLevel level, BlockPos face, Rules r) {
        if (level.canSeeSky(face)) return;
        BlockPos roof = roofOver(level, face);
        if (roof == null) return;
        int span = span(level, face, roof);
        if (span < r.caveSpan()) return;
        double chance = MineAir.caveIn(span, propped(level, face, roof, r.propReach()), r);
        if (chance <= 0 || level.random.nextDouble() >= chance) return;
        warn(level, face, roof, span);
        synchronized (WARNED) {
            WARNED.add(new Warned(level.dimension(), face.immutable(), roof.immutable(), level.getGameTime() + WARNING));
        }
    }

    /** The roof block over {@code face}: the first solid block within {@link #ROOF_REACH}, if it is rock. */
    @Nullable
    static BlockPos roofOver(Level level, BlockPos face) {
        for (int dy = 1; dy <= ROOF_REACH; dy++) {
            BlockPos p = face.above(dy);
            BlockState s = level.getBlockState(p);
            if (Ventilation.passable(level, p, s)) continue;
            return s.is(DeepMine.ROOFS) ? p : null;
        }
        return null;
    }

    /** The roof's span over the face's row: the narrower of its open runs east-west and north-south. */
    static int span(Level level, BlockPos face, BlockPos roof) {
        BlockPos row = new BlockPos(face.getX(), roof.getY() - 1, face.getZ());
        int x = 1 + run(level, row, Direction.EAST, face) + run(level, row, Direction.WEST, face);
        int z = 1 + run(level, row, Direction.SOUTH, face) + run(level, row, Direction.NORTH, face);
        return MineAir.span(x, z);
    }

    /** Open cells under a solid roof from {@code row} along {@code d}; the face being mined counts as open. */
    private static int run(Level level, BlockPos row, Direction d, BlockPos face) {
        int n = 0;
        BlockPos p = row;
        while (n < MAX_RUN) {
            p = p.relative(d);
            BlockState s = level.getBlockState(p);
            if (!p.equals(face) && !Ventilation.passable(level, p, s)) break;
            if (Ventilation.passable(level, p.above(), level.getBlockState(p.above()))) break;
            n++;
        }
        return n;
    }

    /** True when a prop stands under the roof within {@code reach} of the face: a prop block with the roof on it. */
    static boolean propped(Level level, BlockPos face, BlockPos roof, int reach) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int y = roof.getY() - 1; y >= roof.getY() - ROOF_REACH; y--) {
                    p.set(face.getX() + dx, y, face.getZ() + dz);
                    if (!level.getBlockState(p).is(DeepMine.PROPS)) continue;
                    BlockPos above = p.above();
                    if (!Ventilation.passable(level, above, level.getBlockState(above))) return true;
                }
            }
        }
        return false;
    }

    /** Dust sifting from the roof across its span and a groan: the warning. */
    static void warn(ServerLevel level, BlockPos face, BlockPos roof, int span) {
        BlockState rock = level.getBlockState(roof);
        double w = Math.min(span, 6) / 2.0;
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, rock),
                face.getX() + 0.5, roof.getY() - 0.05, face.getZ() + 0.5, 30, w, 0.0, w, 0.0);
        level.playSound(null, roof, SoundEvents.GRAVEL_HIT, SoundSource.BLOCKS, 1.0F, 0.5F);
        level.playSound(null, roof, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6F, 0.4F);
    }

    /**
     * The roof comes down round the face as falling gravel, unless it is propped by now. Returns how many blocks fell.
     * The block straight over the face always falls; the rest of the roof within two blocks falls by half.
     */
    static int collapse(ServerLevel level, BlockPos face, BlockPos roof, Rules r) {
        if (propped(level, face, roof, r.propReach())) return 0;
        int fell = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos p = roof.offset(dx, 0, dz);
                boolean centre = dx == 0 && dz == 0;
                if (!centre && level.random.nextBoolean()) continue;
                if (!level.getBlockState(p).is(DeepMine.ROOFS)) continue;
                if (!Ventilation.passable(level, p.below(), level.getBlockState(p.below()))) continue;
                FallingBlockEntity.fall(level, p, Blocks.GRAVEL.defaultBlockState());
                fell++;
            }
        }
        if (fell > 0) level.playSound(null, roof, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
        return fell;
    }

    /** Brings down the warned roofs of {@code level} that are due. The list is almost always empty. */
    static void tick(ServerLevel level) {
        List<Warned> due = new ArrayList<>();
        synchronized (WARNED) {
            if (WARNED.isEmpty()) return;
            long now = level.getGameTime();
            for (Iterator<Warned> it = WARNED.iterator(); it.hasNext(); ) {
                Warned w = it.next();
                if (w.level().equals(level.dimension()) && w.due() <= now) {
                    due.add(w);
                    it.remove();
                }
            }
        }
        Rules r = MineAirData.INSTANCE.rules();
        for (Warned w : due) if (level.isLoaded(w.roof())) collapse(level, w.face(), w.roof(), r);
    }

    static void clear() {
        synchronized (WARNED) { WARNED.clear(); }
    }
}
