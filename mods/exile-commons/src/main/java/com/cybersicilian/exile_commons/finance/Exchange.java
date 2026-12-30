package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import com.google.gson.Gson;
import java.util.*;
import static java.lang.Math.*;

/**
 * One private clearing book per settlement. Only work on detached drafts. A successful
 * command replaces the saved book and the caller's Ledger balance on the server thread.
 * Custody is physical: cash or securities leave free balances when a lien is opened.
 */
public final class Exchange {
    public static final String BANK = Trade.HOARD.title, SIGN = "Formerly Lehman Brother's";
    public static final String DISCLOSURE = "Your claim survives the death of the expedition. We regret that the collateral may not.";
    static final String CASH = "beads", HOARD = "f1", TOWN = "treasury";
    static final Gson JSON = new Gson();
    /** Stable save keys. Public trading names are shared with the Explorer,
     * never taken from a character, household or a private Company. */
    public enum Trade {
        HOARD("The Eternal Hoard"),
        VENTURE("Widows’ Walk Salvage"),
        SHOP("The Receipted Rat"),
        WORKSHOP("Saw & Surviving Son"),
        FACTORY("The Night Shift"),
        TRADER("Last Cart Out"),
        BANK("Garnet Trust"),
        COOP("Mutual Misfortune"),
        BROKER("The Middle Goblin"),
        INSURER("Acts of Gods"),
        FUND("Dragon’s Rest Fund"),
        INDEX("The Common Basket"),
        EXCHANGE("The Bid Pit"),
        CORPORATION("Several Limited Liabilities");
        public final String title;
        Trade(String title) { this.title=title; }
    }
    enum News { CHARTER, WAGES, RETURN, EATEN, SALVAGE, DISPUTE, RUN, DEFAULT, LIQUIDATED, DIVIDEND, ELECTION, EXPANSION, EVENING, MERGER, RECOVERY, AUDIT, MARGIN, WRIT, LAPSED }
    static final class Firm {
        int id, scale = 1, missed;
        Trade kind;
        Associations.Charter association;
        Refinancing.Bill bill;
        Recruitment.Terms vacant;
        Recruitment.Receipt recruitment;
        ShiftReceipt batch;
        String director, clerk;
        long probate, proceeds, income, wages, inputs, fees, commissions, postage, paid, reserve = 2, lastLoss = -1, lastRun = -1;
        // Null on older registers and until the first measured vacancy.
        Long vacancy;
        Underwriting.Evidence evidence;
        Improvements.Order work;
        RoomHire.Mandate hire;
        EstateMarket.Receipt transfer;
        DeskStaff.Instruction staff;
        DeskStaff.Shift shift;
        boolean failed, retain;
        List<BranchRecord.Entry> events=new ArrayList<>();
        News news = News.CHARTER;
        long newsDay;
        Map<String,String> votes = new TreeMap<>();
        final Ballot ballot=new Ballot();
        String key() { return "f"+id; }
        long earnings() { return income-wages-inputs-fees; }
        void report(News event, long day) { news = event; newsDay = day; }
    }
    record Order(int id, String who, String asset, boolean bid, long price, long units, long day, int venue) {
        // Orders before directed trading used the founding desk.
        Order { if(venue==0) venue=1; }
    }
    record Print(long day, String asset, long price, long units, boolean primary) {}
    private int version = 1;
    int next = 2;
    public long day = -1, revision;
    // Private, one market day only. Construction and evening workers are
    // paid independently of the principal clerk. No employment title is granted.
    private final TreeSet<String> paidHands=new TreeSet<>();
    void openDay(long today) {
        require(today>day,"Already settled");
        paidHands.clear();
        day=today;
        revision=incrementExact(revision);
    }
    void payShift(String payer,String person,long wage) {
        require(wage>0 && person.startsWith("n") && !paidHands.contains(person),"Invalid or duplicate shift");
        pay(payer,person,wage);
        paidHands.add(person);
    }
    public boolean paidShift(UUID resident,long today) {
        if(resident==null || today<0 || day!=today) return false;
        String person="n"+resident;
        if(paidHands.contains(person)) return true;
        // Old saves have dates for ordinary and desk shifts only.
        for(Firm f:firms.values()) if(person.equals(f.clerk) &&
                (f.lastRun==day || f.shift!=null && f.shift.day()==day)) return true;
        return false;
    }
    Map<Integer,Firm> firms = new TreeMap<>();
    Map<String, Map<String,Long>> holdings = new TreeMap<>();
    Map<Integer,Order> orders = new TreeMap<>();
    Map<Integer,Contracts.Deal> deals = new TreeMap<>();
    Map<Integer,Contracts.Counter> counters=new TreeMap<>();
    Map<Integer,String> invited=new TreeMap<>();
    Map<Integer,Long> resale=new TreeMap<>(),basis=new TreeMap<>(),lastSale=new TreeMap<>();
    Map<Integer,ShortCover.Sale> shortSales=new TreeMap<>();
    Map<Integer,Long> calls=new TreeMap<>();
    Map<String,List<String>> statements=new TreeMap<>();
    void entry(String who,String note) {
        if(!HouseBooks.records(who)) return;
        var rows=statements.computeIfAbsent(who,k->new ArrayList<>());
        rows.addFirst("Day "+day+" · "+note);
        if(rows.size()>16) rows.removeLast();
    }
    final Intelligence intelligence=new Intelligence();
    public final HouseBooks houses=new HouseBooks();
    final Performance performance=new Performance();
    Map<String,TradingDesk.Flows> flows=new TreeMap<>();
    MarketHistory history=new MarketHistory();
    List<Print> tape = new ArrayList<>();
    public Map<String,String> heirs = new TreeMap<>();
    Map<String,Long> quotes = new TreeMap<>();
    long danger;
    public Expeditions writs=new Expeditions();
    public Concessions shops=new Concessions();
    final Remittances remittances=new Remittances();
    public Correspondents branches=new Correspondents();
    Estates estates=new Estates();
    final Trustees trustees=new Trustees();
    public final Harvests harvests=new Harvests();
    Perils perils=new Perils();
    public Projects projects=new Projects();
    public MarketGround ground=new MarketGround();
    public Dispatches dispatches=new Dispatches();
    public final Recruitment recruitment=new Recruitment();
    public Exchange() {
        Firm h = new Firm();
        h.kind = Trade.HOARD;
        h.id = 1;
        h.director = "Vellum";
        firms.put(1,h);
        change("Vellum","c1",6);
        change("Tithe","c1",4);
    }

