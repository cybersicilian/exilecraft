package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile.rules.spellcraft.Weave.*;
import com.cybersicilian.exile_core.compat.ars.Spellforge;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.cybersicilian.exile_core.compat.client.Gilt.*;

/** The second leaf of a saved main-hand book. Leave the vanilla Ars editor and its draft underneath. */
public final class ForgeBook extends Screen {
    private static final String[] WARDS = {"Against Monsters","On Ground","In Rain","At Night",
        "Against Burning","Against Wounded","Against Life","Under Open Sky",
        "In Motion","Liquid Resonance","Stored Power","Ripe Crop"};
    private static String wardHint(Ward ward) {
        String title = WARDS[ward.ordinal()];
        return switch (ward) {
            case TURNING -> title+" · Hit a turning Create shaft, cog or machine.";
            case RESONANT -> title+" · Hit a face holding Liquid Resonance, such as a charged jar or pool.";
            case POWERED -> title+" · Hit a face with stored energy.";
            case RIPE -> title+" · Hit a fully grown crop.";
            default -> title;
        };
    }
    private static final String[] VESSELS = {"Sun Amber", "Rain Pearl", "Blood Ruby"};
    private static final String[] HELP = {"Always full. Choose one to three echoes.",
        "Stand in rain with the bound book. One stored drop pays for each echo, up to three.",
        "One echo per missing third of your health, rounded up. None at full health."};
    private final ItemStack[] icons = new ItemStack[Ward.values().length];
    private final ItemStack[] stones = new ItemStack[Vessel.values().length];
    private ForgeBill bill;
    private Gilt confirm;
    private int checkStock;

