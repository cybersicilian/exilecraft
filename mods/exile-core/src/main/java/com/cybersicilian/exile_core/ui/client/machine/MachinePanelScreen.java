package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.UpgradePage;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.fit;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Row;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A non-pausing working instrument. One coordinate transform covers the dies, input and keyboard focus. */
public final class MachinePanelScreen extends Screen {
    static final int ROW = 20;
    private static final int TABLE_X=111, TABLE_Y=35, WIDTH=397, VISIBLE=14, GUTTER=15;
    private static final String PANEL = "work/at_plate";

    private MachinePanel panel;
    private final LongSupplier clock;
    private final Consumer<MachinePanels.Act> send;
    private final List<Hit> hits = new ArrayList<>();
    private final HashMap<MachinePage,Integer> positions = new HashMap<>();
    private final ProcessStrip.Selection selection=new ProcessStrip.Selection();
    private List<MachinePage> pages=List.of(WORK);
    private List<Row> rows=List.of();
    private final HashMap<MachinePage,Integer> heights=new HashMap<>();
    private MachinePage page=WORK;
    private WallView wall;
    private PortTable.Sort sort = new PortTable.Sort(PortTable.Column.TYPE, false);
    private boolean closed, stoppedOnly;
    private int focus=-1, peek;
    private UpgradePage upgrades;
    private long upgradeTicket=Long.MIN_VALUE;
    private Area hovered;
    private long tooltipAt;
    private static final int TOOLTIP_DELAY_MS=325;
    private float scale=1, left, top;
    private Component marker=Component.empty();
    private CabinetInput input;
    private InstrumentDeck deck;
    private CabinetHeader head;
    private ControlBank controls;
    private MachineModel model;
    private ProcessStrip process;
    private StockDrawers drawers;

    MachinePanelScreen(MachinePanel panel) {
        this(panel,Util::getMillis,a -> PacketDistributor.sendToServer(a));
    }

    MachinePanelScreen(MachinePanel panel,LongSupplier clock,Consumer<MachinePanels.Act> send) {
        super(panel.name());
        this.panel=panel;
        this.clock=clock;
        this.send=send;
    }

    public static void install() {
        MachinePanels.onShow = MachinePanelScreen::show;
        UpgradePage.display = MachinePanelScreen::showUpgrades;
        MachinePanels.onRemoved = () -> {
            if (Minecraft.getInstance().screen instanceof MachinePanelScreen open) {
                open.closed = true;
                open.onClose();
            }
        };
        HostPlateRenderer.install();
        PlateOperator.install();
    }

    /** Called by the client packet handler after decoding a rack page on the client thread. */
    private static void showUpgrades(UpgradePage snapshot) {
        var screen=Minecraft.getInstance().screen;
        if (!(screen instanceof MachinePanelScreen open) || open.closed || !open.panel.at().equals(snapshot.host())) return;
        var previous=open.upgrades;
        if (snapshot.ticket()<open.upgradeTicket) return;
        open.upgradeTicket=snapshot.ticket();
        open.upgrades=snapshot.available()?snapshot:null;
        boolean changed=previous==null || previous.ticket()!=snapshot.ticket();
        if (snapshot.startHere() && snapshot.available() && previous==null) open.page=UPGRADES;
        if (open.page==UPGRADES && changed && open.input!=null) {
            open.input.cancel();
            open.positions.put(UPGRADES,0);
            open.focus=-1;
            open.hovered=null;
        }
        if (open.input!=null && (changed || open.page==UPGRADES)) open.arrange();
    }

