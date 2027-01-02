package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.spellcraft.WandLoad.*;
import com.cybersicilian.exile.rules.spellcraft.WandParts.*;
import com.cybersicilian.exile_core.compat.ars.*;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.progress.client.ActCardClient;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.spellcraft.GlyphSchools;
import com.cybersicilian.exile_core.spellcraft.deck.*;
import com.cybersicilian.exile_core.spellcraft.deck.VesselHolder.Fitting;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import static com.cybersicilian.exile_core.compat.client.Gilt.*;

/** Client-side inspection only. Until the player explicitly moves a written book the entire panel
 * runs against copies. Both the estimate and actual placement use the deck reader in WandCheck. */
final class WandPanel {
    private record Inputs(FlightProgram draft,int page,int act,int schools,boolean fusion,boolean reprise,
                          boolean creative,boolean exact,List<Integer> choices,int selected) {}
    private record Row(String name,String value,boolean pass,String hint) {
        String describe(){return name+" "+value+" · "+(pass?"Fits":"Short")+"\n"+hint;}
    }
    private int selected=-1, available, capacity;
    private Gilt badge,selector;
    private Inputs inputs;
    private ItemStack wand=ItemStack.EMPTY,held=ItemStack.EMPTY;
    private VesselHolder.Frame frame;
    private WandCheck.Result result;
    private List<Fitting> catalogue=List.of();
    private List<ItemStack> cuts=List.of();
    private boolean saved, confirming;
    private Part part=Part.APPRENTICE_FOCUS;
    private String name="",position="",circleHint="",casting="";

