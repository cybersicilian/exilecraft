package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Bay;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Mount;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Panel;
import com.cybersicilian.exile_core.ui.client.machine.ServiceRack.Item;
import com.cybersicilian.exile_core.ui.client.machine.ServiceTab.Source;
import com.cybersicilian.exile_core.ui.client.machine.ServiceTab.SourceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** A drawer uses the same machined seats as a task. Plan once per layout change
 * and retain the original handle, page and inspection order at every seat. */
record DrawerBank<T>(Panel<T> panel,ServiceLayout.Drawing drawing) {
    static <T> DrawerBank<T> fit(List<T> parts,ToIntFunction<T> span,Function<T,String> id,
                                 SourceKind kind,int requested,Bay bay,WindowBook.Plan plan) {
        var grid=plan.grid(bay);
        Panel<T> raw=RackLayout.arrange(parts,span,requested,bay,grid);
        var seats=new ArrayList<Mount<Item>>();
        for (var part:raw.entries()) {
            var source=new Source(kind,id.apply(part.value()));
            seats.add(new Mount<>(new Item(source,seats.size(),span.applyAsInt(part.value())),part.tile()));
        }
        var base=new Panel<>(List.copyOf(seats),raw.page(),raw.pages());
        var layout=ServiceLayout.PLAIN;
        var drawing=new ServiceLayout.Drawing(base,null,layout.coupling(),List.of(),0);
        if(plan.drawers()==WindowBook.Drawers.ALL || grid.columns()!=0 || seats.isEmpty())
            return new DrawerBank<>(raw,drawing);

        // Two short fittings can share one upright alongside a full-height drive.
        // The first and third keep their vertical alignment from the original rack.
        if (seats.size()==3 && grid.rows()>1 && seats.stream().allMatch(m->m.value().span()==1)) {
            var lanes=List.of(List.of(seats.getFirst().value().source(),seats.getLast().value().source()),
                    List.of(seats.get(1).value().source()));
            layout=new ServiceLayout(ServiceLayout.Joint.WIRE,0,50,List.of(),lanes,ServiceLayout.Terminals.DETAIL);
        }
        drawing=layout.place(base,grid,bay);
        var mounted=drawing.panel().entries().stream().map(m ->
                new Mount<>(raw.entries().get(m.value().index()).value(),m.tile())).toList();
        return new DrawerBank<>(new Panel<>(mounted,raw.page(),raw.pages()),drawing);
    }
}
