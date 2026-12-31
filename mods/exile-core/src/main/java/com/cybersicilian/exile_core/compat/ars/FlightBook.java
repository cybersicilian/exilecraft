package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.compat.client.FlightEditor;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.hollingsworth.arsnouveau.api.spell.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A single explicit write. Copy, Recall and practice all run locally, without a packet or payment. */
public final class FlightBook {
    private FlightBook() {}
    private static final Map<ServerPlayer,Long> last=new WeakHashMap<>();
    public enum Status {
        WRITE(""), SAVED("Written"), CHANGED("Book changed. Reopen Flight."),
        INVALID("Check the inscription and its glyphs."), LOCKED("Check glyphs, tier, schools and Arcana."),
        FULL("Check source and Touch pages."), STOCK("Missing plain ingredients. Nothing spent.");
        public final String text;
        Status(String text) { this.text=text; }
    }
    public record Message(Status action,int request,int hand,int slot,int stamp,String before,String inscription)
            implements CustomPacketPayload {
        static final Type<Message> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core","flight_book"));
        static final StreamCodec<FriendlyByteBuf,Message> CODEC=StreamCodec.of((b,m) -> {
            b.writeEnum(m.action); b.writeInt(m.request); b.writeByte(m.hand); b.writeByte(m.slot);
            b.writeInt(m.stamp); b.writeUtf(m.before,19); b.writeUtf(m.inscription,4096);
        }, b -> new Message(b.readEnum(Status.class),b.readInt(),b.readByte(),b.readByte(),
                b.readInt(),b.readUtf(19),b.readUtf(4096)));
        public Type<Message> type() { return TYPE; }
    }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2").playBidirectional(
                Message.TYPE, Message.CODEC, (m,ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) handle(p,m);
                    else if (FMLEnvironment.dist.isClient()) FlightEditor.receive(m);
                })));
        if (FMLEnvironment.dist.isClient()) FlightEditor.install(bus);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> last.clear());
        FlightCast.init(bus);
        WandBook.init(bus);
    }

    public static int stamp(ItemStack stack,AbstractCaster<?> book) {
        return Objects.hash(BuiltInRegistries.ITEM.getKey(stack.getItem()),book.getCurrentSlot(),
                book.getMaxSlots(),Spellforge.stamp(book),Spellforge.data(stack).getString("pattern"));
    }

    /** Plain loose ingredients only, even in creative. No armor, off-hand, named or nested stock. */
    public static int[] payment(Player p, List<String> bill) {
        var slots=p.getInventory().items;
        int[] counts=new int[slots.size()];
        List<String> ids=new ArrayList<>(slots.size());
        for (int i=0;i<slots.size();i++) {
            var s=slots.get(i);
            ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            if (i!=p.getInventory().selected && !s.isEmpty() && s.getComponentsPatch().isEmpty()
                    && !s.hasCraftingRemainingItem()) counts[i]=s.getCount();
        }
        return FlightStock.pick(bill,counts,ids);
    }

    private static void handle(ServerPlayer p,Message m) {
        if (m.action!=Status.WRITE) return;
        long now=p.serverLevel().getGameTime();
        if (last.getOrDefault(p,-1L)==now) return;
        last.put(p,now);
        Status result=write(p,m);
        if (result==Status.SAVED) p.inventoryMenu.broadcastChanges();
        PacketDistributor.sendToPlayer(p,new Message(result,m.request,m.hand,m.slot,m.stamp,"",""));
    }

    private static boolean allowed(ServerPlayer p,ItemStack book,Spell spell,Flight flight) {
        return Spellforge.learned(p,book,spell)
                && ArsSpellcraft.schools(spell).stream().allMatch(s -> CircleGate.mayBind(p,s))
                && CircleGate.mayWrite(p,flight.circle(ArsCards.circle(spell)));
    }

    static Status write(ServerPlayer p,Message m) {
        var book=p.getMainHandItem();
        var caster=FlightPages.open(book).orElse(null);
        if (m.action!=Status.WRITE || !p.isAlive() || p.isSpectator() || caster==null || p.getInventory().selected!=m.hand
                || m.slot<0 || m.slot>=FlightPages.slots(caster) || stamp(book,caster)!=m.stamp) return Status.CHANGED;
        Flight before=FlightPages.page(caster.getSpell(m.slot))
                .map(page -> FlightPages.saved(book,m.slot,page)).orElse(Flight.DEFAULT);
        if (!before.encode().equals(m.before)) return Status.CHANGED;
        var draft=FlightProgram.recall(m.inscription).orElse(null);
        if (draft==null) return Status.INVALID;
        if (!FlightPages.fits(caster,m.slot,draft)) return Status.FULL;
        var spell=FlightPages.spell(draft.page()).orElse(null);
        if (spell==null || !FlightPages.compatible(draft,spell)) return Status.INVALID;
        if (!allowed(p,book,spell,draft.flight())) return Status.LOCKED;
        Map<Integer,Spell> pages=new TreeMap<>();
        pages.put(m.slot,spell);
        for (var row:draft.seals().entrySet()) {
            var seal=FlightPages.spell(row.getValue()).orElse(null);
            if (seal==null || !Spellforge.fits(seal,false)) return Status.INVALID;
            if (!allowed(p,book,seal,Flight.DEFAULT)) return Status.LOCKED;
            pages.put(row.getKey(),seal);
        }

        // All construction, recipe checks, slot checks and stock planning precede the first mutation.
        var next=FlightPages.prepare(book,m.slot,draft,pages);
        var check=FlightPages.open(next).orElse(null);
        if (check==null || check.getCurrentSlot()!=m.slot
                || !FlightPages.saved(next,m.slot,draft.page()).equals(draft.flight())
                || pages.entrySet().stream().anyMatch(e -> !FlightPages.page(check.getSpell(e.getKey()))
                .equals(FlightPages.page(e.getValue())))) return Status.INVALID;
        var plan=payment(p,FlightStock.bill(before,draft.flight()));
        if (plan==null) return Status.STOCK;
        for (int i:plan) p.getInventory().items.get(i).shrink(1);
        p.setItemInHand(InteractionHand.MAIN_HAND,next);
        p.getInventory().setChanged();
        return Status.SAVED;
    }
}
