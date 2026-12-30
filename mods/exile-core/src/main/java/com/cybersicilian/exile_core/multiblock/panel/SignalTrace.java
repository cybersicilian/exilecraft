package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Change;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * A private record for one open view. Only actual observations enter it. No polling of unattended
 * chunks, no writes to the machine and no inherited timers when another player opens the controls.
 */
final class SignalTrace {
    record Sample(long tick, long day, MachinePanel.State state, PanelSignals values) {}
    private final ArrayDeque<Change> tape = new ArrayDeque<>();
    private final Rate liquid = new Rate("tank","flow","mb_tick");
    private final Rate energy = new Rate("charge","balance","fe_tick");
    private final java.util.Map<String,Rate> channels=new java.util.HashMap<>();
    private long previous = Long.MIN_VALUE;
    private String last = "";

    PanelSignals observe(Sample sample) {
        if (sample.tick < previous) {
            tape.clear();
            liquid.reset();
            energy.reset();
            channels.clear();
            last = "";
        }
        previous = sample.tick;
        var state = sample.state;
        var why = state.why();
        // Countdown numbers, deficits and item counts change frequently. Record a change of cause or location.
        String cause = why.getContents() instanceof TranslatableContents t ? t.getKey() : why.getString();
        String reasonKey = state.kind().name()+"/"+cause+"/"+state.at();
        if (!reasonKey.equals(last)) {
            if (tape.size()==PanelSignals.MAX_CHANGES) tape.removeFirst();
            tape.addLast(new Change(sample.tick,sample.day,state.kind(),why.copy()));
            last=reasonKey;
        }
        var points = new ArrayList<>(sample.values.points());
        liquid.accept(sample,points);
        energy.accept(sample,points);
        channels.keySet().removeIf(key->sample.values.get(key)==null);
        for (var c:sample.values.contents()) {
            var key=c.key();
            boolean liquid=key.startsWith("tank.");
            if (!liquid && !key.startsWith("charge.") || key.length()>62 || sample.values.get(key)==null) continue;
            channels.computeIfAbsent(key,k->new Rate(k,liquid?"flow"+k.substring(4):"balance"+k.substring(6),
                    liquid?"mb_tick":"fe_tick")).accept(sample,points);
        }
        return new PanelSignals(points,List.copyOf(tape),sample.values.contents());
    }

    /** Signed net change over server ticks. A change in capacity or fluid identity starts a fresh interval. */
    private static final class Rate {
        final String source,key,unit;
        private Point baseline;
        private PanelResource contents;
        private long at;
        private Point result;
        Rate(String source, String key, String unit) {
            this.source=source; this.key=key; this.unit=unit;
        }
        void reset() { baseline=null;result=null;contents=null; }
        void accept(Sample sample, List<Point> points) {
            var point=sample.values.get(source);
            if (point==null || sample.values.get(key)!=null) {
                reset();
                return;
            }
            long ticks=sample.tick-at;
            var next=sample.values.content(source);
            boolean same=contents==null?next==null:next!=null && contents.sameChannel(next);
            if (baseline==null || !same || !baseline.label().equals(point.label()) || !baseline.unit().equals(point.unit())
                    || point.capacity()!=baseline.capacity() || ticks>40) {
                baseline=point;
                at=sample.tick;
                result=null;
            } else if (ticks>0) {
                result=new Point(key,(point.value()-baseline.value())/ticks,0,0,
                        "exile_core.machine.dial.unit."+unit,"exile_core.machine.dial.net_"+key);
                baseline=point;
                at=sample.tick;
            }
            if (!same || ticks>0) contents=next;
            // A setting and a transfer may arrive on the same tick. Keep the earlier baseline until time advances.
            if (result!=null && points.size()<PanelSignals.MAX_POINTS) points.add(result);
        }
    }
}
