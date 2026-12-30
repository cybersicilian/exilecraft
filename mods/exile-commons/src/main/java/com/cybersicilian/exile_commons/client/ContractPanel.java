package com.cybersicilian.exile_commons.client;

import java.util.*;
import java.util.function.*;
import com.cybersicilian.exile_commons.finance.*;
import com.cybersicilian.exile_commons.finance.TradingDesk.*;
import static com.cybersicilian.exile_commons.finance.ContractMenu.Group;
import static com.cybersicilian.exile_commons.client.TradingPanel.Row;

/** Both lists share the same product categories. The two filters are
 * independent so moving through a ticket never changes the book underneath. */
final class ContractPanel {
    private Group drafts=Group.ALL,offers=Group.ALL;

    private void filters(TradingPanel p,int y,Group selected,boolean office,ToIntFunction<Group> count,
                         Consumer<Group> choose) {
        var groups=Arrays.stream(Group.values()).filter(g->office || g!=Group.OFFICE).toList();
        int n=groups.size();
        for(int i=0;i<n;i++) {
            Group g=groups.get(i);
            int x=i*p.w/n,width=(i+1)*p.w/n-x;
            int total=count.applyAsInt(g);
            String name=g.label+" · "+total+(office?" · "+(i+1):"");
            p.button(x,y,width-1,g.label,name,()->choose.accept(g))
                .active=!p.waiting && g!=selected && (g==Group.ALL || total>0);
        }
    }

    private static void select(TradingPanel p,Runnable refresh) {
        p.page=0;
        refresh.run();
        p.focus(p.firstRow);
    }
    void group(TradingPanel p,int number,Runnable refresh) {
        drafts=Group.values()[number];
        select(p,refresh);
    }
    void drafts(TradingPanel p,Statement s,String selected,String account,Consumer<Products.Form> open,Runnable refresh) {
        var all=ContractMenu.rows(s,selected,Group.ALL);
        boolean compact=s.equityOnly();
        if(compact) drafts=Group.ALL;
        else filters(p,22,drafts,true,g->(int)all.stream().filter(r->g.includes(r.group())).count(),
            g->group(p,g.ordinal(),refresh));
        var rows=new ArrayList<Row>();
        for(var item:all) {
            if(!drafts.includes(item.group())) continue;
            var form=item.form();
            var need=item.need();
            String detail=need==null?form.hint():need.reason();
            String verb=need!=null?need.link().label:form.fields().isEmpty()?"Review":"Draft";
            var symbol=DeskIcon.ticket(form.verb());
            String face=form.label()+(need==null?"":" · "+need.reason());
            rows.add(new Row(symbol,face,verb,()->open.accept(form),null,form.label()+" · "+detail));
        }
        p.table("New Contract · "+account+" · "+rows.size(),rows,compact?24:44,
            "No "+drafts.label.toLowerCase(Locale.ROOT)+" actions for this account. Choose All or switch accounts.");
    }

    void deeds(TradingPanel p,Statement s,int category,int y,Function<Claim,Row> row,Runnable refresh) {
        var available=s.claims().stream().filter(d->switch(category) {
            case 0 -> !d.live() && !d.writer();
            case 1 -> d.ask()>0;
            default -> d.holder() || d.writer();
        }).toList();
        boolean filter=category!=1;
        if(filter) filters(p,y,offers,false,g->(int)available.stream().filter(g::includes).count(),
            g->{ offers=g; select(p,refresh); });
        var filtered=available.stream().filter(c->!filter || offers.includes(c)).map(row).toList();
        p.table("Deed and Due Day · Lot @ Face + Fee",filtered,filter?y+21:y,
            available.isEmpty()?"No matching contracts at this branch.":"No matches in this group. Choose All to see the register.");
    }
}
