package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.compat.client.FlightEditor;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.spellcraft.GlyphSchools;
import com.cybersicilian.exile_core.spellcraft.deck.DeckLaying;
import com.cybersicilian.exile_core.spellcraft.deck.VesselHolder;
import com.cybersicilian.exile_core.spellcraft.deck.WandCheck;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The editor reads public school data and the local inventory. Only an explicit Equip sends an inventory request. */
public final class WandBook {
    private WandBook() {}
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();
    public static final int OFF_HAND=40;

    private record Schools(Map<ResourceLocation,School> values) implements CustomPacketPayload {
        static final Type<Schools> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core","wand_schools"));
        static final StreamCodec<FriendlyByteBuf,Schools> CODEC=StreamCodec.of((b,m) -> {
            b.writeVarInt(m.values.size());
            m.values.forEach((key,val) -> { b.writeResourceLocation(key); b.writeEnum(val); });
        }, b -> {
            int n=b.readVarInt();
            if (n<0 || n>8192) throw new IllegalArgumentException("School count");
            var values=new HashMap<ResourceLocation,School>();
            for (int i=0;i<n;i++) values.put(b.readResourceLocation(),b.readEnum(School.class));
            return new Schools(Map.copyOf(values));
        });
        public Type<Schools> type() { return TYPE; }
    }
    public enum Status {
        EQUIP(""), EQUIPPED("Book placed in the wand."), CHANGED("Equipment changed. Check again."),
        WRITE("Write this page first."), BENCH("Stand by an Arcana Bench."), REJECT("Check fit, skills and glyphs.");
        public final String text;
        Status(String text) { this.text=text; }
    }
    public record Message(Status status,int request,int hand,int page,int index,int bookStamp,int wandStamp,
                          String saved) implements CustomPacketPayload {
        static final Type<Message> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core","wand_book"));
        static final StreamCodec<FriendlyByteBuf,Message> CODEC=StreamCodec.of((b,m) -> {
            b.writeEnum(m.status); b.writeInt(m.request); b.writeByte(m.hand); b.writeByte(m.page); b.writeByte(m.index);
            b.writeInt(m.bookStamp); b.writeInt(m.wandStamp); b.writeUtf(m.saved,4096);
        }, b -> new Message(b.readEnum(Status.class),b.readInt(),b.readByte(),b.readByte(),b.readByte(),
                b.readInt(),b.readInt(),b.readUtf(4096)));
        public Type<Message> type() { return TYPE; }
    }
    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> {
            var registrar=e.registrar("2");
            registrar.playToClient(Schools.TYPE,Schools.CODEC,(m,ctx) ->
                    ctx.enqueueWork(() -> GlyphSchools.INSTANCE.accept(m.values)));
            registrar.playBidirectional(Message.TYPE,Message.CODEC,(m,ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p) {
                    if (m.status!=Status.EQUIP) return;
                    long now=p.serverLevel().getGameTime();
                    if (LAST.getOrDefault(p,-1L)==now) return;
                    LAST.put(p,now);
                    var result=equip(p,m);
                    ToClient.send(p,new Message(result,m.request,m.hand,m.page,m.index,0,0,""));
                } else if (FMLEnvironment.dist.isClient()) FlightEditor.receive(m);
            }));
        });
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> {
            var msg=new Schools(GlyphSchools.INSTANCE.snapshot());
            e.getRelevantPlayers().forEach(p -> ToClient.send(p,msg));
        });
    }
    /** Cross-process change detector. Correctness never depends on the client reporting a truthful hash. */
    public static int stamp(Player p,ItemStack s) {
        return s.isEmpty()?0:s.save(p.registryAccess()).hashCode();
    }
    public static boolean selectable(int i) { return i==OFF_HAND || i>=0 && i<36; }

    /** Use the same typed tree as a mounted book, with unappraised seals costed at their base fee. */
    public static WandCheck.Result preview(Player p,ItemStack wand,FlightProgram draft,int price) {
        var frame=VesselHolder.inspect(wand);
        var spell=BoundSpell.inspect(draft,price).orElse(null);
        if (frame==null || spell==null) return new WandCheck.Result(null,WandLoad.Problem.INVALID);
        var card=ArsCards.card(spell.source());
        float burn=frame.build().burn(frame.stats().binding().burn(),card.schoolTags());
        return WandCheck.preview(p,wand,card,spell.demand(burn));
    }
    static Status equip(ServerPlayer p,Message m) {
        if (m.status!=Status.EQUIP || !p.isAlive() || p.isSpectator() || p.containerMenu!=p.inventoryMenu
                || !p.inventoryMenu.getCarried().isEmpty() || !selectable(m.index) || m.index==m.hand
                || p.getInventory().selected!=m.hand) return Status.CHANGED;
        var held=p.getMainHandItem();
        var wand=p.getInventory().getItem(m.index);
        if (VesselHolder.inspect(wand)==null || wand.getCount()!=1 || stamp(p,wand)!=m.wandStamp
                || stamp(p,held)!=m.bookStamp) return Status.CHANGED;
        var saved=FlightPages.read(held,m.page).orElse(null);
        if (saved==null || !saved.inscription(true).equals(m.saved)) return Status.WRITE;
        if (!DeckLaying.atBench(p) && !com.cybersicilian.exile_core.skills.ChannelingPerks.fieldShuffle(p))
            return Status.BENCH;
        // Copy for validation only. The book in hand is consumed by the one move, after all checks pass.
        var next=held.copy();
        FlightPages.open(next).orElseThrow().setCurrentSlot(m.page).saveToStack(next);
        if (!BoundSpell.read(next).filter(b -> b.program().equals(saved) && b.learned(p,next)).isPresent())
            return Status.REJECT;
        if(!DeckLaying.bind(p,wand,held,next))return Status.REJECT;
        com.cybersicilian.exile_core.cue.Cue.show(p,com.cybersicilian.exile_core.cue.Cue.hands(p),wand);
        return Status.EQUIPPED;
    }
}