    private static ItemStack symbol(Ward ward) {
        String id = switch (ward) {
            case MONSTER -> "toomanyglyphs:glyph_filter_monster";
            case GROUND -> "toomanyglyphs:glyph_filter_block";
            case RAIN -> "ars_nouveau:water_essence";
            case NIGHT -> "not_enough_glyphs:glyph_filter_dark";
            case BURNING -> "ars_nouveau:fire_essence";
            case WOUNDED -> "exile_core:congealed_blood";
            case LIVING -> "toomanyglyphs:glyph_filter_living";
            case SKY -> "ars_nouveau:air_essence";
            case TURNING -> "create:cogwheel";
            case RESONANT -> "ars_nouveau:source_jar";
            case POWERED -> "createaddition:capacitor";
            case RIPE -> "farmersdelight:organic_compost";
        };
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id))
                .orElse(Items.BARRIER).getDefaultInstance();
    }
    private final AbstractCaster<?> caster;
    private final Map<Integer,Spellforge.Carrier> carriers = new HashMap<>();
    private final List<Integer> bolts = new ArrayList<>(), seals = new ArrayList<>();
    private final List<Strand> rows = new ArrayList<>();
    private final int stamp;
    private final String original;
    private int source, selected, page, price, x, y, leaf, pitch;
    private boolean quoted, waiting, undo, preview, replacing;
    private String note = "";
    private int timeout;
    private record Pick(Gilt button, int ward, int seal, ItemStack icon) {}
    private final List<Pick> picks = new ArrayList<>();
    private Pick held;
    private int strandAt(double mx,double my) {
        if (mx<x+leaf+10 || mx>=x+2*leaf-10 || my<y+47) return -1;
        int start=y+47;
        for (int i=0;i<rows.size();i++) {
            start+=pitch*(rows.get(i).wards().size()+2);
            if (my<start) return i;
        }
        return -1;
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if (!preview && button==0 && mx>=x+2*leaf-3 && mx<x+2*leaf+11 && my>=y+35) {
            int i=(int)(my-y-35)/23;
            if (i<rows.size()) { selected=i; rebuildWidgets(); return true; }
        }
        if (button==0 && !preview) for (var pick:picks) {
            if (pick.button.isMouseOver(mx,my)) {
                held=pick;
                setFocused(pick.button);
                return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {
        if (button!=0 || held==null) return super.mouseReleased(mx,my,button);
        Pick pick=held;
        held=null;
        if (pick.button.isMouseOver(mx,my)) pick.button.onPress();
        else {
            int target=strandAt(mx,my);
            if (target>=0) {
                selected=target;
                if (pick.seal>=0) seal(pick.seal);
                else if (!active().wards().contains(Ward.values()[pick.ward])) ward(Ward.values()[pick.ward]);
                else rebuildWidgets();
            }
        }
        return true;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        super.render(g,mx,my,tick);
        if (held == null && bill != null && mx >= x+leaf+11 && mx < x+2*leaf-11 && my >= y+28 && my < y+45)
            g.renderTooltip(font, font.split(Component.literal(bill.hint()), Math.min(202, width-26)), mx, my);
        if (held==null && !rows.isEmpty() && mx>=x+leaf+11 && mx<x+2*leaf-11 && my>=y+182 && my<y+195) {
            String hint=note.isEmpty()?costHint():note;
            g.renderTooltip(font,font.split(Component.literal(hint),Math.min(200,width-26)),mx,my);
        }
        if (held==null && preview && !rows.isEmpty() && mx>=x+11 && mx<x+leaf-11 && my>=y+10 && my<y+190) {
            String hint=projection().hint(my-y-11);
            if (!hint.isEmpty()) g.renderTooltip(font,font.split(Component.literal(hint),Math.min(200,width-26)),mx,my);
        }
        if (held != null) {
            g.pose().pushPose();
            g.pose().translate(0,0,350);
            g.renderItem(held.icon,mx-8,my-8);
            g.pose().popPose();
        }
    }
    private int vision;
    private boolean wet = true;
    private static final String[] TARGETS = {"Monster", "Ground", "Creature", "Burning Beast",
        "Moving Shaft", "Source Jar", "Power Cell", "Ripe Crop", "Live Motor"};
    private static final String[] WEATHER = {"Clear Sky", "Rain"};
    private Signs vision() {
        Set<Ward> signs = switch (vision) {
            case 4 -> Set.of(Ward.TURNING);
            case 5 -> Set.of(Ward.RESONANT);
            case 6 -> Set.of(Ward.POWERED);
            case 7 -> Set.of(Ward.RIPE);
            case 8 -> Set.of(Ward.TURNING, Ward.POWERED);
            default -> Set.of();
        };
        boolean ground = vision == 1 || !signs.isEmpty();
        return new Signs(vision==0 || vision==3, ground, wet, minecraft.level.isNight(),
            vision==3, vision==3, !ground, true, 3, 2, signs);
    }
    private void visionButton(int left,int top,int w,String label,String tooltip,Runnable action) {
        addRenderableWidget(new Gilt(left,top,w,16,label,tooltip,ItemStack.EMPTY,TEAL,false,true,action));
    }

    private ForgeVision projection() {
        var signs=vision();
        int match=weave().match(signs);
        int shown=match<0 ? selected : match;
        var strand=rows.get(shown);
        var bolt=carriers.get(source);
        int fee=Spellforge.fee(caster,weave(),shown,price);
        int seal=caster.getSpell(strand.seal()).getCost();
        int count=match<0 ? 0 : strand.count(signs);
        return new ForgeVision(Spellforge.circle(bolt,caster,weave()),match,bolt.cost(),seal,fee,count,
                name(strand.seal()),Spellforge.maximum(bolt,caster,weave(),price),
                bolt.total(Math.max(0,seal)+(long)fee,count),quoted,minecraft.level.isNight());
    }

    private String costHint() {
        if (preview) return projection().describe();
        int fee=Spellforge.fee(caster,weave(),selected,price);
        long each=Math.max(0,caster.getSpell(active().seal()).getCost())+(long)fee;
        return (quoted?"":"Estimate · ")+each+" Resonance per echo ×"+active().limit()
                +". Peak "+Spellforge.maximum(carriers.get(source),caster,weave(),price)+" Resonance.";
    }

    @Override public Component getNarrationMessage() {
        if (rows.isEmpty() || bill==null) return super.getNarrationMessage();
        var message=title.copy().append(". "+name(source)+". "+bill.hint());
        if (preview) message.append(" "+TARGETS[vision]+". "+(wet?"Rain. ":"Clear sky. "));
        message.append(" "+costHint());
        if (!note.isEmpty()) message.append(" "+note);
        return message;
    }

    public static void install() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            var s=e.getScreen();
            if (!(s instanceof FlightEditor.Book)) return;
            var mc = Minecraft.getInstance();
            if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof SpellBook)) return;
            e.addListener(Button.builder(Component.literal("Forge"), b -> {
                var stack = mc.player.getMainHandItem();
                if (stack.getItem() instanceof SpellBook) mc.pushGuiLayer(new ForgeBook(stack));
            }).bounds(Math.max(1,s.width/2-175),s.height/2+49,36,16)
                .tooltip(Tooltip.create(Component.literal("Bind saved spells together. Save new glyphs with Create first."))).build());
        });
    }

    /** Recalled strands are always drafts. Appraisal, confirmation and supplies remain in the Forge. */
    static void recall(ItemStack stack, Weave pattern) {
        var screen = new ForgeBook(stack);
        if (!screen.bolts.contains(pattern.source())
                || pattern.strands().stream().anyMatch(row -> !screen.seals.contains(row.seal()))) return;
        screen.source = pattern.source();
        screen.rows.clear();
        screen.rows.addAll(pattern.strands());
        screen.price = 0;
        screen.note = "Recalled. Appraise to bind.";
        Minecraft.getInstance().pushGuiLayer(screen);
    }

    private ForgeBook(ItemStack stack) {
        super(Component.literal("Spellforging"));
        var book = stack.copy();
        caster = SpellCasterRegistry.from(book);
        stamp = Spellforge.requestStamp(book, caster);
        for (int i=0; i<Math.min(10,caster.getMaxSlots()); i++) {
            if (Spellforge.fits(caster.getSpell(i),true)) {
                bolts.add(i);
                carriers.put(i, Spellforge.carrier(book, caster, i));
            }
            if (Spellforge.fits(caster.getSpell(i),false)) seals.add(i);
        }
        var data = Spellforge.data(stack);
        original = data.getString("pattern");
        var saved = Weave.decode(original).orElse(null);
        if (saved != null && bolts.contains(saved.source()) && saved.strands().stream().allMatch(r -> seals.contains(r.seal()))) {
            source = saved.source();
            rows.addAll(saved.strands());
            price = data.getInt("price");
            if (data.getInt("stamp") != Spellforge.stamp(caster)) note = "Spells changed. Bind again.";
        } else if (!bolts.isEmpty() && !seals.isEmpty()) {
            source = bolts.contains(caster.getCurrentSlot()) ? caster.getCurrentSlot() : bolts.getFirst();
            rows.add(new Strand(List.of(), Vessel.AMBER, 1, seals.getFirst()));
        }
    }

    private String name(int slot) {
        String n = caster.getSpell(slot).name();
        return n.isBlank() ? "Spell " + (slot+1) : n;
    }
    private String details(int slot) {
        var spell = caster.getSpell(slot);
        String words = String.join(" → ",spell.unsafeList().stream().map(p -> p.getLocaleName()).toList());
        var bolt = carriers.get(slot);
        String price = bolt == null ? spell.getCost()+" base Resonance"
                : bolt.cost()+" Resonance · Circle "+bolt.circle()+" before modifiers";
        return (slot+1) + ". " + name(slot) + "\n" + words + "\n" + price;
    }
    private ItemStack glyph(int slot) {
        var item = caster.getSpell(slot).unsafeList().get(1).getGlyph();
        return item == null ? Items.ENCHANTED_BOOK.getDefaultInstance() : item.getDefaultInstance();
    }
    private Weave weave() { return new Weave(source,rows); }
    private Strand active() { return rows.get(selected); }
    private void change() { preview=false; quoted=false; replacing=false; waiting=false; undo=false; price=0; note=""; rebuildWidgets(); }
    private void replace(Strand row) { rows.set(selected,row); change(); }
    private void ward(Ward ward) {
        var s=active();
        var list=new ArrayList<>(s.wards());
        if (!list.remove(ward)) {
            if (list.size()==3) { note="Three wards fit. Lift one first."; rebuildWidgets(); return; }
            list.add(ward);
        }
        replace(new Strand(list,s.vessel(),s.limit(),s.seal()));
    }
    private void seal(int i) { var s=active(); replace(new Strand(s.wards(),s.vessel(),s.limit(),i)); }
    private void echo() { var s=active(); replace(new Strand(s.wards(),s.vessel(),s.limit()%3+1,s.seal())); }
    private void vessel() {
        var s=active();
        replace(new Strand(s.wards(),Vessel.values()[(s.vessel().ordinal()+1)%3],s.limit(),s.seal()));
    }
    private void select(int n, Runnable edit) {
        if (preview) return;
        if (selected==n) edit.run();
        else { selected=n; undo=false; rebuildWidgets(); }
    }
    private void add() {
        rows.add(new Strand(List.of(),Vessel.AMBER,1,seals.getFirst()));
        selected=rows.size()-1;
        change();
    }
    private void request(int action) {
        if (waiting) return;
        if (action!=Spellforge.REMOVE) undo=false;
        if (action==Spellforge.BIND && !bill.ready()) { note="Check binding supplies."; return; }
        if (action==Spellforge.BIND && !original.isEmpty() && !original.equals(weave().encode()) && !replacing) {
            replacing=true; note="Press again to replace."; return;
        }
        if (action==Spellforge.REMOVE && !undo) { undo=true; note="Lose stock? Confirm."; return; }
        if (action!=Spellforge.REMOVE) {
            for (int i=0;i<rows.size();i++) {
                if (rows.get(i).impossible()) { note="Block and creature clash."; return; }
                if (weave().shadowed(i)) { note="An earlier strand catches this."; return; }
            }
        }
        String pattern=action==Spellforge.REMOVE?original:weave().encode();
        waiting=true; timeout=200; note="Reading the threads…";
        var shown = action == Spellforge.BIND ? bill.shown() : List.<ResourceLocation>of();
        PacketDistributor.sendToServer(new Spellforge.Message(action,pattern,stamp,price,shown));
    }
    public static void receive(Spellforge.Message reply) {
        if (!(Minecraft.getInstance().screen instanceof ForgeBook screen) || reply.stamp()!=screen.stamp) return;
        if (reply.action()==Spellforge.SAVED) {
            screen.minecraft.player.displayClientMessage(Component.literal(screen.undo ? "Binding released." :
                "Bound to " + screen.name(screen.source) + " · Cast slot " + (screen.source+1)),true);
            screen.minecraft.popGuiLayer();
            return;
        }
        if (reply.action()!=Spellforge.FAILED && (screen.rows.isEmpty() || !reply.pattern().equals(screen.weave().encode()))) return;
        screen.waiting=false;
        boolean shortfall = reply.action()==Spellforge.MISSING;
        screen.quoted=reply.action()==Spellforge.QUOTE || shortfall;
        screen.price=reply.price();
        screen.note=shortfall ? "Check changed stock." : screen.quoted ? "" : "Check book, glyphs and schools.";
        screen.rebuildWidgets();
    }
    private String quoteHint() { return (quoted?"Bind Spell":"Appraise · Free")+"\n" + bill.hint(); }

    public void tick() {
        // A delivery or a pickup can change the offered ingredients while this page is open.
        // Update the tooltip in place so a keyboard selection or a drag is not interrupted.
        if (confirm != null && !waiting && --checkStock <= 0) {
            checkStock = 10;
            var next = ForgeBill.read(minecraft.player, weave(), original);
            if (!next.shown().equals(bill.shown()) || !next.hint().equals(bill.hint())) {
                bill = next;
                replacing = false;
                note = quoted ? "Check changed stock." : "";
                confirm.setTooltip(Tooltip.create(Component.literal(quoteHint())));
            }
        }
        if (waiting && --timeout==0) { waiting=false; note="No answer. Try again."; }
    }
    public boolean isPauseScreen() { return false; }
    public void onClose() { minecraft.popGuiLayer(); }
    private void button(int left,int top,int w,int h,String title,String hint,ItemStack icon,int color,
                        boolean filled,boolean center,Runnable action) {
        if (preview && left<x+leaf && top<y+193) return;
        addRenderableWidget(new Gilt(left,top,w,h,title,hint,icon,color,filled,center,action));
    }
    private void small(int left,int top,int w,String label,String hint,Runnable click) {
        button(left,top,w,16,label,hint,ItemStack.EMPTY,PLUM,false,true,click);
    }
    protected void init() {
        picks.clear(); held=null; confirm=null;
        leaf=Math.min(196,(width-26)/2);
        x=width/2-leaf; y=(height-222)/2;
        int r=x+leaf+11, w=leaf-22;
        small(x+leaf*2-29,y+9,17,"×","Return to the spell book",this::onClose);
        if (!original.isEmpty()) small(x+11,y+195,47,"Unbind","Keep spells. Thread and settings are spent.",()->request(Spellforge.REMOVE));
        if (rows.isEmpty()) return;
        bill = ForgeBill.read(minecraft.player, weave(), original);
        for (var ward : Ward.values()) icons[ward.ordinal()] = symbol(ward);
        for (var vessel : Vessel.values()) stones[vessel.ordinal()] = ForgeBill.example(vessel.supply());
        if (preview) {
            visionButton(x+11,y+99,w/2+6,TARGETS[vision],"Change the target. Burning Beast is wounded. Live Motor turns and stores energy.",()->{
                vision=(vision+1)%TARGETS.length; rebuildWidgets();
            });
            visionButton(x+19+w/2,y+99,w/2-8,WEATHER[wet?1:0],"Change the imagined weather.",()->{
                wet=!wet; rebuildWidgets();
            });
        }
        for (var ward : Ward.values()) {
            int i=ward.ordinal(), size=Math.min(23,(w-2)/6), step=(w-size-2)/5;
            String label=WARDS[i];
            if (!preview) picks.add(new Pick(addRenderableWidget(new Gilt(x+12+i%6*step,y+28+i/6*24,size,22,
                label,wardHint(ward)+" Click or drag onto a strand.",icons[i],
                active().wards().contains(ward)?TEAL:PLUM,active().wards().contains(ward),false,()->ward(ward))),i,-1,icons[i]));
        }
        if (seals.size()>3) small(x+leaf-39,y+78,26,"›","More saved Touch spells",()->{
            page=(page+1)%((seals.size()+2)/3); rebuildWidgets();
        });
        for (int i=0;i<3 && page*3+i<seals.size();i++) {
            int slot=seals.get(page*3+i);
            if (!preview) picks.add(new Pick(addRenderableWidget(new Gilt(x+11,y+96+i*21,w,20,name(slot),
                details(slot)+"\nClick or drag onto a strand.",glyph(slot),slot==active().seal()?PLUM:TEAL,
                slot==active().seal(),false,()->seal(slot))),-1,slot,glyph(slot)));
        }
        int v=active().vessel().ordinal();
        button(x+11,y+164,w,20,VESSELS[v],HELP[v]+" Click to change vessel.",stones[v],BLUE,false,false,this::vessel);
        if (!preview && rows.size()<3) small(x+leaf-73,y+195,62,"+ Strand","Try another path if earlier wards fail.",this::add);
        button(r,y+8,w-21,18,name(source),details(source)+"\nChoose the next saved Projectile.",ItemStack.EMPTY,PLUM,
            false,false,()->{source=bolts.get((bolts.indexOf(source)+1)%bolts.size());change();});
        int n=rows.stream().mapToInt(s->s.wards().size()+2).sum();
        pitch=Math.min(21,135/n);
        int top=y+47;
        for (int i=0;i<rows.size();i++) {
            int index=i;
            var row=rows.get(i);
            int left=r+8;
            boolean removable=!preview && rows.size()>1;
            if(removable) button(r+w-17,top,17,Math.min(16,pitch*(row.wards().size()+1)),"−","Lift this strand from the draft",ItemStack.EMPTY,RUST,false,true,()->{
                rows.remove(index); selected=Math.min(selected,rows.size()-1); change();
            });
            for (var ward:row.wards()) {
                knot(left,top,r+w-(removable?19:0),WARDS[ward.ordinal()],wardHint(ward)+(preview?"":" Lift this ward."),icons[ward.ordinal()],BLUE,
                    ()->select(index,()->ward(ward)));
                top+=pitch; left+=7;
            }
            knot(left,top,r+w-19,"Echo ×"+row.limit(),VESSELS[row.vessel().ordinal()]+" · "+HELP[row.vessel().ordinal()]+(preview?"":" Click to set the count."),
                stones[row.vessel().ordinal()],TEAL,()->select(index,this::echo));
            top+=pitch;
            knot(left+7,top,r+w,name(row.seal()),details(row.seal())+(preview?"":"\nSelect this strand."),glyph(row.seal()),
                index==selected?PLUM:INK,()->select(index,()->seal(seals.get((seals.indexOf(row.seal())+1)%seals.size()))));
            top+=pitch;
        }
        small(r,y+195,w/2-2,preview?"Back":"Preview",preview?"Return to the weave.":"See the most this spell can cost before discounts.",()->{
            preview=!preview; note=""; rebuildWidgets();
        });
        confirm = addRenderableWidget(new Gilt(r+w/2+1,y+195,w-w/2-1,16,quoted?"Bind Spell":"Appraise",quoteHint(),
            ItemStack.EMPTY,PLUM,true,true,()->request(quoted?Spellforge.BIND:Spellforge.PREVIEW)));
    }
    private void knot(int left,int top,int end,String title,String hint,ItemStack icon,int color,Runnable action) {
        boolean room=pitch>=18 && font.width(title)+24<=end-left;
        button(left,top,end-left,pitch,title,hint,room?icon:ItemStack.EMPTY,color,false,false,action);
    }
    public void renderBackground(GuiGraphics g,int mx,int my,float tick) {
        g.fill(0,0,width,height,0x990f0818);
        Gilt.leaf(g,x,y,leaf-1,222);
        Gilt.leaf(g,x+leaf+1,y,leaf-1,222);
        g.fill(x+leaf-2,y,x+leaf+2,y+222,0xffad7745);
        for (int i : new int[]{0,111,222}) gem(g,x+leaf,y+i,PLUM);
        int r=x+leaf+11,w=leaf-22;
        if(rows.isEmpty()) {
            line(g,"Spellforging",x+13,y+16,w,PLUM);
            g.drawWordWrap(font,Component.literal("Save a Projectile spell and a Touch spell in separate slots. Return here to bind them."),x+13,y+40,w,INK);
            g.drawWordWrap(font,Component.literal("Try Projectile → Harm in slot 1 and Touch → Magelight in slot 2."),r,y+41,w,TEAL);
            return;
        }
        var view=preview ? projection() : null;
        int match=view==null ? selected : view.match();
        for (int i=0;i<rows.size();i++) {
            int u=x+2*leaf-3, v=y+35+23*i;
            cut(g,u,v,14,20,INK);
            cut(g,u+1,v+1,12,18,i==match?0xff9543aa:PLUM);
            g.drawString(font,String.valueOf(i+1),u+4,v+6,IVORY,true);
        }
        if (!preview) {
            line(g,"Wards",x+14,y+14,w,PLUM);
            g.fill(x+54,y+17,x+leaf-22,y+18,GOLD);
            gem(g,x+leaf-22,y+17,TEAL);
            line(g,"Bound Spells",x+14,y+82,w-25,PLUM);
            g.fill(x+11,y+75,x+leaf-11,y+76,GOLD);
            g.fill(x+11,y+160,x+leaf-11,y+161,GOLD);
        }
        if (!preview) line(g,switch(active().vessel()) {
            case AMBER -> "Holds steady";
            case RAIN -> Spellforge.data(minecraft.player.getMainHandItem()).getInt("drops")+" of 3 drops stored";
            case BLOOD -> "Draws on lost health";
        },x+14,y+185,w,TEAL);
        bill.draw(g,font,r+12,y+28,w-12);
        int top=y+47;
        for(int i=0;i<rows.size();i++) {
            var strand=rows.get(i);
            int bottom=top+(strand.wards().size()+1)*pitch+pitch/2;
            if(held!=null && strandAt(mx,my)==i)
                cut(g,r+2,top,w-2,bottom-top+pitch/2,0xffc6ede0);
            if(i==match) cut(g,r+3,bottom-pitch/2,w-3,pitch,0xffffe8ad);
            if(preview && match==i) gem(g,r+w-7,bottom,TEAL);
            rail(g,r+1,y+34,r+8,top+pitch/2);
            int left=r+8;
            for(int j=0;j<=strand.wards().size();j++) {
                rail(g,left-3,top+pitch/2,left+5,top+pitch+pitch/2);
                if(j==strand.wards().size() && leaf>=176) {
                    int edge=r+w-26;
                    g.fill(edge-10*(strand.limit()-1),top+pitch/2,edge+4,top+pitch/2+1,GOLD);
                    for(int k=0;k<strand.limit();k++) gem(g,edge-10*k,top+pitch/2,
                        switch(strand.vessel()){ case RAIN -> 0xff0fccc4; case AMBER -> GOLD; case BLOOD -> RUST; });
                }
                top+=pitch;left+=7;
            }
            top+=pitch;
        }
        if (view!=null) {
            view.draw(g,font,x+14,y+11,w-6);
            if (note.isEmpty()) ForgeVision.amount(g,font,r,y+183,w,view.cost()," this cast",PLUM);
        } else if (note.isEmpty()) {
            var row=active();
            int fee=Spellforge.fee(caster,weave(),selected,price);
            long cost=Math.max(0,caster.getSpell(row.seal()).getCost())+(long)fee;
            var peak=Spellforge.maximum(carriers.get(source),caster,weave(),price);
            ForgeVision.amount(g,font,r,y+183,w/2-2,(quoted?"":"~")+cost," ×"+row.limit(),PLUM);
            ForgeVision.amount(g,font,r+w/2+1,y+183,w-w/2-1,"Max "+peak,"",PLUM);
        }
        if (!note.isEmpty()) line(g,note,r,y+183,w,RUST);
    }
    private void line(GuiGraphics g,String label,int x,int y,int width,int color) {
        g.drawString(font,font.plainSubstrByWidth(label,width),x,y,color,false);
    }
}
