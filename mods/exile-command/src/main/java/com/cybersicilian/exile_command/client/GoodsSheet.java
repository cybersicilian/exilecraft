package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView.Good;
import com.cybersicilian.exile_command.net.WorkDirectory.Catalog;
import com.cybersicilian.exile_command.net.WorkDirectory.Trade;
import java.util.ArrayList;
import java.util.List;

import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.HallSheet.goods;
import static com.cybersicilian.exile_command.client.HallSheet.say;

/** Today’s whole stock is separate from the estimate made against the next workshop shift. */
record GoodsSheet(Good row, Destination next, String target, String reason) {
    enum Destination { INPUT, JOB, PLAN, STATIONS, DETAILS, ALL }

    static GoodsSheet of(Good r,Catalog index) {
        if (r==null) return new GoodsSheet(null,Destination.ALL,"","supply_empty");
        if (!r.subject().isBlank()) {
            var route=switch(r.cause()) {
                case INPUT -> r.id().equals(r.subject()) ? Destination.DETAILS : Destination.INPUT;
                case ROOM -> Destination.PLAN;
                case STAFF, CLOSED, BUSY -> Destination.JOB;
                case PHYSICAL -> Destination.STATIONS;
                case NONE -> null;
            };
            if (route!=null) return new GoodsSheet(r,route,r.subject(),"supply_"+r.cause().name().toLowerCase(java.util.Locale.ROOT));
        }
        if (index!=null) {
            var trade=index.trades().stream().filter(t->t.product().equals(r.id()))
                    .map(Trade::id).filter(v->!v.isBlank()).min(String::compareTo).orElse("");
            if (!trade.isBlank()) return new GoodsSheet(r,Destination.JOB,trade,"supply_maker");
        }
        return new GoodsSheet(r,Destination.DETAILS,"","supply_detail");
    }

    Sheet panel(String missing) {
        if (row==null) return new Sheet(say("supply_title"),say(missing.isEmpty()?"supply_empty":"supply_unknown"),
                missing.isEmpty()?List.of():List.of(new Line(say("supply_good"),goods(missing),ORANGE)),
                say("supply_clear"),say("all"));
        var lines=new ArrayList<Line>();
        lines.add(new Line(say("supply_stock"),Integer.toString(row.stock()),TEXT));
        lines.add(new Line(say("supply_gap"),Integer.toString(row.supply()),row.supply()>0?ORANGE:GREEN));
        lines.add(new Line(say("supply_make"),SupplyTable.rate(row.madeTenths()),BLUE));
        lines.add(new Line(say("supply_use"),SupplyTable.rate(row.usedTenths()),BLUE));
        lines.add(new Line(say("supply_hands"),Integer.toString(row.makers()),TEXT));
        String label=switch(next) {
            case INPUT -> goods(target);
            case JOB -> HallSheet.tradeName(target);
            case PLAN -> HallSheet.room(target);
            case STATIONS -> SupplyTable.label(target).getString();
            default -> "";
        };
        if (!label.isEmpty()) lines.add(new Line(say(next==Destination.JOB?"trade":next==Destination.PLAN?
                "workplace":next==Destination.INPUT?"supply_material":"supply_task"),label,GOLD));
        String button=switch(next) {
            case INPUT -> "supply_follow"; case JOB -> "supply_see_job";
            case PLAN -> "supply_plan"; case STATIONS -> "supply_station";
            default -> "supply_details";
        };
        return new Sheet(goods(row.id()),say(row.supply()>0?"supply_wanted":"supply_balance"),
                lines,say(reason,label),say(button));
    }
}
