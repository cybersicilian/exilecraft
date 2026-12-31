package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.scene.V3;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.compat.ars.*;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.client.gui.book.GuiSpellBook;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static com.cybersicilian.exile_core.compat.client.Gilt.*;

/** A detached draft layered over the Ars book. Only Write and a confirmed Equip send a request to the server. */
public final class FlightEditor extends Screen {
    private enum Tab { FORM, MODS, LOOK, SPELLS, INK, WAND, UPGRADE }
    private static final String[] PARTS={"Core","Trail","Motion","Impact","Primary","Second","Blend","Sound"};
    private static final String[] HELP={"Core symbol","Trail behind the shot","Movement of the symbol",
            "Impact pattern","Core dye","Highlight dye","Color transition","Click to hear the sound"};
    private static final FlightProgram BOLT=new FlightProgram(new FlightProgram.Page("Greater Bolt",List.of(
            "ars_nouveau:glyph_projectile","ars_nouveau:glyph_harm","ars_nouveau:glyph_amplify")),Flight.DEFAULT);
    private static int sequence;
    private final WandPanel wand=new WandPanel();
    private Tab previous=Tab.FORM;
    private final FlightLetter letter=new FlightLetter();
    private final FlightPreview preview=new FlightPreview();
    private final int hand;
    /** Implemented by the pinned Ars book mixin. Never depend on the nested Nuggets screen base at compile time. */
    public interface Book {
        Spell exile$flightDraft();
        void onBookstackUpdated(ItemStack stack);
        default int exile$page() { return GuiSpellBook.class.cast(this).selectedSpellSlot; }
        default boolean exile$main() {
            return GuiSpellBook.class.cast(this).hand==net.minecraft.world.InteractionHand.MAIN_HAND;
        }
        default void exile$refresh(ItemStack stack,int slot) {
            GuiSpellBook.class.cast(this).selectedSpellSlot=slot;
            onBookstackUpdated(stack);
        }
    }
    private final Book editor;
    private ItemStack book;
    private AbstractCaster<?> caster;
    private int slot,stamp,request,waiting,stockTimer,group;
    private Tab tab=Tab.SPELLS;
    private FlightProgram draft;
    private Spell spell;
    private Flight before;
    private boolean confirm,missing,imported;
    private String note="";
    private List<String> due=List.of();
    private int x,y,leaf,h,l,r,w,end;
    private Gilt firstLook;

    private static final KeyMapping OPEN=new KeyMapping("key.exile_core.spell_flights",KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_F6,"key.categories.exile_core");

