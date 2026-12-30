"""Headless walk of real desk sources using inert widgets and transport.

Java 21 and a local Gson jar, as in check_rules.py. The fake font estimates
bounds. This checks screen logic and resulting exchanges, not pixel rendering,
controller mappings, a Minecraft login or the server's signature transport.
"""
from pathlib import Path
import os
import subprocess
import tempfile
from check_rules import parse_gson, RULES, PACKAGE, ROOT

CLIENT = PACKAGE.removesuffix('finance') + 'client'
WORLD = PACKAGE.removesuffix('finance') + 'world'
GUI = 'net.minecraft.client.gui'
STUBS = {
    'net.minecraft.resources.ResourceLocation': """
public record ResourceLocation(String namespace,String path) {
    public static ResourceLocation fromNamespaceAndPath(String ns,String path) {
        assert ns.equals("exile_core") && path.matches("[a-z_]+(/[a-z_]+)+");
        return new ResourceLocation(ns,path);
    }
}""",
    'net.minecraft.network.chat.Component': """
public record Component(String text) {
    public static Component literal(String text) { return new Component(text); }
}""",
    'org.lwjgl.glfw.GLFW': """
public class GLFW {
    public static final int GLFW_KEY_PAGE_UP=266, GLFW_KEY_PAGE_DOWN=267, GLFW_KEY_HOME=268, GLFW_KEY_END=269,
        GLFW_KEY_DOWN=264, GLFW_KEY_UP=265, GLFW_KEY_0=48, GLFW_KEY_1=49, GLFW_KEY_9=57,
        GLFW_KEY_KP_0=320, GLFW_KEY_KP_9=329, GLFW_KEY_BACKSPACE=259, GLFW_KEY_DELETE=261,
        GLFW_KEY_LEFT_BRACKET=91, GLFW_KEY_RIGHT_BRACKET=93;
}""",
    'com.cybersicilian.exile_core.ledger.client.LedgerScreen': """
public class LedgerScreen { public static final int INK=1, RED_INK=2, PAPER=3, PAPER_SHADE=4; }""",
    WORLD+'.DeskNet': """
public class DeskNet {
    public record Request(String window,String instruction) {}
    public record Reply(String window,boolean open,String statement,String message,String receipt) {}
}""",
    'net.neoforged.neoforge.network.PacketDistributor': """
import com.cybersicilian.exile_commons.world.DeskNet.Request;
public class PacketDistributor {
    private static Request next;
    public static void sendToServer(Request r) { assert next==null; next=r; }
    public static String receive() {
        var saved=next; next=null;
        return saved==null?"":saved.instruction();
    }
}""",
    'net.minecraft.client.Minecraft': """
import net.minecraft.client.gui.screens.Screen;
public class Minecraft {
    static final Minecraft instance=new Minecraft();
    public static Minecraft getInstance() { return instance; }
    public Object player=new Object();
    public Screen screen;
    public void setScreen(Screen s) { screen=s; s.rebuildWidgets(); }
    public Object getConnection() { return null; }
}""",
    GUI+'.components.Tooltip': """
import net.minecraft.network.chat.Component;
public class Tooltip { public static Tooltip create(Component c) { return new Tooltip(); } }""",
    GUI+'.components.Button': """
import java.util.function.*;
import net.minecraft.network.chat.Component;
public class Button {
    public String name,description;
    public Button() {}
    protected Button(int x,int y,int w,int h,Component label,Consumer<Button> action,Function<Object,Component> narration) {
        name=label.text(); description=narration.apply(null).text(); this.action=action;
        bounds(x,y,w,h);
    }
    public int getWidth() { return w; }
    public void renderString(net.minecraft.client.gui.GuiGraphics g,net.minecraft.client.gui.Font f,int ink) {}
    public boolean active=true;
    public int x,y,w,h;
    public Consumer<Button> action;
    public static Button builder(Component c,Consumer<Button> fn) {
        var b=new Button(); b.name=c.text(); b.action=fn; return b;
    }
    public Button bounds(int x,int y,int w,int h) { this.x=x; this.y=y; this.w=w; this.h=h; return this; }
    public Button createNarration(Function<Object,Component> fn) { description=fn.apply(null).text(); return this; }
    public Button build() { return this; }
    public void setTooltip(Tooltip t) {}
    public int getX() { return x; }
    public int getY() { return y; }
    public void setHeight(int height) { h=height; }
    public String toString() { return (active?"":"off ")+name+"@"+x+","+y; }
}""",
    GUI+'.Font': r"""
import java.util.*;
import net.minecraft.network.chat.Component;
public class Font {
    public int width(String s) {
        return s.chars().map(c->" il.!:·".indexOf(c)>=0?3:6).sum();
    }
    public String plainSubstrByWidth(String s,int max) {
        int n=0;
        while(n<s.length() && width(s.substring(0,n+1))<=max) n++;
        return s.substring(0,n);
    }
    public List<String> split(Component c,int width) {
        var lines=new ArrayList<String>();
        for(String s:c.text().split("\n")) {
            do {
                int n=plainSubstrByWidth(s,width).length();
                if(n<s.length() && s.lastIndexOf(' ',n)>0) n=s.lastIndexOf(' ',n);
                lines.add(s.substring(0,n));
                s=s.substring(n).stripLeading();
            } while(!s.isEmpty());
        }
        return lines;
    }
}""",
    GUI+'.GuiGraphics': """
import java.util.*;
public class GuiGraphics {
    public record Text(int x,int y,int w,String value) {}
    public final List<Text> lines=new ArrayList<>();
    public final List<Text> icons=new ArrayList<>();
    public void blitSprite(net.minecraft.resources.ResourceLocation icon,int x,int y,int width,int height) {
        assert width==16 && height==16;
        icons.add(new Text(x,y,width,icon.path()));
    }
    public void fill(int x,int y,int x2,int y2,int ink) {}
    public void drawString(Font font,String line,int x,int y,int ink,boolean shadow) {
        if(!line.isEmpty()) lines.add(new Text(x,y,font.width(line),line));
    }
}""",
    GUI+'.screens.Screen': """
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.*;
public class Screen {
    public int width=320,height=240;
    protected final Font font=new Font();
    public final List<Button> widgets=new ArrayList<>();
    private Button focused;
    public Screen(Component title) {}
    protected void init() {}
    public void rebuildWidgets() { focused=null; widgets.clear(); init(); }
    protected Button addRenderableWidget(Button b) { widgets.add(b); return b; }
    public Button getFocused() { return focused; }
    public void setFocused(Button b) { focused=b; }
    public boolean mouseScrolled(double x,double y,double dx,double dy) { return false; }
    public boolean keyPressed(int key,int scan,int modifiers) { return false; }
    public void onClose() {}
    public void removed() {}
    public void tick() {}
    public boolean isPauseScreen() { return true; }
    public void render(GuiGraphics g,int x,int y,float t) {}
    public void renderBackground(GuiGraphics g,int x,int y,float t) {}
}""",
}


