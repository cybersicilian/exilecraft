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

/** Browse without changing the physical pattern. Only the recognized rite can debit the cairn. */
final class HeartbloodScreen extends Screen {
    private static final int W=320,H=236;
    private static final String[] ROMAN={"–","I","II","III","IV","V"};
    private Panel panel;
    private int page,leaf=1,selected,x,y,time,received,notice;
    private final Control[] rows=new Control[com.cybersicilian.exile_core.crafting.HeartbloodMessages.RITES.size()];
    private Control cast;
    private final Control[] tiers=new Control[6];
    private Component hint;

    private HeartbloodScreen(Panel snapshot) {
        super(label("title"));
        panel=snapshot;
        page=snapshot.state()==State.BUILD ? 2 : 0;
        follow();
    }

    private void follow() {
        for (int i=0;i<panel.rites().size();i++) if (panel.rites().get(i).action()==panel.matched()) {
            selected=i;
            leaf=spell().leaf();
        }
    }

    static void show(Panel p) {
        Minecraft mc=Minecraft.getInstance();
        if (p.open()) mc.setScreen(new HeartbloodScreen(p));
        else if (mc.screen instanceof HeartbloodScreen s && s.panel.pos().equals(p.pos())) {
            if (s.watching() && p.state()==State.DONE) {
                s.onClose();
                return;
            }
            boolean follow=p.matched()!=s.panel.matched() || p.state()==State.CHANNEL;
            s.panel=p;
            if (follow) s.follow();
            s.received=s.time;
            if (p.state()==State.DONE || p.state()==State.QUIET || p.state()==State.BROKEN || p.state()==State.SPACE || p.state()==State.LIMIT) s.notice=s.time+35;
            s.refresh();
        }
    }

    private static Component label(String key,Object... args) {
        return Component.translatable(HeartbloodCircle.KEY+key,args);
    }

    private boolean channel() { return panel.state()==State.CHANNEL; }
    private boolean watching() { return channel() && panel.matched()==Action.TEMPEST; }
    private Spell spell() { return panel.rites().get(selected); }
    private boolean locked(Spell s) { return panel.state()==State.BUILD || s.tier()>panel.tier() || s.school().openAct()>panel.act() || s.action().star() && !panel.charged(); }
    private boolean bound(Spell s) {
        return s.action()==Action.STAR_RENEWAL ? panel.renewal() : s.action()==panel.primary();
    }
    private Component status() {
        Spell s=spell();
        if (panel.state()==State.BUILD) return label("state.build");
        if (s.tier()>panel.tier()) return label("state.tier",ROMAN[s.tier()]);
        if (s.school().openAct()>panel.act()) return label("state.locked",s.school().openAct());
        if (s.action().star() && !panel.charged()) return label("state.star");
        if (s.action().star() && bound(s) && panel.state()!=State.DONE) return label("star.bound");
        if (s.action()!=panel.matched()) return label("state.pattern");
        if(panel.state()==State.READY) return label("state.ready",String.format(Locale.ROOT,"%.1f",s.ticks()/20f));
        return label("state."+panel.state().name().toLowerCase(Locale.ROOT));
    }

    @Override protected void init() {
        x=(width-W)/2;
        y=(height-H)/2;
        for(int i=0;i<tiers.length;i++) tiers[i]=addRenderableWidget(new Control(x+29+20*i,y+41,20,15,10+i,i==5 ? label("star.tab") : label("tier",ROMAN[i+1])));
        for(int i=0;i<rows.length;i++) rows[i]=addRenderableWidget(new Control(x+30,y+58,119,22,20+i,Component.empty()));
        addRenderableWidget(new Control(x+26,y+176,35,16,1,label("blood")));
        addRenderableWidget(new Control(x+63,y+176,39,16,2,label("layers")));
        addRenderableWidget(new Control(x+102,y+176,46,16,3,label("fittings")));
        tiers[5].setTooltip(Tooltip.create(label("star.help")));
        cast=addRenderableWidget(new Control(x+181,y+177,103,16,-1,status()));
        refresh();
    }

