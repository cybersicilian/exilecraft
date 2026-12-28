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

import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import net.minecraft.world.item.Items;
import static com.cybersicilian.exile_core.crafting.client.PlinthArt.*;

/** Browse without changing the physical pattern. Only the recognized rite can debit the plinth. */
final class HeartbloodScreen extends Screen {
    private static final int W=316,H=226;
    private static final String[] ROMAN={"–","I","II","III"};
    private static final String[] TABS={"rites","blood","layers"};
    private Panel panel;
    private int page,selected,x,y,time,received,notice;
    private final Control[] rows=new Control[com.cybersicilian.exile_core.crafting.HeartbloodMessages.RITES.size()];
    private Control cast;
    private Component hint;

    private HeartbloodScreen(Panel snapshot) {
        super(label("title"));
        panel=snapshot;
        page=snapshot.state()==State.BUILD ? 2 : 0;
        follow();
    }

    private void follow() {
        for (int i=0;i<panel.rites().size();i++) if (panel.rites().get(i).action()==panel.matched()) selected=i;
    }

    static void show(Panel p) {
        Minecraft mc=Minecraft.getInstance();
        if (p.open()) mc.setScreen(new HeartbloodScreen(p));
        else if (mc.screen instanceof HeartbloodScreen s && s.panel.pos().equals(p.pos())) {
            boolean follow=p.matched()!=s.panel.matched() || p.state()==State.CHANNEL;
            s.panel=p;
            if (follow) s.follow();
            s.received=s.time;
            if (p.state()==State.DONE || p.state()==State.QUIET || p.state()==State.BROKEN) s.notice=s.time+35;
            s.refresh();
        }
    }

    private static Component label(String key,Object... args) {
        return Component.translatable(HeartbloodCircle.KEY+key,args);
    }

    private boolean channel() { return panel.state()==State.CHANNEL; }
    private Spell spell() { return panel.rites().get(selected); }
    private boolean locked(Spell s) { return s.tier()>panel.tier() || s.school().openAct()>panel.act(); }
    private Component status() {
        Spell s=spell();
        if (panel.state()==State.BUILD) return label("state.build");
        if (s.tier()>panel.tier()) return label("state.tier",ROMAN[s.tier()]);
        if (s.school().openAct()>panel.act()) return label("state.locked",s.school().openAct());
        if (s.action()!=panel.matched()) return label("state.pattern");
        return label("state."+panel.state().name().toLowerCase(Locale.ROOT));
    }

    @Override protected void init() {
        x=(width-W)/2;
        y=(height-H)/2;
        for(int i=0;i<3;i++) addRenderableWidget(new Control(x+157+49*i,y+7,49,17,i,label(TABS[i])));
        for(int i=0;i<rows.length;i++) {
            Spell s=panel.rites().get(i);
            rows[i]=addRenderableWidget(new Control(x+10,y+43+i*16+i/3*14,94,16,3+i,label(s.action().key())));
        }
        cast=addRenderableWidget(new Control(x+119,y+194,184,20,-1,status()));
        refresh();
    }

    private void refresh() {
        for(int i=0;i<rows.length;i++) {
            rows[i].visible=page==0;
            rows[i].active=!channel() || i==selected;
            var s=panel.rites().get(i);
            rows[i].setTooltip(Tooltip.create(label("inspect",label(s.action().key()),ROMAN[s.tier()],s.school().openAct())));
        }
        cast.visible=page==0;
        cast.active=channel() || panel.state()==State.READY && spell().action()==panel.matched();
        cast.setMessage(status());
        cast.setTooltip(Tooltip.create(channel() ? label("cancel_tip") :
                spell().count()>0 && (cast.active || panel.state()==State.OFFERING) ? offering(spell()) :
                label(cast.active ? "cast_tip" : "reusable")));
    }

    private void send(Action action) { PacketDistributor.sendToServer(new Cast(panel.pos(),action)); }

    @Override public Component getNarrationMessage() {
        if(page!=0) return title.copy().append(" ").append(label(page==2 ? "plan" : "transfer"));
        var s=spell();
        return title.copy().append(" ").append(label("speak",label(s.action().key()),status(),
                Integer.bitCount(panel.cups()),s.blood(),s.cost(),offering(s)));
    }