def main():
    gson = parse_gson()
    client = RULES.parent/'client'
    with tempfile.TemporaryDirectory(prefix="finance-screen-") as temp:
        source = Path(temp)
        files = list(RULES.glob("*.java"))+[ROOT/"tools/finance/CheckFactoryFinance.java"]
        files.extend(client/f"{name}.java" for name in ("TradingScreen", "TradingPanel", "OptionPanel", "ContractPanel", "DeskIcon", "DeskRows"))
        files.extend([ROOT/"libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/Coins.java",
                      ROOT/"mods/exile-core/src/main/java/com/cybersicilian/exile_core/purse/BeadText.java"])
        for name, body in {**STUBS, PACKAGE+".ScreenWalk": WALK}.items():
            pkg, _, base = name.rpartition(".")
            path = source/(base+".java")
            path.write_text(f"package {pkg};\n{body}\n")
            files.append(path)
        subprocess.run(["javac","-J-XX:ActiveProcessorCount=2","-J-Xmx768m","--release","21",
                        "-proc:none","-implicit:none","-encoding","UTF-8","-cp",str(gson),"-d",temp,*files],check=True)
        subprocess.run(["java","-XX:ActiveProcessorCount=2","-Xmx512m","-ea","-cp",temp+os.pathsep+str(gson),
                        PACKAGE+".ScreenWalk"], check=True)