    private void refresh() {
        int n=0;
        int count=(int)panel.rites().stream().filter(s -> s.leaf()==leaf).count();
        for(int i=0;i<tiers.length;i++) tiers[i].active=!channel() || leaf==i+1;
        for(int i=0;i<rows.length;i++) {
            var s=panel.rites().get(i);
            var row=rows[i];
            row.visible=s.leaf()==leaf;
            if(!row.visible) continue;
            row.setHeight(Math.min(22,112/Math.max(1,count)));
            row.setY(y+58+row.getHeight()*n++);
            row.active=!channel() || i==selected;
            row.setMessage(label(s.action().key()));
            row.setTooltip(Tooltip.create(label("inspect",row.getMessage(),ROMAN[s.tier()],s.school().openAct())));
        }
        // Leave the world visible through the cast. Move the actual button so
        // its mouse target, keyboard focus, tooltip and narration travel with it.
        boolean watch=watching();
        for (var child : children()) if (child instanceof Control control && control!=cast && control.id<20)
            control.visible=!watch;
        if (watch) {
            page=0;
            for (var row : rows) row.visible=false;
            if (getFocused()!=null && getFocused()!=cast) setFocused(cast);
        }
        cast.setPosition(watch ? width/2+12 : x+181,watch ? height-55 : y+177);
        cast.visible=page==0;
        cast.active=channel() || panel.state()==State.READY && spell().action()==panel.matched();
        cast.setMessage(status());
        cast.setTooltip(Tooltip.create(channel() ? label("cancel_tip") :
                panel.state()==State.SKY ? label("sky_help") :
                spell().action()==Action.SOUL_STITCH && panel.state()!=State.OFFERING ? label("soul_help") :
                spell().count()>0 ? offering(spell()) : label(cast.active ? "cast_tip" : "reusable")));
    }

    private void send(Action action) { PacketDistributor.sendToServer(new Cast(panel.pos(),action)); }

