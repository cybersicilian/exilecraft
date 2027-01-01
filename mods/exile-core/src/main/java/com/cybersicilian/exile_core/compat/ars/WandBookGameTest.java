package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import com.cybersicilian.exile_core.spellcraft.deck.*;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import java.util.function.Consumer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The same write, move and cast paths as the editor. No compile-time dependency on Tinkers. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WandBookGameTest {
    private WandBookGameTest() {}
    private static boolean absent(GameTestHelper h){
        if(ModList.get().isLoaded("ars_nouveau") && ModList.get().isLoaded("exile_tinkers"))return false;
        h.succeed();
        return true;
    }
    private static final int INDEX=WandBook.OFF_HAND;
    private static ItemStack item(String id){
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }
    private static ItemStack frame(ServerPlayer p,String rank){
        var tag=(CompoundTag)item("exile_tinkers:wand").save(p.registryAccess());
        var components=tag.getCompound("components");
        var parts=new ListTag();
        for(String place:List.of("focus","conduit"))parts.add(StringTag.valueOf(rank+"_"+place));
        components.put("exile_tinkers:wand_fittings",parts);
        tag.put("components",components);
        return ItemStack.parse(p.registryAccess(),tag).orElseThrow();
    }
    private static ServerPlayer maker(GameTestHelper h,String name){
        h.setBlock(new BlockPos(1,1,2),CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        var p=SpellcraftTestKit.caster(h,name);
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        p.getInventory().selected=0;
        p.setItemInHand(InteractionHand.MAIN_HAND,item("ars_nouveau:archmage_spell_book"));
        p.setItemInHand(InteractionHand.OFF_HAND,frame(p,"apprentice"));
        return p;
    }
    private static FlightBook.Message write(ServerPlayer p,FlightProgram program){
        var b=p.getMainHandItem();
        return new FlightBook.Message(FlightBook.Status.WRITE,1,0,0,FlightBook.stamp(b,FlightPages.open(b).orElseThrow()),
                Flight.DEFAULT.encode(),program.inscription(true));
    }
    private static WandBook.Message move(ServerPlayer p,FlightProgram program){
        return new WandBook.Message(WandBook.Status.EQUIP,2,0,0,INDEX,WandBook.stamp(p,p.getMainHandItem()),
                WandBook.stamp(p,p.getOffhandItem()),program.inscription(true));
    }
    private static void stock(ServerPlayer p,FlightProgram program){
        int i=1;
        for(var id:FlightStock.bill(Flight.DEFAULT,program.flight()))p.getInventory().setItem(i++,item(id));
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void inspectingAVesselDoesNotInitializeIt(GameTestHelper h){
        if(absent(h))return;
        var p=maker(h,"wand_read");
        var spell=FlightProgram.example(FlightExample.DRAGONFLY);
        for(var wand:List.of(item("exile_tinkers:wand"),item("exile_tinkers:staff"),
                p.getOffhandItem(),frame(p,"mage"))){
            var snapshot=wand.copy();
            var initial=wand.save(p.registryAccess()).copy();
            int stamp=WandBook.stamp(p,wand);
            var holder=(VesselHolder)wand.getItem();
            for(int pass=0;pass<2;pass++){
                var current=VesselHolder.inspect(wand);
                h.assertTrue(current!=null && current.stats().equals(holder.stats(wand)),"frame changed");
                holder.cuts(wand);
                WandBook.preview(p,wand,spell,0);
                h.assertTrue(WandBook.stamp(p,wand)==stamp,"inspection changed request stamp");
                h.assertTrue(ItemStack.matches(snapshot,wand) && initial.equals(wand.save(p.registryAccess())),
                        "inspection mutated "+wand.getItem());
            }
        }
        h.succeed();
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void aRecalledFlightUsesStockOnceAndMovesOnlyAfterTheUpgrade(GameTestHelper h){
        if(absent(h))return;
        var p=maker(h,"wand_book");
        var program=FlightProgram.example(FlightExample.DRAGONFLY);
        var recalled=FlightProgram.recall(program.inscription(false)).orElseThrow();
        var blank=p.getMainHandItem().copy();
        var before=p.getOffhandItem().copy();
        float mana=Spellcraft.body().mana(p);
        var result=WandBook.preview(p,before,recalled,0);
        h.assertTrue(!result.fits() && result.report().load().parallel()>=3,"swarm is wider than the conduit");
        var unbound=WandBook.equip(p,move(p,recalled));
        h.assertTrue(unbound==WandBook.Status.WRITE,"clipboard cannot equip, got "+unbound);
        var message=write(p,recalled);
        h.assertTrue(FlightBook.write(p,message)==FlightBook.Status.STOCK,"missing ingredients");
        h.assertTrue(ItemStack.matches(blank,p.getMainHandItem()) && ItemStack.matches(before,p.getOffhandItem()),"changed unpaid draft");
        stock(p,recalled);
        h.assertTrue(FlightBook.write(p,message)==FlightBook.Status.SAVED,"write failed");
        for(int i=1;i<36;i++)h.assertTrue(p.getInventory().getItem(i).isEmpty(),"unpaid item "+i);
        h.assertTrue(FlightBook.write(p,message)==FlightBook.Status.CHANGED,"duplicate request");
        var page=p.getMainHandItem().copy();
        var stale=move(p,recalled);
        h.assertTrue(WandBook.equip(p,stale)==WandBook.Status.REJECT,"over-limit move");
        h.assertTrue(ItemStack.matches(page,p.getMainHandItem()) && ItemStack.matches(before,p.getOffhandItem()),"debit on refusal");
        var wand=frame(p,"mage");
        p.setItemInHand(InteractionHand.OFF_HAND,wand);
        h.assertTrue(WandBook.equip(p,stale)==WandBook.Status.CHANGED,"stale equipment");
        h.assertTrue(WandBook.preview(p,wand,recalled,0).fits(),"upgrade failed");
        var approved=move(p,recalled);
        h.assertTrue(WandBook.equip(p,approved)==WandBook.Status.EQUIPPED,"paid move failed");
        h.assertTrue(p.getMainHandItem().isEmpty() && DeckRuntime.cards(wand).size()==1,"book was copied");
        h.assertTrue(WandBook.equip(p,approved)==WandBook.Status.CHANGED,"replayed move");
        var reloaded=ItemStack.parse(p.registryAccess(),wand.save(p.registryAccess())).orElseThrow();
        var card=DeckRuntime.cards(reloaded).getFirst();
        h.assertTrue(FlightPages.read(card,0).filter(recalled::equals).isPresent(),"saved program changed");
        h.assertTrue(DeckRuntime.card(card).isEmpty(),"book became a loose card");
        h.assertTrue(Spellcraft.body().mana(p)==mana,"spent Resonance while editing");
        h.succeed();
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void aNativeCancellationLeavesTheDrawAndCooldownUntouched(GameTestHelper h){
        if(absent(h))return;
        var p=maker(h,"wand_veto");
        var hand=InteractionHand.OFF_HAND;
        var program=FlightProgram.example(FlightExample.DRAGONFLY);
        stock(p,program);
        h.assertTrue(FlightBook.write(p,write(p,program))==FlightBook.Status.SAVED,"write");
        var wand=frame(p,"mage");
        p.setItemInHand(hand,wand);
        var equipped=WandBook.equip(p,move(p,program));
        h.assertTrue(equipped==WandBook.Status.EQUIPPED,"arm, got "+equipped);
        wand.remove(DeckItems.STATE.get());
        var original=wand.copy();
        float before=Spellcraft.body().mana(p);
        int[] seen={0};
        Consumer<SpellCastEvent> veto=e->{
            if(e.getEntity()==p){seen[0]++;e.setCanceled(true);}
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,SpellCastEvent.class,veto);
        try {
            DeckRuntime.use(p,hand,VesselHolder.of(wand));
            h.assertTrue(seen[0]==1 && ItemStack.matches(original,wand),"canceled draw changed state");
            h.assertTrue(!p.getCooldowns().isOnCooldown(wand.getItem()),"native veto caused a cooldown");
            DeckRuntime.playAll(p,hand,VesselHolder.of(wand),0);
            h.assertTrue(seen[0]==2 && ItemStack.matches(original,wand),"canceled first draw changed deck");
            h.assertTrue(!p.getCooldowns().isOnCooldown(wand.getItem()) && before==Spellcraft.body().mana(p),
                    "cancellation charged cooldown or mana");
        } finally {NeoForge.EVENT_BUS.unregister(veto);}
        h.succeed();
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void changingTheVesselCannotSpendADraw(GameTestHelper h){
        if(absent(h))return;
        var p=maker(h,"wand_bound");
        var program=FlightProgram.example(FlightExample.DRAGONFLY);
        stock(p,program);
        h.assertTrue(FlightBook.write(p,write(p,program))==FlightBook.Status.SAVED,"write flight");
        var page=p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var strong=frame(p,"mage");
        var weak=p.getOffhandItem();
        float mana=Spellcraft.body().mana(p);
        for(var wand:List.of(weak,strong)){
            DeckRuntime.store(wand,List.of(page.copy()));
            wand.set(DeckItems.STATE.get(),new DeckItems.State(0,3,17));
            var snapshot=wand.copy();
            // First a real held vessel with insufficient capacity, then a detached higher-tier vessel.
            var played=DeckRuntime.play(p,wand,VesselHolder.of(strong));
            String reason=wand==weak?"over capacity":"not held";
            h.assertTrue(played.fired()==0,reason+" fired");
            h.assertTrue(ItemStack.matches(snapshot,wand),reason+" changed deck or card");
            h.assertTrue(!p.getCooldowns().isOnCooldown(wand.getItem()) && Spellcraft.body().mana(p)==mana,"refusal charged");
        }
        p.setItemInHand(InteractionHand.OFF_HAND,strong);
        h.assertTrue(DeckRuntime.play(p,strong,VesselHolder.of(weak)).fired()>0,"held upgrade did not cast");
        h.succeed();
    }
}