    private Component offering(Spell s) {
        return s.count()==0 ? label("basic") : label("offhand",s.count(),new ItemStack(s.offering()).getHoverName());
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

        seal(g,x+19,y+15,Action.HEART_WARD,ROSE);
        DuskArt.spaced(g,font,title,x+88,y+12,opaque(Dusk.GILT_HI),1);
        DuskArt.rule(g,x+11,y+28,W-22);
        if(page==2) foundations(g,mx,my);
        else if(page==1) blood(g,time+partial);
        else ritual(g,mx,my,time+partial);
        super.render(g,mx,my,partial);
        if (hint!=null) g.renderTooltip(font,hint,mx,my);
    }

    private void center(GuiGraphics g,Component c,int cx,int top,int color) {
        g.drawString(font,c,cx-font.width(c)/2,top,opaque(color),false);
    }
    private boolean inside(int mx,int my,int l,int top,int w,int h) {
        return mx>=l && mx<l+w && my>=top && my<top+h;
    }

    private void ritual(GuiGraphics g,int mx,int my,float t) {
        if (!(minecraft.level.getBlockEntity(panel.pos()) instanceof CraftingStumpBlockEntity tray)) return;
        g.fill(x+109,y+35,x+110,y+214,opaque(Dusk.SLOT_EDGE));
        for(int i=0;i<3;i++) {
            int top=y+36+i*62;
            boolean built=panel.state()!=State.BUILD && i<panel.tier();
            DuskArt.diamond(g,x+16,top+2,2,opaque(built ? Dusk.GILT : Dusk.MARK));
            text(g,label("tier",ROMAN[i+1]),x+23,top-1,built ? Dusk.HEADING : Dusk.MUTED,64);
            g.fill(x+64,top+3,x+101,top+4,opaque(built ? Dusk.GILT_DIM : Dusk.SLOT_EDGE));
        }
        Spell s=spell();
        int ink=ink(s.action()),cx=x+211,cy=y+111;
        DuskArt.spaced(g,font,label(s.action().key()),cx,y+35,opaque(ink),1);
        center(g,label(s.action().key()+".detail",s.seconds(),s.radius()),cx,y+48,Dusk.TEXT);
        float elapsed=channel() ? Math.min(s.ticks(),panel.elapsed()+Math.min(5,t-received)) : 0;
        float progress=elapsed/s.ticks();
        dial(g,cx,cy,ink,t,progress,panel.cups());
        for(int i=0;i<4;i++) {
            int l=cx+(i%2==0 ? -70 : 70),top=cy+(i<2 ? -25 : 25);
            boolean full=(panel.cups() & 1<<i)!=0;
            chalice(g,l,top,full,t);
            if(inside(mx,my,l-9,top-9,19,19)) hint=label(full ? "draw" : "pour");
        }
        for(int i=0;i<6;i++) {
            int l=cx-35+i%3*25,top=cy-22+i/3*24;
            ItemStack need=new ItemStack(s.pattern().get(i));
            ItemStack actual=tray.item(i/3,i%3);
            boolean fit=actual.is(need.getItem()) && actual.getCount()==1;
            DuskArt.slot(g,l,top,21,21);
            g.renderItem(need,l+3,top+3);
            if(fit) {
                DuskArt.box(g,l,top,21,21,opaque(Dusk.GILT_DIM));
                DuskArt.diamond(g,l+18,top+18,1,opaque(ink));
            } else {
                g.fill(l+1,top+1,l+20,top+20,0x64090504);
                if(!actual.isEmpty()) DuskArt.box(g,l,top,21,21,opaque(Dusk.HEALTH));
            }
            if(inside(mx,my,l,top,21,21)) hint=label(fit ? "set" : "place",need.getHoverName());
        }
        int top=y+167;
        int balance=Integer.bitCount(panel.cups());
        seal(g,x+126,top+4,Action.HEART_WARD,ROSE);
        text(g,label("count",s.blood()),x+135,top+1,balance>=s.blood() ? Dusk.TEXT : ROSE,35);
        if(inside(mx,my,x+119,top-3,45,17)) hint=label("cost",balance,s.blood());
        if(s.count()>0) {
            g.renderItem(new ItemStack(s.offering()),x+164,top-4);
            text(g,label("count",s.count()),x+182,top+1,panel.state()==State.OFFERING ? ROSE : Dusk.TEXT,23);
            if(inside(mx,my,x+164,top-4,40,18)) hint=offering(s);
        }
        DuskArt.diamond(g,x+211,top+4,4,opaque(Dusk.MANA));
        DuskArt.diamond(g,x+211,top+4,1,opaque(Dusk.SLOT));
        int paid=(int)(s.cost()*progress);
        text(g,channel() ? label("ratio",paid,s.cost()) : label("price",s.cost()),x+220,top+1,Dusk.RARE,49);
        if(inside(mx,my,x+205,top-4,57,18)) hint=label("mana",panel.mana(),s.cost());
        right(g,label("time",String.format(Locale.ROOT,"%.1f",(s.ticks()-elapsed)/20f)),x+301,top+1,Dusk.TEXT);
        if(channel()) DuskArt.bar(g,x+120,y+183,182,4,progress,ink,false);
        else DuskArt.rule(g,x+121,y+185,180);
    }

