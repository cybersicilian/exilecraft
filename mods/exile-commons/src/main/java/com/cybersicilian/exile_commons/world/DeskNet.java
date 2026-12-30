package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.finance.*;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Single-player, negotiated channel. A reply replaces only the requesting window. */
public final class DeskNet {
    private DeskNet() {}
    public record Request(String window,String instruction) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(ExileCommons.id("finance_request"));
        static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(36),Request::window,ByteBufCodecs.stringUtf8(160),Request::instruction,Request::new);
        public Type<Request> type() { return TYPE; }
    }
    public record Reply(String window,boolean open,String statement,String message,String receipt) implements CustomPacketPayload {
        static final Type<Reply> TYPE=new Type<>(ExileCommons.id("finance_statement"));
        static final StreamCodec<ByteBuf,Reply> CODEC=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(36),Reply::window,ByteBufCodecs.BOOL,Reply::open,
            ByteBufCodecs.stringUtf8(TradingDesk.WIRE_LIMIT),Reply::statement,ByteBufCodecs.stringUtf8(2048),Reply::message,
            ByteBufCodecs.stringUtf8(36),Reply::receipt,Reply::new);
        public Type<Reply> type() { return TYPE; }
    }
    static final class Window {
        final String token=UUID.randomUUID().toString();
        final UUID character,town;
        long revision;
        int account,deadline,receiving;
        UUID invitation,house,speaker;
        ShopOffer purchase;
        void stop() { receiving=0; invitation=null; purchase=null; }
        void offerNumber() {
            int offset=java.util.concurrent.ThreadLocalRandom.current().nextInt(999);
            for(int n=0;n<999;n++) {
                int candidate=1+(offset+n)%999;
                if(windows.values().stream().anyMatch(w->w.town.equals(town) && w.receiving==candidate)) continue;
                receiving=candidate;
                invitation=UUID.randomUUID();
                return;
            }
            throw new IllegalArgumentException("All visiting desks are occupied");
        }
        Window(UUID character,UUID town) { this.character=character; this.town=town; }
        boolean valid(UUID id,UUID branch,int tick) {
            return character.equals(id) && town.equals(branch) && deadline>=tick;
        }
    }
    private static final Map<ServerPlayer,Window> windows=new WeakHashMap<>();
    /** An address allows a single unsolicited offer, never a withdrawal or a signature. */
    static Window destination(ServerPlayer payer,Window source,int number) {
        for(var player:payer.server.getPlayerList().getPlayers()) {
            Window other=windows.get(player);
            if(other==null || other.receiving!=number || other.invitation==null || player==payer ||
                player.serverLevel()!=payer.serverLevel() || player.isSpectator() || !player.isAlive() ||
                !source.town.equals(other.town) || !com.cybersicilian.exile_core.character.Characters.created(player) ||
                !other.valid(com.cybersicilian.exile_core.character.Characters.id(player),source.town,payer.server.getTickCount())) continue;
            if(SettlementData.get(player.server).townAt(player.serverLevel(),player.blockPosition())
                    .filter(t->t.settlement.id.equals(source.town)).isPresent()) return other;
        }
        throw new IllegalArgumentException("Ask the buyer to open Receive Offer at this branch");
    }
    static boolean send(ServerPlayer p,Window w,Exchange b,TradingDesk.Statement view,String message,String nonce) {
        boolean first=windows.get(p)!=w;
        if(!ToClient.send(p,new Reply(w.token,first,view.encode(),message,nonce))) return false;
        w.deadline=p.server.getTickCount()+2400;
        w.revision=b.revision;
        windows.put(p,w);
        return true;
    }
    static void reject(ServerPlayer p,Window w,String reason) {
        if(windows.get(p)==w) ToClient.send(p,new Reply(w.token,false,"",reason,""));
    }
    private static void request(ServerPlayer p,Request r) {
        Window w=windows.get(p);
        if(w==null || !w.token.equals(r.window())) return;
        if(r.instruction().equals("dismiss")) {
            windows.remove(p);
            CountingHouse.dismiss(p);
        } else CountingHouse.use(p,r.instruction(),w);
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("1").optional();
        registrar.playToClient(Reply.TYPE,Reply.CODEC,(r,c)->c.enqueueWork(()->
            com.cybersicilian.exile_commons.client.TradingScreen.accept(r)));
        registrar.playToServer(Request.TYPE,Request.CODEC,(r,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer p) request(p,r);
        }));
    }
}