WALK = r"""
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.TradingDesk.*;
import static org.lwjgl.glfw.GLFW.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.network.PacketDistributor;
import com.cybersicilian.exile_commons.client.TradingScreen;
import com.cybersicilian.exile_commons.world.DeskNet;

public class ScreenWalk {
    static final String BANKER="p-president", CUSTOMER="p-investor", RUNNER="p-runner";
    static Exchange book;
    static Screen screen;
    static int w,h,account,frames;
    static String actor;
    static boolean hosted;
    static List<GuiGraphics.Text> print;
    static final Set<String> seen=new HashSet<>();
    static boolean beads;
    static void placed(GuiGraphics widget,int x,int y,int w,int h) {
        for(var icon:widget.icons) {
            seen.add(icon.value());
            assert icon.x()>=x && icon.y()>=y && icon.x()+16<=x+w && icon.y()+16<=y+h:icon;
            for(var t:widget.lines)
                assert t.x()+t.w()<=icon.x() || t.x()>=icon.x()+16 || t.y()+8<=icon.y() || t.y()>=icon.y()+16:
                    t+" over "+icon;
        }
        for(var text:widget.lines) {
            beads|=text.value().chars().anyMatch(ch->com.cybersicilian.exile_core.purse.BeadText.isIcon((char)ch));
            assert text.x()>=x && text.x()+text.w()<=x+w && text.y()>=y && text.y()+8<=y+h:text;
        }
    }
    static TradingDesk.Statement state() {
        return view(book,actor,account,"South Quay",120,List.of(),0,false,hosted?"Hosted · Read Only":"");
    }
    static void open(String who,int desk,boolean locked) {
        hosted=locked;
        actor=who;
        account=desk;
        TradingScreen.accept(new DeskNet.Reply("window",true,state().encode(),"",""));
        screen=Minecraft.getInstance().screen;
        screen.width=w; screen.height=h; screen.rebuildWidgets();
        assert !screen.isPauseScreen();
        inspect();
    }
    static void inspect() {
        frames++;
        var page=new GuiGraphics();
        screen.render(page,0,0,0);
        print=page.lines;
        placed(page,0,0,w,h);
        for(var a:screen.widgets) {
            var widget=new GuiGraphics();
            a.renderString(widget,new Font(),-1);
            placed(widget,a.x,a.y,a.w,a.h);
            assert a.description.chars().noneMatch(ch->com.cybersicilian.exile_core.purse.BeadText.isIcon((char)ch));
            for(var t:page.icons) assert t.x()+16<=a.x || t.x()>=a.x+a.w || t.y()+16<=a.y || t.y()>=a.y+a.h:t+" under "+a;
            assert !a.name.isBlank() && !a.description.isBlank():a;
            assert a.x>=0 && a.y>=0 && a.x+a.w<=w && a.y+a.h<=h && a.h>=14 && a.w>=18:a;
            for(var b:screen.widgets) if(a!=b)
                assert a.x+a.w<=b.x || b.x+b.w<=a.x || a.y+a.h<=b.y || b.y+b.h<=a.y:a+" overlaps "+b;
            for(var t:print)
                assert t.x()+t.w()<=a.x || t.x()>=a.x+a.w || t.y()+8<=a.y || t.y()>=a.y+a.h:
                    a+" covers "+t;
        }
        for(var t:print) assert t.x()>=0 && t.x()+t.w()<=w && t.y()>=0 && t.y()+8<=h:t;
    }
    static String controls() {
        return screen.widgets.stream().filter(b->b.active).map(b->
            b+" "+b.description.substring(0,Math.min(58,b.description.length()))).toList().toString();
    }
    static Button find(String s) {
        return screen.widgets.stream().filter(b->b.active && b.description.startsWith(s)).findFirst().orElse(null);
    }
    static void press(String prefix) {
        Button b=find(prefix);
        assert b!=null:prefix+" missing "+controls();
        screen.setFocused(b); b.action.accept(b);
        inspect();
    }
    static void key(int key) {
        assert screen.keyPressed(key,0,0):"Key "+key+" ignored";
        inspect();
    }
    static void back() { screen.onClose(); inspect(); }
    static void seek(String prefix) {
        for(int pages=0;pages<80;pages++) {
            if(find(prefix)!=null) { press(prefix); return; }
            assert find("Next Page")!=null:prefix+" missing "+controls();
            key(GLFW_KEY_PAGE_DOWN);
        }
        throw new AssertionError(prefix);
    }
    static String consume(String prefix) {
        String input=PacketDistributor.receive();
        assert input.startsWith(prefix):"Expected "+prefix+", got "+input;
        return input;
    }
    static void quiet() { assert PacketDistributor.receive().isEmpty():"Sent without preview"; }
    static void sign(String expected,boolean payoff) {
        String order=consume(expected);
        var saved=book.save();
        var draft=book.draft();
        String command=account==0?order:"manage "+account+" "+order;
        long after=draft.act(actor,120,book.revision,command);
        var terms=review(book,draft,actor,command,120,after);
        assert terms.length()<=2048 && !terms.contains(CUSTOMER);
        TradingScreen.accept(new DeskNet.Reply("window",false,"",terms,"fresh-seal"));
        inspect();
        if(payoff) {
            press("Payoff");
            press("Strike"); press("+"); press("Back to Review");
        }
        while(find("Next ›")!=null) {
            assert screen.widgets.stream().noneMatch(b->b.active && b.name.startsWith("Sign"));
            press("Next ›");
        }
        quiet();
        assert book.save().equals(saved);
        Button sign=screen.widgets.stream().filter(b->b.active && b.name.startsWith("Sign")).findFirst().orElseThrow();
        assert sign.description.startsWith("Sign") && sign.description.contains(com.cybersicilian.exile_core.purse.BeadText.readable(terms));
        sign.action.accept(sign);
        assert consume("sign ").equals("sign fresh-seal");
        assert screen.widgets.stream().noneMatch(b->b.active);
        book=draft.draft();
        TradingScreen.accept(new DeskNet.Reply("window",false,state().encode(),"Filed",""));
        inspect(); quiet();
    }
    static Exchange equipped() {
        var b=new Exchange();
        b.day=8;
        for(var id:List.of(BANKER,CUSTOMER,RUNNER)) b.change(id,CASH,400);
        b.found(BANKER,Trade.BANK,70);
        b.found(CUSTOMER,Trade.FACTORY,15);
        b.found(RUNNER,Trade.VENTURE,20);
        b.quotes.putAll(Map.of("grain",4L,"ore",3L));
        b.change("f2","ore",2);
        b.order("f2","c5",true,1,15);
        b.cancel("f2",b.best("p2",false,"").id());
        return b;
    }
    static void cycle(Kind kind) {
        book=equipped();
        int id=book.next;
        if(kind==Kind.SOVEREIGN) offer(book,TOWN,kind,CASH,1,10,1,8);
        else {
            open(BANKER,2,false);
            key(GLFW_KEY_1+2);
            press("+ New Contract");
            String verb="offer "+kind.name().toLowerCase(Locale.ROOT);
            var group=ContractMenu.Group.of(kind);
            key(GLFW_KEY_1+group.ordinal());
            assert screen.getFocused()!=null:controls();
            var row=ContractMenu.rows(state(),"c1",group).stream().filter(r->r.form().verb().equals(verb)).findFirst().orElseThrow();
            seek("Draft · "+row.form().label()+" ·");
            if(kind==Kind.BOND) assert find("Review").description.contains("If Funded  +2 garnet beads   →   Owe 3 garnet beads");
            quiet(); press("Review"); sign(verb,kind==Kind.CALL || kind==Kind.PUT);
        }
        if(kind==Kind.CALAMITY) {
            open(CUSTOMER,0,false); key(GLFW_KEY_1+2); seek("Terms · Town Stores");
            assert find("Take")==null;
            quiet();
            return;
        }
        boolean venture=kind==Kind.WRIT || kind==Kind.POLICY;
        open(venture?RUNNER:CUSTOMER,venture?8:0,false);
        key(GLFW_KEY_1+2);
        boolean option=kind==Kind.CALL || kind==Kind.PUT;
        seek((option?"Buy":"Take")+" · ");
        if(!option) { quiet(); press("Take"); }
        sign("take "+id,option);
        assert book.deals.get(id).live();
        press("My Deeds");
        assert screen.widgets.stream().anyMatch(b->b.active && b.description.contains(kind.name()) && b.y>100):controls();
        quiet();
        service(id,kind);
    }
    static void own(String who,int desk) {
        open(who,desk,false); key(GLFW_KEY_1+2); press("My Deeds");
        var claim=state().claims().stream().filter(d->d.writer() || d.holder()).findFirst().orElseThrow();
        String action=claim.action().isEmpty()?"Terms":claim.action();
        seek(action+" · ");
    }
    static void deal(String button,String verb) {
        quiet();
        press(button);
        if(find("Review")!=null) { quiet(); press("Review"); }
        sign(verb+" ",false);
    }
    static void service(int id,Kind k) {
        long total=book.census();
        var d=book.deals.get(id);
        switch(k) {
            case MORTGAGE,LOAN -> {
                own(BANKER,2); deal("Instalment","instalment");
                assert book.deals.get(id).prepaid()==1;
                own(BANKER,2); deal("Repay","repay");
                assert book.get("f2",d.asset())>0;
            }
            case CONVERTIBLE -> {
                long before=book.get(CUSTOMER,d.asset());
                own(CUSTOMER,0); deal("Exercise","exercise");
                assert book.get(CUSTOMER,d.asset())==before+1;
            }
            case SAVINGS -> {
                long before=book.cash(CUSTOMER);
                own(CUSTOMER,0); deal("Redeem","redeem");
                assert book.cash(CUSTOMER)==before+d.face();
            }
            case BOND,SOVEREIGN -> {
                own(CUSTOMER,0); deal("List","list");
                own(CUSTOMER,0); deal("Unlist","unlist");
                own(CUSTOMER,0); deal("List","list");
                open(RUNNER,0,false); key(GLFW_KEY_1+2); press("Bond Sales");
                seek("Purchase · "); deal("Purchase","purchase");
                assert book.deals.get(id).holder().equals(RUNNER);
                own(RUNNER,0); deal("Assign","assign");
                assert book.deals.get(id).holder().equals("f1");
                book.day=d.end(); settle(book);
            }
            case SHORT -> {
                own(CUSTOMER,0);
                if(find("Margin")!=null) deal("Margin","margin");
                else deal("Add Margin","margin");
                own(CUSTOMER,0); deal("Return","return");
            }
            case FUTURE -> {
                own(CUSTOMER,0); deal("Add Margin","margin");
                assert book.cash(lock(id))==d.face();
                book.day=d.end(); settle(book);
                assert book.get(CUSTOMER,d.asset())==1;
            }
            case CREDIT -> {
                long old=book.cash("f1");
                own(CUSTOMER,0); deal("Pay Charter","exercise");
                assert book.cash("f1")==old+d.face();
            }
            case POLICY -> {
                long old=book.cash("f8");
                book.day++; Underwriting.loss(book,book.firm(8),Underwriting.Cause.WILDS);
                own(RUNNER,8); deal("Claim","claim");
                assert book.cash("f8")>old;
            }
            case FORWARD,SWAP,CALL,PUT,WRIT -> {
                book.day=d.end(); settle(book);
                if(k==Kind.FORWARD) assert book.get(CUSTOMER,d.asset())==1;
            }
            default -> throw new AssertionError(k);
        }
        assert !book.deals.containsKey(id) && book.census()==total:k;
        quiet();
    }
    static void bargain() {
        book=equipped();
        int id=book.next;
        long total=book.census();
        open(BANKER,2,false); key(GLFW_KEY_1+2); press("+ New Contract");
        seek("Draft · Private Forward");
        press("Buyer # · 1 · Increase");
        press("Review"); sign("forward 5 ore ",false);
        assert book.invited.get(id).equals("f5");
        open(RUNNER,0,false);
        assert state().claims().isEmpty();
        open(CUSTOMER,5,false); key(GLFW_KEY_1+2);
        seek("Take · "); press("Counter");
        press("Price Each · 2 garnet beads · Increase"); press("Review"); sign("counter "+id+" 3 1",false);
        assert book.cash(lock(id))==4;
        own(BANKER,2); deal("Agree","agree");
        assert book.deals.get(id).live() && book.deals.get(id).price()==3;
        book.day=book.deals.get(id).end(); settle(book);
        assert book.get("f5","ore")==1 && book.census()==total;
    }
    static void borrowedSale() {
        book=equipped();
        long total=book.census();
        int id=book.next;
        offer(book,"f2",Kind.SHORT,"c5",1,15,1,7);
        book.order(BANKER,"c5",true,1,12);
        open(RUNNER,0,false); key(GLFW_KEY_1+2);
        seek("Take · "); deal("Borrow and Sell","short");
        assert book.get(BANKER,"c5")==1 && book.get(RUNNER,"c5")==0;
        own(RUNNER,0); deal("Buy to Cover","cover");
        assert book.get("f2","c5")==1 && !book.deals.containsKey(id) && book.census()==total;
    }
    static void shift() {
        book=CheckFactoryFinance.factory(false,3);
        int id=book.deals.keySet().iterator().next();
        open(CheckFactoryFinance.LENDER,0,false);
        key(GLFW_KEY_1+2); seek("Take · "); press("Take"); sign("take "+id,false);
        assert book.cash("f2")==18 && book.cash(CheckFactoryFinance.LENDER)==0;
        var m=CheckFactoryFinance.hiring(book,500,0);
        m.prices.putAll(Map.of("ore",8L,"ingots",21L));
        m.stock.putAll(Map.of("ore",1L,"ingots",0L));
        CheckFactoryFinance.close(book,m,7);
        open(CheckFactoryFinance.OWNER,2,false);
        key(GLFW_KEY_RIGHT_BRACKET); press("Ownership, Shifts and Director Election");
        seek("Shift · Day 7");
        var g=new GuiGraphics();
        screen.render(g,0,0,0);
        String text=g.lines.toString();
        assert text.contains("1 ore") && text.contains("1 ingot") && text.contains(DeskMoney.amount(11)):text;
        back(); back(); quiet();
    }
    static void dividends() {
        book=equipped();
        long total=book.census();
        book.pay(RUNNER,"f2",12); income(book,"f2",12);
        open(BANKER,0,false); key(GLFW_KEY_RIGHT_BRACKET);
        press("Ownership, Shifts and Director Election"); back();
        var before=book.cash(BANKER);
        press("Dividend"); sign("dividend 2",false);
        assert book.cash(BANKER)>before && book.census()==total;
    }
    static void stocks() {
        book=equipped();
        open(CUSTOMER,0,false);
        key(GLFW_KEY_RIGHT_BRACKET);
        press("Trading History"); back();
        press("Buy");
        assert find("Limit Each · 70 garnet beads")!=null;
        press("Desk · best · Increase");
        press("Desk · 1 · Increase");
        assert find("Review")==null && find("Limit Each · Set Limit")!=null;
        press("Limit Each · Set Limit"); key(GLFW_KEY_1); key(GLFW_KEY_0); key(GLFW_KEY_1);
        assert find("Apply to Ticket").description.contains("1 topaz bead 1 garnet bead");
        press("Apply");
        press("Desk · 2 · Increase");
        assert find("Limit Each · 1 topaz bead 1 garnet bead")!=null;
        back(); quiet();
        press("Buy"); press("Shares · ");
        key(GLFW_KEY_1); press("Apply"); quiet();
        press("Review"); sign("buy c2 1 ",false);
        assert book.get(CUSTOMER,"c2")==1;
        press("Sell");
        assert find("Review")==null && find("Limit Each · Set Limit")!=null;
        press("Limit Each · Set Limit"); key(GLFW_KEY_1+5); press("Apply");
        press("Review"); sign("sell c2 1 6",false);
        press("Open Orders"); seek("Cancel · Sell"); sign("cancel ",false);
        assert book.get(CUSTOMER,"c2")==1;
        press("Risk"); press("Receipts"); press("News"); press("Returns"); press("Positions");
        key(GLFW_KEY_1+1);
        press("Write Covered Call"); press("Review"); sign("offer call c2 ",true);
        open(RUNNER,0,false);
        key(GLFW_KEY_RIGHT_BRACKET); key(GLFW_KEY_1+1);
        press("All Expiries"); press("Show · Day"); press("Call · Day"); sign("take ",true);
        press("My Written"); press("Call · Day"); sign("exercise ",true);
        assert book.get(RUNNER,"c2")==1 && book.get(CUSTOMER,"c2")==0;
    }
    static void closed() {
        book=equipped();
        open(CUSTOMER,0,true);
        assert find("Buy")==null && find("Sell")==null;
        press("View Options");
        assert find("Write")==null;
        key(GLFW_KEY_1+2);
        assert find("+ New Contract")==null;
        press("Goods");
        assert find("Buy")==null;
        press("My Deeds"); press("Estates"); press("Ground");
        key(GLFW_KEY_1+3); press("Risk"); press("Orders"); quiet();
    }
    public static void main(String[] args) {
        if(!ScreenWalk.class.desiredAssertionStatus()) throw new AssertionError();
        for(int[] size:List.of(new int[]{320,240},new int[]{390,252},new int[]{640,360})) {
            w=size[0]; h=size[1]; frames=0; seen.clear(); beads=false;
            int failures=0;
            for(var k:Kind.values()) {
                try { cycle(k); }
                catch(RuntimeException|AssertionError failure) {
                    System.err.println("Failed "+k+" at "+w+" x "+h);
                    failure.printStackTrace();
                    PacketDistributor.receive();
                    failures++;
                }
            }
            for(var task:List.<Runnable>of(ScreenWalk::stocks,ScreenWalk::borrowedSale,ScreenWalk::bargain,
                    ScreenWalk::dividends,ScreenWalk::shift,ScreenWalk::closed)) try { task.run(); }
            catch(RuntimeException|AssertionError failure) {
                failure.printStackTrace();
                PacketDistributor.receive();
                failures++;
            }
            assert beads && seen.containsAll(Set.of("perk/trade/investor","perk/trade/barter","perk/forgery/trade_writ",
                "perk/trade/ledger_keeping","ledger/diary/quill","perk/trade/caravans","perk/trade/guild_ties")):seen;
            if(failures>0) throw new AssertionError(failures+" incomplete screen workflows");
            System.out.println("PASS inert desk widgets "+w+" × "+h+" · "+frames+" layouts and "+seen.size()+" native symbols, every deed, assignment, delivery, margin, early payment, private counter, insurance, dividends, shorts, stocks, options and hosted boundaries");
        }
    }
}
"""


if __name__ == '__main__':
    main()