    private void blood(GuiGraphics g,float t) {
        int cx=x+158;
        DuskArt.spaced(g,font,label("stored",Integer.bitCount(panel.cups())),cx,y+40,opaque(Dusk.GILT_HI),1);
        for(int i=0;i<4;i++) chalice(g,cx-48+32*i,y+65,(panel.cups()&1<<i)!=0,t);
        DuskArt.rule(g,x+28,y+85,260);
        g.renderItem(new ItemStack(Items.ROTTEN_FLESH),x+23,y+100);
        g.renderItem(new ItemStack(Items.SPIDER_EYE),x+42,y+100);
        text(g,label("basin"),x+69,y+95,Dusk.HEADING,230);
        text(g,label("feed"),x+69,y+108,Dusk.TEXT,230);
        text(g,label("hunt"),x+69,y+120,Dusk.TEXT,230);
        DuskArt.rule(g,x+28,y+137,260);
        g.renderItem(new ItemStack(Items.GLASS_BOTTLE),x+23,y+151);
        g.renderItem(new ItemStack(CraftingRegistry.BLOOD_VESSEL.get()),x+42,y+151);
        text(g,label("vessel"),x+69,y+147,Dusk.HEADING,230);
        text(g,label("draw"),x+69,y+160,Dusk.TEXT,230);
        text(g,label("pour"),x+69,y+172,Dusk.TEXT,230);
        DuskArt.rule(g,x+28,y+190,260);
        center(g,label("consent"),cx,y+201,Dusk.MUTED);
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
        text(g,label(formed ? "formed" : "strike"),x+96,y+87,formed ? Dusk.UNCOMMON : ROSE,201);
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

    private final class Control extends AbstractButton {
        private final int id;
        Control(int l,int top,int w,int h,int id,Component message) {
            super(l,top,w,h,message);
            this.id=id;
        }
        @Override public void onPress() {
            if(!active) return;
            if(id<0) {
                active=false;
                send(channel() ? Action.CANCEL : panel.matched());
                return;
            }
            if(id<3) page=id;
            else selected=id-3;
            refresh();
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float pt) {
            int l=getX(),top=getY();
            boolean lit=isHoveredOrFocused() && active;
            if(id>=3) {
                Spell s=panel.rites().get(id-3);
                boolean chosen=id-3==selected;
                int ink=ink(s.action());
                if(lit || chosen) g.fill(l,top,l+width,top+height,opaque(lit ? Dusk.BUTTON_LIT : Dusk.SLOT_HI));
                if(chosen) g.fill(l,top+1,l+2,top+height-1,opaque(ink));
                seal(g,l+10,top+7,s.action(),locked(s) && !chosen ? Dusk.MUTED : ink);
                text(g,getMessage(),l+19,top+4,chosen ? Dusk.GILT_HI : locked(s) ? Dusk.MUTED : Dusk.TEXT,69);
                if(s.action()==panel.matched() && !locked(s)) DuskArt.diamond(g,l+89,top+8,2,opaque(ink));
                else if(locked(s)) {
                    DuskArt.box(g,l+87,top+4,5,6,opaque(Dusk.MUTED));
                    g.fill(l+86,top+7,l+93,top+12,opaque(Dusk.MUTED));
                }
                return;
            }
            if(id>=0) {
                if(id==page || lit) g.fill(l+5,top+height,l+width-5,top+height+1,opaque(Dusk.GILT));
                center(g,getMessage(),l+width/2,top+5,id==page || lit ? Dusk.GILT_HI : Dusk.MUTED);
                return;
            }
            g.fill(l,top,l+width,top+height,opaque(lit ? Dusk.BUTTON_LIT : Dusk.BUTTON_DARK));
            DuskArt.box(g,l,top,width,height,opaque(lit ? Dusk.GILT_HI : active ? Dusk.GILT_DIM : Dusk.SLOT_EDGE));
            int color=active ? Dusk.GILT_HI : Dusk.TEXT;
            center(g,getMessage(),l+width/2,top+6,color);
            if(active) for(int sign : new int[]{-1,1})
                DuskArt.diamond(g,l+width/2+sign*79,top+9,2,opaque(ink(spell().action())));
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
