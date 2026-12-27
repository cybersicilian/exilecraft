package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Cast;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Panel;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.State;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

/** Both arrangements stay visible. Only the pattern actually in the world may channel. */
final class HeartbloodScreen extends Screen {
    private static final int W=312,H=216, RUBY=0xE85462, PALE=0xFFB2A2;
    private Panel panel;
    private boolean plan;
    private int x,y,time,received,notice;
    private ActionButton toggle,cast;
    private Component hint;

    private HeartbloodScreen(Panel snapshot) {
        super(label("title"));
        panel=snapshot;
        plan=snapshot.state()==State.BUILD;
    }

    static void show(Panel p) {
        Minecraft mc=Minecraft.getInstance();
        if (p.open()) mc.setScreen(new HeartbloodScreen(p));
        else if (mc.screen instanceof HeartbloodScreen s && s.panel.pos().equals(p.pos())) {
            s.panel=p;
            s.received=s.time;
            if (p.state()==State.DONE || p.state()==State.QUIET || p.state()==State.BROKEN) s.notice=s.time+35;
            s.refresh();
        }
    }

    private static Component label(String key,Object... args) {
        return Component.translatable(HeartbloodCircle.KEY+key,args);
    }

    private static String name(Action action) { return action.name().toLowerCase(Locale.ROOT); }
    private boolean channel() { return panel.state()==State.CHANNEL; }
    private boolean storm() { return panel.matched()==Action.STORM_SIGHT; }
    private Spell spell() { return storm() ? panel.storm() : panel.feather(); }
    private boolean matched() { return storm() || panel.matched()==Action.FEATHERFALL; }
    private Component status() { return label("state."+panel.state().name().toLowerCase(Locale.ROOT)); }

    @Override protected void init() {
        x=(width-W)/2;
        y=(height-H)/2;
        toggle=addRenderableWidget(new ActionButton(x+228,y+8,72,16,()->{plan=!plan; refresh();}));
        cast=addRenderableWidget(new ActionButton(x+132,y+105,166,19,()->{
            cast.active=false;
            send(channel() ? Action.CANCEL : panel.matched());
        }));
        refresh();
    }

    private void refresh() {
        toggle.setMessage(label(plan ? "rites" : "layers"));
        cast.visible=!plan;
        cast.active=channel() || panel.state()==State.READY;
        cast.setMessage(status());
        cast.setTooltip(Tooltip.create(label(channel() ? "cancel_tip" : "cast_tip")));
    }

    private void send(Action action) { PacketDistributor.sendToServer(new Cast(panel.pos(),action)); }

    @Override public Component getNarrationMessage() {
        return title.copy().append(" ").append(plan ? label("plan") :
                label("speak",label(name(panel.matched())),status(),Integer.bitCount(panel.cups()),panel.mana()));
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (minecraft.player==null || minecraft.level==null || !minecraft.player.canInteractWithBlock(panel.pos(),0)
                || !(minecraft.level.getBlockEntity(panel.pos()) instanceof CraftingStumpBlockEntity be)
                || be.kind()!=StationKind.HEARTBLOOD_ALTAR) { onClose(); return; }
        time++;
        if (time>=notice && time-received>=10 && time%10==0) send(Action.REFRESH);
    }

    private void text(GuiGraphics g,Component c,int l,int top,int color,int limit) {
        String s=c.getString();
        if (font.width(s)>limit) s=font.plainSubstrByWidth(s,limit-6)+"…";
        g.drawString(font,s,l,top,opaque(color),false);
    }

    private void right(GuiGraphics g,Component c,int r,int top,int color) {
        g.drawString(font,c,r-font.width(c),top,opaque(color),false);
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float pt) {
        g.fill(0,0,width,height,0x5506000A);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        hint=null;
        DuskArt.panel(g,x,y,W,H,251);
        DuskArt.diamond(g,x+20,y+16,6,opaque(Dusk.GILT_DIM));
        DuskArt.diamond(g,x+20,y+16,4,opaque(Dusk.HEALTH));
        DuskArt.diamond(g,x+19,y+15,1,opaque(PALE));
        DuskArt.spaced(g,font,title,x+92,y+12,opaque(Dusk.GILT_HI),1);
        for (int i=0;i<3;i++)
            DuskArt.diamond(g,x+170+i*11,y+16,3,opaque(panel.state()!=State.BUILD && i<panel.tier() ? Dusk.GILT : Dusk.MARK));
        DuskArt.rule(g,x+11,y+28,W-22);
        if (plan) foundations(g,mx,my);
        else ritual(g,mx,my,partial);
        super.render(g,mx,my,partial);
        if (hint!=null) g.renderTooltip(font,hint,mx,my);
    }

