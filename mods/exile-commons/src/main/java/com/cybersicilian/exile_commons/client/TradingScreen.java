package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.finance.*;
import com.cybersicilian.exile_commons.finance.TradingDesk.*;
import com.cybersicilian.exile_commons.finance.Products.*;
import com.cybersicilian.exile_commons.world.DeskNet;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import static java.lang.Math.*;
import static org.lwjgl.glfw.GLFW.*;

/** Keyboard-focusable native controls throughout. All prices, custody and receipts come from the branch. */
public final class TradingScreen extends Screen {
    private enum Tab { Stocks, Options, Contracts, Portfolio }
    private enum Sheet { MAIN, PICK, NEW, TICKET, ENTRY, DETAILS, REVIEW, NOTE, ACCOUNTS, BOARD }
    private record Row(String text,String action,Runnable run,Runnable sell) {
        Row(String text,String action,Runnable run) { this(text,action,run,null); }
    }
    private TicketInput input;
    private int entryIndex,entrySlot,entryPage,mainPage,pages=1,firstRow,visibleRows;
    private Sheet ticketFrom;
    private final String token;
    private Statement state;
    private Tab tab=Tab.Stocks;
    private Sheet sheet=Sheet.MAIN,returnTo=Sheet.MAIN;
    private int selection,page,category,step=1,reviewPage,waitTicks;
    private Form ticket;
    private int[] values;
    private Claim selected;
    private OptionPayoff payoff;
    private boolean plotting;
    private long sample;
    private boolean waiting;
    private int left,top,w,h;
    private String message="",receipt="";
    private final List<Runnable> paint=new ArrayList<>();
    private GuiGraphics canvas;
    private final List<Button> buttons=new ArrayList<>();
    private TradingScreen(String token,Statement state) {
        super(Component.literal("The Counting House"));
        this.token=token;
        this.state=state;
    }
    public static void accept(DeskNet.Reply r) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null) return;
        if(r.open()) {
            var opened=new TradingScreen(r.window(),TradingDesk.read(r.statement()));
            var visit=opened.state.visit();
            if(visit!=null) {
                opened.selection=visit.initial(opened.state.stocks());
                if(visit.speaker()!=null) opened.message=visit.speaker().title()+" · Read More in Portfolio → News";
            }
            if(!r.receipt().isEmpty()) {
                opened.tab=Tab.Portfolio;
                opened.sheet=Sheet.REVIEW;
                opened.receipt=r.receipt();
                opened.message=r.message();
            }
            mc.setScreen(opened);
        } else if(mc.screen instanceof TradingScreen desk && desk.token.equals(r.window())) {
            desk.waiting=false;
            if(!r.statement().isEmpty()) {
                String key=desk.stock().asset();
                desk.state=TradingDesk.read(r.statement());
                desk.selection=0;
                for(int i=0;i<desk.state.stocks().size();i++) if(desk.state.stocks().get(i).asset().equals(key)) desk.selection=i;
            }
            desk.message=r.message();
            desk.receipt=r.receipt();
            desk.reviewPage=0;
            if(!desk.receipt.isEmpty()) desk.sheet=Sheet.REVIEW;
            else if(r.statement().isEmpty()) desk.sheet=Sheet.NOTE;
            else {
                if(desk.sheet!=Sheet.MAIN) desk.page=desk.mainPage;
                desk.sheet=Sheet.MAIN;
            }
            desk.rebuildWidgets();
        }
    }
    private void send(String instruction) {
        if(waiting) return;
        waiting=true; waitTicks=0;
        buttons.forEach(b->b.active=false);
        PacketDistributor.sendToServer(new DeskNet.Request(token,instruction));
    }
    @Override public void tick() {
        if(waiting && ++waitTicks>200) {
            waiting=false;
            message="Reply delayed. Refresh to check the register before trying again.";
            receipt="";
            sheet=Sheet.NOTE; returnTo=Sheet.MAIN;
            rebuildWidgets();
        }
    }
    @Override public void removed() {
        if(Minecraft.getInstance().getConnection()!=null)
            PacketDistributor.sendToServer(new DeskNet.Request(token,"dismiss"));
    }
    @Override public boolean isPauseScreen() { return false; }
    private Stock stock() { return state.stocks().get(selection); }
    private void show(Sheet s) {
        if(sheet==Sheet.MAIN) mainPage=page;
        if(s==Sheet.MAIN) mainPage=0;
        sheet=s; page=0; rebuildWidgets();
    }
    private void back() {
        if(sheet==Sheet.ENTRY) { exitEntry(); return; }
        if(plotting) { plotting=false; rebuildWidgets(); return; }
        if(sheet==Sheet.REVIEW || sheet==Sheet.NOTE) {
            receipt=""; message=""; sheet=returnTo;
        } else if(sheet==Sheet.TICKET) sheet=ticketFrom;
        else { if(sheet==Sheet.NEW || sheet==Sheet.PICK || sheet==Sheet.ACCOUNTS || sheet==Sheet.BOARD) page=mainPage; sheet=Sheet.MAIN; }
        rebuildWidgets();
    }
    @Override public void onClose() {
        if(sheet==Sheet.MAIN || waiting) super.onClose();
        else back();
    }
    private void preview(String v) {
        if(sheet==Sheet.MAIN) mainPage=page;
        returnTo=sheet;
        plotting=false;
        payoff=null;
        if(sheet==Sheet.TICKET && (ticket.verb().equals("offer call") || ticket.verb().equals("offer put")))
            payoff=new OptionPayoff(ticket.verb().equals("offer call"),true,values[1],values[2],values[3]);
        else if(selected!=null && selected.option() && (v.startsWith("take ") || v.startsWith("exercise ")))
            payoff=selected.payoff();
        send(v);
    }
    private void ticket(Form f) {
        if(sheet!=Sheet.DETAILS) selected=null;
        ticketFrom=sheet;
        if(sheet==Sheet.MAIN) mainPage=page;
        ticket=f;
        values=f.fields().stream().mapToInt(Field::initial).toArray();
        step=1;
        if(values.length==0) preview(f.instruction(values));
        else { sheet=Sheet.TICKET; rebuildWidgets(); }
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(!waiting && modifiers==0 && !plotting) {
            if(sheet==Sheet.ENTRY && ticket.fields().get(entryIndex).numeric()) {
                if(key>=GLFW_KEY_0 && key<=GLFW_KEY_9) return typedDigit(key-GLFW_KEY_0);
                if(key>=GLFW_KEY_KP_0 && key<=GLFW_KEY_KP_9) return typedDigit(key-GLFW_KEY_KP_0);
                if(key==GLFW_KEY_BACKSPACE) return pad(-1);
                if(key==GLFW_KEY_DELETE) return pad(-2);
            }
            if(pages>1) {
                if(key==GLFW_KEY_PAGE_DOWN) return turn(page+1);
                if(key==GLFW_KEY_PAGE_UP) return turn(page-1);
                if(key==GLFW_KEY_HOME) return turn(0);
                if(key==GLFW_KEY_END) return turn(pages-1);
                int slot=buttons.indexOf(getFocused())-firstRow;
                if(slot>=0 && slot<visibleRows) {
                    if(key==GLFW_KEY_DOWN && slot==visibleRows-1 && page+1<pages) return turn(page+1);
                    if(key==GLFW_KEY_UP && slot==0 && page>0) { turn(page-1); focus(firstRow+visibleRows-1); return true; }
                }
            }
        }
        if(sheet==Sheet.MAIN && !waiting && modifiers==0) {
            int first=org.lwjgl.glfw.GLFW.GLFW_KEY_1;
            if(key>=first && key<first+Tab.values().length) {
                tab=Tab.values()[key-first]; category=0; message=""; show(Sheet.MAIN); return true;
            }
            if(tab==Tab.Stocks || tab==Tab.Options) {
                if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_BRACKET) {
                    choose(floorMod(selection-1,state.stocks().size())); return true;
                }
                if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_BRACKET) {
                    choose((selection+1)%state.stocks().size()); return true;
                }
            }
        }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if(!waiting && pages>1 && vertical!=0 && x>=left && x<left+w && y>=top && y<top+h)
            return turn(page+(vertical<0?1:-1));
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    private boolean turn(int to) {
        int next=clamp(to,0,pages-1);
        if(next!=page) {
            page=next;
            rebuildWidgets();
            focus(firstRow);
        }
        return true;
    }
    private void choose(int index) { selection=index; show(Sheet.MAIN); }
    private void focus(int i) {
        if(i>=0 && i<buttons.size() && buttons.get(i).active) setFocused(buttons.get(i));
    }
    private Button button(int x,int y,int width,String label,String hint,Runnable action) {
        String face=clip(label,width-6);
        var btn=Button.builder(Component.literal(face),b->action.run()).bounds(left+x,top+y,width,18)
            .createNarration(n->Component.literal(hint)).build();
        btn.setTooltip(Tooltip.create(Component.literal(hint)));
        btn.active=!waiting;
        buttons.add(addRenderableWidget(btn));
        return btn;
    }
    private Button button(int x,int y,int width,String label,Runnable action) {
        return button(x,y,width,label,label,action);
    }
    private String clip(String text,int width) {
        if(font.width(text)<=width) return text;
        return font.plainSubstrByWidth(text,max(0,width-font.width("…")))+"…";
    }
    private void line(int x,int y,int width,String text,int ink) {
        paint.add(()->canvas.drawString(font,clip(text,width),left+x,top+y,ink,false));
    }
    private void shade(int y) {
        paint.add(()->canvas.fill(left,top+y,left+w,top+y+18,PAPER_SHADE));
    }
    private void wrap(String text,int y,int lines) {
        var split=font.split(Component.literal(text),w-4);
        for(int i=0;i<min(lines,split.size());i++) {
            int n=i;
            paint.add(()->canvas.drawString(font,split.get(n),left+2,top+y+n*10,INK,false));
        }
    }
    @Override protected void init() {
        buttons.clear(); paint.clear(); pages=1; visibleRows=0;
        w=min(width-12,480); h=min(height-12,312);
        left=(width-w)/2; top=(height-h)/2;
        line(2,4,w-144,state.town()+" · Day "+state.day(),RED_INK);
        if(sheet==Sheet.MAIN) {
            String name=state.account()==0?(state.house()?"House":"Personal"):(state.house()?"House #":"Firm #")+state.account();
            button(w-126,0,80,name,name+" · Switch Account",()->show(Sheet.ACCOUNTS));
            button(w-44,0,44,"↻","Refresh This Branch",()->send("view "+state.account()));
        } else button(w-64,0,64,"← Back",this::back);
        if(plotting) { plot(); return; }
        if(sheet==Sheet.MAIN) main();
        else if(sheet==Sheet.REVIEW || sheet==Sheet.NOTE) review();
        else if(sheet==Sheet.TICKET) edit();
        else if(sheet==Sheet.ENTRY) entry();
        else if(sheet==Sheet.DETAILS) details();
        else if(sheet==Sheet.BOARD) board();
        else if(sheet==Sheet.NEW) {
            var rows=Products.create(state,stock().asset()).stream().map(f->new Row(f.label(),"Draft",()->ticket(f))).toList();
            table("New Contract · "+account(),rows,24,"No eligible contracts");
        } else if(sheet==Sheet.PICK) {
            List<Row> rows=new ArrayList<>();
            for(int i=0;i<state.stocks().size();i++) {
                int idx=i;
                var s=state.stocks().get(i);
                rows.add(new Row(s.asset()+" · "+s.name()+" · "+price(s),"View",()->choose(idx)));
            }
            table("Share Register · Common (c) and Preferred (p)",rows,24,"No issues");
        } else {
            List<Row> rows=new ArrayList<>();
            if(state.officer()) rows.add(new Row(state.house()?"Your Character":"House Equity · Shared Purse","Open",
                    ()->send(state.house()?"desk personal":"desk house")));
            for(int id:state.accounts()) rows.add(new Row(id==0?(state.house()?"House Equity":"Your Character"):state.stocks().stream()
                .filter(i->i.asset().equals("c"+id)).findFirst().orElseThrow().name(),"Open",()->send("view "+id)));
            table("Choose an Account",rows,24,"No managed accounts");
        }
    }
    private String account() { return state.account()==0?(state.house()?"House Equity":"Personal"):(state.house()?"House Charter #":"Charter #")+state.account(); }
    private String price(Stock s) {
        if(s.closed()) return "Closed";
        if(s.tape().isEmpty()) return "No trades";
        Tick t=s.tape().getLast();
        return t.price()+" · day "+t.day()+(state.day()-t.day()>2?" · stale":"");
    }
    private void main() {
        int col=w/4;
        for(var t:Tab.values()) {
            int x=t.ordinal()*col;
            button(x,21,col-2,t.name(),t.name()+" · "+(t.ordinal()+1),()->{ tab=t; category=0; message=""; show(Sheet.MAIN); }).active=!waiting && t!=tab;
            if(t==tab) paint.add(()->canvas.fill(left+x,top+39,left+x+col-2,top+41,RED_INK));
        }
        line(2,45,w-4,"Vault "+state.vault()+" · Ledger "+state.ledger()+" · "+account(),INK);
        switch(tab) {
            case Stocks,Options -> {
                button(0,57,22,"‹","Previous Security · [",()->choose(floorMod(selection-1,state.stocks().size())));
                button(24,57,w-48,stock().name()+" · "+stock().asset()+
                    (stock().asset().startsWith("p")?" Preferred":" Common"),()->show(Sheet.PICK));
                button(w-22,57,22,"›","Next Security · ]",()->choose((selection+1)%state.stocks().size()));
                if(tab==Tab.Stocks) stocks(); else chain();
            }
            case Contracts -> contracts();
            case Portfolio -> portfolio();
        }
        String foot=state.readOnly()?state.notice():message.isEmpty()?Exchange.BANK+" · "+Exchange.SIGN:message;
        line(2,h-10,w-4,foot,RED_INK);
    }
    private void week(Stock s) {
        returnTo=Sheet.MAIN;
        message=state.weekDetails(s);
        sheet=Sheet.NOTE;
        reviewPage=0;
        rebuildWidgets();
    }
    private void stocks() {
        Stock s=stock();
        line(1,81,w/2-2,"Last · "+price(s),RED_INK);
        line(w/2,81,w/2,"Yours "+s.owned()+" / "+s.issued()+" · free "+s.free(),INK);
        int third=w/3;
        if(s.week()==null) line(1,96,third,"Closes →",INK);
        else button(0,91,third-3,"7d "+s.week().change()+" ›","Seven-Day Return and Local Reports · "+s.week().change(),()->week(s));
        line(third,96,third,"Bid × Size #Desk",INK);
        line(third*2,96,third,"Ask × Size #Desk",INK);
        for(int i=0;i<3;i++) {
            int k=i;
            for(int j=1;j<=2;j++) {
                var book=j==1?s.bids():s.asks();
                String value=k<book.size()?book.get(k).price()+" × "+book.get(k).size()+" #"+book.get(k).venue():"—";
                line(j*third,109+i*12,third-1,value,INK);
            }
        }
        paint.add(()->chart(s.tape(),third-8));
        line(1,148,w-101,"Net "+s.earnings()+" · dividends "+s.paid()+(s.director()?" · Director":""),INK);
        if(state.common(s).board()!=null) button(w-96,143,96,"Register ›","Ownership and Director Election",()->show(Sheet.BOARD));
        if(state.readOnly()) {
            button(0,162,w/2-1,"View Options",()->{ tab=Tab.Options; category=0; show(Sheet.MAIN); });
            button(w/2+1,162,w/2-1,"Open Orders",()->{ tab=Tab.Portfolio; category=1; show(Sheet.MAIN); });
            wrap(state.notice(),186,2);
            return;
        }
        if(!s.closed()) {
            int size=w/3;
            button(0,162,size-2,"Buy",()->ticket(Products.order(state,s,true)));
            button(size,162,size-2,"Sell",()->ticket(Products.order(state,s,false)));
            String id=s.asset().substring(1);
            if(s.director()) button(size*2,162,size,"Dividend",()->preview("dividend "+id));
            else if(s.asset().startsWith("c") && s.owned()>0 && (state.account()==0 ||
                    s.kind()!=Exchange.Trade.CORPORATION && s.kind()!=Exchange.Trade.HOARD &&
                    state.stocks().stream().anyMatch(i->i.asset().equals("c"+state.account()) &&
                        i.kind()==Exchange.Trade.CORPORATION)))
                button(size*2,162,size,state.account()==0?"Stand for Vote":"Seek Control",()->preview("elect "+id));
            else button(size*2,162,size,"Options",()->{ tab=Tab.Options; category=0; show(Sheet.MAIN); });
        }
        var speaker=state.visit()==null?null:state.visit().speaker();
        if(speaker!=null && s.asset().equals("c"+speaker.office()) && h>=251)
            wrap(speaker.title()+" · "+speaker.words(),206,3);
        else if(s.asset().equals("c1") && h>=251) wrap(state.voice(),206,3);
        else if(h>=237 && (s.scale()>1 || s.work()>0))
            line(1,207,w-2,"Capacity "+s.scale()+(s.work()>0?" · building fund "+s.work():""),INK);
        button(0,184,w/2-1,"New Contract",()->show(Sheet.NEW));
        button(w/2+1,184,w/2-1,"Open Orders",()->{ tab=Tab.Portfolio; category=1; show(Sheet.MAIN); });
    }
    private void board() {
        var common=state.common(stock());
        var preferred=state.preferred(stock());
        var n=common.board();
        int x=w/2, p=w*3/4;
        line(2,25,w-4,common.name()+" · "+(common.closed()?"Closed":n.retain()?"Retaining Earnings":"Surplus Dividends"),RED_INK);
        line(2,40,x,"Share Register",RED_INK);
        line(x,40,p-x,"Common",RED_INK);
        if(preferred!=null) line(p,40,w-p,"Preferred",RED_INK);
        long[] c={common.issued(),n.corporate(),common.issued()-n.corporate(),10-common.issued(),common.owned()};
        long[] pref=preferred==null?null:new long[]{preferred.issued(),n.preferredCorporate(),preferred.issued()-n.preferredCorporate(),4-preferred.issued(),preferred.owned()};
        String[] labels={"Outstanding","  Other Charters","  Other Holders","Unissued",
            state.account()==Integer.parseInt(common.asset().substring(1))?"Yours · Treasury":"Yours · Incl. Pledges"};
        for(int i=0;i<labels.length;i++) {
            int y=52+11*i;
            int ink=i==4?RED_INK:INK;
            line(2,y,x-3,labels[i],ink);
            line(x,y,p-x,""+c[i],ink);
            if(pref!=null) line(p,y,w-p,""+pref[i],ink);
        }
        var rows=new ArrayList<Row>();
        String counts=n.cast()+" / "+common.issued()+" common votes · "+(common.issued()/2+1)+" to elect";
        String full=common.name()+" · "+counts+"\nCash "+n.cash()+" · reserve "+n.reserve()+" · debt "+n.debt()+
            "\nWages "+n.wages()+" · inputs "+n.inputs()+" · fees and losses "+n.fees()+
            "\nNet earnings "+common.earnings()+" · dividends paid "+common.paid()+
            "\nCommon shares vote even while offered or pledged. Preferred shares have first claim on dividends. " +
            "The charter’s own unissued shares never vote. Selling your last common share ends your vote and nomination. "+
            "Changing a nomination releases its supporters. A majority replaces the director immediately."+
            "\n“Two heads, one vote. See Schedule Hydra for the exception.”";
        for(var choice:n.choices()) {
            boolean view=state.readOnly() || choice.signed();
            rows.add(new Row(choice.label(),state.readOnly()?"Read":choice.action(),()->{
                if(!view) { preview(choice.order()); return; }
                returnTo=Sheet.BOARD; message=choice.label()+"\n"+full; reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
            }));
        }
        rows.add(new Row("Cash "+n.cash()+" · debt "+n.debt()+" · rules","Details",()->{
            returnTo=Sheet.BOARD; message=full; reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
        }));
        table(common.closed()?"Final Register":counts,rows,113,"No common shares issued");
    }
    private void chart(List<Tick> tape,int width) {
        int baseline=top+142;
        canvas.fill(left,top+108,left+width,baseline,PAPER_SHADE);
        long high=tape.stream().mapToLong(Tick::price).max().orElse(1);
        int dx=max(2,width/max(4,tape.size()));
        for(int i=0;i<tape.size();i++) {
            int x=left+dx*i;
            canvas.fill(x,baseline-(int)max(1,tape.get(i).price()*32/high),x+dx-1,baseline,RED_INK);
        }
    }
    private Row row(Claim d) {
        String title=d.kind().equals("CALAMITY")?d.terms():(d.directed()?"◆ Private · ":"")+d.kind()+" "+d.units()+"×"+d.asset()+" @"+d.strike()+" · "+d.premium()+" · d"+d.end();
        if(!d.evidence().isEmpty() && !d.kind().equals("MORTGAGE")) title=d.kind().equals("POLICY")?"! "+d.evidence():d.kind()+" #"+d.id()+" · "+d.evidence();
        if(d.margin()>0) title="! +"+d.margin()+" "+title;
        if(d.ask()>0) title="Sale "+d.ask()+" · "+title;
        return new Row(title,state.readOnly() || d.action().isEmpty()?"Terms":d.action(),()->{
            selected=d;
            if(!state.readOnly() && d.option() && !d.instruction().isEmpty()) preview(d.instruction());
            else { sheet=Sheet.DETAILS; rebuildWidgets(); }
        });
    }
    private void chain() {
        if(state.equityOnly()) {
            wrap("The house holds unpledged equity. Open a controlled charter to trade options.",84,4);
            button(0,128,w,"Choose an Account",()->show(Sheet.ACCOUNTS));
            return;
        }
        int n=w/2;
        if(!state.readOnly()) button(0,79,n-1,"Write Call",()->ticket(Products.option(state,stock(),true)));
        if(!state.readOnly()) button(n+1,79,n-1,"Write Put",()->ticket(Products.option(state,stock(),false)));
        table("Type · Lot @ Strike · Premium · Expiry",state.claims().stream().filter(c->c.option() && c.asset().equals(stock().asset()))
            .map(this::row).toList(),state.readOnly()?80:101,"No open calls or puts for this class.");
    }
    private void categories(String... labels) {
        int size=w/labels.length;
        for(int i=0;i<labels.length;i++) {
            int index=i;
            button(size*i,57,size-1,labels[i],()->{ category=index; show(Sheet.MAIN); }).active=!waiting && category!=i;
        }
    }
    private void contracts() {
        if(state.equityOnly()) {
            if(!state.readOnly()) button(0,58,w,"House Capital and Charters",()->show(Sheet.NEW));
            button(0,79,w,"Manage a Charter",()->show(Sheet.ACCOUNTS));
            wrap(HouseBooks.NOTICE,104,7);
            return;
        }
        categories("Offers","Bond Sales","Goods","My Deeds","Estates","Ground");
        if(category==5) {
            var rows=new ArrayList<Row>();
            var ground=state.ground();
            if(ground!=null) {
                rows.add(new Row(ground.label(),"Terms",()->{
                    returnTo=Sheet.MAIN; message=ground.terms(); reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
                }));
                for(Form form:Products.ground(state)) rows.add(new Row(form.label(),"Review",()->ticket(form)));
                state.claims().stream().filter(c->c.asset().equals(ground.asset())).map(this::row).forEach(rows::add);
            }
            table("Market Ground · Registered Lease",rows,81,"No surveyed trading square. The centre of a commercial district must lie inside its boundary.");
            return;
        }
        boolean personal=state.account()==0;
        if(!state.readOnly()) button(0,78,personal?w-123:w,"+ New Contract or Charter",()->show(Sheet.NEW));
        if(personal && !state.readOnly()) {
            boolean open=state.receiving()>0;
            button(w-121,78,121,open?"Stop · #"+state.receiving():"Receive Offer",
                open?"Desk #"+state.receiving()+" · Share this number locally for one personal forward. Click to stop.":
                "Get a temporary number for one private forward. This never accepts an offer.",
                ()->send(open?"receive off":"receive on"));
        }
        int topY=state.readOnly()?79:100;
        if(category==4) {
            table("Receiver · Lot × Available @ Price",state.lots().stream().map(lot->
                new Row(lot.label(),"Buy",state.readOnly()?null:()->ticket(Products.receiver(lot)))).toList(),topY,"No goods for sale by a receiver.");
            return;
        }
        if(category==2) {
            List<Row> rows=new ArrayList<>();
            for(var e:new TreeMap<>(state.quotes()).entrySet()) rows.add(new Row(e.getKey()+" @ "+e.getValue()+
                    " · held "+state.stores().getOrDefault(e.getKey(),0L),"Buy",state.readOnly()?null:()->ticket(Products.goods(state,"stock",e.getKey())),
                    !state.readOnly() && state.stores().getOrDefault(e.getKey(),0L)>0?()->ticket(Products.goods(state,"deliver",e.getKey())):null));
            table("Local Fixings · Vault",rows,topY,"No local fixing");
            return;
        }
        table("Contract · Lot @ Face · Fee · Day",state.claims().stream().filter(d->switch(category) {
            case 0 -> !d.live() && !d.writer();
            case 1 -> d.ask()>0;
            default -> d.holder() || d.writer();
        }).map(this::row).toList(),topY,"No matching contracts at this branch.");
    }
    private void portfolio() {
        categories("Positions","Orders","Risk","Receipts","News","Returns");
        var f=state.flows();
        line(1,81,w-2,"Paid "+f.purchases()+" · sold "+f.sales()+" · dividends +"+f.dividends()+" · option net "+f.premiums(),INK);
        List<Row> rows=new ArrayList<>();
        if(category==0) {
            for(int i=0;i<state.stocks().size();i++) {
                var s=state.stocks().get(i);
                int index=i;
                if(s.owned()>0) rows.add(new Row(s.asset()+" · "+s.owned()+
                    (s.asset().substring(1).equals(""+state.account())?" unissued / ":" held / ")+s.free()+" free · "+price(s),state.readOnly()?"View":"Trade",()->{
                    tab=Tab.Stocks; choose(index);
                }));
            }
            if(state.visit()!=null && state.visit().filing()!=null) {
                var writ=state.visit().filing();
                boolean ready=writ.ready() && !state.readOnly();
                var label=writ.title()+" · "+writ.detail();
                if(ready && state.hearing()) rows.addFirst(new Row(writ.title()+" · Seek Reduced Family Claim","Hearing",
                    ()->preview("hearing "+writ.id())));
                rows.addFirst(new Row(label,ready?"File":"View",()->{
                    if(ready) { preview("file "+writ.id()); return; }
                    returnTo=Sheet.MAIN; message=label; reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
                }));
            }
            if(state.visit()!=null) for(var right:state.visit().rights()) rows.add(new Row(right.label(),"Shop",()->{
                returnTo=Sheet.MAIN; message=right.details(); reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
            }));
            if(state.ground()!=null && state.ground().owner())
                rows.add(new Row(state.ground().label(),"View",()->{ tab=Tab.Contracts; category=5; show(Sheet.MAIN); }));
            for(var d:state.claims()) if(d.writer() || d.holder()) rows.add(row(d));
        } else if(category==1) {
            if(state.assignment()!=null)
                rows.add(new Row(state.assignment().label(),"Cancel",state.readOnly()?null:()->preview("unstaff now")));
            for(var o:state.orders()) rows.add(new Row((o.bid()?"Buy ":"Sell ")+o.units()+" "+o.asset()+" @ "+o.limit()+
                " #"+o.venue()+" · day "+o.day(), "Cancel",state.readOnly()?null:()->preview("cancel "+o.id())));
            for(var c:state.claims()) if(c.writer() && !c.live() || c.holder() && c.ask()>0) rows.add(row(c));
        } else if(category==2) {
            for(Form hire:Products.staffing(state))
                rows.add(new Row(state.assignment()==null?hire.label()+" · 7 days":state.assignment().label(),
                    state.assignment()==null?"Set Limit":"Cancel",()->ticket(hire)));
            if(!state.readOnly()) Products.succession(state).ifPresent(form->{
                if(state.trustee()>0) rows.add(new Row("Trustee #"+state.trustee()+" · 1 bead held","Revoke",()->preview(form.verb())));
                else rows.add(new Row("Estate · open orders pass to heirs","Appoint",()->ticket(form)));
            });
            for(String entry:state.recoveries()) rows.add(new Row(entry,"Terms",()->{
                returnTo=Sheet.MAIN; message=entry+(entry.startsWith("Branch")?". A closed road can strand payment. The borrower can default.":
                    ". The receiver sells to real bidders. Unpaid deposits rank before bonds. There may be no further recovery.");
                sheet=Sheet.NOTE; reviewPage=0; rebuildWidgets();
            }));
            state.claims().stream().filter(d->d.writer() || d.holder()).sorted(Comparator.comparingLong(Claim::margin).reversed())
                .map(this::row).forEach(rows::add);
        } else if(category==5) {
            var selectedStock=stock();
            if(selectedStock.week()!=null) rows.add(new Row(selectedStock.asset()+" · market 7d "+
                    selectedStock.week().change(),"Basis",()->week(selectedStock)));
            for(var result:state.returns()) rows.add(new Row(result.row(),"Details",()->{
                returnTo=Sheet.MAIN; message=result.details(); sheet=Sheet.NOTE; reviewPage=0; rebuildWidgets();
            }));
        } else for(String entry:category==4?state.reports():state.history()) rows.add(new Row(entry,"Read",()->{
            returnTo=Sheet.MAIN; message=entry; sheet=Sheet.NOTE; reviewPage=0; rebuildWidgets();
        }));
        table(switch(category) {
            case 0 -> "Positions and Obligations";
            case 1 -> "Open Orders and Offers";
            case 2 -> "! Margin Needed · Exposure by Maturity";
            case 5 -> "Share Returns · Net of Trading Fees";
            case 4 -> "Branch News · Local Reports and Couriers";
            default -> "Latest Receipts · This Account";
        },rows,96,"No entries for this account.");
    }
    private void table(String title,List<Row> rows,int y,String empty) {
        line(1,y,w-2,title,RED_INK);
        int size=TicketInput.rows(h,y);
        pages=TicketInput.pages(rows.size(),size);
        firstRow=buttons.size();
        page=min(page,pages-1);
        if(rows.isEmpty()) wrap(empty,y+20,3);
        for(int i=0;i<size && i+page*size<rows.size();i++) {
            Row row=rows.get(i+page*size);
            int rowY=y+13+20*i;
            if(i%2==0) shade(rowY);
            if(row.run()==null) {
                line(3,rowY+5,w-6,row.text(),INK);
                continue;
            }
            boolean pair=row.sell()!=null;
            line(3,rowY+5,w-(pair?99:78),row.text(),INK);
            button(w-(pair?94:73),rowY,pair?46:73,row.action(),row.action()+" · "+row.text(),row.run());
            if(pair) button(w-46,rowY,46,"Sell","Sell · "+row.text(),row.sell());
        }
        visibleRows=buttons.size()-firstRow;
        if(pages>1) {
            button(0,h-33,54,"‹ Prev","Previous Page · Page Up",()->turn(page-1)).active=!waiting && page>0;
            line(w/2-26,h-28,70,(page+1)+" / "+pages,INK);
            button(w-54,h-33,54,"Next ›","Next Page · Page Down",()->turn(page+1)).active=!waiting && page+1<pages;
        }
    }
    private void edit() {
        line(1,23,w-2,ticket.label()+" · "+account()+" · vault "+state.vault(),RED_INK);
        wrap(ticket.hint(),36,3);
        boolean valid=true;
        for(int i=0;i<values.length;i++) {
            Field f=ticket.fields().get(i);
            int y=68+20*i;
            int index=i;
            if(i%2==0) shade(y);
            line(2,y+5,w/2-10,f.label(),INK);
            if(!f.numeric() && f.choices().isEmpty()) {
                line(w/2,y+5,w/2,"Unavailable",RED_INK);
                valid=false;
                continue;
            }
            int x=w/2-6;
            boolean editable=f.numeric()?f.max()>1:f.choices().size()>1;
            if(editable) {
                int slot=buttons.size();
                String label=f.caption(values[i]);
                button(x+24,y,w-x-48,label+" ›",f.label()+" · "+label+(f.numeric()?" · Enter Amount":" · Choose"),()->{
                    entryIndex=index; entrySlot=slot; entryPage=page;
                    input=new TicketInput(f,values[index]);
                    page=f.numeric()?0:TicketInput.pageAt(values[index],f.choices().size(),TicketInput.rows(h,25));
                    sheet=Sheet.ENTRY; rebuildWidgets();
                    focus(f.numeric()?1:firstRow+values[index]%TicketInput.rows(h,25));
                });
            } else line(x+24,y+5,w-x-48,f.caption(values[i]),INK);
            for(int direction:new int[]{-1,1}) {
                String hint=f.label()+" · "+f.caption(values[i])+(direction<0?" · Decrease":" · Increase");
                int slot=buttons.size();
                button(direction<0?x:w-22,y,22,direction<0?"−":"+",hint,()->{
                    int n=values[index];
                    values[index]=f.numeric()?clamp(n+step*direction,1,f.max()):floorMod(n+direction,f.choices().size());
                    rebuildWidgets(); focus(slot);
                }).active=!waiting && (f.numeric()?f.max()>1:f.choices().size()>1);
            }
        }
        button(0,h-22,w/2-1,"Step ×"+step,()->{step=step==100000?1:step*10; rebuildWidgets();});
        button(w/2+1,h-22,w/2-1,"Review",()->preview(ticket.instruction(values))).active=valid && !waiting;
    }
    private void exitEntry() {
        page=entryPage; sheet=Sheet.TICKET; input=null;
        rebuildWidgets(); focus(entrySlot);
    }
    private boolean typedDigit(int n) {
        pad(n);
        if(input.value()>0) focus(buttons.size()-1);
        return true;
    }
    private boolean pad(int n) {
        int slot=buttons.indexOf(getFocused());
        if(n==-2) input.clear();
        else if(n==-1) input.erase();
        else input.digit(n);
        rebuildWidgets(); focus(slot);
        return true;
    }
    private void entry() {
        Field field=ticket.fields().get(entryIndex);
        if(!field.numeric()) {
            var rows=new ArrayList<Row>();
            for(int i=0;i<field.choices().size();i++) {
                int idx=i;
                rows.add(new Row(input.choice(state,i),values[entryIndex]==i?"Selected":"Choose",()->{
                    values[entryIndex]=idx; exitEntry();
                }));
            }
            table("Choose "+field.label(),rows,25,"No choices");
            return;
        }
        line(1,26,w-2,input.prompt(),RED_INK);
        line(1,41,w-2,"1 – "+field.max()+" · Apply updates this ticket only",INK);
        int width=min(w,270)/3, x=(w-width*3)/2;
        for(int i=0;i<12;i++) {
            int n=i<9?i+1:i==9?-2:i==10?0:-1;
            String name=n==-2?"Clear":n==-1?"⌫":""+n;
            button(x+i%3*width,57+i/3*23,width-2,name,(n==-1?"Backspace":name)+" · "+input.prompt(),()->pad(n));
        }
        button(x,151,width*3-2,"Apply",input.prompt()+" · Apply to Ticket",()->{
            values[entryIndex]=input.value(); exitEntry();
        }).active=!waiting && input.value()>0;
    }
    private void details() {
        if(com.cybersicilian.exile_commons.finance.MarketGround.asset(selected.asset())) button(w-138,0,72,"Terms",()->{
            returnTo=Sheet.DETAILS; message=selected.terms(); reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
        });
        if(selected.option()) button(w-140,0,73,"Payoff",selected.payoff().summary()+" Explore Payoff",()->{
            payoff=selected.payoff(); plotting=true; sample=payoff.strike(); rebuildWidgets();
        });
        line(2,25,w-4,"Deed #"+selected.id()+" · "+(selected.writer()?"Writer":selected.holder()?"Holder":"Available"),RED_INK);
        wrap(selected.terms()+"\n"+Products.risk(selected.kind()),41,12);
        if(state.readOnly()) {
            line(2,h-16,w-4,state.notice(),RED_INK);
            return;
        }
        var forms=Products.actions(state,selected);
        for(int i=0;i<forms.size();i++) {
            var form=forms.get(i);
            int width=w/forms.size();
            button(width*i,h-26,width-1,form.label(),()->ticket(form));
        }
    }
    private void plot() {
        long hi=payoff.upper(),price=sample;
        long loValue=min(payoff.net(0),payoff.net(hi)),hiValue=max(payoff.net(0),payoff.net(hi));
        long floor=min(0,loValue),ceiling=max(0,hiValue);
        line(2,24,w-4,(payoff.call()?"Call":"Put")+" · "+(payoff.writer()?"Writer":"Buyer")+
            " · "+payoff.units()+" × "+payoff.strike()+" · premium "+payoff.premium(),RED_INK);
        line(2,37,w-4,payoff.point(price),INK);
        int y=top+51,depth=max(18,h-176);
        paint.add(()->{
            int zero=y+(int)(depth*ceiling/(ceiling-floor));
            canvas.fill(left,y,left+w,y+depth+1,PAPER_SHADE);
            canvas.fill(left,zero,left+w,zero+1,INK);
            int mark=left+(int)((w-1)*price/hi);
            canvas.fill(mark,y,mark+1,y+depth+1,INK);
            int prev=-1;
            for(int x=0;x<w;x++) {
                double at=(double)x*hi/(w-1);
                double value=max(0.0,payoff.call()?at-payoff.strike():payoff.strike()-at)*payoff.units()-payoff.premium();
                int next=y+(int)round(depth*(ceiling-(payoff.writer()?-value:value))/(ceiling-floor));
                if(prev<0) prev=next;
                canvas.fill(left+x,min(prev,next),left+x+1,max(prev,next)+2,RED_INK);
                prev=next;
            }
            int center=y+(int)(depth*(ceiling-payoff.net(price))/(ceiling-floor));
            canvas.fill(mark-2,center-2,mark+3,center+3,INK);
        });
        line(2,h-117,w/3,"0",INK);
        line(w/3,h-117,w/3,"Share Price →",INK);
        line(w-60,h-117,60,""+hi,INK);
        int i=0;
        for(long n:new long[]{0,payoff.move(price,-1),payoff.strike(),payoff.move(price,1),hi}) {
            int slot=buttons.size();
            String caption=List.of("Zero","−","Strike","+","High").get(i);
            button(i*w/5,h-104,w/5-1,caption,caption+" · "+payoff.point(n),()->{
                sample=n; rebuildWidgets(); focus(slot);
            });
            i++;
        }
        wrap(payoff.threshold()+" "+payoff.delivery()+". Assumes favourable exercise before expiry. Excludes underlying gains and losses.",h-81,5);
        String label=sheet==Sheet.REVIEW?"Back to Review":"Back to Terms";
        button(0,h-23,w,label,label+" · "+payoff.point(price)+" · "+payoff.summary(),this::back);
    }
    private void review() {
        boolean sign=!receipt.isEmpty();
        if(sign && payoff!=null) {
            button(w-140,0,73,"Payoff",payoff.summary()+" Explore Payoff",()->{
                plotting=true;
                sample=payoff.strike();
                rebuildWidgets();
            });
        }
        line(2,25,w-4,sign?"Review and Sign · 30 Seconds":"Branch Notice",RED_INK);
        var lines=font.split(Component.literal(message),w-6);
        int count=max(1,(h-87)/10);
        int pages=max(1,Math.ceilDiv(lines.size(),count));
        reviewPage=min(reviewPage,pages-1);
        for(int i=0;i<count && count*reviewPage+i<lines.size();i++) {
            int idx=i;
            paint.add(()->canvas.drawString(font,lines.get(reviewPage*count+idx),left+2,top+43+idx*10,INK,false));
        }
        if(pages>1) {
            line(w/2-26,h-42,70,(reviewPage+1)+" / "+pages,INK);
            button(0,h-47,65,"‹ Prev",()->{ reviewPage--; rebuildWidgets(); }).active=!waiting && reviewPage>0;
            button(w-65,h-47,65,"Next ›",()->{ reviewPage++; rebuildWidgets(); }).active=!waiting && reviewPage+1<pages;
        }
        long price=state.visit()==null?0:state.visit().purchase();
        String submit=price>0?"Sign and Pay "+price+(price==1?" Bead":" Beads"):"Sign This Receipt";
        if(sign) button(0,h-23,w,submit,message+" · "+submit,()->send("sign "+receipt))
            .active=!waiting && reviewPage+1==pages;
        else button(0,h-23,w,"Refresh Account",()->send("view "+state.account()));
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        canvas=g;
        g.fill(left-5,top-5,left+w+5,top+h+5,INK);
        g.fill(left-3,top-3,left+w+3,top+h+3,PAPER);
        for(var op:paint) op.run();
        super.render(g,x,y,partial);
        canvas=null;
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta) {
        // Paper already fills the panel. Leave the world visible around it.
    }
}
