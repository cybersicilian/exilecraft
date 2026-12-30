package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.finance.OptionChain;
import com.cybersicilian.exile_commons.finance.Products;
import com.cybersicilian.exile_commons.finance.TradingDesk.*;
import java.util.*;
import java.util.function.Consumer;
import static com.cybersicilian.exile_commons.finance.OptionChain.*;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import static com.cybersicilian.exile_commons.client.TradingPanel.Row;

/** Local navigation only. Quote buttons use the same server preview as Portfolio. */
final class OptionPanel {
    private String asset="";
    private View view=View.OFFERS;
    private long expiry=ALL;
    private Series selected;
    private boolean calls;

    void table(TradingPanel p,Statement s,Stock stock,Consumer<Products.Form> ticket,Consumer<Claim> inspect,
               Runnable dates,Runnable compare,Runnable refresh) {
        if(!stock.asset().equals(asset)) { asset=stock.asset(); expiry=ALL; }
        var book=new OptionChain(s,stock,view);
        if(!book.expiries().containsKey(expiry)) expiry=ALL;
        int width=p.w;
        boolean write=!s.readOnly() && !stock.closed();
        int edge=write?width/6:0;
        if(write) {
            boolean canWrite=stock.free()>0;
            p.button(0,79,edge-1,canWrite?"+ Call":"Stocks",canWrite?"Write Covered Call":"A covered call needs free shares of this class. Open Stocks.",()->ticket.accept(Products.option(s,stock,true)));
            p.button(width-edge+1,79,edge-1,"+ Put","Write Cash-Secured Put",()->ticket.accept(Products.option(s,stock,false)));
        }
        int tab=(width-2*edge)*3/10;
        for(View next:View.values()) {
            p.button(edge+next.ordinal()*tab,79,tab-1,next.label,
                next==View.MINE?"My Written and Purchased Options":"Available Offers",()->{
                    view=next; expiry=ALL; refresh.run();
                }).active=!p.waiting && view!=next;
        }
        p.button(edge+2*tab,79,width-2*(edge+tab)-1,expiry==ALL?"Expiry ▾":"Day "+expiry+" ▾",
            expiry==ALL?"All Expiries · Choose a Day":"Showing Day "+expiry+" · Change Expiry",dates)
            .active=!p.waiting && !book.expiries().isEmpty();
        int middle=Math.min(144,width*2/5),side=(width-middle)/2;
        p.line(2,101,side-2,"↗ Call",RED_INK);
        p.line(side+2,101,middle-4,"Strike × Lot · Day",INK);
        p.line(width-side+2,101,side-2,"↘ Put",RED_INK);
        var rows=book.rows(expiry);
        if(rows.isEmpty()) {
            p.wrap(view==View.MINE?"No written or purchased options for this class.":
                "No offers for this class. A missing quote has no price.",121,4);
            return;
        }
        int size=p.beginRows(rows.size(),101);
        for(int i=0;i<size && p.page*size+i<rows.size();i++) {
            var series=rows.get(p.page*size+i);
            int y=114+20*i;
            if(i%2==0) p.shade(y);
            var t=series.terms();
            p.line(side+3,y+5,middle-5,TradingPanel.money(t.strike())+" × "+t.units()+" · d"+t.day(),INK);
            for(boolean call:new boolean[]{true,false}) {
                int x=call?0:width-side;
                List<Claim> offers=series.side(call);
                if(offers.isEmpty()) p.line(x+side/2-3,y+5,side/2,"—",INK);
                else {
                    String price=offers.size()==1?action(offers.getFirst(),s.readOnly())+" "+
                        TradingPanel.money(offers.getFirst().premium()):series.face(call,s.readOnly());
                    p.button(x,y,side-1,price,series.hint(call,s.readOnly()),()->{
                        if(offers.size()==1) inspect.accept(offers.getFirst());
                        else { selected=series; calls=call; compare.run(); }
                    });
                }
            }
        }
        p.endRows();
    }
    void dates(TradingPanel p,Statement s,Stock stock,Runnable refresh) {
        var book=new OptionChain(s,stock,view);
        List<Row> rows=new ArrayList<>();
        rows.add(new Row(DeskIcon.DATE,"All Expiries",expiry==ALL?"Selected":"Show",()->{ expiry=ALL; refresh.run(); }));
        book.expiries().forEach((end,total)->rows.add(new Row(DeskIcon.DATE,"Day "+end+" · "+total+(total==1?" deed":" deeds"),
            expiry==end?"Selected":"Show",()->{ expiry=end; refresh.run(); })));
        p.table(stock.asset()+" · "+view.label+" by Expiry",rows,24,"");
    }
    void compare(TradingPanel p,Statement s,Consumer<Claim> inspect) {
        var t=selected.terms();
        List<Row> rows=new ArrayList<>();
        for(Claim c:selected.side(calls)) {
            String title=c.writer()?(c.live()?"Written":"My Offer"):c.holder()?"Bought":c.issuer();
            rows.add(new Row(DeskIcon.OPTIONS,TradingPanel.money(c.premium())+" · "+title+" · #"+c.id(),action(c,s.readOnly()),()->inspect.accept(c)));
        }
        p.table((calls?"Call":"Put")+" · "+t.description()+" · Total Premium",rows,25,"Offer closed");
    }
}
