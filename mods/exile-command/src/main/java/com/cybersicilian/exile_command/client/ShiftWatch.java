package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.ShiftIssue;
import com.cybersicilian.exile_command.net.PostingNetwork.Follow;
import com.cybersicilian.exile_command.net.PostingNetwork.Reading;
import com.cybersicilian.exile_command.net.PostingNetwork.Yield;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import static com.cybersicilian.exile_command.client.TownDesk.*;

/** One follow-up per open charter. A late reply cannot fill a different person's or town's panel. */
final class ShiftWatch {
    private Follow request;
    private String name;
    private Reading latest;
    private long signed;

    void expect(Follow post, String name) {
        request = post;
        this.name = name;
        latest = null;
    }
    void clear() { request = null; latest = null; }
    boolean active(UUID town) { return request != null && request.town().equals(town); }
    UUID followed(UUID town) {
        return active(town) && latest!=null && latest.pinned() ? request.worker() : null;
    }
    boolean waiting() { return request != null && latest == null; }
    Follow next(UUID town) { return active(town) && latest != null && latest.pinned() ? request : null; }

    boolean accept(Reading reply) {
        if (!reply.post().equals(request)) return false;
        if (latest == null) {
            if (!reply.accepted()) return false;
            signed = reply.day();
        } else if (reply.accepted() || reply.day() < latest.day() || !latest.pinned()) return false;
        latest = reply;
        return true;
    }

    Optional<Yield> made() {
        if (latest == null || latest.day() <= signed || !latest.pinned() || !latest.assigned()) return Optional.empty();
        return latest.made().filter(y -> Double.isFinite(y.units()) && y.units() > 0 && !y.good().isBlank());
    }
    Optional<ShiftIssue> issue() {
        if (latest==null || latest.day()<=signed || !latest.pinned() || !latest.assigned() || made().isPresent())
            return Optional.empty();
        return latest.crew().issue().filter(i -> !i.subject().isBlank());
    }
    boolean current(UUID town,Reading displayed) { return active(town) && displayed!=null && displayed.equals(latest); }

    private static String say(String key, Object... args) { return t(key, args).getString(); }

    CharterSheet panel(UUID town) {
        if (!active(town) || latest == null) return null;
        var output = made();
        var lines = new ArrayList<Line>();
        var trade = SkillTable.trade(request.trade()).getString();
        lines.add(new Line(say("trade"), trade, BLUE));
        var crew=latest.crew();
        if (crew.posts()>=0 && crew.filled()>=0) {
            var count = HallSheet.staffing(crew.filled(), crew.posts());
            lines.add(Line.detail(say("in_post"), count, count.replace(" ",""), crew.filled()<crew.posts()?ORANGE:GREEN));
        }
        lines.add(new Line(say("signed"), String.valueOf(signed), TEXT));
        lines.add(new Line(say("day"), String.valueOf(latest.day()), TEXT));
        output.ifPresent(y -> {
            String product = HallSheet.goods(y.good());
            String units = y.units() < .01 ? "< 0.01" : java.math.BigDecimal.valueOf(y.units())
                    .setScale(2, java.math.RoundingMode.DOWN).stripTrailingZeros().toPlainString();
            lines.add(new Line(product, "+" + units, GREEN));
        });
        var stop=issue().orElse(null);
        if (stop!=null) {
            boolean room=stop.room();
            String what=room?HallSheet.room(stop.subject()):HallSheet.goods(stop.subject());
            String cause=switch(stop.kind()) {
                case NO_INPUT -> "missing_input";
                case PROTECTED -> "protected_input";
                case NO_SEAT -> "no_seat";
            };
            String note=say(room?"no_seat_hint":stop.kind()==ShiftIssue.Kind.PROTECTED?"protected_hint":"missing_hint");
            lines.add(Line.detail(say("needed"),what,SupplyTable.label(stop.subject()).getString(),ORANGE));
            return new CharterSheet(new Sheet(name,say(cause),lines,note,say(room?"check_rooms":"check_goods")),
                    room?TownPlan.Choice.BEDS:TownPlan.Choice.GOODS,"","",-1,request.worker(),latest);
        }
        String state = !latest.pinned() ? "released" : !latest.assigned() ? "reserved" :
                output.isPresent() ? "produced" : "assigned";
        String note = !latest.pinned() ? "changed" : !latest.assigned() ? "seat_hint" :
                output.isPresent() ? "goods_hint" : latest.day() <= signed ? "shift_hint" : "unconfirmed";
        return new CharterSheet(new Sheet(name, say(state), lines, say(note), say("see_worker")),
                TownPlan.Choice.CREW, "", "", -1, request.worker(),latest);
    }
}