    private void ritual(GuiGraphics g,int mx,int my,float partial) {
        var block=minecraft.level.getBlockEntity(panel.pos());
        if (!(block instanceof CraftingStumpBlockEntity tray)) return;
        int accent=!matched() ? Dusk.GILT : storm() ? Dusk.RARE : Dusk.UNCOMMON;
        g.drawCenteredString(font,label("wells"),x+62,y+36,opaque(Dusk.HEADING));
        for (int i=0;i<6;i++) {
            int l=x+22+28*(i%3),t=y+49+25*(i/3);
            DuskArt.slot(g,l,t,25,23);
            var item=tray.item(i/3,i%3);
            if (!item.isEmpty()) {
                g.renderItem(item,l+4,t+3);
                if (item.getCount()>1) g.renderItemDecorations(font,item,l+4,t+3);
                DuskArt.box(g,l,t,25,23,opaque(matched() ? accent : Dusk.GILT_DIM));
                if (inside(mx,my,l,t,25,23)) hint=item.getHoverName();
            }
        }
        g.fill(x+117,y+34,x+118,y+126,opaque(Dusk.SLOT_EDGE));
        for (int i=0;i<4;i++) chalice(g,x+21+22*i,y+104,(panel.cups() & 1<<i)!=0);
        if (inside(mx,my,x+15,y+99,95,27)) hint=label("sacrifice");
        text(g,label(name(panel.matched())),x+132,y+37,accent,101);
        if (matched()) right(g,Component.translatable("exile_core.spellcraft.school."+spell().school().id()),x+297,y+37,Dusk.MUTED);
        text(g,matched() ? label(name(panel.matched())+".detail",spell().seconds(),spell().radius()) :
                label("arrange"),x+132,y+51,Dusk.TEXT,167);
        int elapsed=channel() ? Math.min(spell().ticks(),panel.elapsed()+time-received) : 0;
        int cost=matched() ? spell().cost() : 0;
        int drawn=channel() ? elapsed*cost/spell().ticks() : 0;
        text(g,label(channel() ? "channel" : "resonance"),x+132,y+68,Dusk.RARE,94);
        right(g,matched() ? label("ratio",channel() ? drawn : panel.mana(),cost) :
                Component.literal(Integer.toString(panel.mana())),x+297,y+68,Dusk.TEXT);
        float f=channel() ? (elapsed+partial)/spell().ticks() : cost>0 ? (float)panel.mana()/cost : 0;
        DuskArt.bar(g,x+133,y+80,163,5,Math.min(1f,f),Dusk.MANA,false);
        if (channel()) DuskArt.diamond(g,x+133+Math.round(Math.min(1f,f)*163),y+82,3,opaque(Dusk.GILT_HI));
        text(g,label("blood",Integer.bitCount(panel.cups())),x+132,y+91,PALE,166);
        DuskArt.rule(g,x+11,y+132,W-22);
        recipe(g,panel.storm(),Action.STORM_SIGHT,x+11,y+140,Dusk.RARE,mx,my);
        recipe(g,panel.feather(),Action.FEATHERFALL,x+158,y+140,Dusk.UNCOMMON,mx,my);
        DuskArt.rule(g,x+11,y+188,W-22);
        text(g,label(channel() ? "hold" : panel.cups()==0 ? "feed" : "reusable"),x+14,y+196,Dusk.TEXT,285);
    }

    private static boolean inside(int mx,int my,int left,int top,int w,int h) {
        return mx>=left && my>=top && mx<left+w && my<top+h;
    }

    private static void chalice(GuiGraphics g,int l,int t,boolean full) {
        int metal=opaque(full ? Dusk.GILT : Dusk.GILT_DIM);
        g.fill(l,t,l+16,t+2,metal);
        g.fill(l+1,t+2,l+15,t+8,metal);
        g.fill(l+4,t+8,l+12,t+10,metal);
        g.fill(l+7,t+10,l+9,t+15,metal);
        g.fill(l+3,t+15,l+13,t+17,metal);
        g.fill(l+2,t+1,l+14,t+7,opaque(full ? Dusk.HEALTH : Dusk.SLOT));
        if (full) g.fill(l+3,t+1,l+13,t+3,opaque(RUBY));
    }

