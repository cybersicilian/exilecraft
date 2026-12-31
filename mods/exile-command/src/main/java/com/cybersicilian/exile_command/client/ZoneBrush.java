package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.post.Zoning;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** One drag, using the same two endpoints and eye as the order. A book refresh invalidates the mask. */
final class ZoneBrush {
    private record Key(BlockPos start, BlockPos end, DistrictKind kind, boolean erase, Vec3 eye, boolean sight) {}
    private Key last;
    private List<DistrictTray.Shown> plots;
    private ZoneDraft draft;
    private ZoneStroke stroke;

    ZoneStroke stroke() { return stroke; }

    void clear() { last = null; plots = null; draft = null; stroke = null; }

    @Nullable ZoneDraft preview(TacticalScreen screen, BlockPos a, BlockPos b, DistrictKind kind, boolean erase) {
        var view = screen.lookout();
        if (view == null) return null;
        boolean seen = screen.seesGround(a) || screen.seesGround(b);
        var key = new Key(a, b, kind, erase, view.eye(), seen);
        if (plots != DistrictTray.book() || !key.equals(last)) {
            last = key;
            plots = DistrictTray.book();
            draft = ZoneDraft.trace(a.getX(), a.getZ(), b.getX(), b.getZ(), kind, erase, seen,
                    Zoning.ground(screen.land, view.eye(), screen.range), plots);
            stroke = ZoneStroke.of(kind, a.getX(), a.getZ(), b.getX(), b.getZ(), draft, plots);
        }
        return draft;
    }

    static Component hint(ZoneDraft mask) {
        Component area = footprint(mask);
        return mask.joins() ? text("join", mask.overlaps().size(), area) : area;
    }

    private static Component footprint(ZoneDraft mask) {
        if (!mask.sight()) return text("sight");
        if (mask.limited()) return text("limit", mask.count(), mask.total(), Districts.MAX_SIDE);
        if (mask.count() == 0) return text(mask.erase() ? "empty" : "occupied");
        var what = text(mask.erase() ? "erasing" : "painting", mask.count(), mask.total());
        if (!mask.clipped()) return what;
        var reason = mask.distant() > 0 ? text("distant", mask.distant()) : text(mask.erase() ? "bare" : "claimed");
        return text("partial", what, reason);
    }

    static Component text(String key, Object... args) {
        return Component.translatable("screen.exile_command.district_" + key, args);
    }
}