    static void show(MachinePanel p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MachinePanelScreen open && open.panel.at().equals(p.at())) {
            open.refresh(p);
        } else if (p.opens()) {
            var screen=new MachinePanelScreen(p);
            screen.wall=PlateOperator.opened(mc,p.at());
            screen.page=screen.wall==null?PlateOperator.selected(mc,p.at()):WALL;
            mc.setScreen(screen);
            Moves.moment(WorkBeat.PLATE.moment());
            Moves.play(WorkBeat.PLATE.moment());
            Moves.condition(PANEL, true);
        }
    }

    @Override
    protected void init() {
        var book=InstrumentAssets.current();
        var rig=InstrumentAssets.resolve(book,minecraft,panel);
        bind(new InstrumentMotion(book,rig,panel,clock.getAsLong(),InstrumentMotion::play),new MachineModel());
    }
    void bind(InstrumentMotion motion,MachineModel model) {
        input=new CabinetInput(motion,send);
        deck=new InstrumentDeck(input,clock,panel);
        this.model=model;
        arrange();
    }

    @Override public boolean isPauseScreen() { return false; }

    private FormedMasterBlockEntity master() {
        return minecraft==null || minecraft.level==null?null:
                FormedParts.loadedMaster(minecraft.level,panel.at()).orElse(null);
    }

    @Override public void tick() {
        if (wall!=null) {
            var host=master();
            if (host==null || !wall.current(host)) { onClose();return; }
        }
        if (peek>0) peek--;
        if (input.motion.book!=InstrumentAssets.current()) init();
        if (minecraft!=null && minecraft.player!=null && !MachinePanels.inReach(minecraft.player,panel.at())) onClose();
    }

    @Override public void removed() {
        if (input!=null) input.cancel();
        if (deck!=null) deck.leave();
        if (!closed) {
            send.accept(new MachinePanels.Act(panel.at(),MachinePanels.CLOSE,"",0));
            closed=true;
        }
        upgrades=null;
        Moves.condition(PANEL,false);
    }

    void refresh(MachinePanel next) {
        if (input==null) { panel=next; return; }
        input.motion.accept(next,clock.getAsLong(),!page.controls());
        input.sync(next);
        deck.observe(next,page);
        panel=next;
        arrange();
    }

    private boolean open(String setting) {
        var value=InstrumentMotion.setting(panel,setting);
        return value==null || value.chosen()==0;
    }

    private List<Row> rows(int width) {
        var sheet=new MachineRows(font,width,panel,send);
        return switch(page.kind) {
            case WORK, WALL, METERS, CHECKS, TUNE, SERVICE -> List.of();
            case PROCESS -> sheet.work(this::locate,()->selectPage(PORTS),false);
            case PORTS -> new PortTable(font,width,panel.at(),this::locate,open("feed"),open("eject"))
                    .arrange(panel.ports(),sort,this::sort);
            case SETUP -> sheet.setup(this::locate);
            case UPGRADES -> new UpgradeTable(font,width,upgrades,send,this::locate).rows();
            case JOBS -> sheet.orders(stoppedOnly,this::filter,this::locate);
        };
    }

    private void arrange() {
        hits.clear();
        pages=MachinePage.pages(panel,deck,upgrades!=null);
        if (wall!=null) {
            wall.observe(panel,width,height);
            var tabs=new ArrayList<>(pages);
            tabs.add(1,WALL);
            pages=List.copyOf(tabs);
        }
        if (!pages.contains(page) && page!=PROCESS) {
            deck.leave();
            input.cancel();
            String id=page.name();
            page=pages.stream().filter(t->t.name().equals(id)).findFirst().orElse(WORK);
            focus=-1;
            hovered=null;
        }
        process=new ProcessStrip(panel,input,font,()->selectPage(PROCESS),selection);
        if (page==WALL) {
            rows=List.of();
            return;
        }
        head=new CabinetHeader(panel,input.motion,page,pages,width,height,this::selectPage,this::locate,this::locateController,this::onClose);
        var rail=head.rail();
        scale=rail.scale(width,height);
        left=(width-(InstrumentBook.WIDTH-rail.extraX())*scale)/2;
        top=(height-(InstrumentBook.HEIGHT-rail.extraY())*scale)/2;
        controls=new ControlBank(panel,input,clock,this::locate,()->selectPage(PROCESS));
        drawers=new StockDrawers(panel,input,selection,this::locate,()->selectPage(pages.contains(SETUP)?SETUP:PROCESS));
        rows=rows(WIDTH);
        if (rows.size()>VISIBLE) rows=rows(WIDTH-GUTTER);
        heights.merge(page,rows.size(),Math::max);
        positions.put(page,Math.clamp(positions.getOrDefault(page,0),0,last()));
    }

    private int visible() { return Math.min(VISIBLE,rows.size()); }
    private int fixed() { return page==PORTS || page==JOBS || page==UPGRADES?1:0; }
    private int last() { return Math.max(0,rows.size()-VISIBLE); }
    private void selectPage(MachinePage tab) {
        if (page==tab || !pages.contains(tab) && tab!=PROCESS) return;
        input.cancel();
        deck.leave();
        page=tab;
        hovered=null;
        model.resetPin();
        focus=-1;
        arrange();
    }

    private void sort(PortTable.Sort value) {
        sort=value; focus=-1;
        positions.put(PORTS,0);
        arrange();
    }

    private void filter() {
        stoppedOnly=!stoppedOnly;
        focus=-1;
        positions.put(JOBS,0);
        arrange();
    }

    private void locate(MachinePanel.Port port) { locate(port.at(),PortTable.name(port)); }
    private void locateController() { locate(panel.at(),panel.name()); }
    private void locate() {
        var s=panel.state();
        if (s.at()==null) { locateController(); return; }
        send.accept(new MachinePanels.Act(panel.at(),MachinePanels.WHY,"",0));
        locate(s.at(),s.why());
    }
    private void locate(BlockPos pos,Component name) {
        WorksBeam.showPart(pos);
        marker=name.copy().append(" · ").append(pos.toShortString());
        peek=32;
        deck.leave();
        hits.clear();
        input.cancel();
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float pt) {
        if (peek==0) g.fill(0,0,width,height,DuskArt.argb(Dusk.EDGE,104));
    }

    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        super.render(g,mx,my,pt);
        if (peek>0) {
            int size=Math.min(width-4,font.width(marker)+30);
            DuskArt.panel(g,(width-size)/2,height-34,size,24,243);
            g.drawCenteredString(font,fit(font,marker,size-22),width/2,height-26,DuskArt.opaque(Dusk.HEADING));
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Hit over;
        try {
            over=drawCabinet(g,mx,my,minecraft.player==null?null:minecraft.player.getInventory());
        } finally {
            RenderSystem.disableBlend();
        }
        if (showTip(over)) tooltip(g,mx,my,over);
    }

    boolean showTip(@Nullable Hit hit) {
        if (hit==null || input.gripped() || deck.switches.gripped()) {
            hovered=null;
            return false;
        }
        if (focus>=0) return true;
        long now=clock.getAsLong();
        if (!hit.area().equals(hovered)) {
            hovered=hit.area();
            // Inspect native stacks immediately. Keep an instrument visible during its operation.
            tooltipAt=now+(hit.part()==null && !hit.cell().item().isEmpty()?0:TOOLTIP_DELAY_MS);
        }
        return now>=tooltipAt;
    }

    @Nullable Hit drawCabinet(GuiGraphics g,double mx,double my,@Nullable Inventory bag) {
        hits.clear();
        long now=clock.getAsLong();
        input.motion.advance(now);
        deck.advance(now);
        var ink=new CabinetInk(g,font,scale);
        ink.style(input.motion.style);
        input.motion.notes.observe(panel);
        if (page==WALL) {
            var host=master();
            double tick=host==null?now/50.:host.level().getGameTime()+minecraft.getTimer().getGameTimeDeltaPartialTick(false);
            wall.draw(g,ink,input.motion,panel,deck,process,hits,now,host,tick,()->selectPage(WORK),this::onClose);
            if (focus>=hits.size()) focus=-1;
            Hit over=focus<0?under(localX(mx),localY(my)):hits.get(focus);
            if (over!=null && (over.actionable() || focus>=0)) {
                var box=over.area();
                var l=wall.layout;
                g.pose().pushPose();
                g.pose().translate(0,0,170);
                g.renderOutline((int)l.screenX(box.x()),(int)l.screenY(box.y()),
                        (int)Math.ceil(box.w()*l.sx()),(int)Math.ceil(box.h()*l.sy()),0xffffd55b);
                g.pose().popPose();
            }
            return over;
        }
        ink.push(left,top,scale,scale);
        double x=localX(mx),y=localY(my);
        ink.ground();
        head.draw(ink,hits);
        if (page.deck()) {
            deck.draw(ink,page,hits,model,this::locate,this::locateController,x,y,this::scroll);
            if (page.inventory()) {
                drawers.draw(ink,hits,minecraft,bag);
                model.add(modelArea(),panel,hits,x,y,this::locate,this::locateController);
            }
        }
        else {
            controls.draw(ink,page==WORK,hits);
            if (page!=WORK) table(ink,x,y);
            if (shortTable()) process.draw(ink,hits);
            if (showPack()) drawers.draw(ink,hits,minecraft,bag);
            model.add(modelArea(),panel,hits,x,y,this::locate,this::locateController);
        }
        if (focus>=hits.size()) focus=-1;
        Hit over=focus<0?under(x,y):hits.get(focus);
        if(page==WORK && focus<0)over=controls.identify(over,x,y);
        if (!page.deck() || page.inventory()) model.focus(ink,modelArea(),panel,over);
        if (over!=null && (over.actionable() || focus>=0)) ink.focus(over.area());
        ink.pop();
        return over;
    }

    private boolean shortTable() { return !page.deck() && (page==WORK || heights.getOrDefault(page,0)<=5); }
    private boolean showPack() { return page.inventory() || !page.deck() && (page==WORK || heights.getOrDefault(page,0)<=8); }

    private boolean onModel(double x,double y) { return page.deck()?deck.onModel(x,y) || page.inventory() && modelArea().has(x,y):modelArea().has(x,y); }

    private Area modelArea() {
        return showPack()?input.motion.layout.get("ports").area():new Area(13,148,87,95);
    }

    private void tooltip(GuiGraphics g,int mx,int my,Hit hit) {
        var c=hit.cell();
        int x=focus<0?mx:(int)(page==WALL?wall.layout.screenX(hit.area().cx()):left+hit.area().cx()*scale);
        int y=focus<0?my:(int)(page==WALL?wall.layout.screenY(hit.area().cy()):top+hit.area().cy()*scale);
        if (!c.item().isEmpty()) {
            var stack=c.item();
            var text=new ArrayList<>(getTooltipFromItem(minecraft,stack));
            int index=Math.min(1,text.size());
            if (!c.name().getString().equals(stack.getHoverName().getString())) text.add(index++,c.name());
            if (c.hint()!=null) text.add(index,c.hint().copy().withColor(Dusk.GILT_HI));
            g.renderTooltip(font,text,stack.getTooltipImage(),stack,x,y);
            return;
        }
        List<FormattedCharSequence> lines=new ArrayList<>();
        int wrap=Math.min(236,width-32);
        lines.addAll(font.split(c.name(),wrap));
        if (c.hint()!=null) lines.addAll(font.split(c.hint().copy().withColor(Dusk.GILT_HI),wrap));
        g.renderTooltip(font,lines,x,y);
    }

    private void table(CabinetInk ink,double mx,double my) {
        ink.frame(LEDGER,104,27,413,shortTable()?116:showPack()?174:292);
        if (!shortTable()) tableActions(ink);
        tableRows(ink,mx,my);
    }

    private void tableActions(CabinetInk ink) {
        if (showPack()) {
            var here=new Area(14,147,85,51);
            ink.die(CASE,11,145,92,56);
            controls.locator(ink,here,hits);
            return;
        }
        var back=new Area(14,286,85,27);
        ink.die(TAB,back);
        ink.lettering(tr("hardware.return"),back.cx(),back.cy()-2,69,8.4,0x34190a,false);
        hits.add(new Hit(back,cell(back,tr("hardware.return"),null,()->selectPage(WORK)),null,-1));
        controls.locator(ink,new Area(14,246,85,37),hits);
    }

    private void tableRows(CabinetInk ink,double mx,double my) {
        int offset=positions.get(page);
        for(int i=0;i<visible();i++) {
            var row=rows.get(i<fixed()?i:offset+i);
            int x=TABLE_X,y=TABLE_Y+i*ROW;
            if (i%2==1) ink.tile(x,y,WIDTH-(last()>0?GUTTER:0),ROW,0x161b1008);
            if (i>0) ink.tile(x,y,WIDTH-(last()>0?GUTTER:0),.56,i==fixed()?0xffb7823e:0xff48301c);
            if(row.label()!=null) {
                CabinetType.column(ink.g,font,row.label(),x,y+1,MachineRows.LABEL-4,DuskArt.opaque(Dusk.HEADING));
                x+=MachineRows.LABEL;
            }
            for (var c:row.cells()) {
                drawCell(ink,mx,my,x,y+1,c);
                x+=c.width()+row.gap();
            }
        }
        if (last()>0) {
            int x=TABLE_X+WIDTH-13,track=visible()*ROW-40;
            int size=Math.max(5,track*visible()/rows.size());
            int y=TABLE_Y+20+(track-size)*offset/last();
            ink.tile(x+5,TABLE_Y+20,3,track,0xff38271b);
            ink.die(ARM,x+4,y,5,size);
            if (offset>0) drawCell(ink,mx,my,x,TABLE_Y+1,arrow(-1));
            if (offset<last()) drawCell(ink,mx,my,x,TABLE_Y+visible()*ROW-19,arrow(1));
        }
    }

    private Cell arrow(int direction) {
        return new Cell(13,tr(direction>0?"action.down":"action.up"),()->scroll(direction),
                (g,x,y,lit)->MachineKit.caret(g,x+6,y+9,direction>0,DuskArt.opaque(lit?Dusk.GILT_HI:Dusk.GILT)));
    }

    private void drawCell(CabinetInk ink,double mx,double my,int x,int y,Cell cell) {
        var hit=new Hit(new Area(x,y,cell.width(),18),cell,null,-1);
        cell.paint().draw(ink.g,x,y,focus<0?hit.over(mx,my):focus==hits.size());
        hits.add(hit);
    }

    private Hit under(double x,double y) {
        for (var hit:hits) if (hit.over(x,y)) return model.pointed(hit,x,y);
        return null;
    }
    private double localX(double x) { return page==WALL?wall.layout.localX(x):(x-left)/scale; }
    private double localY(double y) { return page==WALL?wall.layout.localY(y):(y-top)/scale; }

    @Override public void mouseMoved(double x,double y) {
        focus=-1;
        if (model!=null && !onModel(localX(x),localY(y))) model.leave();
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if (peek>0) { peek=0;return true; }
        focus=-1;
        hovered=null;
        if (button==0 || button==1) {
            double x=localX(mx),y=localY(my);
            var hit=under(x,y);
            if (page.controls() && deck.switches.press(hit,button,x,y)) return true;
            if (hit!=null && hit.part()!=null)
                return input.press(hit,panel,button,x,y,clock.getAsLong());
            if (input.activate(hit,button==1,minecraft!=null && hasShiftDown(),clock.getAsLong())) return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        if (page.controls() && deck.switches.drag(button,localX(mx),localY(my),minecraft!=null && hasShiftDown())) return true;
        return input.drag(button,localX(mx),localY(my)) || super.mouseDragged(mx,my,button,dx,dy);
    }

    @Override public boolean mouseReleased(double mx,double my,int button) {
        if (page.controls() && deck.switches.release(button,localX(mx),localY(my),minecraft!=null && hasShiftDown())) return true;
        return input.release(panel,button,localX(mx),localY(my),clock.getAsLong()) || super.mouseReleased(mx,my,button);
    }

    private boolean scroll(int delta) {
        if (page.deck()) {
            if (page==WALL || !deck.scroll(page,delta)) return false;
            focus=-1;
            hits.clear();
            return true;
        }
        int from=positions.get(page),to=Math.clamp(from+delta,0,last());
        if (to==from) return false;
        positions.put(page,to);
        focus=-1;
        hits.clear();
        return true;
    }

    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy) {
        if (peek>0) return true;
        hovered=null;
        if (dy==0) return super.mouseScrolled(mx,my,dx,dy);
        int by=dy<0?1:-1;
        double x=localX(mx),y=localY(my);
        var hit=under(x,y);
        if (hit!=null && hit.part()!=null && hit.part().kind()==InstrumentBook.Kind.SELECTOR) {
            var s=InstrumentMotion.setting(panel,hit.part().key());
            if (s!=null) input.choose(panel,hit.part(),s.chosen()+by,clock.getAsLong());
            return true;
        }
        if (page.controls() && deck.switches.wheel(hit,-by,minecraft!=null && hasShiftDown())) return true;
        if (onModel(x,y) && model.cycle(panel,by)) {
            focus=-1;
            hits.clear();
            return true;
        }
        if (shortTable() && process.scroll(x,y,by) || showPack() && drawers.scroll(x,y,by)) {
            hits.clear();
            return true;
        }
        return scroll(by) || super.mouseScrolled(mx,my,dx,dy);
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (peek>0 && key!=GLFW.GLFW_KEY_ESCAPE) { peek=0;return true; }
        if (minecraft!=null && minecraft.options.keyInventory.matches(key,scan)) { onClose();return true; }
        if (showPack() && minecraft!=null)
            for (int i=0;i<9;i++) if(minecraft.options.keyHotbarSlots[i].matches(key,scan)) {
                MachineBelt.select(minecraft,i);
                return true;
            }
        if (page.controls() && focus>=0 && focus<hits.size()
                && deck.switches.key(hits.get(focus),key,(modifiers&GLFW.GLFW_MOD_SHIFT)!=0)) return true;
        if(key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT) {
            int direction=key==GLFW.GLFW_KEY_LEFT?-1:1;
            int index=Math.floorMod(Math.max(0,pages.indexOf(page))+direction,pages.size());
            selectPage(pages.get(index));
            return true;
        }
        int step=Math.max(1,visible()-fixed());
        if (key==GLFW.GLFW_KEY_PAGE_UP || key==GLFW.GLFW_KEY_UP) return scroll(key==GLFW.GLFW_KEY_UP?-1:-step);
        if (key==GLFW.GLFW_KEY_PAGE_DOWN || key==GLFW.GLFW_KEY_DOWN) return scroll(key==GLFW.GLFW_KEY_DOWN?1:step);
        if (key==GLFW.GLFW_KEY_HOME || key==GLFW.GLFW_KEY_END) return scroll(key==GLFW.GLFW_KEY_HOME?-last():last());
        if(key==GLFW.GLFW_KEY_TAB && !hits.isEmpty()) {
            boolean reverse=(modifiers&GLFW.GLFW_MOD_SHIFT)!=0;
            boolean inspect=(modifiers&GLFW.GLFW_MOD_CONTROL)!=0;
            for(int i=0;i<hits.size();i++) {
                focus=Math.floorMod(focus<0?reverse?-1:0:focus+(reverse?-1:1),hits.size());
                if(inspect || hits.get(focus).actionable()) break;
            }
            return true;
        }
        if (focus>=0 && focus<hits.size() && (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER
                || key==GLFW.GLFW_KEY_SPACE)) {
            var hit=hits.get(focus);
            return input.activate(hit,key==GLFW.GLFW_KEY_SPACE && hit.cell().right()!=null,
                    (modifiers&GLFW.GLFW_MOD_SHIFT)!=0,clock.getAsLong());
        }
        return super.keyPressed(key,scan,modifiers);
    }

    @Override protected void updateNarrationState(NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE,panel.name().copy().append(" · ").append(page.label()));
        if(peek>0) out.add(NarratedElementType.HINT,marker);
        else if(focus>=0 && focus<hits.size()) {
            var c=hits.get(focus).cell();
            out.add(NarratedElementType.HINT,c.name());
            if(c.hint()!=null) out.add(NarratedElementType.USAGE,c.hint());
        } else {
            out.add(NarratedElementType.HINT,panel.state().why());
            out.add(NarratedElementType.USAGE,tr("action.keys"));
        }
    }
}