    public String save() { return JSON.toJson(this); }
    public static Exchange load(String json) {
        require(json.contains("\"version\""), "Missing charter seal");
        Exchange x = JSON.fromJson(json,Exchange.class);
        require(x.version==1 && x.firms.get(1).kind==Trade.HOARD, "Unknown charter seal");
        // Gson instantiates insertion-ordered maps for interface fields. Restore
        // canonical order before elections, NPC selection and subsequent saves.
        x.firms=new TreeMap<>(x.firms);
        x.statements=new TreeMap<>(x.statements);
        x.flows=new TreeMap<>(x.flows);
        x.performance.restore();
        x.history.restore();
        x.houses.restore();
        x.intelligence.restore();
        x.orders=new TreeMap<>(x.orders);
        x.deals=new TreeMap<>(x.deals);
        x.counters=new TreeMap<>(x.counters);
        x.invited=new TreeMap<>(x.invited);
        x.calls=new TreeMap<>(x.calls);
        x.shortSales=new TreeMap<>(x.shortSales);
        x.resale=new TreeMap<>(x.resale);
        x.basis=new TreeMap<>(x.basis);
        x.lastSale=new TreeMap<>(x.lastSale);
        x.holdings=new TreeMap<>(x.holdings);
        x.holdings.replaceAll((key,assets)->new TreeMap<>(assets));
        x.heirs=new TreeMap<>(x.heirs);
        x.quotes=new TreeMap<>(x.quotes);
        for(Firm f:x.firms.values()) { f.votes=new TreeMap<>(f.votes); f.ballot.restore(); }
        x.projects.restore();
        x.ground.restore();
        x.branches.restore();
        x.recruitment.restore();
        x.remittances.restore();
        x.estates.restore();
        x.trustees.restore();
        x.harvests.restore();
        x.perils.restore();
        x.shops.restore();
        x.writs.restore();
        Underwriting.migrate(x);
        x.audit();
        return x;
    }
    public Exchange draft() { return load(save()); }
    /** Only the town close can open a new trading day. Apply this to both
     * preview and signature, even if the market revision is unchanged. */
    public void requireTradingDay(long today,boolean checkpoint) {
        require(!checkpoint,"Settlement checkpoint in progress. Refresh before signing");
        require(day>=0 && day==today,"Wait for the market and calendar to agree, then review again");
    }
    public Exchange tradingDraft(long today,boolean checkpoint) {
        requireTradingDay(today,checkpoint);
        return draft();
    }
    public static void require(boolean ok,String reason) {
        if (!ok) throw new IllegalArgumentException(reason);
    }
    static long number(String term) {
        long n=Long.parseLong(term);
        require(n>0 && n<=1_000_000,"Enter between 1 and 1,000,000");
        return n;
    }
    int serial() { next=incrementExact(next); return next-1; }
    static String lock(int id) { return "l"+id; }
    long get(String who,String asset) { return holdings.getOrDefault(who,Map.of()).getOrDefault(asset,0L); }
    public long cash(String who) { return get(who,CASH); }
    void change(String who,String asset,long delta) {
        long after=addExact(get(who,asset),delta);
        require(after>=0,"Insufficient free "+asset);
        if(after>0) holdings.computeIfAbsent(who,k->new TreeMap<>()).put(asset,after);
        else if(holdings.containsKey(who)) {
            holdings.get(who).remove(asset);
            if(holdings.get(who).isEmpty()) holdings.remove(who);
        }
    }
    void send(String a,String b,String asset,long n) {
        require(n>=0 && !a.equals(b),"Both parties must be distinct");
        change(a,asset,-n);
        change(b,asset,n);
    }
    void pay(String a,String b,long n) { send(a,b,CASH,n); }
    void release(String from,String to) {
        new TreeMap<>(holdings.getOrDefault(from,Map.of())).forEach((a,n)->send(from,to,a,n));
    }
    public long census() { return total(CASH); }
    long total(String asset) {
        long sum=0;
        for(var h:holdings.values()) sum=addExact(sum,h.getOrDefault(asset,0L));
        return sum;
    }
    void audit() {
        // At most one build, one regular shift and one evening crew per charter.
        require(paidHands!=null && paidHands.size()<=3*64 && paidHands.stream().allMatch(s->s.startsWith("n") &&
            s.length()>1 && s.length()<=64),"Invalid daily payroll");
        ground.audit(this);
        projects.audit(this);
        branches.audit(this);
        recruitment.audit(this);
        remittances.audit(this);
        dispatches.paper.audit(this);
        intelligence.audit(this);
        estates.audit(this);
        trustees.audit(this);
        shops.audit(this);
        writs.audit(this);
        if(projects.debt!=0) {
            var debt=deals.get(projects.debt);
            require(debt!=null && debt.kind()==Contracts.Kind.SOVEREIGN && debt.live() && debt.writer().equals(TOWN) &&
                projects.last!=null && projects.last.status()==Projects.Status.FUNDED && projects.last.end()==debt.end() &&
                projects.last.principal()==debt.face() && projects.last.interest()==debt.fee(),"Unmatched public debt");
        }
        require(projects.mandates.size()<=1024 && projects.mandates.values().stream().allMatch(n->n>0&&n<=1_000_000),"Invalid subscription");
        require(firms.size()<=64 && orders.size()<=512 && deals.size()<=256 && holdings.size()<=4096,"Register full");
        for(var h:holdings.values()) for(long v:h.values()) require(v>0,"Bad custody");
        for(var f:firms.values()) {
            f.ballot.reconcile(this,f);
            Improvements.audit(this,f);
            DeskStaff.audit(this,f);
            ShiftReceipt.audit(this,f);
            EstateMarket.audit(this,f);
            Refinancing.audit(this,f);
            require(f.association==null || f.association.kind==f.kind,"Invalid charter affiliation");
            require(f.proceeds>=0 && f.proceeds<=f.income && (f.proceeds==0 || f.failed),"Invalid receiver proceeds");
            require(f.probate>=0 && f.probate<=f.income-f.commissions-f.postage,"Invalid probate fees");
            require(f.postage>=0 && f.postage<=f.income-f.commissions,"Invalid remittance fees");
            require(f.events.size()<=5 && f.events.stream().allMatch(e->e.day()>=0 && e.day()<=day && e.kind()!=null && e.result()!=null),
                "Invalid public receipts");
            require(total("c"+f.id)==10 && total("p"+f.id)==(f.id==1?0:4),"Broken share register");
        }
        for(var entry:counters.entrySet()) {
            var d=deals.get(entry.getKey());
            var quote=entry.getValue();
            require(d!=null && !d.live() && invited.containsKey(d.id()) && quote.price()>0 && quote.price()<=1_000_000
                && quote.fee()>0 && quote.fee()<=1_000_000 && cash(lock(d.id()))==quote.cost(d),"Unfunded counteroffer");
        }
        for(var i:invited.entrySet()) {
            var d=deals.get(i.getKey());
            require(d!=null && d.kind()==Contracts.Kind.FORWARD && (firms.values().stream().anyMatch(f->f.key().equals(i.getValue())) ||
                i.getValue().matches("p[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) && !d.writer().equals(i.getValue()) && (!d.live() || d.holder().equals(i.getValue())),"Invalid invitation");
        }
        for(var market:List.of(resale,basis,lastSale)) for(var entry:market.entrySet()) {
            var claim=deals.get(entry.getKey());
            require(claim!=null && claim.live() && claim.debt() && entry.getValue()>0 && entry.getValue()<=1_000_000,
                    "Orphaned loan transfer");
        }
        shortSales.forEach((id,sale)->{
            var d=deals.get(id);
            require(d!=null && d.live() && d.kind()==Contracts.Kind.SHORT && sale.gross()>0 &&
                sale.commission()>=0 && sale.commission()<sale.gross() && sale.gross()<=d.units()*1_000_000,
                "Orphaned short sale");
        });
        for(var id:calls.keySet()) {
            var d=deals.get(id);
            require(d!=null && d.live() && (d.kind()==Contracts.Kind.FUTURE || d.kind()==Contracts.Kind.SHORT),"Invalid margin call");
        }
        for(var d:deals.values()) {
            String escrow=lock(d.id());
            require(!d.daily() || d.secured() && d.face()>=2 && d.opened()<=day &&
                    d.end()>d.opened() && d.end()-d.opened()<=120,"Invalid daily schedule");
            require(d.prepaid()==0 || d.live() && d.secured() && d.prepaid()>0 && d.prepaid()<d.face(),"Invalid principal receipt");
            if(d.kind()==Contracts.Kind.WRIT)
                require((CASH.equals(d.asset()) || Salvage.ore(d) || Expeditions.hunt(d)) && d.units()==1 && d.price()>=8 &&
                    d.price()<=1_000_000 && d.fee()>0 && d.fee()<=d.face()/4,"Invalid writ terms");
            long pledged=switch(d.kind()) {
                case PUT,SWAP,CREDIT,POLICY,CALAMITY,WRIT -> d.face();
                default -> 0L;
            };
            if(d.live()) pledged+=switch(d.kind()) {
                case FUTURE -> ceilDiv(d.face(),4L);
                case SWAP,SHORT,CREDIT,FORWARD -> d.face();
                default -> 0L;
            };
            require(cash(escrow)>=pledged,"Missing margin");
            switch(d.kind()) {
                case CALL,LOAN,MORTGAGE,CONVERTIBLE,FUTURE,FORWARD ->
                    require(get(escrow,d.asset())==d.units(),"Missing security");
                case SHORT -> require(d.live() || get(escrow,d.asset())==d.units(),"Missing loan stock");
                default -> { }
            }
        }
        for(var o:orders.values()) require(firms.containsKey(o.venue) && Banking.registrar(firms.get(o.venue)),"Order at closed desk");
        for(var o:orders.values()) require(get(lock(o.id),o.bid?CASH:o.asset)==
                (o.bid?multiplyExact(o.units,o.price):o.units),"Unfunded order");
        census();
    }
    Firm firm(int id) {
        require(firms.containsKey(id) && !firms.get(id).failed,"Charter closed or unknown");
        return firms.get(id);
    }
    Firm security(String asset) {
        require(asset.matches("[cp][1-9][0-9]{0,8}"),"Use c for common or p for preferred and the charter number");
        return firm(Integer.parseInt(asset.substring(1)));
    }
    long free(Firm f) {
        long debt=Contracts.due(this,f.key());
        return max(0,cash(f.key())-f.reserve-debt);
    }
    int found(String who,Trade kind,long price) {
        return found(who,kind,price,1);
    }
    int found(String who,Trade kind,long price,int counter) {
        require(kind!=Trade.HOARD && firms.size()<64,"Charter unavailable");
        Firm broker=firm(counter);
        require(Banking.registrar(broker) && !who.equals(CorporateControl.officer(this,broker)),"Use an independent bank, exchange or broker");
        pay(who,broker.key(),1);
        Contracts.income(this,broker.key(),1);
        Firm f=new Firm();
        f.kind=kind; f.id=serial(); f.director=who; f.newsDay=day;
        firms.put(f.id,f);
        change(f.key(),"c"+f.id,10);
        change(f.key(),"p"+f.id,4);
        send(f.key(),who,"c"+f.id,2);
        pay(who,f.key(),multiplyExact(2,price));
        long cost=addExact(multiplyExact(2,price),1);
        TradingDesk.flow(this,who,cost,0,0,0);
        performance.record(this,who,"c"+f.id,2,cost,0,0);
        print("c"+f.id,price,2,true);
        order(f.key(),"c"+f.id,false,8,price,counter);
        order(f.key(),"p"+f.id,false,4,addExact(price,1),counter);
        return f.id;
    }
    void print(String asset,long price,long units,boolean issue) {
        tape.add(new Print(day,asset,price,units,issue));
        history.trade(tape.getLast());
        if(tape.size()>256) tape.removeFirst();
    }
    Order best(String asset,boolean bid,String skip) {
        return best(asset,bid,skip,0);
    }
    private Order best(String asset,boolean bid,String skip,int venue) {
        return orders.values().stream().filter(o->o.asset.equals(asset) && o.bid==bid && !o.who.equals(skip)
                && (venue==0 || o.venue==venue))
                .min(Venues.priority(bid)).orElse(null);
    }
    void order(String who,String asset,boolean buy,long units,long limit) {
        order(who,asset,buy,units,limit,0);
    }
    void order(String who,String asset,boolean buy,long units,long limit,int venue) {
        int restAt=Venues.route(this,venue);
        Firm f=security(asset);
        require(units>0 && limit>0 && orders.size()<512,"Bad lot or book full");
        require(!buy || !who.equals(f.key()),"No treasury wash sales");
        Order opposite=best(asset,!buy,"",venue);
        if(opposite!=null && opposite.who.equals(who))
            require(buy?limit<opposite.price:limit>opposite.price,"Cancel your crossing order first");
        int id=serial();
        intelligence.submit(this,f,id,who);
        send(who,lock(id),buy?CASH:asset,buy?multiplyExact(units,limit):units);
        while(units>0) {
            Order m=best(asset,!buy,"",venue);
            if(m==null || (buy?m.price>limit:m.price<limit)) break;
            require(!who.equals(m.who),"No wash trades");
            long size=min(units,m.units);
            String buyer=buy?who:m.who, seller=buy?m.who:who;
            long fee=Venues.settle(this,m,seller,lock(buy?id:m.id),seller.equals(f.key()),size);
            send(lock(buy?m.id:id),buyer,asset,size);
            if(buy && limit>m.price) pay(lock(id),who,multiplyExact(size,limit-m.price));
            String fill=size+" "+asset+" @ "+m.price+" · desk #"+m.venue;
            entry(buyer,"Bought "+fill);
            entry(seller,"Sold "+fill+" · fee "+fee);
            TradingDesk.flow(this,buyer,multiplyExact(size,m.price),0,0,0);
            if(!seller.equals(f.key())) TradingDesk.flow(this,seller,0,multiplyExact(size,m.price)-fee,0,0);
            intelligence.fill(id);
            intelligence.fill(m.id);
            performance.exchange(this,asset,buyer,seller,size,multiplyExact(size,m.price),fee);
            print(asset,m.price,size,seller.equals(f.key()));
            orders.remove(m.id);
            if(size<m.units) orders.put(m.id,new Order(m.id,m.who,asset,m.bid,m.price,m.units-size,m.day,m.venue));
            units-=size;
        }
        if(units>0) orders.put(id,new Order(id,who,asset,buy,limit,units,day,restAt));
        if(asset.startsWith("c")) f.ballot.reconcile(this,f);
    }
    void cancel(String who,int id) {
        Order o=orders.get(id);
        require(o!=null && o.who.equals(who),"No such order of yours");
        release(lock(id),who);
        orders.remove(id);
        intelligence.cancel(id);
    }
    Map<String,Long> owners(String asset) {
        Map<String,Long> out=new TreeMap<>();
        for(String who:holdings.keySet()) {
            long n=get(who,asset);
            if(n==0) continue;
            String owner=who;
            if(who.startsWith("l")) {
                int id=Integer.parseInt(who.substring(1));
                owner=orders.containsKey(id)?orders.get(id).who:deals.get(id).writer();
            }
            out.merge(owner,n,Math::addExact);
        }
        return out;
    }
    long issued(String asset) {
        return total(asset)-owners(asset).getOrDefault("f"+asset.substring(1),0L);
    }
    void elect(String voter,Firm f,String candidate) {
        f.ballot.cast(this,f,voter,candidate,Ballot.Policy.CURRENT);
    }
    void dividend(Firm f) {
        long available=min(free(f),f.earnings()-f.paid);
        for(String key:List.of("p"+f.id,"c"+f.id)) {
            long n=issued(key);
            if(n<=0 || available<=0) continue;
            long each=min(available/n,key.startsWith("p")?1:Long.MAX_VALUE);
            if(each==0) break;
            for(var e:owners(key).entrySet()) if(!e.getKey().equals(f.key())) {
                long amount=each*e.getValue();
                pay(f.key(),e.getKey(),amount);
                entry(e.getKey(),key+" dividends +"+amount);
                TradingDesk.flow(this,e.getKey(),0,0,amount,0);
                performance.record(this,e.getKey(),key,0,0,0,amount);
                Contracts.income(this,e.getKey(),amount);
                available-=amount; f.paid+=amount;
            }
            history.distribute(key,day,each);
            f.report(News.DIVIDEND,day);
        }
    }
    public boolean hasEstate(String who) {
        return trustees.selected(who)!=0 || estates.owed(who) || invited.containsValue(who) || holdings.containsKey(who) || orders.values().stream().anyMatch(o->o.who.equals(who)) ||
                deals.values().stream().anyMatch(d->d.writer().equals(who)||d.holder().equals(who)) ||
                firms.values().stream().anyMatch(f->who.equals(f.director)) || projects.mandates.containsKey(who);
    }
    public void inherit(String dead,String heir) {
        require(!dead.equals(heir),"Self inheritance");
        trustees.execute(this,dead,heir);
        // If both sides pass to the same estate, unwind any funded counter first.
        for(var d:List.copyOf(deals.values())) {
            String buyer=invited.get(d.id());
            if(dead.equals(buyer) && heir.equals(d.writer()) || heir.equals(buyer) && dead.equals(d.writer()))
                Contracts.finish(this,d);
        }
        invited.replaceAll((id,buyer)->dead.equals(buyer)?heir:buyer);
        release(dead,heir);
        statements.remove(dead);
        remittances.revoke(dead);
        intelligence.inherit(dead,heir);
        estates.inherit(dead,heir);
        performance.retire(dead);
        flows.remove(dead); // the heir receives title, not the deceased’s trade history
        orders.replaceAll((i,o)->o.who.equals(dead)?new Order(i,heir,o.asset,o.bid,o.price,o.units,o.day,o.venue):o);
        resale.keySet().removeIf(i->deals.get(i).holder().equals(dead));
        deals.replaceAll((i,d)->d.inherit(dead,heir));
        for(var f:firms.values()) {
            if(dead.equals(f.director)) { CorporateControl.revoke(this,f); f.director=heir; }
            f.votes.remove(dead);
            f.votes.values().removeIf(dead::equals);
        }
        heirs.remove(dead);
        projects.mandates.remove(dead);
        revision=incrementExact(revision);
        audit();
    }
    /** Spot delivery. Only the authority owning the goods may supply these figures. */
    public long spot(String who,String good,long units,long value,long stores,long treasury,boolean buy) {
        houses.authorize(who,buy?"stock":"deliver");
        require(quotes.containsKey(good) && units>0 && units<=100 && value>0,"Unknown local lot");

        if(buy) require(stores>=units,"Insufficient stock");
        else require(treasury>=value,"Treasury cannot pay");
        long cost=buy?value:-value;
        addExact(treasury,cost);
        change(who,CASH,-cost);
        change(who,good,buy?units:-units);
        if(who.startsWith("f")) {
            Firm f=firm(Integer.parseInt(who.substring(1)));
            if(buy) {
                require(cash(who)>=f.reserve+Contracts.due(this,who),"Cash committed to wages and creditors");
                f.inputs=addExact(f.inputs,value);
            } else Contracts.income(this,who,value);
        }
        entry(who,(buy?"Bought ":"Delivered ")+units+" "+good+" for "+value);
        revision++;
        audit();
        return cost;
    }
    public String bulletin() { return Gazette.publish(this); }
    public String receipt(String who) {
        var assets=new StringJoiner(" · ");
        assets.add(amount(cash(who)));
        holdings.getOrDefault(who,Map.of()).forEach((asset,n)->{
            if(!asset.equals(CASH)) assets.add(n+" × "+asset);
        });
        return assets.toString();
    }
    public String warning(String instruction) {
        String[] a=instruction.split(" +");
        if(a[0].equals("manage")) a=Arrays.copyOfRange(a,2,a.length);
        return switch(a[0]) {
            case "buy" -> "Up to "+amount(multiplyExact(number(a[2]),number(a[3])))+" committed. Unfilled bids lock cash. Shares can lose all value.";
            case "sell" -> "Up to "+a[2]+" shares leave your free register. Unfilled lots stay locked until cancelled or expired.";
            case "found" -> "Two founder shares cost "+amount(multiplyExact(2,number(a[2])))+". Filing costs "+amount(1)+" at charter #"+(a.length==4?a[3]:"1")+". "+
                (InstitutionalOrders.input(Trade.valueOf(a[1].toUpperCase(Locale.ROOT))).isEmpty()?"":
                    "Competing shifts may pay up to two extra beads per lot. ")+DISCLOSURE;
            case "take","offer","forward" -> {
                Contracts.Deal d=deals.get(a[0].equals("take")?(int)number(a[1]):next-1);
                if(Salvage.ore(d)) yield Salvage.terms(d.face(),d.fee());
                if(Expeditions.hunt(d)) yield Expeditions.huntTerms(d);
                if(d.kind()==Contracts.Kind.WRIT) yield "Bounty "+amount(d.face())+" locked until day "+d.end()+". Venture pays "+amount(d.fee())+" on signing. Report a new restless dead resolution here. No prize after combat halves the award. Officer takes a quarter, prior kin claims a third on recovered heirlooms. No report, no award.";
                if(d.kind()==Contracts.Kind.CALAMITY && d.asset().equals(Perils.CARGO))
                    yield "Lock "+amount(d.face())+" until day "+d.end()+". If bought, earn "+amount(d.fee())+". First insured shipwreck from next dawn pays the town up to its cash invoice. Credit and routine losses excluded.";
                if(d.kind()==Contracts.Kind.CALAMITY) yield "Lock "+amount(d.face())+" until day "+d.end()+". If the town buys, earn "+amount(d.fee())+" and pay one bead per unit destroyed in the first flood, wildfire or tornado with losses. War and plague excluded.";
                if(d.kind()==Contracts.Kind.FUTURE) yield "Face "+amount(d.face())+" · initial margin "+amount(ceilDiv(d.face(),4L))+
                    " · fee "+amount(d.fee())+" · full payment on day "+d.end()+". A missed call closes the lot at the local fixing.";
                if(d.kind()==Contracts.Kind.SHORT) yield "Loan of "+d.units()+" "+d.asset()+" · fee "+amount(d.fee())+
                    " · collateral "+amount(d.face())+". Meet margin by next dawn or face recall. Return shares by day "+d.end()+".";
                yield "Face "+amount(d.face())+" · due day "+d.end()+" · "+(d.debt()?
                    "Repayment "+amount(addExact(d.face(),d.fee()))+" subject to default. Any pledged assets can be seized.":
                    "Fee "+amount(d.fee())+" paid on signing by the taker. Collateral stays locked. Rights expire at dawn.");
            }
            case "stock","deliver" -> "Final delivery against the signed town quote.";
            case "trustee" -> Trustees.TERMS;
            case "revoke" -> "Cancel the appointment. The bead returns now. On succession orders and liabilities pass together.";
            case "will" -> "Local Ledger money, vault assets, shop rights and debts pass together when this sleeper leaves the register. A serving trustee cancels unsigned instructions.";
            case "hearing" -> "File both accounts. One bead to the registrar. A sixth of the award goes to the family claim. Final.";
            case "file" -> "Release the award and publish the outcome. The venture keeps only the balance after wages, restitution and its signing fee.";
            case "sponsor" -> "Seven days at "+a[1]+". Pay the town four beads and the keeper two now. Earn one per twenty in receipts. A change of keeper suspends commissions. No refund if the shop closes.";
            case "subscribe" -> "One local public works loan up to this limit. Seven days at 5% rounded up. The town may default. Cash stays available. Use unsubscribe now before funding to revoke.";
            case "unsubscribe" -> "Cancel the standing instruction. Signed debt stays in force.";
            case "dispatch" -> Intelligence.TERMS;
            case "buyground" -> "Pay "+amount(number(a[1]))+" for the remaining lease. "+MarketGround.TERMS;
            case "listground" -> "Allow a buyer to take the remaining lease for "+amount(number(a[1]))+", including all future rent.";
            case "unlistground" -> "Withdraw the unfilled sale. The lease remains yours.";
            case "receiver" -> "Purchase loose goods from a closed charter. Payment is final. Depositors rank ahead of bonds.";
            case "rumour" -> "Two beads to print. Misstating the ore fixing risks another six at audit.";
            case "staff" -> DeskStaff.Role.valueOf(a[1].toUpperCase(Locale.ROOT)).review(number(a[2]),addExact(day,7));
            case "unstaff" -> "Withdraw the unused assignment at no cost. Completed trades and wages stand.";
            case "evening" -> "One extra shift within seven days, up to "+amount(number(a[1]))+" total. Hire a free worker, rent a workshop for one and buy one input. Needs a staffed day shift and a profitable local bid. No charge until filled.";
            case "unhire" -> "Withdraw the pending evening request. No charge.";
            case "expand" -> Improvements.terms(firm((int)number(a[1])));
            case "halt" -> "Cancel before construction. Return the entire building fund to the charter.";
            case "merge" -> "The subsidiary closes permanently. Its assets pass to the parent.";
            case "relief" -> "A permanent gift to the town treasury.";
            case "purchase" -> {
                var d=deals.get((int)number(a[1]));
                yield "Cost "+amount(basis.get(d.id()))+" · promised "+amount((d.face()+d.fee()))+" on day "+d.end()+
                    ". The debt may default. A resale does not pay the borrower twice.";
            }
            case "list" -> "A buyer keeps the claim and collateral rights. Your proceeds arrive only on sale.";
            case "branch" -> "Authorize one external bond up to "+amount(number(a[1]))+", subject to the branch reserve. One to fourteen days. Delivery, road closures and default can delay or prevent recovery. No fixed yield.";
            case "recall" -> "Revoke the unfilled branch instruction. A signed advance remains due.";
            case "redeem" -> "Withdraw principal now. Forfeit all promised interest. A cash shortage can prevent withdrawal.";
            case "instalment" -> "Reduce principal now. Interest stays fixed. Pledged shares remain locked until final payment.";
            case "repay" -> "Settle the outstanding principal and all promised interest early. The pledge returns now.";
            case "counter" -> "The branch holds the revised price and fee in full until accepted, withdrawn or expired.";
            case "agree" -> "Accept the funded price. Receive the fee now and the balance on physical delivery.";
            case "refuse" -> "Decline this private forward. Goods and any counter payment return to their owners.";
            case "decline","retract" -> "Refund the proposed price and fee. The original offer stays open.";
            case "assign" -> "The recipient acquires the repayment claim for no consideration.";
            case "dividend" -> "Preferred holders are paid first. Only uncommitted realised gains can leave.";
            default -> "Only the displayed instruction will be signed. It expires in 30 seconds.";
        };
    }
    public List<String> page(String who) { return Gazette.page(this,who); }

    public boolean manages(String who,int id) {
        Firm f=firms.get(id);
        if(f==null || f.failed || id==1) return false;
        return who.equals(f.director) || who.equals(CorporateControl.officer(this,f));
    }

    /** A draft may be discarded after any error. The caller supplies the authentic Ledger balance. */
    public long act(String who,long balance,long expected,String request) {
        return act(who,balance,expected,request,null);
    }
    /** Only the server may resolve a voluntary desk number to a local character. */
    public long act(String who,long balance,long expected,String request,UUID recipient) {
        require(revision==expected,"The book changed. Read it again");
        long before=addExact(census(),balance);
        String[] a=request.toLowerCase(Locale.ROOT).strip().split(" +");
        require(request.length()<=160 && a.length>=2,"Read the prospectus first");
        String op=a[0];
        houses.authorize(who,op);
        if(op.equals("trustee")) {
            require(a.length==2,"Choose a bank");
            trustees.appoint(this,who,(int)number(a[1]));
        } else if(op.equals("revoke")) {
            require(a.length==2 && a[1].equals("trustee"),"Choose an appointment");
            trustees.revoke(this,who);
        } else if(op.equals("will")) {
            require(a.length==2 && a[1].matches("p[0-9a-f-]{36}") && !who.equals(a[1]),"Name another sleeper");
            heirs.put(who,a[1]);
        } else if(op.equals("deposit") || op.equals("withdraw")) {
            require(a.length==2,"Give one amount");
            long n=number(a[1])*(op.equals("deposit")?1:-1);
            balance=subtractExact(balance,n);
            require(balance>=0,"Insufficient town Ledger balance");
            change(who,CASH,n);
        } else {
            String actor=who;
            if(op.equals("manage")) {
                Firm f=firm((int)number(a[1]));
                require(manages(who,f.id) && a.length>=4,"Director only");
                actor=f.key();
                a=Arrays.copyOfRange(a,2,a.length);
                op=a[0];
                require(Set.of("elect","buy","sell","offer","forward","invite","take","exercise","cancel","close","assign","margin","return","cover","short","list","unlist","purchase","sponsor","counter","agree","retract","decline","refuse","repay","instalment","redeem","claim","evening","unhire","staff","unstaff","recruit","bridge","branch","recall","dispatch","receiver","buyground","listground","unlistground").contains(op),"Outside the charter");
            }
            if(!Set.of("found","buy","sell","offer","forward","invite","exercise","margin","list","assign","merge","elect","counter","instalment","receiver","staff").contains(op))
                require(a.length==2,"Unexpected terms. Read /finance help");
            switch(op) {
                case "staff","unstaff" -> {
                    require(!actor.equals(who),"Select the employing institution first");
                    Firm desk=firm(Integer.parseInt(actor.substring(1)));
                    if(op.equals("staff")) {
                        require(a.length==3,"Choose a role and total spending limit");
                        DeskStaff.mandate(this,desk,DeskStaff.Role.valueOf(a[1].toUpperCase(Locale.ROOT)),number(a[2]));
                    } else {
                        require(a[1].equals("now"),"Choose Withdraw Request");
                        DeskStaff.mandate(this,desk,null,0);
                    }
                }
                case "evening","unhire" -> {
                    require(actor.startsWith("f"),"Use the managed workshop or factory");
                    if(op.equals("unhire")) require(a[1].equals("now"),"Choose Cancel Evening Hire");
                    RoomHire.mandate(this,firm(Integer.parseInt(actor.substring(1))),op.equals("evening")?number(a[1]):0);
                }
                case "found" -> { require(a.length==3 || a.length==4,"found type price [registrar]");
                    found(actor,Trade.valueOf(a[1].toUpperCase(Locale.ROOT)),number(a[2]),a.length==4?(int)number(a[3]):1); }
                case "buy","sell" -> {
                    require(a.length==4 || a.length==5,"buy/sell cN quantity price [desk]");
                    int venue=a.length==4 || a[4].equals("best")?0:(int)number(a[4]);
                    order(actor,a[1],op.equals("buy"),number(a[2]),number(a[3]),venue);
                }
                case "recruit" -> {
                    require(!actor.equals(who) && a[1].equals("now"),"Select the hiring employer first");
                    Recruitment.advertise(this,firm(Integer.parseInt(actor.substring(1))));
                }
                case "bridge" -> {
                    require(!actor.equals(who) && a[1].equals("now"),"Select the borrowing bank first");
                    Refinancing.issue(this,firm(Integer.parseInt(actor.substring(1))));
                }
                case "branch","recall" -> {
                    require(!actor.equals(who),"Select the lending bank first");
                    if(op.equals("recall")) require(a[1].equals("now"),"Choose recall now");
                    branches.mandate(this,firm(Integer.parseInt(actor.substring(1))),op.equals("branch")?number(a[1]):0);
                }
                case "file","hearing" -> writs.file(this,who,(int)number(a[1]),op.equals("hearing"));
                case "sponsor" -> {
                    require(!actor.equals(who),"Use manage charter-number sponsor counter");
                    shops.sign(this,firm(Integer.parseInt(actor.substring(1))),a[1]);
                }
                case "subscribe" -> projects.authorize(this,actor,number(a[1]));
                case "unsubscribe" -> { require(a[1].equals("now"),"unsubscribe now"); projects.authorize(this,actor,0); }
                case "buyground" -> ground.buy(this,actor,number(a[1]));
                case "listground" -> ground.list(this,actor,number(a[1]));
                case "unlistground" -> {
                    require(a[1].equals("now"),"Choose the active sale");
                    ground.list(this,actor,0);
                }
                case "receiver" -> {
                    require(a.length==4,"Select the estate, goods and quantity");
                    ReceiverSales.buy(this,actor,(int)number(a[1]),a[2],number(a[3]));
                }
                case "dispatch" -> {
                    require(a[1].equals("sealed"),"Choose a sealed dispatch");
                    intelligence.subscribe(this,actor);
                }
                case "rumour" -> dispatches.rumour(this,actor,number(a[1]));
                case "relief" -> {
                    long amount=number(a[1]);
                    pay(actor,TOWN,amount);
                }
                case "cancel" -> cancel(actor,(int)number(a[1]));
                case "elect" -> {
                    Firm f=firm((int)number(a[1]));
                    f.ballot.sign(this,f,actor,a);
                }
                case "dividend","retain","expand","halt","merge" -> {
                    Firm f=firm((int)number(a[1]));
                    require(manages(actor,f.id),"Director only");
                    if(op.equals("retain")) f.retain=true;
                    if(op.equals("dividend")) { f.retain=false; dividend(f); }
                    if(op.equals("expand")) Improvements.request(this,f);
                    if(op.equals("halt")) {
                        require(f.work!=null,"No pending build");
                        Improvements.cancel(this,f);
                    }
                    if(op.equals("merge")) {
                        require(a.length==3,"merge parent subsidiary");
                        Contracts.merge(this,f,firm((int)number(a[2])));
                    }
                }
                case "invite" -> {
                    require(recipient!=null && a.length==7 && number(a[1])<=999 && !who.equals("p"+recipient),
                        "Choose a different open desk here");
                    Contracts.offer(this,actor,Contracts.Kind.FORWARD,a[2],number(a[3]),number(a[4]),number(a[5]),number(a[6]));
                    invited.put(next-1,"p"+recipient);
                    Contracts.dueNotice(this,deals.get(next-1),"private offer · review before signing");
                }
                default -> Contracts.command(this,actor,a);
            }
            if(actor.startsWith("f")) {
                Firm f=firm(Integer.parseInt(actor.substring(1)));
                require(cash(actor)>=f.reserve,"Operating reserve");
                if(op.equals("dispatch")||op.equals("buy")||op.equals("purchase")||op.equals("counter")||op.equals("repay")||op.equals("instalment")) require(cash(actor)-f.reserve>=Contracts.due(this,actor),"Cash committed to creditors");
            }
        }
        audit();
        require(addExact(census(),balance)==before,"Unbalanced settlement");
        revision=incrementExact(revision);
        return balance;
    }
}
