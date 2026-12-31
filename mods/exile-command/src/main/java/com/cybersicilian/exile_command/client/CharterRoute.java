package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.BuildNetwork.Row;
import com.cybersicilian.exile_command.net.StampNetwork.Pin;
import java.util.List;
import static com.cybersicilian.exile_command.client.TownDesk.*;

/** A selected site and the district supplying one of its materials.
 * Stable keys survive sorting. Missing or replaced targets are never reinterpreted as a different row. */
final class CharterRoute {
    private Pin pinned;
    private int district = -1;
    private MaterialSource source;
    private String item = "";

    boolean locked() { return pinned != null; }
    boolean visiting() { return locked() && district >= 0 && source != null; }
    int district() { return visiting() ? district : -1; }
    void clear() { pinned = null; item = ""; back(); }
    void back() { source = null; district = -1; }
    void hold(Pin pin) {
        clear();
        pinned = pin;
    }
    Pin find(List<Pin> lots) {
        if (locked()) for (var p : lots) {
            if (p.site().equals(pinned.site()) && p.blueprint().equals(pinned.blueprint())
                    && p.origin().equals(pinned.origin()) && p.width()==pinned.width() && p.depth()==pinned.depth()) return p;
        }
        return null;
    }
    boolean visit(String key, MaterialSource lead, List<DistrictTray.Shown> areas) {
        if (!locked() || lead==null || key.isBlank()) return false;
        int i=MaterialSource.choice(lead.kind(),district,areas);
        if (i<0) return false;
        district=areas.get(i).view().id();
        source=lead;
        item=key;
        return true;
    }
    DistrictTray.Shown findSource(List<DistrictTray.Shown> areas) {
        if (visiting()) for (var area:areas) {
            if (area.view().id()==district && area.kind()==source.kind()) return area;
        }
        return null;
    }
    int selected(Row order) {
        if (order!=null && locked() && order.site().key().equals(pinned.site()) && !item.isEmpty()) {
            var lines=order.needs();
            for (int i=0;i<lines.size();i++) if (item.equals(lines.get(i).item())) return i;
        }
        return -1;
    }
    void remember(Row order,int at) {
        if (locked() && order!=null && order.site().key().equals(pinned.site()))
            item=at<0 || at>=order.needs().size() ? "" : order.needs().get(at).item();
    }

    /** Keep the district editable. This text reports the request, never a promised delivery. */
    CharterSheet supply(DistrictTray.Shown area,Row order) {
        var base=CharterSheet.district(area);
        var card=base.view();
        var rows=new java.util.ArrayList<Line>();
        int index=selected(order);
        if (index>=0) {
            var need=order.needs().get(index);
            rows.add(Line.progress(WorksTab.material(need.item()),need.have(),need.need()));
        }
        rows.addAll(card.lines());
        String destination=StampTray.name(pinned.blueprint()).getString();
        String hint=t("source_hint",WorksTab.material(source.item()),destination).getString();
        return new CharterSheet(new Sheet(card.title(),card.detail(),rows,hint,card.button()),base.action(),"","",district,null);
    }
}
