package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.finance.Exchange;
import com.cybersicilian.exile_commons.finance.PostalNetwork;
import com.cybersicilian.exile_commons.finance.TradingDesk;
import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;
import com.cybersicilian.exile_commons.finance.MarketDay;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Workforce;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperRegister;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import com.cybersicilian.exile.rules.names.TownVoice;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The active character signs at the local counter. Never accept a principal or town from chat. */
final class CountingHouse {
    record Signature(UUID token,UUID town,long revision,long balance,String order,String result,int deadline) {}
    private static final Map<ServerPlayer,Signature> pending=new WeakHashMap<>();
    // Preview and signature both consume the previous receipt. On refusal it
    // must not become valid again when a checkpoint finishes.
    static Signature beginOrder(ServerPlayer p) {
        Signature sig=pending.remove(p);
        EconomyLink.financeAccess().requireSettlement();
        return sig;
    }
    private static final String PREFIX="/finance ";
    private static String key(UUID id) { return "p"+id; }
    static boolean local() {
        return EconomyLink.financeAccess().writable();
    }
    static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("finance")
            .executes(c->use(c.getSource().getPlayerOrException(),""))
            .then(Commands.argument("instruction",StringArgumentType.greedyString()).executes(c->
                use(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"instruction")))));
    }
    private static void action(ServerPlayer p,String label,String instruction,boolean submit) {
        p.sendSystemMessage(Component.literal(label).withStyle(s->s.withUnderlined(true).withColor(0xF3CC78)
                .withClickEvent(new ClickEvent(submit?ClickEvent.Action.RUN_COMMAND:ClickEvent.Action.SUGGEST_COMMAND,PREFIX+instruction))));
    }
    static void open(ServerPlayer p) { use(p,"desk"); }
    static void open(ServerPlayer player,UUID speaker) { use(player,"desk",null,speaker); }
    static boolean propose(ServerPlayer player,SettlementData.Town town,com.cybersicilian.exile_commons.town.Townsperson keeper) {
        pending.remove(player);
        try {
            EconomyLink.financeAccess().requireSettlement();
            var data=SettlementData.get(player.server);
            Exchange.require(data.townAt(player.serverLevel(),player.blockPosition()).orElse(null)==town,"Visit the keeper’s town");
            data.flushFinance();
            town.finance.requireTradingDay(player.server.overworld().getDayTime()/24_000L,EconomyLink.financeBusy());
            var offer=ShopOffer.open(player,town,keeper);
            var actor=offer.terms().customer();
            var w=new DeskNet.Window(actor,town.settlement.id);
            w.purchase=offer;
            long balance=data.balance(town,actor);
            UUID token=UUID.randomUUID();
            var sig=new Signature(token,w.town,town.finance.revision,balance,"shopright",w.token,player.server.getTickCount()+600);
            String name=ShopOffer.name(player,keeper);
            if(!statement(player,w,town.finance,town.settlement.name,balance,offer.terms().review(name),token.toString())) return false;
            pending.put(player,sig);
            return true;
        } catch(IllegalArgumentException|ArithmeticException ex) {
            player.displayClientMessage(Component.literal("Unsigned · "+ex.getMessage()),true);
            return false;
        }
    }
    static void dismiss(ServerPlayer p) { pending.remove(p); }
    private static int use(ServerPlayer p,String input) { return use(p,input,null); }
    private static UUID office(ServerPlayer p) {
        return HouseOffice.mandate(com.cybersicilian.exile_core.company.Fellows.house(p).orElse(null),Characters.id(p));
    }
    private static boolean statement(ServerPlayer p,DeskNet.Window w,Exchange b,String town,long balance,String msg,String receipt) {
        var roster=SleeperRegister.get(p.server).find(p.getUUID());
        List<String> heirs=roster==null?List.of():roster.sleepers().stream().filter(s->s.created()&&!w.character.equals(s.id()))
            .map(s->s.name()).limit(64).toList();
        UUID office=office(p);
        Exchange.require(w.house==null || w.house.equals(office),"House office expired. Reopen the Ledger");
        String principal=w.house==null?key(w.character):com.cybersicilian.exile_commons.finance.HouseBooks.key(w.house);
        var access=EconomyLink.financeAccess();
        if(!access.writable()) w.stop();
        var visit=w.account==0 && w.house==null?ShopOffer.visit(p,w,b):TradingDesk.Visit.NONE;
        var view=TradingDesk.view(b,principal,w.account,town,balance,heirs,w.receiving,office!=null,access.notice,visit);
        return DeskNet.send(p,w,b,view,msg,receipt);
    }
    static int use(ServerPlayer p,String input,DeskNet.Window w) {
        return use(p,input,w,null);
    }
    private static int use(ServerPlayer p,String input,DeskNet.Window w,UUID speaker) {
        try {
            Exchange.require(!p.isSpectator() && p.isAlive() && Characters.created(p),"Choose a living character first");
            var data=SettlementData.get(p.server);
            var t=data.townAt(p.serverLevel(),p.blockPosition()).orElseThrow(()->new IllegalArgumentException("Visit a town first"));
            UUID id=Characters.id(p);
            var access=EconomyLink.financeAccess();
            if(access.writable()) data.flushFinance();
            else {
                pending.remove(p);
                if(w!=null) w.stop();
            }
            Exchange book=t.finance;
            if(w!=null) {
                if(!input.startsWith("sign ")) w.purchase=null;
                Exchange.require(w.valid(id,t.settlement.id,p.server.getTickCount()),"Window expired. Reopen the local Ledger.");
                if(input.equals("desk house") || input.equals("desk personal")) {
                    UUID next=office(p);
                    boolean shared=input.equals("desk house");
                    Exchange.require(!shared || next!=null,"Only a house leader or officer may open this purse");
                    pending.remove(p);
                    w.stop();
                    w.account=0;
                    w.house=shared?next:null;
                    statement(p,w,book,t.settlement.name,data.balance(t,shared?next:id),shared?"House Equity · Cash and Shares":"Personal Account","");
                    return 1;
                }
                Exchange.require(w.house==null || w.house.equals(office(p)),"House office expired. Return to Personal");
            }
            UUID owner=w==null || w.house==null?id:w.house;
            String who=w==null || w.house==null?key(id):com.cybersicilian.exile_commons.finance.HouseBooks.key(owner);
            long balance=data.balance(t,owner);
            if(w==null && input.equals("desk")) {
                pending.remove(p);
                var opening=new DeskNet.Window(id,t.settlement.id);
                if(speaker!=null && t.settlement.person(speaker).isPresent()) opening.speaker=speaker;
                if(statement(p,opening,book,t.settlement.name,balance,"","")) return 1;
                input="";
            }
            if(w!=null) {
                if(input.equals("receive on") || input.equals("receive off")) {
                    Exchange.require(w.account==0 && w.house==null,"Use your personal account");
                    pending.remove(p);
                    w.stop();
                    if(input.endsWith(" on")) {
                        access.requireSettlement();
                        w.offerNumber();
                    }
                    statement(p,w,book,t.settlement.name,balance,"","");
                    return 1;
                }
                if(input.startsWith("view ")) {
                    int account=Integer.parseInt(input.substring(5));
                    Exchange.require(account==0 || book.manages(who,account),"Director only");
                    pending.remove(p);
                    if(account!=0) w.stop();
                    w.account=account;
                    statement(p,w,book,t.settlement.name,balance,"","");
                    return 1;
                }
                Exchange.require(input.equals(input.strip()) && !input.isBlank() && !input.startsWith("page ") && !input.equals("help")
                        && !input.startsWith("manage ") && (w.account==0 || book.manages(who,w.account)),"Reopen your account");
                Exchange.require(w.revision==book.revision,"Book changed. Refresh and review again.");
                if(w.account>0 && !input.startsWith("sign ")) input="manage "+w.account+" "+input;
            }
            if(input.isBlank() || input.startsWith("page ")) {
                int page=input.isBlank()?1:Integer.parseInt(input.substring(5));
                var rows=book.page(who);
                int pages=Math.ceilDiv(rows.size(),9);
                Exchange.require(page>0 && page<=pages,"Choose a page between 1 and "+pages);
                p.sendSystemMessage(Component.literal("Town Ledger "+balance+" · day "+Math.max(0,book.day)));
                rows.stream().skip((page-1)*9L).limit(9).forEach(line->p.sendSystemMessage(Component.literal(line)));
                if(page>1) action(p,"← Previous Page","page "+(page-1),true);
                if(page<pages) action(p,"Next Page → "+(page+1)+" / "+pages,"page "+(page+1),true);
                action(p,"Stocks, Options and Contracts","desk",true);
                if(!access.writable()) {
                    p.sendSystemMessage(Component.literal(access.notice));
                    return 1;
                }
                action(p,"↓ Deposit","deposit 10",false);
                action(p,"↑ Withdraw","withdraw 10",false);
                action(p,"⚒ Charter an Expedition","found venture 2",false);
                action(p,"⇄ Place a Bid","buy c2 1 2",false);
                action(p,"↑ Offer Shares","sell c2 1 3",false);
                action(p,"⚒ Fund Public Works","subscribe 10",false);
                action(p,"⚑ File Expedition Proof","file ",false);
                action(p,"✎ Take a Deed","take ",false);
                action(p,"§ Terms and Instructions","help",true);
                return 1;
            }
            if(input.equals("help")) {
                for(String s:List.of("found shop 2","buy c2 1 2","sell p2 1 3","cancel 3","elect 2","dividend 2",
                        "retain 2","expand 2","merge 2 3","relief 10","subscribe 10","unsubscribe now","rumour 9","stock grain 1","deliver grain 1","offer call c2 1 4 1 7","offer calamity beads 1 8 1 7","offer writ beads 1 12 1 14","manage 2 take 5","file 5",
                        "list 5 8","unlist 5","purchase 5","forward 2 ore 1 4 1 7","counter 5 3 1","agree 5","retract 5","decline 5","repay 5","take 5","close 5","exercise 5","margin 5 2","return 5","assign 5 2","manage 2 offer bond beads 1 8 1 6","manage 2 sponsor smelter","will "))
                    action(p,s,s,false);
                p.sendSystemMessage(Component.literal("Charters "+Arrays.toString(Exchange.Trade.values())+
                    " · 2 founder shares plus 1 bead fee. c votes, p has dividend priority.\n"+
                    "Deeds · kind, asset, units, unit price, total fee, days. Calls lock shares, puts lock strike. "+
                    "Forwards lock full price. Private forwards name a charter first. Futures lock a quarter and call for more by next dawn. Swap caps both sides at face. Loan / mortgage pledge shares. "+
                    "Short requires margin. Bond / convertible pay face plus fee. Savings can default. "+
                    "Policy covers expeditions, except disputed toll claims below a quarter premium. Credit names a beneficiary on exercise."));
                return 1;
            }
            Signature sig=beginOrder(p);
            boolean signing=input.startsWith("sign ");
            if(signing) {
                Exchange.require(sig!=null && input.equals("sign "+sig.token) && sig.deadline>=p.server.getTickCount()
                    && sig.town.equals(t.settlement.id) && sig.revision==book.revision && sig.balance==balance,"Receipt expired. Preview again");
                if(sig.order.equals("shopright")) {
                    Exchange.require(w!=null && w.account==0 && w.house==null && w.purchase!=null &&
                        sig.result.equals(w.token),"Reopen the offer with the keeper");
                    book.requireTradingDay(p.server.overworld().getDayTime()/24_000L,EconomyLink.financeBusy());
                    var offer=w.purchase;
                    w.purchase=null;
                    offer.buy(p,t);
                    data.setDirty();
                    statement(p,w,t.finance,t.settlement.name,balance,"Paid "+amount(offer.terms().price())+" · shop right acquired","");
                    return 1;
                }
                input=sig.order;
            }
            var draft=book.tradingDraft(p.server.overworld().getDayTime()/24_000L,EconomyLink.financeBusy());
            String order=input.strip().toLowerCase(Locale.ROOT).replaceAll(" +"," ");
            book.ground.validate(book,order,()->Settlement.SHUT.test(t.settlement)?null:MarketSurvey.square(t.districts));
            if(order.startsWith("will ")) {
                String name=order.substring(5);
                var roster=SleeperRegister.get(p.server).find(p.getUUID());
                Exchange.require(roster!=null,"No register");
                var matches=roster.sleepers().stream().filter(s->s.created()&&s.name().equalsIgnoreCase(name)).toList();
                Exchange.require(matches.size()==1,"Name one other sleeper on your register");
                order="will "+key(matches.getFirst().id());
            }
            DeskNet.Window recipient=null;
            if(order.matches("(manage [0-9]+ )?invite .*")) {
                Exchange.require(w!=null && w.house==null,"Use Personal Forward at the local counter");
                var args=order.split(" ");
                int ticket=Integer.parseInt(args[order.startsWith("manage ")?3:1]);
                Exchange.require(ticket>0 && ticket<=999,"Choose a visiting desk number");
                recipient=DeskNet.destination(p,w,ticket);
            }
            String good=null,spotActor=who,spotOrder=order;
            if(order.matches("manage [0-9]+ (stock|deliver) .*")) {
                var parts=order.split(" ",3);
                int issuer=Integer.parseInt(parts[1]);
                Exchange.require(book.manages(who,issuer),"Director only");
                spotActor="f"+issuer;
                spotOrder=parts[2];
            }
            long delta=0,cost=0,after=balance;
            var market=t.settlement.market;
            if(spotOrder.startsWith("stock ")||spotOrder.startsWith("deliver ")) {
                String[] parts=spotOrder.split(" +");
                Exchange.require(parts.length==3,"Try stock grain 1");
                good=parts[1];
                var commodity=DailyTick.goods.get(good).orElseThrow(()->new IllegalArgumentException("No local quote"));
                long qty=Long.parseLong(parts[2]);
                delta=spotOrder.startsWith("stock ")?-qty:qty;
                Exchange.require(qty>0 && qty<=100,"Choose 1 to 100 units");
                var trial=new Market(market.treasury());
                trial.setRingFactor(market.ringFactor());
                trial.setStock(good,market.stock(good));
                double target=t.settlement.target(commodity);
                Market.Trade lot=delta<0?trial.buyFromTown(commodity,(int)qty,target,1,book.cash(spotActor)):
                        trial.sellToTown(commodity,(int)qty,target,1);
                Exchange.require(lot.units()==qty && (delta>0 || trial.stock(good)>=t.settlement.keep(commodity)),
                        "Not enough unreserved stock or cash");
                cost=draft.spot(spotActor,good,qty,lot.coins(),(long)market.stock(good),market.treasury(),delta<0);
            } else after=draft.act(who,balance,book.revision,order,recipient==null?null:recipient.character);
            if(!book.writs.carries(who) && draft.writs.carries(who))
                for(var other:data.towns()) Exchange.require(other==t || !other.finance.writs.carries(who),
                        "Report your other expedition first");
            String title=TradingDesk.summary(order.startsWith("will ")?input:order);
            String result="Ledger "+amount(balance)+" → "+amount(after)+" · free vault "+book.receipt(spotActor)+" → "+draft.receipt(spotActor);
            String seal=who+"|"+order+"|"+result+"|"+cost+"|"+draft.day+
                (recipient==null?"":"|"+recipient.character+"|"+recipient.invitation);
            if(!signing) {
                UUID nonce=UUID.randomUUID();
                pending.put(p,new Signature(nonce,t.settlement.id,book.revision,balance,input,seal,p.server.getTickCount()+600));
                if(w!=null) {
                    statement(p,w,book,t.settlement.name,balance,TradingDesk.review(book,draft,who,
                        order.startsWith("will ")?input:order,balance,after),nonce.toString());
                    return 1;
                }
                p.sendSystemMessage(Component.literal(title+"\n"+result+"\n"+draft.warning(order)));
                var original=new HashSet<>(book.page(who));
                for(String line:draft.page(who)) if(!original.contains(line)) p.sendSystemMessage(Component.literal(line));
                action(p,"✎ Sign Within 30 Seconds","sign "+nonce,true);
                return 1;
            }
            Exchange.require(sig.result.equals(seal),"Quote changed. Preview again");
            EconomyLink.financeAccess().requireSettlement();
            if(good!=null) {
                market.addTreasury(cost);
                FinanceStock.apply(t.shelves,market,Map.of(good,delta));
            }
            if(after!=balance) t.accounts.put(owner,after);
            t.finance=draft;
            if(recipient!=null) recipient.stop();
            data.setDirty();
            if(w!=null) {
                if(w.account!=0 && !draft.manages(who,w.account)) w.account=0;
                statement(p,w,draft,t.settlement.name,after,"Sealed · "+title,"");
            } else p.sendSystemMessage(Component.literal("Sealed · "+result));
            return 1;
        } catch(IllegalArgumentException|ArithmeticException ex) {
            if(w!=null) {
                pending.remove(p);
                DeskNet.reject(p,w,"Unsigned · "+ex.getMessage());
                return 0;
            }
            p.sendSystemMessage(Component.literal("Unsigned · "+ex.getMessage()+" · /finance help"));
            return 0;
        }
    }

    static void retail(SettlementData.Town t,UUID keeper,long gross) {
        String who="n"+keeper;
        if(!local() || !t.finance.shops.hasKeeper(who)) return;
        var market=t.settlement.market;
        var draft=t.finance.draft();
        long share=draft.shops.sale(draft,who,gross,market.treasury());
        if(draft.revision==t.finance.revision) return;
        market.addTreasury(-share);
        t.finance=draft;
    }

    private static boolean open(Settlement from,Settlement to) {
        return TownTrade.law().terms(TownTrade.stall(from),TownTrade.stall(to)).open();
    }

    private static void correspondents(SettlementData data,long day,PostalNetwork post) {
        List<SettlementData.Town> towns=new ArrayList<>();
        data.towns().forEach(towns::add);
        towns.sort(Comparator.comparing(t->t.settlement.id));
        for(var from:towns) {
            var s=from.settlement;
            if(from.finance.day!=day || Settlement.SHUT.test(s)) continue;
            var links=TownLinks.linksOf(data,s.id);
            links.sort(Comparator.comparingInt((com.cybersicilian.exile_commons.town.Transport.Link l)->l.length)
                .thenComparing(l->l.a).thenComparing(l->l.b));
            for(var link:links) {
                if(!link.inRange()) continue;
                var other=data.town(link.a.equals(s.id)?link.b:link.a).orElse(null);
                if(other==null || other.finance.day!=day || Settlement.SHUT.test(other.settlement) ||
                    !open(s,other.settlement) || !open(other.settlement,s)) continue;
                try {
                    var pair=com.cybersicilian.exile_commons.finance.Correspondents.clear(s.id,from.finance,
                            other.settlement.id,other.finance,true);
                    if(pair!=null) {
                        from.finance=pair.source();
                        other.finance=pair.destination();
                        data.setDirty();
                    }
                    UUID destination=other.settlement.id;
                    int travel=Math.max(1,Math.ceilDiv(link.length,Math.max(1,(int)link.built.cargoPerDay*4)));
                    post.connect(s.id,destination,travel);
                } catch(IllegalArgumentException | ArithmeticException ex) {
                    ExileCommons.LOG.warn("Correspondent transfer refused on day {}: {}",day,ex.getMessage());
                }
            }
        }
        Map<UUID,Exchange> books=new TreeMap<>();
        for(var t:towns) if(t.finance.day==day && !Settlement.SHUT.test(t.settlement))
            books.put(t.settlement.id,t.finance);
        try {
            var debits=post.close(books,day);
            // All purse deductions and seals have already been checked. Publish
            // together on the server thread in the same settlement save.
            for(var t:towns) {
                t.finance=books.getOrDefault(t.settlement.id,t.finance);
                for(var p:t.settlement.people) p.purse-=debits.getOrDefault("n"+p.id,0L);
            }
        } catch(IllegalArgumentException | ArithmeticException ex) {
            ExileCommons.LOG.warn("Household post refused on day {}: {}",day,ex.getMessage());
        }
    }
    /** Freeze ambiguous home addresses before either town employs the
     * worker. A partially copied move may not earn two shifts or route mail. */
    static Set<UUID> duplicateResidents(Iterable<SettlementData.Town> towns) {
        Set<UUID> seen=new HashSet<>(),duplicate=new HashSet<>();
        for(var town:towns) for(var p:town.settlement.people)
            if(!seen.add(p.id)) duplicate.add(p.id);
        return duplicate;
    }

    static boolean dawn(MinecraftServer server,SettlementData data,long day) {
        return dawn(server,data,day,Map.of(),List.of());
    }
    static boolean dawn(MinecraftServer server,SettlementData data,long day,Map<UUID,Map<String,Double>> crops,
                        List<TownTrade.Shipment> freight) {
        // Guard the freight-aware entry itself. A partial close would still settle
        // contracts and estates even with all outside purses set to zero.
        if(!local()) return false;
        boolean changed=data.flushFinance();
        boolean pendingDay=false;
        for(var town:data.towns()) if(town.finance.day<day) { pendingDay=true; break; }
        if(!pendingDay) return changed;
        var post=new PostalNetwork();
        var duplicates=duplicateResidents(data.towns());
        duplicates.forEach(post::ambiguous);
        Map<UUID,List<TownTrade.Shipment>> arrivals=new HashMap<>();
        for(var load:freight) arrivals.computeIfAbsent(load.to(),id->new ArrayList<>()).add(load);
        // Freeze all origins at the previous close so iteration order cannot create instant news.
        Map<UUID,Exchange> prior=new HashMap<>();
        data.towns().forEach(t->prior.put(t.settlement.id,t.finance));
        for(var t:data.towns()) {
            if(t.finance.day>=day) continue;
            try {
                var s=t.settlement;
                var b=t.finance.draft();
                b.houses.reconcile(b,id->com.cybersicilian.exile_core.company.CompanyRegister.get(server).all().get(id)
                    .filter(g->g.kind()==com.cybersicilian.exile.rules.company.Company.Kind.HOUSE).isPresent());
                var transfers=new TreeMap<UUID,UUID>();
                if(!b.heirs.isEmpty()) {
                    var registry=SleeperRegister.get(server);
                    for(var e:new TreeMap<>(b.heirs).entrySet()) {
                        UUID owner=UUID.fromString(e.getKey().substring(1)),heir=UUID.fromString(e.getValue().substring(1));
                        if(registry.sleeper(owner).isEmpty() && registry.sleeper(heir).isPresent()) {
                            b.inherit(e.getKey(),e.getValue());
                            transfers.put(owner,heir);
                        }
                    }
                }
                var bequests=CounterEscrow.retirement(EconomyLink.financeAccess(),t,transfers);
                MarketDay m=new MarketDay(b);
                m.local=true;
                m.square=MarketSurvey.square(t.districts);
                m.crownSeat=TownTrade.law().crownSeat(s.id);
                m.harvest=crops.getOrDefault(s.id,Map.of());
                for(var load:arrivals.getOrDefault(s.id,List.of())) {
                    m.freight(load.commodity(),load.units(),load.received());
                    if(load.sea()) m.invoice(load.paid(),load.owed(),load.wrecked());
                }
                m.leanCrop=s.yieldOf(DailyTick.goods,"produce")<0.75;
                m.mill=s.features.contains("mill");
                m.workshops=s.rooms.getOrDefault(com.cybersicilian.exile_commons.room.RoomType.WORKSHOP,0);
                m.shrine=s.rooms.entrySet().stream().anyMatch(room->room.getValue()>0 &&
                    room.getKey().is(com.cybersicilian.exile_commons.room.RoomType.SHRINE));
                com.cybersicilian.exile_commons.town.TownEvents.households(s,m.households);
                m.shortage=DailyTick.goods.all().stream().filter(g->g.food()).mapToDouble(g->s.market.stock(g.id())).sum()<s.population();
                m.treasury=s.market.treasury();
                Map<String,Long> before=new HashMap<>();
                for(var g:DailyTick.goods.all()) {
                    long price=s.market.price(g,s.target(g));
                    if(price<=0 || price>1_000_000) continue;
                    m.prices.put(g.id(),price);
                    before.put(g.id(),Math.max(0L,(long)s.market.stock(g.id())-s.keep(g)));
                    FinanceStock.bind(m.lots,s.market,g,s.target(g),before.get(g.id()));
                    if(g.food() || g.id().equals("tools"))
                        m.needed.put(g.id(),Math.max(0L,(long)(s.keep(g)-s.market.stock(g.id()))));
                }
                m.stock.putAll(before);
                for(var q:s.people) if(!q.isChild(s.day) && !duplicates.contains(q.id)) {
                    if(Workforce.committed(s,q) || q.employed() || com.cybersicilian.exile_commons.economy.TownWants.wage(s,q)>0 || q.isSpecialist() || s.workedToday(q.id) ||
                            com.cybersicilian.exile_commons.town.Absences.away(s,q) ||
                            q.profession!=null && (Settlement.SIMULATED.test(s) || Settlement.REAL_WORK.test(s,q.profession)))
                        m.onDuty.add("n"+q.id);
                    var voice=TownVoice.Voice.parse(q.voice).orElseGet(()->TownVoice.forPerson(q.id,q.profession));
                    m.households.temperament("n"+q.id,switch(voice.temperament()) {
                        case CAUTIOUS -> -10;
                        case BRISK -> 8;
                        case EARNEST -> -3;
                        default -> 0;
                    });
                    int regard=q.relationships.values().stream().mapToInt(Integer::intValue).sum();
                    m.people.add(new MarketDay.Resident("n"+q.id,q.purse,
                        s.wage(q,DailyTick.professions,DailyTick.goods),(int)q.needs.mood(),
                        q.needs.food>=60 && q.housed,Objects.toString(q.profession,""),regard));
                }
                DailyTick.level(server,t.dimension).ifPresent(level->
                    TownShops.keepers(level,t).forEach((keeper,kind)->{
                        if(!duplicates.contains(keeper)) m.counters.put(kind.id(),"n"+keeper);
                    }));
                var present=new HashSet<String>();
                for(var p:m.people) present.add(p.id());
                int roads=0;
                for(var link:TownLinks.linksOf(data,s.id)) {
                    if(!link.inRange()) continue;
                    UUID origin=link.a.equals(s.id)?link.b:link.a;
                    var other=data.town(origin).orElse(null);
                    if(other==null || !open(other.settlement,s)) continue;
                    roads++;
                    if(!Settlement.SHUT.test(other.settlement) && open(s,other.settlement))
                        prior.get(origin).recruitment.arrivals(m,s.id,present,day);
                    // A retry without its own receipt cannot borrow a fast
                    // passage from the previous day's cached cargo.
                    boolean shipment=arrivals.getOrDefault(s.id,List.of()).stream().anyMatch(load->load.from().equals(origin) &&
                        load.to().equals(s.id) && load.received()>0);
                    b.dispatches.carry(s.id.toString(),origin.toString(),prior.get(origin),day,link.length,
                            Math.max(1,(int)link.built.cargoPerDay*4),shipment);
                }
                boolean thunder=day==server.overworld().getDayTime()/24_000L && server.overworld().isThundering();
                m.run(new MarketDay.Conditions(day,(long)s.safetyWithGuards(),thunder,
                        Settlement.SHUT.test(s),roads,s.id.getLeastSignificantBits()));
                var rents = RentDay.stage(server, t, day, b.day, m, duplicates, transfers.keySet());
                EconomyLink.financeAccess().requireSettlement();
                s.market.addTreasury(m.treasury-s.market.treasury());
                before.replaceAll((g,n)->m.stock.get(g)-n);
                FinanceStock.apply(t.shelves,s.market,before);
                post.register(s.id,m);
                for(var q:s.people) if(!duplicates.contains(q.id)) q.purse=m.purses.getOrDefault("n"+q.id,q.purse);
                bequests.run();
                rents.run();
                t.finance=b;
                changed=true;
                data.setDirty();
            } catch(IllegalArgumentException|ArithmeticException ex) {
                ExileCommons.LOG.warn("Finance day {} was not settled: {}",day,ex.getMessage());
            }
        }
        if(changed && local()) {
            PublicWorks.close(data,day);
            correspondents(data,day,post);
        }
        return changed;
    }
}
