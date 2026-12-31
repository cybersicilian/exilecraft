package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.YardPlan;
import java.util.List;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.role.growth.TownFixtures;
import java.util.ArrayList;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.TownPlan.Choice;

/** Same endpoints and cell mask as the map. A designation predicts no ground clearance or storage. */
record ZoneStroke(DistrictKind kind, long across, long deep, ZoneDraft mask, boolean narrow) {
    static final int YARD = TownFixtures.YARD_SIDE + 2; // room for the corner posts

    static ZoneStroke of(DistrictKind kind, int x0, int z0, int x1, int z1, ZoneDraft mask,
                         List<? extends ZoneDraft.Area> areas) {
        boolean lacks=false;
        if (kind==DistrictKind.STOCKPILE && !mask.erase()) {
            var cover=mask.included().cells();
            if (!mask.overlaps().isEmpty()) {
                // Never mutate a survey or a worker's actual order while testing an extension.
                var enlarged=new Cells();
                cover.forEach(enlarged::add);
                for (var previous:mask.overlaps()) previous.forEach(enlarged::add);
                cover=enlarged;
            }
            lacks=!fits(cover,roads(areas));
        }
        return new ZoneStroke(kind, Math.abs((long)x1-x0)+1, Math.abs((long)z1-z0)+1, mask,lacks);
    }

    static List<Cells> roads(List<? extends ZoneDraft.Area> areas) {
        return areas.stream().filter(d->d.kind()==DistrictKind.ROAD).map(ZoneDraft.Area::cells).toList();
    }

    static boolean fits(Cells cells,List<Cells> roads) { return YardPlan.hasSquare(cells,roads,YARD); }
    static String yard() { return YARD+" × "+YARD; }

    String status() {
        if (!mask.sight()) return "unseen";
        if (mask.limited()) return "oversize";
        if (mask.count()==0) return "no_cells";
        if (mask.joins()) return "join_areas";
        if (narrow()) return "yard_small";
        if (mask.clipped()) return "edge";
        return mask.erase() ? "unmark" : "sweep";
    }

    /** Preserve the exact reason in the inspector and narration. Show the short action in the terrain strip. */
    static void guide(GuiGraphics g, Font f, int width, int y, DistrictKind kind, int roadWidth,
                      boolean erasing, boolean drawing, ZoneDraft mask) {
        boolean warning=drawing && (mask==null || mask.clipped());
        boolean join=mask!=null && mask.joins();
        int space=TownInk.hintRoom(width,warning,join);
        String key=erasing ? "erase" : kind==DistrictKind.ROAD ? "road" : "hint";
        Component message=!drawing ? ZoneBrush.text(key,Component.translatable(DistrictTray.kindKey(kind)),roadWidth)
                : mask==null ? ZoneBrush.text("release") : ZoneBrush.hint(mask);
        if (f.width(message.getString())>space) {
            if (!drawing) message=t("drag_"+key,roadWidth);
            else if (mask==null) message=t("release_cancel");
            else if (!mask.sight()) message=t("unseen");
            else if (mask.limited()) message=t("limit_brief",Districts.MAX_SIDE);
            else if (join) message=t("join_brief",mask.overlaps().size());
            else if (mask.distant()>0) message=ZoneBrush.text("distant",mask.distant());
            else if (mask.count()==0) message=t("no_cells");
            else if (mask.clipped()) message=ZoneBrush.text(mask.erase()?"bare":"claimed");
            else message=Component.literal(mask.count()+" / "+mask.total());
        }
        TownInk.planningHint(g,f,width,y,message,warning,join);
    }

    CharterSheet sheet(Choice active) {
        var rows=new ArrayList<Line>();
        rows.add(new Line(t("bounds").getString(),across+" × "+deep,narrow() ? ORANGE : BLUE));
        rows.add(new Line(t(mask.erase() ? "unmark_count" : "mark_count").getString(),
                String.valueOf(mask.count()),mask.count()>0 ? BLUE : ORANGE));
        if (mask.clipped()) rows.add(new Line(t("skipped").getString(),String.valueOf(mask.total()-mask.count()),ORANGE));
        if (mask.joins()) rows.add(new Line(t("merge_count").getString(),String.valueOf(mask.overlaps().size()),ORANGE));
        if (kind==DistrictKind.STOCKPILE && !mask.erase()) rows.add(new Line(t("yard_floor").getString(),yard(),TEXT));
        if (mask.limited()) rows.add(new Line(t("side_limit").getString(),String.valueOf(Districts.MAX_SIDE),ORANGE));
        String help=narrow && mask.count()>0 ? t("yard_keep",yard()).getString() :
                mask.joins() || mask.clipped() ? ZoneBrush.hint(mask).getString()
                : t(mask.erase() ? "erase_drag" : kind==DistrictKind.STOCKPILE ? "yard_patch" : "sweep_hint",yard()).getString();
        return CharterSheet.page(t("brush."+active.key).getString(),t(status()).getString(),rows,
                help,t("done").getString(),active);
    }
}