    @Override public Component getNarrationMessage() {
        if(page==3) return title.copy().append(" ").append(label("rod_help")).append(" ").append(label("tap_help")).append(" ").append(label("chime"));
        if(page!=0) return title.copy().append(" ").append(label(page==2 ? "plan" : "transfer"));
        var s=spell();
        var narration=title.copy().append(" ").append(detail(s)).append(" ").append(label("speak",label(s.action().key()),status(),
                Integer.bitCount(panel.cups()),s.blood(),s.cost(),offering(s)));
        if(s.action().ward() || s.action().aid() || s.action().spawns()) narration.append(" ").append(help(s));
        if(s.action().star()) narration.append(" ").append(label("star.help"));
        if(s.action().ward()) narration.append(" ").append(label("ward_help"));
        return narration;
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

    private void center(GuiGraphics g,Component c,int cx,int top,int color) {
        g.drawString(font,c,cx-font.width(c)/2,top,opaque(color),false);
    }
    private boolean inside(int mx,int my,int l,int top,int w,int h) {
        return mx>=l && mx<l+w && my>=top && my<top+h;
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float pt) {
        if (!watching()) g.fill(0,0,width,height,0x8304040D);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        hint=null;
        if (watching()) {
            Spell rite=spell();
            int l=width/2-115, top=height-55;
            float elapsed=Math.min(rite.ticks(),panel.elapsed()+Math.min(5,time+pt-received));
            float part=elapsed/rite.ticks();
            int tint=ink(rite.action());
            g.fill(l-4,top-4,l+234,top+20,0xE3100E1C);
            emblem(g,l+8,top+8,16,rite.action());
            text(g,label(rite.action().key()),l+20,top+1,Dusk.GILT_HI,58);
            text(g,label("ratio",(int)(part*rite.cost()),rite.cost()),l+79,top+1,tint,42);
            DuskArt.bar(g,l+20,top+12,98,2,part,tint,false);
            super.render(g,mx,my,pt);
            return;
        }
        book(g,x,y);
        center(g,title,x+88,y+27,RED);
        g.fill(x+40,y+172,x+136,y+173,0x70622D1C);
        DuskArt.diamond(g,x+88,y+172,2,opaque(RED));
        if(page==1) {
            blood(g,time+pt);
            if(inside(mx,my,x+180,y+35,104,75)) hint=label("pipe_help");
        }
        else if(page==2) layers(g,mx,my);
        else if(page==3) fittings(g,mx,my);
        else ritual(g,mx,my,time+pt);
        super.render(g,mx,my,pt);
        if(hint!=null) g.renderTooltip(font,hint,mx,my);
    }

    private Component help(Spell s) {
        if (!s.action().spawns()) return label(s.action().key()+".help",s.seconds(),s.radius());
        return label(s.action().key()+".help",s.seconds(),s.radius()).copy().append(" ")
                .append(panel.charged() ? label("spawn.bound") : label("spawn.timed",s.seconds()));
    }

    private Component detail(Spell s) {
        if (s.action().spawns() && panel.charged()) return label("spawn.range",s.radius());
        if (s.action().star()) return label("star.range",s.radius(),
                panel.tier()==5 && s.action()!=Action.STAR_RENEWAL ? "II" : "I");
        return label(s.action().key()+".detail",s.seconds(),s.radius());
    }

    private Component soulName() {
        var id=net.minecraft.resources.ResourceLocation.tryParse(panel.soul());
        return id==null ? label("no_soul") : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                .map(type -> type.getDescription()).orElse(label("no_soul"));
    }

    private void ritual(GuiGraphics g,int mx,int my,float t) {
        if (!(minecraft.level.getBlockEntity(panel.pos()) instanceof CraftingStumpBlockEntity tray)) return;
        Spell s=spell();
        int cx=x+232,accent=ink(s.action());
        float elapsed=channel() ? Math.min(s.ticks(),panel.elapsed()+Math.min(5,t-received)) : 0;
        float progress=elapsed/s.ticks();
        DuskArt.spaced(g,font,label(s.action().key()),cx,y+25,opaque(Dusk.GILT_HI),1);
        stars(g,cx,y+65,s.action(),t,progress);
        if (channel() && s.action().sign!=null) {
            s.action().sign.draw(progress,(dx,dy,dz,size)->{
                int l=cx+(int)Math.round(19*dx), top=y+65-(int)Math.round(19*(dy-1.16)-4*dz);
                g.fill(l-1,top-1,l+1,top+1,opaque(accent));
            });
        } else emblem(g,cx,y+65,48,s.action());
        center(g,detail(s),cx,y+98,Dusk.TEXT);
        Component line=s.action().ward() ? label("ward") : s.action().weather() ? label(panel.localSky() ? "local" : "world") :
                s.action()==Action.SOUL_STITCH ? soulName() : s.count()>0 ? new ItemStack(s.offering()).getHoverName() :
                label("focus_hint");
        if(s.action().star()) line=label(!panel.charged() ? "state.star" : bound(s) ?
                (panel.tier()<s.tier() ? "dormant" : "star.bound") :
                s.action()==Action.STAR_RENEWAL ? "star.secondary" : "star.primary");
        if(channel() && !s.action().weather() && s.action()!=Action.SOUL_STITCH)
            line=label("time",String.format(Locale.ROOT,"%.1f",(s.ticks()-elapsed)/20f));
        if(font.width(line)>115) line=Component.literal(font.plainSubstrByWidth(line.getString(),107)+"…");
        center(g,line,cx,y+109,accent);
        if(inside(mx,my,cx-56,y+35,112,84)) {
            if(s.action().star()) hint=label("star.help");
            else if(s.action().ward()) hint=label(s.action().key()+".help").copy().append(" ").append(label("ward_help"));
            else if(s.action().aid() || s.action().spawns()) hint=help(s);
            else hint=s.action()==Action.SOUL_STITCH ? label("soul_help") :
                    s.action().weather() ? label("sky_help") : label("reusable");
        }
        for(int i=0;i<6;i++) {
            int l=cx-30+i%3*21,top=y+121+i/3*19;
            var need=new ItemStack(s.pattern().get(i));
            var actual=tray.item(i/3,i%3);
            boolean fit=actual.is(need.getItem()) && actual.getCount()==1;
            g.fill(l,top,l+18,top+18,0xff080915);
            g.fill(l+1,top+1,l+18,top+18,0xff534254);
            g.fill(l+1,top+1,l+17,top+17,0xff100e1c);
            int mark=fit ? Dusk.GILT : actual.isEmpty() ? 0x60544C : ROSE;
            for(int corner=0;corner<4;corner++) {
                int dx=corner%2==0 ? l : l+17,dy=corner<2 ? top : top+17;
                g.fill(dx,dy,dx+(corner%2==0 ? 4 : -3),dy+1,opaque(mark));
                g.fill(dx,dy,dx+1,dy+(corner<2 ? 4 : -3),opaque(mark));
            }
            g.renderItem(need,l+1,top+1);
            if(!fit) g.fill(l+1,top+1,l+17,top+17,0x5909080C);
            else DuskArt.diamond(g,l+16,top+16,1,opaque(accent));
            if(inside(mx,my,l,top,18,18)) hint=label(fit ? "set" : "place",need.getHoverName());
        }
        for(int i=0;i<4;i++) {
            int l=cx+(i%2==0 ? -46 : 46),top=y+129+i/2*19;
            boolean full=(panel.cups() & 1<<i)!=0;
            cup(g,l,top,1,full,t);
            if(inside(mx,my,l-7,top-7,15,15)) hint=label(full ? "draw" : "pour");
        }
        int top=y+164;
        emblem(g,cx-46,top+3,16,Action.NONE);
        text(g,label("count",s.blood()),cx-37,top,Integer.bitCount(panel.cups())<s.blood() ? ROSE : Dusk.TEXT,20);
        if(inside(mx,my,cx-55,top-4,32,16)) hint=label("cost",Integer.bitCount(panel.cups()),s.blood());
        if(s.count()>0) {
            g.renderItem(new ItemStack(s.offering()),cx-21,top-5);
            text(g,label("count",s.count()),cx-4,top,panel.state()==State.OFFERING ? ROSE : Dusk.TEXT,18);
            if(inside(mx,my,cx-22,top-4,34,16)) hint=offering(s);
        }
        DuskArt.diamond(g,cx+19,top+3,3,opaque(Dusk.RARE));
        text(g,channel() ? label("ratio",(int)(progress*s.cost()),s.cost()) : label("price",s.cost()),cx+25,top,accent,34);
        if(inside(mx,my,cx+14,top-4,43,16)) hint=label("mana",panel.mana(),s.cost());
    }

    private void blood(GuiGraphics g,float t) {
        int cx=x+232;
        center(g,label("stored",Integer.bitCount(panel.cups())),cx,y+26,Dusk.GILT_HI);
        cup(g,cx,y+63,3,panel.cups()!=0,t);
        for(int i=0;i<4;i++) cup(g,cx-30+i*20,y+97,1,(panel.cups()&1<<i)!=0,t);
        center(g,label("basin"),cx,y+111,Dusk.GILT_HI);
        center(g,label("feed"),cx,y+123,Dusk.TEXT);
        center(g,label("hunt"),cx,y+134,Dusk.TEXT);
        g.renderItem(new ItemStack(Items.GLASS_BOTTLE),cx-21,y+146);
        g.renderItem(new ItemStack(CraftingRegistry.BLOOD_VESSEL.get()),cx+5,y+146);
        center(g,label("bottle"),cx,y+166,Dusk.TEXT);
        center(g,label("decant"),cx,y+178,Dusk.TEXT);
    }

    private void fittings(GuiGraphics g,int mx,int my) {
        int cx=x+232;
        center(g,label("fittings"),cx,y+26,Dusk.GILT_HI);
        g.renderItem(new ItemStack(Items.LIGHTNING_ROD),cx-50,y+45);
        text(g,label("rod"),cx-29,y+41,Dusk.GILT_HI,84);
        int required=panel.rites().stream().filter(r->r.action()==panel.ward()).mapToInt(Spell::tier).findFirst().orElse(2);
        text(g,fit(panel.rod(),required),cx-29,y+53,Dusk.TEXT,84);
        Action ward=panel.ward();
        center(g,label(ward==Action.NONE ? "plain" : ward.key()),cx,y+68,Dusk.TEXT);
        center(g,label("rounds",panel.shots()+(ward==Action.NONE ? 4*Integer.bitCount(panel.cups()) : 0)),cx,y+79,Dusk.GILT_HI);
        if(inside(mx,my,cx-54,y+38,108,52)) hint=label("rod_help");
        g.renderItem(new ItemStack(Items.IRON_BARS),cx-50,y+98);
        g.renderItem(new ItemStack(Items.BONE_BLOCK),cx-50,y+114);
        text(g,label("tap"),cx-29,y+100,Dusk.GILT_HI,84);
        text(g,fit(panel.tap(),3),cx-29,y+112,Dusk.TEXT,84);
        text(g,label("tap_rate"),cx-29,y+124,Dusk.TEXT,84);
        if(inside(mx,my,cx-54,y+95,108,42)) hint=label("tap_help");
        g.renderItem(new ItemStack(Items.RED_STAINED_GLASS),cx-39,y+149);
        g.renderItem(new ItemStack(Items.END_ROD),cx+23,y+149);
        g.renderItem(new ItemStack(Items.AMETHYST_SHARD),cx-8,y+149);
        center(g,label("chime_short"),cx,y+171,Dusk.GILT_HI);
        if(inside(mx,my,cx-54,y+141,108,46))
            hint=label(mx<cx-17 ? "link_help" : mx>cx+17 ? "coil_help" : "chime");
    }

    private Component fit(boolean present,int tier) {
        return label(!present ? "missing" : panel.state()==State.BUILD || panel.tier()<tier ? "dormant" : "ready");
    }

    private void layers(GuiGraphics g,int mx,int my) {
        int cx=x+232,ready=0;
        center(g,label("layers"),cx,y+26,Dusk.GILT_HI);
        for(int i=0;i<9;i++) {
            int l=cx-26+i%3*18,top=y+37+i/3*18;
            Block b=i==4 ? Blocks.CHISELED_STONE_BRICKS : i%2==0 ? Blocks.COPPER_GRATE : Blocks.STONE_BRICKS;
            boolean set=panel.state()!=State.BUILD || minecraft.level.getBlockState(panel.pos().offset(i%3-1,-1,i/3-1)).is(b);
            g.renderItem(new ItemStack(b),l,top);
            if(set){ ready++; DuskArt.diamond(g,l+15,top+15,1,opaque(Dusk.GILT_HI)); }
            if(inside(mx,my,l,top,18,18)) hint=b.getName();
        }
        center(g,label("frame",ready,panel.pots()),cx,y+92,Dusk.TEXT);
        center(g,label(panel.state()==State.BUILD ? "strike" : "formed"),cx,y+103,Dusk.GILT_HI);
        if(inside(mx,my,cx-55,y+90,110,22)) hint=label("plan");
        for(int i=0;i<panel.courses().size();i++) course(g,mx,my,i+2);
    }

    private void course(GuiGraphics g,int mx,int my,int n) {
        var course=panel.courses().get(n-2);
        var field=new ItemStack(course.field());
        var corner=new ItemStack(course.corners());
        int top=y+116+19*(n-2),done=course.placed(),total=(2*n+1)*(2*n+1);
        int l=x+180;
        g.renderItem(field,l,top);
        g.renderItem(corner,l+18,top);
        text(g,label("course",ROMAN[n],done,total),l+39,top+3,Dusk.TEXT,70);
        DuskArt.bar(g,l+39,top+14,60,2,done/(float)total,Dusk.GILT,false);
        if(inside(mx,my,l,top,104,19)) hint=label("materials",total-4,field.getHoverName(),corner.getHoverName());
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
            if(id>=10) {
                if(id>=20) selected=id-20;
                else {
                    leaf=id-9;
                    if(spell().leaf()!=leaf) for(int i=0;i<rows.length;i++)
                        if(panel.rites().get(i).leaf()==leaf){ selected=i; break; }
                    if(panel.rites().stream().anyMatch(s -> s.leaf()==leaf && s.action()==panel.matched())) follow();
                }
                page=0;
            } else page=page==id ? 0 : id;
            refresh();
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float pt) {
            int l=getX(),top=getY();
            boolean lit=isHoveredOrFocused() && active;
            if(id>=20) {
                Spell s=panel.rites().get(id-20);
                boolean chosen=id-20==selected && page==0;
                if(chosen) ribbon(g,l,top+1,width,height-2,lit);
                else if(lit) g.fill(l,top+1,l+width,top+height-1,0x307D3017);
                emblem(g,l+12,top+height/2,16,s.action());
                text(g,getMessage(),l+26,top+height/2-4,chosen ? Dusk.GILT_HI : locked(s) ? FADED : INK,80);
                int x0=l+109,yy=top+height/2,color=opaque(chosen ? Dusk.GILT_HI : RED);
                if(locked(s)) {
                    DuskArt.box(g,x0-2,yy-4,5,6,color);
                    g.fill(x0-3,yy,x0+4,yy+5,color);
                } else if(s.action().star() && bound(s)) DuskArt.diamond(g,x0,yy,4,color);
                else if(s.action()==panel.matched()) DuskArt.diamond(g,x0,yy,2,color);
                return;
            }
            if(id>=0) {
                boolean selectedTab=id>=10 ? id-9==leaf && page==0 : id==page;
                if(id==15) g.renderItem(new ItemStack(Items.NETHER_STAR),l+2,top-1);
                else center(g,getMessage(),l+width/2,top+4,selectedTab || lit ? RED : INK);
                if(selectedTab || lit) g.fill(l+5,top+height-1,l+width-5,top+height,opaque(RED));
                return;
            }
            if(active) ribbon(g,l,top,width,height,lit);
            int color=active ? Dusk.GILT_HI : Dusk.TEXT;
            center(g,getMessage(),l+width/2,top+4,color);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