    private static List<Integer> choices(Player player) {
        var order=new ArrayList<Integer>();
        for(int i=-1;i<36;i++){
            int slot=i<0?WandBook.OFF_HAND:i;
            if(player.getInventory().getItem(slot).getItem() instanceof VesselHolder)order.add(slot);
        }
        return List.copyOf(order);
    }
    boolean sync(Player player,FlightProgram draft,int page,ItemStack book,int hand) {
        var choices=choices(player);
        if(!choices.contains(selected))selected=choices.isEmpty()?-1:choices.getFirst();
        var stack=player.getMainHandItem();
        boolean exact=player.getInventory().selected==hand && ItemStack.matches(book,stack);
        var state=new Inputs(draft,page,ActCardClient.current(),GlyphSchools.INSTANCE.revision(),
                FightSync.clientHas("channeling.spell_fusion"),FightSync.clientHas("channeling.reprise"),
                player.isCreative(),exact,choices,selected);
        var current=selected<0?ItemStack.EMPTY:player.getInventory().getItem(selected);
        int last=available,limit=capacity;
        available=ResonancePool.amount(player);
        capacity=ResonancePool.capacity(player);
        if(state.equals(inputs) && ItemStack.matches(wand,current) && ItemStack.matches(held,stack)){
            if(available!=last || capacity!=limit){
                String info=hint();
                if(badge!=null)badge.present(badge(),info,color());
                if(selector!=null)selector.present(choice(),info,PLUM);
            }
            return false;
        }
        inputs=state;
        wand=current.copy();
        held=stack.copy();
        confirming=false;
        saved=exact && FlightPages.read(book,page).filter(draft::equals).isPresent();
        frame=VesselHolder.inspect(wand.copy());
        result=null;
        var ink=FlightPages.spell(draft.page());
        circleHint="";
        if(ink.isPresent()){
            int highest=draft.flight().circle(ArsCards.circle(ink.get()));
            for(var pageToBind:draft.seals().values()){
                var seal=FlightPages.spell(pageToBind);
                if(seal.isEmpty()){highest=0;break;}
                highest=Math.max(highest,ArsCards.circle(seal.get()));
            }
            if(highest>0)circleHint="\nHighest Circle · "+highest;
        }
        casting="";
        catalogue=List.of(); cuts=List.of();
        name=selected<0?"No Wand":wand.getHoverName().getString();
        position=selected<0?"":selected==WandBook.OFF_HAND?"Off Hand":
                selected<9?"Hotbar "+(selected+1):"Inventory "+(selected-8);
        if(frame!=null) {
            int price=saved?Spellforge.data(book).getInt("price"):0;
            result=WandBook.preview(player,wand.copy(),draft,price);
            if(result.report()!=null && result.report().load().power()>0)
                casting=castingAdvice(result.report().load().power());
            if(!player.isCreative() && result.fits() && (frame.build().act()>inputs.act
                    || result.report()!=null && result.report().load().schools().stream().anyMatch(s -> s.openAct()>inputs.act)))
                result=new WandCheck.Result(result.report(),Problem.LOCKED);
            var holder=(VesselHolder)wand.getItem();
            catalogue=holder.fittings();
            cuts=holder.cuts(wand.copy());
        }
        return true;
    }
    private static String castingAdvice(int circle){
        return WandLoad.training(circle).map(t->"\nChanneling "+t.first()+
                (t.first()==t.normal()?"":" with overreach · "+t.normal()+" normally"))
                .orElse("\nAbove Circle "+Circles.MAX+" · Split this draw");
    }
    String circleHint(){return circleHint;}
    int selected(){return selected;}
    private String choice(){return position.isEmpty()?name:position+" · "+name;}
    void badge(Gilt button){badge=button;}
    boolean pending(){return confirming;}
    boolean upgradable(){return !catalogue.isEmpty();}
    boolean canEquip(){return canMove();}
    boolean confirm(){
        if(!canMove())return false;
        if(confirming){confirming=false;return true;}
        confirming=true;
        return false;
    }
    void cancel(){confirming=false;}
    int wandStamp(Player player){return WandBook.stamp(player,wand);}
    private boolean canMove(){return saved && result!=null && result.fits();}
    float reach(){return frame==null?1:frame.build().reach();}
    private boolean shortOnMana(){
        return result!=null && result.report()!=null && !inputs.creative && available<result.report().load().resonance();
    }
    int color(){return result==null?PLUM:result.fits() && inputs.exact && !shortOnMana()?TEAL:RUST;}
    String badge(){return result==null?"◇ Wand":!inputs.exact || !result.fits()?"× Wand":shortOnMana()?"! Wand":"✓ Wand";}
    private static String schools(Set<School> list,String empty) {
        return list.isEmpty()?empty:list.stream().sorted().map(FlightEditor::label).collect(Collectors.joining(", "));
    }
    private String remedy(){
        if(selected<0)return "Carry a wand or staff";
        if(result==null)return "Use a craftable wand";
        if(!inputs.exact)return "Book changed · Reopen";
        if(!inputs.creative && result.report()!=null && result.report().load().schools().stream()
                .anyMatch(s -> s.openAct()>inputs.act))return "School locked · Check act";
        if(!result.fits())return switch(result.problem()){
            case SLOTS -> "Lift a card or fit a larger focus";
            case COMPLEXITY -> "Fit a better conduit";
            case PARALLEL -> "Stagger casts or fit a conduit";
            case SCHOOLS -> "Change focus crystal";
            case LOCKED -> "Check act and schools";
            default -> result.problem().remedy;
        };
        if(confirming)return "Move whole book? Enter";
        if(shortOnMana())return "Fits · Restore Resonance";
        return saved?"Fits · Ready to equip":"Fits · Write to equip";
    }
    String hint(){
        String head=position.isEmpty()?name:name+" · "+position;
        String tip=head+"\n"+remedy();
        if(result!=null && result.report()!=null) {
            var r=result.report();
            tip+="\nRequired / available · peak draw";
            for(Row row:rows())tip+="\n"+row.name+" "+row.value+(row.pass?" · Fits":" · Short");
            tip+="\nFocus · "+schools(r.limits().schools(),"All Schools")
                    +"\nSockets · "+r.sockets()+"/"+r.limits().sockets();
            if(!result.fits())tip+="\n"+result.problem().remedy;
        }
        return tip+circleHint+casting+"\nK · Check Wand   [ ] · Select   U · Upgrades\nFree preview · Check the book, glyphs and schools.";
    }
    private Row amount(String name,int need,int limit,String hint){
        return new Row(name,need+" / "+limit,need<=limit,hint);
    }
    private List<Row> rows(){
        if(result==null || result.report()==null)return List.of();
        var report=result.report();
        var cap=report.limits(); var use=report.load();
        String required=schools(use.schools(),"None");
        return List.of(
            amount("Slots",report.slots(),cap.slots(),"One slot for this book plus the existing cards."),
            amount("Power",use.power(),cap.power(),"Combined circles per draw / focus limit."+circleHint+casting+"\nBook, glyph and school gates still apply."),
            amount("Complexity",use.complexity(),cap.complexity(),"Glyphs, modifiers and logic / conduit limit."),
            amount("Parallel",use.parallel(),cap.parallel(),"Simultaneous casts / conduit channels."),
            new Row("Resonance",use.resonance()+" / "+(inputs.creative?"∞":available),!shortOnMana(),
                    "Peak draw / current supply. Capacity "+capacity+". A paid seal uses its appraisal."),
            new Row("Schools",required,report.schoolFit(),"Draw · "+required+"\nFocus · "+schools(cap.schools(),"All Schools")));
    }
    void controls(FlightEditor ui,int x,int top,int w,int h,boolean upgrade,Runnable rebuild,Runnable modify,
                  Runnable toggle,Runnable equip,Runnable preview){
        var list=inputs.choices;
        int gap=list.size()>1?18:0;
        if(gap>0)ui.button(x,top,16,16,"‹","[ · Previous Wand",PLUM,false,()->cycle(-1,rebuild));
        selector=ui.button(x+gap,top,w-gap*2,16,choice(),hint(),PLUM,false,()->cycle(1,rebuild));
        selector.active&=list.size()>1;
        if(gap>0)ui.button(x+w-16,top,16,16,"›","] · Next Wand",PLUM,false,()->cycle(1,rebuild));
        if(upgrade && !catalogue.isEmpty()){
            var entry=entry();
            int y=top+19;
            ui.button(x,y,16,16,"‹","Previous part type",TEAL,false,()->type(-1,rebuild));
            ui.button(x+18,y,w-36,16,FlightEditor.label(part.place),installed(),TEAL,true,()->type(1,rebuild));
            ui.button(x+w-16,y,16,16,"›","Next part type",TEAL,false,()->type(1,rebuild));
            ui.button(x,y+18,16,16,"‹","Previous fitting",PLUM,false,()->piece(-1,rebuild));
            ui.button(x+18,y+18,w-36,16,part.label(),recipe(entry),PLUM,false,()->piece(1,rebuild));
            ui.button(x+w-16,y+18,16,16,"›","Next fitting",PLUM,false,()->piece(1,rebuild));
            ui.button(x,top+h-16,w,16,"Back to Fit",hint(),TEAL,false,toggle);
            return;
        }
        int left=(w-2)*2/5;
        int y=top+h-34;
        ui.button(x,y,left,16,"Preview","R · Replay freely, including over-limit spells.",TEAL,false,preview);
        ui.button(x+left+2,y,w-left-2,16,"Modify Spell","Return to the draft.",PLUM,false,modify);
        ui.button(x,y+18,w-left-2,16,"Upgrade Wand","See fitted parts and Crafting Stump recipes.",PLUM,false,()->{
            suggest();toggle.run();
        }).active&=!catalogue.isEmpty();
        String tip=canMove()?"E · Move this entire book into "+position+" at the Arcana Bench. Lift the card to get the book back.":
                !saved?"Write the draft before moving the book.":remedy();
        ui.button(x+w-left,y+18,left,16,confirming?"Move":"Equip",tip,canMove()?TEAL:RUST,canMove(),equip)
                .active&=canMove();
    }
    void cycle(int dir,Runnable rebuild){
        var list=inputs.choices;
        if(list.size()<2)return;
        selected=list.get(Math.floorMod(list.indexOf(selected)+dir,list.size()));
        rebuild.run();
    }
    void suggest(){
        Place place=result==null?Place.FOCUS:switch(result.problem()){
            case COMPLEXITY,PARALLEL -> Place.CONDUIT;
            case RESONANCE -> Place.BINDING;
            default -> shortOnMana()?Place.BINDING:Place.FOCUS;
        };
        var list=options(place);
        if(list.isEmpty()){part=catalogue.getFirst().part();return;}
        part=list.stream().filter(p->p.rank!=null && result!=null && result.report()!=null && meets(p,result.report()))
                .findFirst().orElse(list.getFirst());
    }
    private boolean meets(Part p,Report r){
        var trial=frame.build().replace(frame.build().at(p.place).orElse(null),p).orElse(frame.build());
        var cap=trial.limits(frame.cut());
        return p.place==Place.FOCUS?r.slots()<=cap.slots() && r.load().power()<=cap.power() && r.sockets()<=cap.sockets()
                :r.load().complexity()<=cap.complexity() && r.load().parallel()<=cap.parallel();
    }
    private List<Part> options(Place place){
        return catalogue.stream().map(Fitting::part).filter(p->p.place==place).toList();
    }
    private void type(int step,Runnable rebuild){
        var places=Arrays.stream(Place.values()).filter(p->!options(p).isEmpty()).toList();
        part=options(places.get(Math.floorMod(places.indexOf(part.place)+step,places.size()))).getFirst();
        rebuild.run();
    }
    private void piece(int step,Runnable rebuild){
        var list=options(part.place);
        part=list.get(Math.floorMod(list.indexOf(part)+step,list.size()));
        rebuild.run();
    }
    private Fitting entry(){
        var e=catalogue.stream().filter(f->f.part()==part).findFirst().orElse(catalogue.getFirst());
        part=e.part();return e;
    }
    private static String names(List<ItemStack> items){
        return items.stream().map(s->s.isEmpty()?"Unavailable":s.getHoverName().getString()).collect(Collectors.joining(" + "));
    }
    private String installed(){
        var fitted=frame.build().parts().stream().map(Part::label).collect(Collectors.joining(", "));
        return "Original cut · "+names(cuts)+"\nFitted · "+(fitted.isEmpty()?"None":fitted)
                +"\nSockets "+frame.build().sockets()+" / "+frame.limits().sockets();
    }
    private String recipe(Fitting e){
        return e.part().label()+" · Act "+part.act+"\n"+part.description+"\nCrafting Stump · "+names(e.bill())
                +"\nSneak-use the first piece, add the rest in order and hammer. Repeat with the vessel first and the fitting second."
                +"\nFlint lifts a fitting. Cycle the ghost before hammering.\n"+installed();
    }
    void draw(FlightEditor ui,GuiGraphics g,Font f,int x,int top,int w,int h,boolean upgrade){
        if(upgrade && !catalogue.isEmpty()){
            var e=entry();
            int y=top+56;
            String fit=frame.build().parts().stream().filter(p->p.place==part.place).map(Part::label).collect(Collectors.joining(", "));
            String current=fit.isEmpty()?"Original cut":fit;
            ui.line(g,"In use · "+current,x,y,w,INK);
            ui.line(g,"Act "+part.act+" · "+part.description,x,y+11,w,PLUM);
            int step=Math.min(18,(w-23)/Math.max(1,e.bill().size()));
            for(int i=0;i<e.bill().size();i++)icon(g,e.bill().get(i),x+i*step,y+24);
            ui.line(g,"→",x+w-25,y+27,10,TEAL);
            icon(g,e.item(),x+w-14,y+24);
            ui.line(g,"Crafting Stump · Hammer",x,y+41,w,TEAL);
            if(h>=155)ui.line(g,"Then fit to the vessel",x,y+53,w,INK);
            if(h>=171)ui.line(g,"Flint lifts a fitting",x,y+65,w,INK);
            if(h>=188)ui.line(g,"Sockets "+frame.build().sockets()+" / "+frame.limits().sockets(),x,y+77,w,PLUM);
            return;
        }
        int pitch=(h-68)/6,y=top+18;
        if(result==null || result.report()==null) {
            ui.line(g,"Carry a wand or staff.",x,y+3,w,INK);
            ui.line(g,"Off hand is checked first.",x,y+16,w,INK);
            ui.line(g,"You can still preview.",x,y+29,w,TEAL);
        }else{
            for(var row:rows()){
                g.fill(x,y,x+w,y+pitch-1,row.pass?0x17235b59:0x29bd3318);
                int mid=y+(pitch-8)/2;
                ui.line(g,row.pass?"✓":"×",x+2,mid,10,row.pass?TEAL:RUST);
                ui.line(g,row.name,x+13,mid,58,INK);
                int start=Math.max(x+17+f.width(row.name),x+w-3-f.width(row.value));
                ui.line(g,row.value,start,mid,x+w-start-1,row.pass?TEAL:RUST);
                y+=pitch;
            }
        }
        ui.line(g,remedy(),x+1,top+h-46,w-2,color());
    }
    String hover(int mx,int my,int x,int top,int w,int h,boolean upgrade){
        if(mx<x || mx>=x+w || my<top+18 || my>=top+h-16)return null;
        if(upgrade && !catalogue.isEmpty())return my>=top+55?recipe(entry()):null;
        if(my>=top+h-47)return my<top+h-35?hint():null;
        int index=(my-top-18)/Math.max(1,(h-68)/6);
        var rows=rows();
        return index>=0 && index<rows.size()?rows.get(index).describe():null;
    }
    private static void icon(GuiGraphics g,ItemStack stack,int x,int y){
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(.75f,.75f,1);
        g.renderItem(stack,0,0);g.pose().popPose();
    }
}