    public static void install(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            var mc=Minecraft.getInstance();
            boolean pressed=false;
            while (OPEN.consumeClick()) pressed=true;
            if (pressed && mc.screen==null && mc.player!=null && FlightPages.open(mc.player.getMainHandItem()).isPresent())
                mc.setScreen(new FlightEditor(mc.player.getMainHandItem(),mc.player.getInventory().selected,null));
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            var screen=e.getScreen();
            if (!(screen instanceof Book page) || !page.exile$main()) return;
            var mc=Minecraft.getInstance();
            if (mc.player==null || FlightPages.open(mc.player.getMainHandItem()).isEmpty()) return;
            e.addListener(Button.builder(Component.literal("Flight"),b -> open(screen))
                    .bounds(Math.max(1,screen.width/2-175),screen.height/2+31,36,16)
                    .tooltip(Tooltip.create(Component.literal("Try a draft, test an example or copy an inscription. In hand · ")
                            .append(OPEN.getTranslatedKeyMessage()))).build());
        });
    }

    private static boolean open(Screen screen) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || !(screen instanceof Book nativeBook) || !nativeBook.exile$main()) return false;
        var stack=mc.player.getMainHandItem();
        if (FlightPages.open(stack).isEmpty()) return false;
        mc.pushGuiLayer(new FlightEditor(stack,mc.player.getInventory().selected,nativeBook));
        return true;
    }

    private FlightEditor(ItemStack stack,int hand,Book editor) {
        super(Component.literal("Spell Flights"));
        this.hand=hand;
        this.editor=editor;
        snapshot(stack);
        select(Math.clamp(editor==null ? caster.getCurrentSlot() : editor.exile$page(),0,FlightPages.slots(caster)-1));
        if (editor==null) return;
        var page=FlightPages.page(editor.exile$flightDraft()).orElse(null);
        if (page!=null && !page.equals(draft.page()) && FlightPages.spell(page).isPresent()) {
            change(new FlightProgram(page,FlightPages.saved(book,slot,page)));
            tab=projectile()?Tab.FORM:Tab.INK;
            note="Unsaved Ars draft";
        }
    }
    private void snapshot(ItemStack stack) {
        book=stack.copy();
        caster=FlightPages.open(book).orElseThrow();
        stamp=FlightBook.stamp(book,caster);
    }
    private void select(int page) {
        slot=Math.floorMod(page,FlightPages.slots(caster));
        var saved=FlightPages.read(book,slot);
        imported=false;
        change(saved.orElse(BOLT));
        if (saved.isEmpty()) note=caster.getSpell(slot).size()==0 ? "Blank page · sample draft" : "Page unavailable · sample draft";
        else if (!projectile()) { tab=Tab.INK; note="Copy or recall this spell."; }
    }
    private String title() { return draft.page().name().isBlank() ? "Spell "+(slot+1) : draft.page().name(); }
    static String label(Enum<?> e) {
        var s=new StringJoiner(" ");
        for (var word:e.name().split("_")) s.add(word.charAt(0)+word.substring(1).toLowerCase(Locale.ROOT));
        return s.toString();
    }
    private void say(String text) {
        note=text;
        if (minecraft!=null) minecraft.getNarrator().sayNow(Component.literal(text));
    }
    private boolean projectile() { return spell!=null && spell.getCastMethod() instanceof MethodProjectile; }
    private void change(FlightProgram program) {
        confirm=false; note="";
        wand.cancel();
        draft=program;
        spell=FlightPages.spell(program.page()).orElse(null);
        preview.reset(program,spell==null?FlightPath.Glyphs.PLAIN:FlightPages.traits(spell));
        before=FlightPages.page(caster.getSpell(slot)).map(page -> FlightPages.saved(book,slot,page)).orElse(Flight.DEFAULT);
        due=FlightStock.bill(before,draft.flight());
    }
    private void flight(Flight f) {
        if (!projectile()) { say("Choose a projectile first."); return; }
        change(new FlightProgram(draft.page(),f,draft.weave(),draft.seals()));
        rebuildWidgets();
    }
    private void example(int i) {
        tab=Tab.SPELLS;
        imported=false;
        change(FlightProgram.example(FlightExample.values()[i]));
        if (spell==null) note="Glyph unavailable";
        rebuildWidgets();
    }
    private void toggle(Flight.Mod mod) {
        if (mod==Flight.Mod.POISON && !draft.page().glyphs().contains("ars_nouveau:glyph_harm")) {
            say("Poison needs Harm."); return;
        }
        try { flight(draft.flight().toggle(mod)); }
        catch (IllegalArgumentException ex) { say("Lift a modifier first."); }
    }

    private void copy() {
        if (letter.text().isEmpty()) { say("Inscription too long."); return; }
        minecraft.keyboardHandler.setClipboard(letter.text());
        tab=Tab.INK; confirm=false; say(letter.latin?"Copied as text":"Copied as runes");
        rebuildWidgets();
    }
    private void recall() {
        var program=FlightProgram.recall(minecraft.keyboardHandler.getClipboard()).orElse(null);
        confirm=false;
        if (program==null) { say("Damaged or unknown inscription."); rebuildWidgets(); return; }
        var s=FlightPages.spell(program.page()).orElse(null);
        if (s==null || !FlightPages.compatible(program,s)
                || program.seals().values().stream().anyMatch(p -> FlightPages.spell(p).filter(q -> Spellforge.fits(q,false)).isEmpty())) {
            say("Missing or invalid glyphs."); rebuildWidgets(); return;
        }
        var weave=Weave.decode(program.weave()).orElse(null);
        if (weave!=null && !FlightPages.fits(caster,weave.source(),program)) {
            say("Check source and Touch pages."); rebuildWidgets(); return;
        }
        if (weave!=null) slot=weave.source();
        imported=true; tab=Tab.INK;
        change(program);
        say(weave==null?"Recalled · draft only":"Recalled · bind in Forge");
        rebuildWidgets();
    }

    private String supplies() {
        if (due.isEmpty()) return "No new materials.";
        var bill=new StringJoiner("\n");
        for (String item:new LinkedHashSet<>(due))
            bill.add(Collections.frequency(due,item)+" × "+icon(item).getHoverName().getString());
        return (missing?"Missing plain ingredients\n":"Materials on Write\n")+bill;
    }
    private static ItemStack icon(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDefaultInstance();
    }
    private String review() {
        String tip=String.join(" → ",spell==null ? draft.page().glyphs()
                : spell.unsafeList().stream().map(p -> p.getLocaleName()).toList());
        var f=draft.flight();
        if (projectile()) {
            tip+="\n"+label(f.form());
            for (var m:Flight.Mod.values()) if (f.has(m)) tip+=" · "+label(m);
        }
        for (var entry:new TreeMap<>(draft.seals()).entrySet())
            tip+="\nTouch "+(entry.getKey()+1)+" · "+entry.getValue().name();
        var weave=Weave.decode(draft.weave()).orElse(null);
        if (weave!=null) {
            for (var row:weave.strands()) {
                var wards=new StringJoiner(" + ");
                row.wards().forEach(ward -> wards.add(label(ward)));
                tip+="\n"+(wards.length()==0?"Always":wards.toString())+" → "+(row.seal()+1)
                        +" · "+label(row.vessel())+" ×"+row.limit();
            }
            tip+="\nBind recalled strands in the Forge.";
        }
        return tip+wand.writeAdvice();
    }
    private String writeHint() {
        String overwrite=caster.getSpell(slot).size()>0 ? "Replace page "+(slot+1) : "Write page "+(slot+1);
        return overwrite+"\n"+review()+"\n"+supplies()+"\nNo refunds on removal.";
    }
    private boolean comparing(){return tab==Tab.WAND || tab==Tab.UPGRADE;}
    private boolean syncWand(){
        return wand.sync(minecraft.player,draft,slot,book,hand);
    }
    private void compare(){
        if(comparing())tab=previous;
        else {previous=tab;tab=Tab.WAND;}
        note="";confirm=false;wand.cancel();
        if(comparing()){
            syncWand();
            minecraft.getNarrator().sayNow(Component.literal(wand.hint()));
        }
        rebuildWidgets();
    }
    private void upgrades(){
        tab=tab==Tab.UPGRADE?Tab.WAND:Tab.UPGRADE;
        wand.cancel();confirm=false;note="";rebuildWidgets();
    }
    private void equip(){
        if(waiting>0 || !comparing())return;
        if(syncWand()){say("Equipment changed.");rebuildWidgets();return;}
        confirm=false;
        if(!wand.canEquip()){say("Check wand fit and write the page first.");return;}
        if(!wand.confirm()){
            say("Move the whole book?");
            rebuildWidgets();return;
        }
        waiting=120;request=++sequence;note="Equipping…";
        PacketDistributor.sendToServer(new WandBook.Message(WandBook.Status.EQUIP,request,hand,slot,wand.selected(),
                WandBook.stamp(minecraft.player,book),wand.wandStamp(minecraft.player),draft.inscription(true)));
        rebuildWidgets();
    }
    public static void receive(WandBook.Message reply){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof FlightEditor ui) || ui.waiting==0 || reply.request()!=ui.request
                || reply.hand()!=ui.hand || reply.page()!=ui.slot || mc.player==null)return;
        ui.waiting=0;
        if(reply.status()==WandBook.Status.EQUIPPED){
            if(ui.editor!=null)mc.popGuiLayer();
            mc.setScreen(null);
        }else{ui.say(reply.status().text);ui.rebuildWidgets();}
    }
    private void write() {
        wand.cancel();
        if (waiting>0) return;
        if (spell==null || !FlightPages.compatible(draft,spell)) { say("Check spell and modifiers."); return; }
        if (!FlightPages.fits(caster,slot,draft)) { say("Check page space."); return; }
        if (letter.text().isEmpty()) { say("Inscription too long."); return; }
        if (!confirm && (!due.isEmpty() || caster.getSpell(slot).size()>0 || !draft.seals().isEmpty())) {
            confirm=true;
            say("Confirm page "+(slot+1)+" · "+due.size()+" items");
            rebuildWidgets(); return;
        }
        waiting=120; request=++sequence; confirm=false; note="Writing…";
        PacketDistributor.sendToServer(new FlightBook.Message(FlightBook.Status.WRITE,request,hand,slot,
                stamp,before.encode(),draft.inscription(true)));
        rebuildWidgets();
    }

    public static void receive(FlightBook.Message reply) {
        var mc=Minecraft.getInstance();
        if (!(mc.screen instanceof FlightEditor ui) || ui.waiting==0 || reply.request()!=ui.request
                || reply.hand()!=ui.hand || reply.slot()!=ui.slot || mc.player==null) return;
        ui.waiting=0;
        if (reply.action()==FlightBook.Status.SAVED) {
            var stack=mc.player.getMainHandItem();
            var actual=FlightPages.read(stack,ui.slot).orElse(null);
            if (actual==null || !actual.page().equals(ui.draft.page()) || !actual.flight().equals(ui.draft.flight())) {
                ui.say("Written · reopen the book."); ui.rebuildWidgets(); return;
            }
            var pattern=Weave.decode(ui.draft.weave()).orElse(null);
            boolean bind=ui.imported && pattern!=null;
            if (ui.editor!=null) ui.editor.exile$refresh(stack,ui.slot);
            ui.snapshot(stack);
            ui.select(ui.slot);
            ui.say("Written · page "+(ui.slot+1));
            ui.rebuildWidgets();
            if (bind) ForgeBook.recall(stack,pattern);
        } else { ui.say(reply.action().text); ui.rebuildWidgets(); }
    }

    @Override public void tick() {
        if(minecraft.player==null){onClose();return;}
        if(waiting==0 && syncWand()) { confirm=false;note="";rebuildWidgets(); }
        preview.step();
        if (waiting>0 && --waiting==0) { say("Check the book before retrying."); rebuildWidgets(); }
        if (--stockTimer<=0 && waiting==0) {
            stockTimer=8;
            boolean lack=FlightBook.payment(minecraft.player,due)==null;
            if (lack!=missing) {
                missing=lack; confirm=false; note=""; rebuildWidgets();
            }
        }
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() {
        if (editor==null) minecraft.setScreen(null);
        else minecraft.popGuiLayer();
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (waiting>0) return super.keyPressed(key,scan,mods);
        if (isCopy(key)) { copy(); return true; }
        if (isPaste(key)) { recall(); return true; }
        if (key>=GLFW.GLFW_KEY_1 && key<=GLFW.GLFW_KEY_6 && mods==0) {
            example(key-GLFW.GLFW_KEY_1); return true;
        }
        if (key==GLFW.GLFW_KEY_K && mods==0) { compare();return true; }
        if(comparing() && mods==0){
            if(key==GLFW.GLFW_KEY_LEFT_BRACKET || key==GLFW.GLFW_KEY_RIGHT_BRACKET){
                wand.cycle(key==GLFW.GLFW_KEY_LEFT_BRACKET?-1:1,this::rebuildWidgets);
                minecraft.getNarrator().sayNow(Component.literal(wand.hint()));
                return true;
            }
            if(key==GLFW.GLFW_KEY_U && wand.upgradable()){
                if(tab==Tab.WAND)wand.suggest();
                upgrades();return true;
            }
            if(tab==Tab.WAND && (key==GLFW.GLFW_KEY_E && !wand.pending()
                    || key==GLFW.GLFW_KEY_ENTER && wand.pending())){equip();return true;}
        }
        if (key==GLFW.GLFW_KEY_I && mods==0) { tab=Tab.INK; confirm=false; rebuildWidgets(); return true; }
        if (key==GLFW.GLFW_KEY_L && mods==0) {
            tab=Tab.LOOK; confirm=false; note=""; rebuildWidgets();
            if (firstLook!=null) setFocused(firstLook);
            return true;
        }
        if (key==GLFW.GLFW_KEY_W && mods==0) { write(); return true; }
        if (key==GLFW.GLFW_KEY_R && mods==0) { preview.restart(); return true; }
        return super.keyPressed(key,scan,mods);
    }

    Gilt button(int left,int top,int width,int height,String text,String tip,int color,boolean picked,Runnable action) {
        var b=addRenderableWidget(new Gilt(left,top,width,height,text,tip,ItemStack.EMPTY,color,picked,true,action));
        b.active=waiting==0;
        return b;
    }
    private void small(int left,int top,int width,String text,String tip,Runnable action) {
        button(left,top,width,15,text,tip,PLUM,false,action);
    }

    @Override protected void init() {
        leaf=Math.min(216,(width-22)/2); h=Math.min(270,height-22);
        x=width/2-leaf; y=(height-h)/2; end=y+h;
        l=x+10; r=l+leaf+1; w=leaf-21;
        firstLook=null;
        syncWand();
        if(!comparing())wand.cancel();
        if(!comparing() || tab==Tab.UPGRADE)preview.reach(1);
        else preview.reach(wand.reach());
        letter.prepare(draft,font,w-4,h-104);
        missing=FlightBook.payment(minecraft.player,due)==null;
        small(l,y+9,16,"‹","Previous saved page",()->{ select(slot-1); rebuildWidgets(); });
        small(l+w-16,y+9,16,"›","Next saved page",()->{ select(slot+1); rebuildWidgets(); });
        small(l+18,y+9,w-36,"Page "+(slot+1),"Restore this saved page and discard draft edits.",()->{ select(slot); rebuildWidgets(); });
        int row=y+29;
        var labels=new String[]{"Form","Mods","Look","Spells"};
        for (int i=0;i<4;i++) {
            Tab part=Tab.values()[i]; int u=l+w*i/4;
            button(u,row,l+w*(i+1)/4-u-1,16,labels[i],switch (part) {
                case FORM -> "Select one projectile shape.";
                case MODS -> "Stack up to eight modifiers.";
                case LOOK -> "L · Choose a core. Ingredients are spent only on Write.";
                default -> "Six examples · keys 1 to 6";
            },PLUM,tab==part,()->{ tab=part; confirm=false; note=""; rebuildWidgets(); });
        }
        leftControls();
        int split=w*11/20;
        button(l,end-26,split,16,tab==Tab.INK?(letter.latin?"Latin ↻":"Runes ↻"):"Inscription",
                "Open the spell seed. Switch between runes and plain text. I",TEAL,tab==Tab.INK,()->{
                    if (tab==Tab.INK) letter.latin=!letter.latin;
                    tab=Tab.INK; confirm=false; rebuildWidgets();
                });
        wand.badge(button(l+split+2,end-26,w-split-2,16,wand.badge(),wand.hint(),wand.color(),comparing(),this::compare));
        rightControls();
    }

    private void leftControls() {
        var f=draft.flight();
        int top=y+50, space=h-80;
        switch (tab) {
            case WAND,UPGRADE -> wand.controls(this,l,top,w,space,tab==Tab.UPGRADE,this::rebuildWidgets,
                    this::compare,this::upgrades,this::equip,()->{
                        if(projectile()){preview.restart();say("Free preview · Wand");}
                        else say("Choose a projectile for flight practice.");
                    });
            case SPELLS -> {
                int pitch=space/6;
                for (var e:FlightExample.values()) {
                    int i=e.ordinal();
                    button(l,top+pitch*i,w,pitch-2,e.title,(i+1)+" · "+label(e.flight.form())+" · "+e.finish+
                            "\n"+e.flight.form().hint,TEAL,draft.equals(FlightProgram.example(e)),()->example(i));
                }
            }
            case FORM -> {
                int pitch=space/7;
                for (var form:Flight.Form.values()) {
                    int i=form.ordinal();
                    button(l+i%2*(w/2+1),top+pitch*(i/2),w/2-1,pitch-2,label(form),form.hint,
                            TEAL,form==f.form(),()->flight(f.choose(form)));
                }
                small(l+w/2+1,top+pitch*6,w/2-1,"Plain","Clear the flight and finish, keep the glyphs.",()->flight(Flight.DEFAULT));
            }
            case MODS -> {
                var category=Flight.Group.values()[group];
                small(l,top,16,"‹","Previous modifier group",()->cycle(-1));
                small(l+18,top,w-36,label(category),"Next group · "+f.mods().size()+"/8 selected",()->cycle(1));
                small(l+w-16,top,16,"›","Next modifier group",()->cycle(1));
                var choices=Arrays.stream(Flight.Mod.values()).filter(m -> m.group==category).toList();
                int pitch=Math.min(24,(space-18)/choices.size());
                for (int i=0;i<choices.size();i++) {
                    var m=choices.get(i);
                    button(l,top+18+i*pitch,w,pitch-1,(f.has(m)?"✓ ":"")+label(m),m.hint,
                            TEAL,f.has(m),()->toggle(m));
                }
            }
            case LOOK -> {
                var current=f.look().choices();
                int pitch=space/8;
                for (int i=0;i<8;i++) {
                    int index=i, at=top+pitch*i;
                    var pick=current.get(i);
                    int half=Math.min(56,w*2/5);
                    button(l+half-4,at,14,pitch-1,"‹","Previous "+PARTS[i],PLUM,false,()->style(index,-1));
                    var value=button(l+half+11,at,w-half-11,pitch-1,label(pick),HELP[i]+"\nNext "+PARTS[i],TEAL,
                            pick.ordinal()!=0,()->style(index,1));
                    if (i==0) firstLook=value;
                }
            }
            case INK -> {
                small(l,top,16,"‹","Previous inscription section",()->{ letter.index=Math.floorMod(letter.index-1,letter.pages()); rebuildWidgets(); });
                small(l+w-16,top,16,"›","Next inscription section",()->{ letter.index=(letter.index+1)%letter.pages(); rebuildWidgets(); });
            }
        }
    }
    private void cycle(int dir) {
        group=Math.floorMod(group+dir,Flight.Group.values().length); rebuildWidgets();
    }
    private void style(int index,int delta) {
        var look=draft.flight().look();
        var choice=look.choices().get(index);
        int n=choice.getDeclaringClass().getEnumConstants().length;
        var next=look.with(index,Math.floorMod(choice.ordinal()+delta,n));
        flight(draft.flight().finish(next));
        if (index==7 && projectile()) {
            var pos=minecraft.player.position();
            FlightVisuals.listen(next.voice(),new V3(pos.x,pos.y,pos.z),.32f);
        }
    }
    private void distance(int delta) {
        preview.distance=Math.clamp(preview.distance+delta,4,32); preview.restart();
    }
    private void rightControls() {
        small(r+w-15,y+9,15,"×","Close Flight",this::onClose);
        if (projectile()) {
            int t=end-116;
            small(r,t,14,"−","Move target 2 m closer",()->distance(-2));
            small(r+15,t,14,"+","Move target 2 m farther",()->distance(2));
            small(r+30,t,w-76,label(preview.target),"Cycle dummy, moving, group and cover",()->{
                preview.nextTarget(); rebuildWidgets();
            });
            small(r+w-45,t,26,preview.slow?"1×":"½×","Change playback speed",()->{
                preview.slow=!preview.slow; preview.restart(); rebuildWidgets();
            });
            small(r+w-18,t,18,"↻","Replay · R",preview::restart);
        }
        int third=(w-4)/3;
        small(r,end-26,third,"Copy","Copy the full inscription. Ctrl or Command + C",this::copy);
        small(r+third+2,end-26,third,"Recall","Read clipboard into a draft. Ctrl or Command + V",this::recall);
        button(r+2*third+4,end-26,w-2*third-4,15,confirm?"Seal":"Write",writeHint(),
                missing?RUST:PLUM,true,this::write);
    }

    void line(GuiGraphics g,String text,int x,int y,int width,int color) {
        if (font.width(text)>width) text=font.plainSubstrByWidth(text,width-6)+"…";
        g.drawString(font,text,x,y,color,false);
    }
    private void bill(GuiGraphics g) {
        if (due.isEmpty()) {
            String finish="No new materials";
            for (var example:FlightExample.values()) if (draft.flight().look().equals(example.flight.look())) finish=example.finish;
            line(g,finish,r,end-66,w,TEAL);
            return;
        }
        int step=Math.min(18,w/due.size());
        int u=r+(w-step*due.size())/2;
        for (int i=0;i<due.size();i++) {
            int at=u+i*step;
            g.fill(at,end-71,at+step-1,end-53,missing?0xffefbbb1:0xffd8eed5);
            g.pose().pushPose();
            g.pose().translate(at+step/2-6,end-68,0);
            g.pose().scale(.75f,.75f,1);
            g.renderItem(icon(due.get(i)),0,0);
            g.pose().popPose();
        }
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick) {
        g.fill(0,0,width,height,0xa4110c1a);
        leaf(g,x,y,leaf-1,h); leaf(g,x+leaf+1,y,leaf-1,h);
        g.fill(x+leaf-2,y,x+leaf+2,end,0xffad7745);
        for (int v:new int[]{y,y+h/2,end}) gem(g,x+leaf,v,PLUM);
        if(comparing())wand.draw(this,g,font,l,y+50,w,h-80,tab==Tab.UPGRADE);
        else if (tab==Tab.LOOK) {
            int pitch=(h-80)/8;
            for (int i=0;i<8;i++) line(g,PARTS[i],l,y+46+i*pitch+pitch/2,w*2/5-4,INK);
        } else if (tab==Tab.INK) {
            g.drawCenteredString(font,"§5"+(letter.index+1)+" / "+letter.pages(),l+w/2,y+54,PLUM);
            letter.draw(g,font,l+2,y+71,w-4,h-104);
        }
        line(g,title(),r+2,y+13,w-19,PLUM);
        if (projectile()) preview.render(g,font,r+2,y+29,w-4,h-151,tick);
        else {
            line(g,"Spell Inscription",r,y+34,w,TEAL);
            line(g,"Select a projectile",r,y+50,w,INK);
            line(g,"for flight practice.",r,y+62,w,INK);
        }
        var f=draft.flight();
        if (spell!=null) {
            String effect=spell.unsafeList().stream().filter(p -> p instanceof com.hollingsworth.arsnouveau.api.spell.AbstractEffect)
                    .map(p -> p.getLocaleName()).findFirst().orElse("");
            String name=projectile()?label(f.form())+" · "+(f.has(Flight.Mod.POISON)?"Poison":effect):effect;
            line(g,name+(f.mods().isEmpty()?"":" · "+f.mods().size()+" mods"),r,end-96,w,INK);
            int cost=spell.getCost(), extra=f.fee(cost);
            line(g,"C"+f.circle(ArsCards.circle(spell))+" · "+((long)cost+extra)+" Res."+(extra>0?" (+"+extra+")":""),
                    r,end-84,w,TEAL);
        }
        bill(g);
        var modifiers=new StringJoiner(" · ");
        for (var mod:Flight.Mod.values()) if (f.has(mod)) modifiers.add(label(mod));
        String summary=modifiers.length()==0 ? (projectile()?"Direct path":"Glyph program") : modifiers.toString();
        line(g,summary,r,end-50,w,PLUM);
        line(g,!note.isEmpty()?note:missing?"Missing ingredients":due.isEmpty()?"Preview · no cost":due.size()+(due.size()==1?" item":" items")+" on Write",
                r,end-39,w,missing?RUST:INK);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        super.render(g,mx,my,tick);
        if(comparing()){
            var detail=wand.hover(mx,my,l,y+50,w,h-80,tab==Tab.UPGRADE);
            if(detail!=null)setTooltipForNextRenderPass(Component.literal(detail));
        }
        if (mx<r || mx>=r+w) return;
        String tip=null;
        if (my>=end-98 && my<end-73) tip=review()+"\nBase Resonance before discounts, dual casting or Forge echoes.";
        if (my>=end-72 && my<end-50) tip=supplies();
        if (my>=end-50 && my<end-40) tip=review();
        if (my>=end-40 && my<end-29) tip=note;
        if (tip!=null && !tip.isEmpty()) setTooltipForNextRenderPass(Component.literal(tip));
    }
}
