package com.cybersicilian.exile_portals.far;

import com.cybersicilian.exile_portals.window.TurnMath;
import com.cybersicilian.exile_portals.window.Window;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * The far box of a window: the sections the viewer can see through it, as an axis-aligned block of sections. It runs
 * {@link #DEPTH} blocks away from the far plane in the viewing direction and {@link #SIDE} blocks wider than the window
 * on every other side. The far side is this box and nothing else: no second world, no chunk manager.
 */
public record BoxPlan(int minSx, int minSy, int minSz, int sx, int sy, int sz) {
    public static final int DEPTH = 48, SIDE = 24;

    public static final StreamCodec<ByteBuf, BoxPlan> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoxPlan::minSx, ByteBufCodecs.VAR_INT, BoxPlan::minSy,
            ByteBufCodecs.VAR_INT, BoxPlan::minSz, ByteBufCodecs.VAR_INT, BoxPlan::sx,
            ByteBufCodecs.VAR_INT, BoxPlan::sy, ByteBufCodecs.VAR_INT, BoxPlan::sz, BoxPlan::new);

    /** The box for {@code w}, clipped to the far level's build height ({@code minY} inclusive, {@code maxY} exclusive). */
    public static BoxPlan of(Window w, int minY, int maxY) {
        Vec3 view = w.farView();
        Vec3 fw = TurnMath.apply(w.turn(), w.axisW()), fh = TurnMath.apply(w.turn(), w.axisH());
        double hw = w.width() / 2 + SIDE, hh = w.height() / 2 + SIDE;
        double[] lo = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] hi = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
                for (double depth : new double[] {-1, DEPTH}) {
                    Vec3 p = w.farCenter().add(fw.scale(a * hw)).add(fh.scale(b * hh)).add(view.scale(depth));
                    double[] c = {p.x, p.y, p.z};
                    for (int i = 0; i < 3; i++) {
                        lo[i] = Math.min(lo[i], c[i]);
                        hi[i] = Math.max(hi[i], c[i]);
                    }
                }
            }
        }
        int x0 = SectionPos.blockToSectionCoord((int) Math.floor(lo[0])), x1 = SectionPos.blockToSectionCoord((int) Math.floor(hi[0]));
        int y0 = Math.max(SectionPos.blockToSectionCoord(minY), SectionPos.blockToSectionCoord((int) Math.floor(lo[1])));
        int y1 = Math.min(SectionPos.blockToSectionCoord(maxY - 1), SectionPos.blockToSectionCoord((int) Math.floor(hi[1])));
        int z0 = SectionPos.blockToSectionCoord((int) Math.floor(lo[2])), z1 = SectionPos.blockToSectionCoord((int) Math.floor(hi[2]));
        return new BoxPlan(x0, y0, z0, x1 - x0 + 1, Math.max(1, y1 - y0 + 1), z1 - z0 + 1);
    }

    public int sectionCount() {
        return sx * sy * sz;
    }

    public boolean contains(BlockPos p) {
        int x = SectionPos.blockToSectionCoord(p.getX()) - minSx, y = SectionPos.blockToSectionCoord(p.getY()) - minSy,
                z = SectionPos.blockToSectionCoord(p.getZ()) - minSz;
        return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz;
    }

    /** The index of a section in the box, or -1 outside it. */
    public int index(int secX, int secY, int secZ) {
        int x = secX - minSx, y = secY - minSy, z = secZ - minSz;
        if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return -1;
        return (y * sz + z) * sx + x;
    }

    /** The chunk columns the box stands on. */
    public List<ChunkPos> columns() {
        List<ChunkPos> out = new ArrayList<>();
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) out.add(new ChunkPos(minSx + x, minSz + z));
        }
        return out;
    }
}
