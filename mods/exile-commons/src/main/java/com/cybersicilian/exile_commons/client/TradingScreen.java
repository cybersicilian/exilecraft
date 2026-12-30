package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.finance.*;
import com.cybersicilian.exile_commons.finance.TradingDesk.*;
import com.cybersicilian.exile_commons.finance.Products.*;
import com.cybersicilian.exile_commons.world.DeskNet;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.client.DeskIcon.*;
import static org.lwjgl.glfw.GLFW.*;

/** Keyboard-focusable native controls throughout. All prices, custody and receipts come from the branch. */
public final class TradingScreen extends TradingPanel {
    private enum Tab { Stocks, Options, Contracts, Portfolio }
    private enum Sheet { MAIN, PICK, NEW, TICKET, ENTRY, DETAILS, REVIEW, NOTE, ACCOUNTS, BOARD, EXPIRY, SERIES, HISTORY }
    private TicketInput input;
    private int entryIndex,entrySlot,entryPage,mainPage;
    private final OptionPanel options=new OptionPanel();
    private final ContractPanel contracts=new ContractPanel();
    private String message="",receipt="";
    private Sheet ticketFrom,detailsFrom=Sheet.MAIN;
    private final String token;
    private Statement state;
    private Tab tab=Tab.Stocks;
    private Sheet sheet=Sheet.MAIN,returnTo=Sheet.MAIN;
    private int selection,category,step=1,reviewPage,waitTicks;
    private Form ticket;
    private Products.Draft draft;
    private Claim selected;
    private OptionPayoff payoff;
    private boolean plotting;
    private long sample;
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
        else if(sheet==Sheet.DETAILS) sheet=detailsFrom;
        else { page=mainPage; sheet=Sheet.MAIN; }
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
            payoff=new OptionPayoff(ticket.verb().equals("offer call"),true,draft.get(1),draft.get(2),draft.get(3));
        else if(selected!=null && selected.option() && (v.startsWith("take ") || v.startsWith("exercise ")))
            payoff=selected.payoff();
        send(v);
    }
    private void follow(ContractMenu.Requirement need,String title) {
        message=title+" · "+need.reason();
        switch(need.link()) {
            case INFO -> { returnTo=sheet; sheet=Sheet.NOTE; reviewPage=0; rebuildWidgets(); return; }
            case ACCOUNTS -> { show(Sheet.ACCOUNTS); return; }
            case SHARES -> { tab=Tab.Stocks; category=0; }
            case GOODS -> { tab=Tab.Contracts; category=2; }
            case GROUND -> { tab=Tab.Contracts; category=5; }
            case ORDERS -> { tab=Tab.Portfolio; category=1; }
        }
        show(Sheet.MAIN);
    }
    private void ticket(Form f) {
        var need=ContractMenu.need(f);
        if(need!=null) { follow(need,f.label()); return; }
        if(sheet!=Sheet.DETAILS) selected=null;
        ticketFrom=sheet;
        if(sheet==Sheet.MAIN) mainPage=page;
        ticket=f;
        draft=new Products.Draft(state,stock(),f);
        step=1;
        if(draft.size()==0) preview(draft.instruction());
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
        }
        if(!waiting && modifiers==0 && !plotting && sheet==Sheet.NEW && !state.equityOnly() &&
                key>=GLFW_KEY_1 && key<GLFW_KEY_1+ContractMenu.Group.values().length) {
            contracts.group(this,key-GLFW_KEY_1,this::rebuildWidgets);
            return true;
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
    private void choose(int index) { selection=index; show(Sheet.MAIN); }
    @Override protected void init() {
        super.init();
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
        else if(sheet==Sheet.HISTORY) trades();
        else if(sheet==Sheet.EXPIRY) options.dates(this,state,stock(),()->show(Sheet.MAIN));
        else if(sheet==Sheet.SERIES) options.compare(this,state,this::inspect);
        else if(sheet==Sheet.NEW) contracts.drafts(this,state,stock().asset(),account(),this::ticket,this::rebuildWidgets);
        else if(sheet==Sheet.PICK) {
            List<Row> rows=new ArrayList<>();
            for(int i=0;i<state.stocks().size();i++) {
                int idx=i;
                var s=state.stocks().get(i);
                rows.add(new Row(of(s.kind().name(),STOCKS),s.asset()+" · "+s.name()+" · "+price(s),"View",()->choose(idx)));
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
        return money(t.price())+" · d"+t.day()+(state.day()-t.day()>2?" · stale":"");
    }
    private void main() {
        // Reserve the true label width before splitting spare room. Long
        // labels should not lose letters just because a shorter tab got spare space.
        int needed=Arrays.stream(Tab.values()).mapToInt(t->font.width(t.name())+25).sum();
        int free=w-needed, cursor=0;
        for(var t:Tab.values()) {
            int x=cursor;
            int col=t==Tab.Portfolio?w-x:free<0?w/4:font.width(t.name())+25+free/4;
            cursor+=col;
            pictured(of(t.name(),PORTFOLIO),x,21,col-2,t.name(),t.name()+" · "+(t.ordinal()+1),()->{ tab=t; category=0; message=""; show(Sheet.MAIN); }).active=!waiting && t!=tab;
            if(t==tab) paint.add(()->canvas.fill(left+x,top+39,left+x+col-2,top+41,RED_INK));
        }
        line(2,45,w-4,"Vault "+money(state.vault())+"    Ledger "+money(state.ledger()),INK);
        switch(tab) {
            case Stocks,Options -> {
                button(0,57,22,"‹","Previous Security · [",()->choose(floorMod(selection-1,state.stocks().size())));
                String asset=stock().asset()+" · "+stock().name()+(stock().asset().startsWith("p")?" · Preferred":" · Common");
                pictured(of(stock().kind().name(),STOCKS),24,57,w-48,asset,asset+" · Choose Security",()->show(Sheet.PICK));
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
        if(s.tape().isEmpty()) line(1,81,w/2-2,"Last · "+price(s),RED_INK);
        else button(0,77,w/2-2,"Last · "+price(s)+" ›","Trading History · "+price(s),
            ()->show(Sheet.HISTORY)).setHeight(14);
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
                String value=k<book.size()?money(book.get(k).price())+" × "+book.get(k).size()+" #"+book.get(k).venue():"—";
                line(j*third,109+i*12,third-1,value,INK);
            }
        }
        paint.add(()->chart(s.tape(),third-8));
        line(1,148,w-101,"Net "+money(s.earnings())+" · paid "+money(s.paid())+(s.director()?" · Director":""),INK);
        if(state.common(s).board()!=null) button(w-96,143,96,"Register ›","Ownership, Shifts and Director Election",()->show(Sheet.BOARD));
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
            line(1,207,w-2,"Capacity "+s.scale()+(s.work()>0?" · building fund "+money(s.work()):""),INK);
        pictured(CONTRACTS,0,184,w/2-1,"New Contract","New Contract",()->show(Sheet.NEW));
        pictured(ORDERS,w/2+1,184,w/2-1,"Open Orders","Open Orders",()->{ tab=Tab.Portfolio; category=1; show(Sheet.MAIN); });
    }
    private void trades() {
        Stock s=stock();
        var days=new ArrayList<Row>();
        if(s.week()!=null) days.add(new Row("Seven-Day Return · "+s.week().change(),"Basis",()->{
            returnTo=Sheet.HISTORY; message=state.weekDetails(s); sheet=Sheet.NOTE; reviewPage=0; rebuildWidgets();
        }));
        for(Tick t:s.tape().reversed()) {
            String title="Day "+t.day()+" · "+money(t.price())+" × "+t.size();
            days.add(new Row(title,"Read",()->{
                returnTo=Sheet.HISTORY; reviewPage=0;
                message=s.name()+" · "+s.asset()+"\nDay "+t.day()+" · close "+money(t.price())+" · volume "+t.size()+
                    " shares. This is a historical trade. Check the live bids and asks before ordering.";
                sheet=Sheet.NOTE; rebuildWidgets();
            }));
        }
        table(s.asset()+" · Trading Day · Close × Volume",days,25,"No trades");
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
        String full=common.name()+" · "+counts+"\nCash "+money(n.cash())+" · reserve "+money(n.reserve())+" · debt "+money(n.debt())+
            "\nWages "+money(n.wages())+" · inputs "+money(n.inputs())+" · fees and losses "+money(n.fees())+
            "\nNet earnings "+money(common.earnings())+" · dividends paid "+money(common.paid())+
            "\nCommon shares vote even while offered or pledged. Preferred shares have first claim on dividends. " +
            "The charter’s own unissued shares never vote. Selling your last common share ends your vote and nomination. "+
            "Changing a nomination releases its supporters. A majority replaces the director immediately."+
            "\n“Two heads, one vote. See Schedule Hydra for the exception.”";
        if(common.batch()!=null) {
            var run=common.batch();
            rows.add(new Row(of(common.kind().name(),WORKSHOP),"Day "+run.day()+" · "+run.flow(common.kind()),"Shift",()->{
                returnTo=Sheet.BOARD; message=run.detail(common.kind()); reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
            }));
        }
        for(var choice:n.choices()) {
            boolean view=state.readOnly() || choice.signed();
            rows.add(new Row(choice.label(),state.readOnly()?"Read":choice.action(),()->{
                if(!view) { preview(choice.order()); return; }
                returnTo=Sheet.BOARD; message=choice.label()+"\n"+full; reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
            }));
        }
        rows.add(new Row("Cash "+money(n.cash())+" · debt "+money(n.debt())+" · rules","Details",()->{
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
        String title=d.kind().equals("CALAMITY")?d.terms():(d.directed()?"◆ Private · ":"")+d.kind()+" "+d.units()+"×"+d.asset()+" @"+money(d.strike())+" · "+money(d.premium())+" · d"+d.end();
        if(!d.evidence().isEmpty() && !d.kind().equals("MORTGAGE") && d.ask()==0) title=d.kind().equals("POLICY")?"! "+d.evidence():d.kind()+" #"+d.id()+" · "+d.evidence();
        if(d.margin()>0) title="! +"+money(d.margin())+" "+title;
        if(d.ask()>0) title="Sale "+money(d.ask())+" · "+title;
        var symbol=d.margin()>0?RISK:d.receiver()?ESTATES:of(d.kind(),CONTRACTS);
        String verb=state.readOnly() || d.action().isEmpty() || ContractMenu.need(state,d)!=null?"Terms":d.action();
        return new Row(symbol,DeskRows.deed(d),verb,()->inspect(d),null,title+" · "+d.terms());
    }
    private void inspect(Claim d) {
        selected=d;
        reviewPage=0;
        if(!state.readOnly() && d.option() && !d.instruction().isEmpty()) preview(d.instruction());
        else { detailsFrom=sheet; sheet=Sheet.DETAILS; rebuildWidgets(); }
    }
    private void chain() {
        if(state.equityOnly()) {
            wrap("The house holds unpledged equity. Open a controlled charter to trade options.",84,4);
            button(0,128,w,"Choose an Account",()->show(Sheet.ACCOUNTS));
            return;
        }
        options.table(this,state,stock(),this::ticket,this::inspect,
            ()->show(Sheet.EXPIRY),()->show(Sheet.SERIES),()->show(Sheet.MAIN));
    }
    private void categories(String... labels) {
        int size=w/labels.length;
        for(int i=0;i<labels.length;i++) {
            int index=i;
            String name=labels[i],brief=DeskRows.shortName(name);
            Runnable choose=()->{ category=index; show(Sheet.MAIN); };
            var symbol=of(name.replace(' ','_'),CONTRACTS);
            boolean fits=font.width(brief)+23<=size-1;
            var control=fits?pictured(symbol,size*i,57,size-1,brief,name,choose):button(size*i,57,size-1,brief,name,choose);
            control.active=!waiting && category!=i;
            if(category==i) paint.add(()->canvas.fill(left+size*index,top+75,left+size*(index+1)-1,top+77,RED_INK));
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
        if(!state.readOnly()) pictured(CONTRACTS,0,78,personal?w-123:w,"+ New Contract","+ New Contract or Charter",()->show(Sheet.NEW));
        if(personal && !state.readOnly()) {
            boolean open=state.receiving()>0;
            button(w-121,78,121,open?"Stop · #"+state.receiving():"Receive Offer",
                open?"Desk #"+state.receiving()+" · Share this number locally for one personal forward. Click to stop.":
                "Receive Offer · Get a temporary number for one private forward. This never accepts an offer.",
                ()->send(open?"receive off":"receive on"));
        }
        int topY=state.readOnly()?79:100;
        if(category==4) {
            var sales=new ArrayList<Row>();
            state.claims().stream().filter(d->d.ask()>0 && d.receiver()).map(this::row).forEach(sales::add);
            for(var lot:state.lots()) sales.add(new Row(lot.label(),"Buy",state.readOnly()?null:()->ticket(Products.receiver(lot))));
            table("Receiver · Bonds and Goods",sales,topY,"No lots for sale by a receiver.");
            return;
        }
        if(category==2) {
            List<Row> rows=new ArrayList<>();
            for(var e:new TreeMap<>(state.quotes()).entrySet()) rows.add(new Row(of(e.getKey(),GOODS),e.getKey()+" @ "+money(e.getValue())+
                    " · held "+state.stores().getOrDefault(e.getKey(),0L),"Buy",state.readOnly()?null:()->ticket(Products.goods(state,"stock",e.getKey())),
                    !state.readOnly() && state.stores().getOrDefault(e.getKey(),0L)>0?()->ticket(Products.goods(state,"deliver",e.getKey())):null));
            table("Local Fixings · Vault",rows,topY,"No local fixing");
            return;
        }
        contracts.deeds(this,state,category,topY,this::row,this::rebuildWidgets);
    }
    private void portfolio() {
        categories("Positions","Orders","Risk","Receipts","News","Returns");
        var f=state.flows();
        line(1,81,w-2,"Bought "+money(f.purchases())+"  Sold "+money(f.sales())+"  Div "+money(f.dividends())+"  Options "+money(f.premiums()),INK);
        List<Row> rows=new ArrayList<>();
        if(category==0) {
            for(int i=0;i<state.stocks().size();i++) {
                var s=state.stocks().get(i);
                int index=i;
                if(s.owned()>0) rows.add(new Row(of(s.kind().name(),STOCKS),s.asset()+" · "+s.owned()+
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
            for(var o:state.orders()) rows.add(new Row(ORDERS,(o.bid()?"Buy ":"Sell ")+o.units()+" "+o.asset()+" @ "+money(o.limit())+
                " #"+o.venue()+" · day "+o.day(), "Cancel",state.readOnly()?null:()->preview("cancel "+o.id())));
            for(var c:state.claims()) if(c.writer() && !c.live() || c.holder() && c.ask()>0) rows.add(row(c));
        } else if(category==2) {
            if(!state.readOnly() && state.posting()!=null)
                rows.add(new Row(HIRED,state.posting().label(),"Post",()->preview("recruit now")));
            if(!state.readOnly() && state.gap()!=null)
                rows.add(new Row(BANK,state.gap().label(),"Bridge",()->preview("bridge now")));
            for(Form hire:Products.staffing(state))
                rows.add(new Row(HIRED,state.assignment()==null?hire.label()+" · 7 days":state.assignment().label(),
                    state.assignment()==null?"Set Limit":"Cancel",()->ticket(hire)));
            if(!state.readOnly()) Products.succession(state).ifPresent(form->{
                if(state.trustee()>0) rows.add(new Row("Trustee #"+state.trustee()+" · "+money(1)+" held","Revoke",()->preview(form.verb())));
                else rows.add(new Row("Estate · open orders pass to heirs","Appoint",()->ticket(form)));
            });
            for(String entry:state.recoveries()) rows.add(new Row(ESTATES,entry,"Terms",()->{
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
        } else for(String entry:category==4?state.reports():state.history()) rows.add(new Row(category==4?NEWS:RECEIPTS,entry,"Read",()->{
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
    private void edit() {
        mark(DeskIcon.ticket(ticket.verb()),1,20);
        line(21,24,w-22,ticket.label()+" · "+account()+" · "+money(state.vault()),RED_INK);
        wrap(draft.hint(),37,3);
        boolean valid=true;
        int row=0;
        for(int i=0;i<draft.size();i++) {
            Field f=ticket.fields().get(i);
            if(f.numeric() && draft.get(i)<=0) valid=false;
            if(f.label().equals("Currency") && f.choices().equals(List.of("beads"))) continue;
            int y=68+20*row;
            int index=i;
            if(row++%2==0) shade(y);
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
                String label=f.caption(draft.get(i));
                button(x+24,y,w-x-48,label+" ›",f.label()+" · "+label+(f.numeric()?" · Enter Amount":" · Choose"),()->{
                    entryIndex=index; entrySlot=slot; entryPage=page;
                    input=new TicketInput(f,draft.get(index));
                    page=f.numeric()?0:TicketInput.pageAt(draft.get(index),f.choices().size(),TicketInput.rows(h,25));
                    sheet=Sheet.ENTRY; rebuildWidgets();
                    focus(f.numeric()?1:firstRow+draft.get(index)%TicketInput.rows(h,25));
                });
            } else {
                line(x+24,y+5,w-x-24,f.caption(draft.get(i)),INK);
                continue;
            }
            for(int direction:new int[]{-1,1}) {
                String hint=f.label()+" · "+f.caption(draft.get(i))+(direction<0?" · Decrease":" · Increase");
                int slot=buttons.size();
                button(direction<0?x:w-22,y,22,direction<0?"−":"+",hint,()->{
                    int n=draft.get(index);
                    draft.set(index,f.numeric()?clamp(n+step*direction,1,f.max()):floorMod(n+direction,f.choices().size()));
                    rebuildWidgets(); focus(slot);
                }).active=!waiting && (f.numeric()?f.max()>1 && (direction>0?draft.get(index)<f.max():draft.get(index)>1):f.choices().size()>1);
            }
        }
        int end=68+20*row;
        String effect=draft.effect();
        if(!effect.isEmpty() && end+14<=h-23) {
            if(font.width(effect)<=w-4) line(2,end+4,w-4,effect,RED_INK);
            else if(end+24<=h-23) wrap(effect,end+2,2);
        }
        button(0,h-22,w/2-1,"Step ×"+step,()->{step=step==100000?1:step*10; rebuildWidgets();});
        button(w/2+1,h-22,w/2-1,"Review","Review"+(effect.isEmpty()?"":" · "+effect),()->preview(draft.instruction())).active=valid && !waiting;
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
                rows.add(new Row(input.choice(state,i),draft.get(entryIndex)==i?"Selected":"Choose",()->{
                    draft.set(entryIndex,idx); exitEntry();
                }));
            }
            table("Choose "+field.label(),rows,25,"No choices");
            return;
        }
        line(1,26,w-2,input.prompt(),RED_INK);
        line(1,41,w-2,"1 – "+field.max()+" · Draft Only",INK);
        int width=min(w,270)/3, x=(w-width*3)/2;
        for(int i=0;i<12;i++) {
            int n=i<9?i+1:i==9?-2:i==10?0:-1;
            String name=n==-2?"Clear":n==-1?"⌫":""+n;
            button(x+i%3*width,57+i/3*23,width-2,name,(n==-1?"Backspace":name)+" · "+input.prompt(),()->pad(n));
        }
        button(x,151,width*3-2,"Apply","Apply to Ticket · "+input.prompt(),()->{
            draft.set(entryIndex,input.value()); exitEntry();
        }).active=!waiting && input.value()>0;
    }
    private void details() {
        if(com.cybersicilian.exile_commons.finance.MarketGround.asset(selected.asset())) button(w-138,0,72,"Terms",()->{
            returnTo=Sheet.DETAILS; message=selected.terms(); reviewPage=0; sheet=Sheet.NOTE; rebuildWidgets();
        });
        if(selected.option()) button(w-140,0,73,"Payoff","Payoff · "+selected.payoff().summary(),()->{
            payoff=selected.payoff(); plotting=true; sample=payoff.strike(); rebuildWidgets();
        });
        mark(of(selected.kind(),CONTRACTS),2,21);
        line(22,25,w-24,"Deed #"+selected.id()+" · "+(selected.writer()?"Writer":selected.holder()?"Holder":"Available"),RED_INK);
        pages(selected.terms()+"\n"+Products.risk(selected.kind()));
        if(state.readOnly()) {
            line(2,h-16,w-4,state.notice(),RED_INK);
            return;
        }
        var need=ContractMenu.need(state,selected);
        if(need!=null) {
            if(need.link()==ContractMenu.Link.INFO) line(2,h-20,w-4,need.reason(),RED_INK);
            else button(0,h-26,w,need.link().label+" · "+need.reason(),()->follow(need,selected.kind()));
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
            " · "+payoff.units()+" × "+money(payoff.strike())+" · premium "+money(payoff.premium()),RED_INK);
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
        line(2,h-117,w/3,money(0),INK);
        line(w/3,h-117,w/3,"Share Price →",INK);
        line(w*2/3,h-117,w/3,money(hi),INK);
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
    private int pages(String text) {
        var lines=font.split(Component.literal(text),w-6);
        int count=max(1,(h-92)/10);
        int pages=max(1,Math.ceilDiv(lines.size(),count));
        reviewPage=min(reviewPage,pages-1);
        for(int i=0;i<count && count*reviewPage+i<lines.size();i++) {
            int idx=i;
            paint.add(()->canvas.drawString(font,lines.get(reviewPage*count+idx),left+2,top+43+idx*10,INK,false));
        }
        if(pages>1) {
            int target=buttons.size();
            line(w/2-26,h-42,70,(reviewPage+1)+" / "+pages,INK);
            button(0,h-47,65,"‹ Prev",()->{ reviewPage--; rebuildWidgets(); focus(target); }).active=!waiting && reviewPage>0;
            button(w-65,h-47,65,"Next ›",()->{ reviewPage++; rebuildWidgets(); focus(target+1); }).active=!waiting && reviewPage+1<pages;
        }
        return pages;
    }
    private void review() {
        boolean sign=!receipt.isEmpty();
        if(sign && payoff!=null) {
            button(w-140,0,73,"Payoff","Payoff · "+payoff.summary(),()->{
                plotting=true;
                sample=payoff.strike();
                rebuildWidgets();
            });
        }
        line(2,25,w-4,sign?"Review and Sign · 30 Seconds":"Branch Notice",RED_INK);
        int pages=pages(message);
        long price=state.visit()==null?0:state.visit().purchase();
        String submit=price>0?"Sign and Pay "+money(price):"Sign This Receipt";
        if(sign) pictured(QUILL,0,h-23,w,submit,submit+" · "+message,()->send("sign "+receipt))
            .active=!waiting && reviewPage+1==pages;
        else button(0,h-23,w,"Refresh Account",()->send("view "+state.account()));
    }
}
