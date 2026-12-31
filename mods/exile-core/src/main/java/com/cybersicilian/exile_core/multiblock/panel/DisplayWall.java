package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Bounded face flood. Only edge neighbours, never corners or adjacent planes.
 * Oversize walls fail closed rather than showing different machines at the two ends. */
public final class DisplayWall {
    private DisplayWall() {}
    public static final int MAX_CELLS = 64;
    public record Seat(BlockPos pos, int joins, int index, int count) {}
    public record Group(List<Seat> seats, boolean overflow) {
        public Group { seats = List.copyOf(seats); }
        List<BlockPos> positions() { return seats.stream().map(Seat::pos).toList(); }

        /** One outer case across all panels. Inside, a different colour starts its own bank,
         * with its own title and automatic instrument order. Returning to a colour past an
         * intervening machine is a new bank, never an unexplained second dial. */
        public Map<BlockPos,DisplayView> layout(Direction face, DisplayLinks bus,
                                               Map<BlockPos,DisplayView.Tuning> settings) {
            var banks = new EnumMap<DisplayLinks.Channel,Map<BlockPos,Direction>>(DisplayLinks.Channel.class);
            var result = new HashMap<BlockPos,DisplayView>();
            var physical = new HashMap<BlockPos,Seat>();
            var readings = new EnumMap<DisplayLinks.Channel,DisplayLinks.Result>(DisplayLinks.Channel.class);
            for (var seat : seats) {
                var at = seat.pos;
                var choice = settings.get(at);
                if (choice == null) continue;
                physical.put(at,seat);
                var link = readings.computeIfAbsent(choice.channel(),bus::read);
                banks.computeIfAbsent(link.tuned(),c -> new HashMap<>()).put(at,face);
            }
            for (var plane : banks.values()) {
                var runs = new HashMap<BlockPos,DisplayView.Run>();
                var step=face.getCounterClockWise();
                for(var first:plane.keySet()) {
                    if(plane.containsKey(first.relative(step.getOpposite()))) continue;
                    int n=1;
                    while(plane.containsKey(first.relative(step,n))) n++;
                    for(int i=0;i<n;i++) runs.put(first.relative(step,i),new DisplayView.Run(i,n));
                }
                for (var group : PanelTopology.groups(plane)) {
                    // Use one continuous scale, on the longest uninterrupted
                    // course. A lower course wins a tie, then the leftmost.
                    int ruler=0, width=0;
                    var primary=new EnumMap<Page,Integer>(Page.class);
                    int occupied=0;
                    for(int i=0;i<group.size();i++) {
                        var at=group.get(i);
                        var run=runs.get(at);
                        if(run.start() && (run.width()>width || run.width()==width
                                && at.getY()<group.get(ruler).getY())) {
                            ruler=i;
                            width=run.width();
                        }
                        var choice=settings.get(at);
                        var r=readings.get(choice.channel()).reading();
                        if(r==null || !r.supports(choice.page())) continue;
                        var selected=r.page(choice.page(),i);
                        occupied|=1<<selected.ordinal();
                        if(choice.page()==Page.AUTO) primary.putIfAbsent(selected,i);
                        else primary.put(selected,i);
                    }
                    for (int i=0;i<group.size();i++) {
                        var at = group.get(i);
                        var seat = physical.get(at);
                        var pick = settings.get(at);
                        int shared = PanelShape.edges(plane.keySet(),at,face) & 15;
                        var link=readings.get(pick.channel());
                        int elsewhere=occupied;
                        if(link.reading()!=null) {
                            var selected=link.reading().page(pick.page(),i);
                            if(primary.getOrDefault(selected,-1)==i) elsewhere&=~(1<<selected.ordinal());
                            // Two different comparator pages can carry the same
                            // hand stroke. Coalesce the faces, never the outputs.
                            if(link.reading().drive().recovery() && primary.containsKey(Page.FIRST)) {
                                if(selected==Page.STATUS) elsewhere|=1<<Page.CYCLE.ordinal();
                                else if(pick.page()==Page.AUTO && primary.containsKey(Page.CYCLE)) {
                                    boolean pin=settings.get(group.get(primary.get(Page.CYCLE))).page()==Page.CYCLE;
                                    if(selected==(pin?Page.FIRST:Page.CYCLE)) elsewhere|=1<<selected.ordinal();
                                }
                            }
                        }
                        var run=runs.get(at).scale(i>=ruler && i<ruler+width);
                        result.put(at,new DisplayView(seat.joins,i,seat.count,pick,link,shared,run,elsewhere));
                    }
                }
            }
            return result;
        }
    }

    public static Group find(BlockPos start, Direction front, Function<BlockPos,Direction> panelAt) {
        if (!front.getAxis().isHorizontal() || panelAt.apply(start) != front) return new Group(List.of(), false);
        var seen = new HashSet<BlockPos>();
        var todo = new ArrayDeque<BlockPos>();
        var steps = List.of(front.getClockWise(),front.getCounterClockWise(),Direction.UP,Direction.DOWN);
        seen.add(start.immutable());
        todo.add(start.immutable());
        while (!todo.isEmpty()) {
            var cell = todo.remove();
            for (var d : steps) {
                var next = cell.relative(d);
                if (seen.contains(next) || panelAt.apply(next) != front) continue;
                if (seen.size() >= MAX_CELLS) return new Group(List.of(), true);
                seen.add(next);
                todo.add(next);
            }
        }
        var ordered = seen.stream().sorted(PanelTopology.order(front)).toList();
        var seats = new java.util.ArrayList<Seat>(ordered.size());
        for (int i = 0; i < ordered.size(); i++) {
            var pos = ordered.get(i);
            seats.add(new Seat(pos, PanelShape.edges(seen, pos, front), i, ordered.size()));
        }
        return new Group(seats, false);
    }
}