    private void recipe(GuiGraphics g,Spell spec,Action action,int l,int t,int color,int mx,int my) {
        if (panel.matched()==action) DuskArt.box(g,l,t,143,42,opaque(color));
        for (int i=0;i<6;i++) {
            int a=l+4+(i%3)*18,b=t+4+i/3*18;
            DuskArt.slot(g,a,b,17,17);
            ItemStack item=new ItemStack(spec.pattern().get(i));
            g.renderItem(item,a+1,b+1);
            if (inside(mx,my,a,b,17,17)) hint=item.getHoverName();
        }
        text(g,label(name(action)),l+62,t+7,color,78);
        text(g,label("price",spec.cost()),l+62,t+20,Dusk.TEXT,78);
        text(g,label("time",spec.ticks()/20f),l+62,t+30,Dusk.MUTED,78);
    }

    private void foundations(GuiGraphics g,int mx,int my) {
        int ready=0;
        boolean formed=panel.state()!=State.BUILD;
        for (int i=0;i<9;i++) {
            int l=x+16+i%3*23,t=y+38+i/3*23;
            Block b=i==4 ? Blocks.CHISELED_STONE_BRICKS : i%2==0 ? Blocks.COPPER_GRATE : Blocks.STONE_BRICKS;
            boolean placed=formed || minecraft.level.getBlockState(panel.pos().offset(i%3-1,-1,i/3-1)).is(b);
            DuskArt.slot(g,l,t,22,22);
            g.renderItem(new ItemStack(b),l+3,t+3);
            if (placed) { ready++; DuskArt.diamond(g,l+18,t+18,2,opaque(Dusk.GILT_HI)); }
            else g.fill(l+1,t+1,l+21,t+21,0x75000000);
            if (inside(mx,my,l,t,22,22)) hint=b.getName();
        }
        text(g,label("base",ready),x+96,y+40,Dusk.GILT_HI,201);
        text(g,label("pots",panel.pots()),x+96,y+55,Dusk.TEXT,201);
        text(g,label("center"),x+96,y+70,Dusk.TEXT,201);
        text(g,label(formed ? "formed" : "strike"),x+96,y+87,formed ? Dusk.UNCOMMON : PALE,201);
        DuskArt.rule(g,x+11,y+112,W-22);
        course(g,2,panel.lower(),25,Blocks.POLISHED_DEEPSLATE,Blocks.GOLD_BLOCK,y+120);
        course(g,3,panel.bottom(),49,Blocks.BLACKSTONE,Blocks.OBSIDIAN,y+155);
        DuskArt.rule(g,x+11,y+188,W-22);
        text(g,label("bonus"),x+14,y+196,Dusk.TEXT,285);
    }

    private void course(GuiGraphics g,int n,int done,int total,Block field,Block corner,int top) {
        g.renderItem(new ItemStack(field),x+14,top+5);
        g.renderItem(new ItemStack(corner),x+33,top+5);
        text(g,label("layer"+n),x+56,top,Dusk.HEADING,192);
        right(g,label("ratio",done,total),x+297,top,Dusk.TEXT);
        text(g,label("materials",total-4,field.getName(),corner.getName()),x+56,top+12,Dusk.TEXT,242);
        DuskArt.bar(g,x+56,top+24,240,3,done/(float)total,Dusk.GILT,false);
    }

    private final class ActionButton extends AbstractButton {
        private final Runnable click;
        ActionButton(int l,int t,int w,int h,Runnable click) { super(l,t,w,h,Component.empty()); this.click=click; }
        @Override public void onPress() { if (active) click.run(); }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float pt) {
            int l=getX(),t=getY();
            boolean lit=isHoveredOrFocused() && active;
            g.fill(l,t,l+width,t+height,opaque(lit ? Dusk.BUTTON_LIT : Dusk.BUTTON_DARK));
            DuskArt.box(g,l,t,width,height,opaque(lit ? Dusk.GILT_HI : active ? Dusk.GILT_DIM : Dusk.SLOT_EDGE));
            g.drawCenteredString(font,getMessage(),l+width/2,t+(height-8)/2,opaque(active ? Dusk.GILT_HI : Dusk.TEXT));
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
