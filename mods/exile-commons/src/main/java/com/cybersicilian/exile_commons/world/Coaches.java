package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.trade.CoachFares;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import io.netty.buffer.ByteBuf;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Hitchhiking;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Coaches between towns, Skyrim's carriages (Ian, 2026-12-05: "roads for Via Romana shouldn't allow fast travel with
 * the sign; it should allow the skyrim-esque cart mechanic"). Each town road's signpost ({@link RoadWorks}) is a coach
 * stop: using it stands a board up beside it with every town the roads reach from here and the fare, cheapest first.
 * Pick one and pay from the purse; the town takes the fare, the view goes dark for the ride, and you step down at the
 * other town's end of its road. The world's time runs on (it is played multiplayer), so the ride costs coin, not
 * hours. Coaches run on built and charted roads ({@link CoachFares#runs}), never on trails or sea lanes, and not on a
 * road the realms' law shuts; a tolled border adds its toll to the fare ({@link CoachFares}, #2330). Via Romana's own
 * sign warp is off (exile_compat {@code viaromana.SignWarpOffMixin}).
 */
public final class Coaches {
    /** How near the signpost a rider must stand when they pick. */
    static final double REACH = 8;
    /** Ticks of darkness before the rider steps down at the other end. */
    static final int RIDE_TICKS = 40;
    /** Most towns one board lists (the board's own limit). */
    static final int MOST_STOPS = 160;

    /** A town the coach goes to from a stop: by road, how far, and for how much (fare and tolls together). */
    public record Fare(UUID town, String name, int blocks, long copper) {
    }

    /** Server to client: the board at a stop, with the purse's coin so the client lights what it can pay. */
    public record Stop(BlockPos sign, long purse, List<Fare> fares, UUID quote) implements CustomPacketPayload {
        public static final Type<Stop> TYPE = new Type<>(ExileCommons.id("coach_stop"));
        public static final StreamCodec<FriendlyByteBuf, Stop> CODEC = StreamCodec.of((buf, s) -> {
            buf.writeBlockPos(s.sign);
            buf.writeUUID(s.quote);
            buf.writeVarLong(s.purse);
            buf.writeVarInt(s.fares.size());
            for (Fare f : s.fares) {
                buf.writeUUID(f.town);
                buf.writeUtf(f.name, 64);
                buf.writeVarInt(f.blocks);
                buf.writeVarLong(f.copper);
            }
        }, buf -> {
            BlockPos sign = buf.readBlockPos();
            UUID quote = buf.readUUID();
            long purse = buf.readVarLong();
            int n = Math.min(buf.readVarInt(), MOST_STOPS);
            List<Fare> fares = new ArrayList<>(n);
            for (int i = 0; i < n; i++) fares.add(new Fare(buf.readUUID(), buf.readUtf(64), buf.readVarInt(), buf.readVarLong()));
            return new Stop(sign, purse, fares, quote);
        });

        @Override
        public Type<Stop> type() {
            return TYPE;
        }
    }

    /** Client to server: ride from the stop at {@code sign} to {@code town}. */
    public record Ride(BlockPos sign, UUID town, UUID quote) implements CustomPacketPayload {
        public static final Type<Ride> TYPE = new Type<>(ExileCommons.id("coach_ride"));
        public static final StreamCodec<ByteBuf, Ride> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Ride::sign, net.minecraft.core.UUIDUtil.STREAM_CODEC, Ride::town,
                net.minecraft.core.UUIDUtil.STREAM_CODEC, Ride::quote, Ride::new);

        @Override
        public Type<Ride> type() {
            return TYPE;
        }
    }

    /** A rider in the dark, and where and when they step down. */
    private record Riding(ServerLevel level, double x, double z, long due, UUID owner, UUID start, UUID end, boolean paid) {
    }

    private static final Map<UUID, Riding> RIDING = new HashMap<>();

    static final String COMPANY="hitchhiking.good_company";
    private record Arrival(UUID owner, UUID prior, UUID town, BlockPos door, long expires, String dimension) {
        boolean valid(ServerPlayer p) {
            return Characters.is(p,owner) && p.level().dimension().location().toString().equals(dimension)
                    && p.level().getGameTime()<expires && door.closerToCenterThan(p.position(),REACH)
                    && ExileSkills.has(p,COMPANY);
        }
    }
    private record Offer(UUID id, UUID owner, BlockPos door, UUID from, List<Fare> choices, Arrival story, long expires) {}
    private static final Map<ServerPlayer,Arrival> arrivals=new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer,Offer> offers=new java.util.WeakHashMap<>();

    private Coaches() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("2");
        r.playToClient(Stop.TYPE, Stop.CODEC, (stop, ctx) -> ctx.enqueueWork(
                () -> com.cybersicilian.exile_commons.client.CoachBoard.open(stop)));
        r.playToServer(Ride.TYPE, Ride.CODEC, Coaches::onRide);
    }

    public static void init() {
        Hitchhiking.coach=Coaches::story;
        NeoForge.EVENT_BUS.addListener(Coaches::onUse);
        NeoForge.EVENT_BUS.addListener(Coaches::onTick);
    }

    /** A stop's town and the links of the road network it stands on. */
    private record At(SettlementData.Town town, SettlementData data) {
    }

    /** The town whose road signpost stands at {@code pos}, if it is one. */
    static Optional<At> stop(ServerLevel level, BlockPos pos) {
        SettlementData data = SettlementData.get(level.getServer());
        long at = pos.asLong();
        String dim = level.dimension().location().toString();
        for (Transport.Link l : data.links()) {
            UUID id = l.signA == at ? l.a : l.signB == at ? l.b : null;
            if (id == null) continue;
            Optional<SettlementData.Town> t = data.town(id).filter(x -> x.dimension.equals(dim));
            if (t.isPresent()) return Optional.of(new At(t.get(), data));
        }
        return Optional.empty();
    }

    static boolean runs(Transport.Link l) {
        return CoachFares.runs(l);
    }

    public static long fare(int blocks) {
        return CoachFares.fare(blocks);
    }

    /**
     * Every town the coach reaches from {@code from} by the shortest open road, nearest first, each with its trip (the
     * fare, the tolls on the way and the link it arrives by). Shut roads drop out under {@link TownTrade#law()}.
     */
    static List<Map.Entry<Fare, CoachFares.Trip>> fares(SettlementData data, SettlementData.Town from) {
        List<Map.Entry<Fare, CoachFares.Trip>> out = new ArrayList<>();
        for (CoachFares.Trip t : CoachFares.trips(data.links(), from.settlement.id, (a, b) -> terms(data, a, b))) {
            if (out.size() >= MOST_STOPS) break;
            data.town(t.town()).ifPresent(town -> out.add(Map.entry(
                    new Fare(t.town(), town.settlement.name, t.blocks(), t.price()), t)));
        }
        return out;
    }

    /** The realms' law for a rider going from one town into the next, as goods and merchants go by it. */
    private static TownTrade.Terms terms(SettlementData data, UUID from, UUID to) {
        Optional<SettlementData.Town> a = data.town(from), b = data.town(to);
        if (a.isEmpty() || b.isEmpty()) return TownTrade.Terms.FREE;
        return TownTrade.law().terms(stall(a.get()), stall(b.get()));
    }

    private static TownTrade.Stall stall(SettlementData.Town t) {
        return TownTrade.stall(t.settlement); // with its keep levels (#1926)
    }

    /** Using a town's road signpost stands its coach board up. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer p)) return;
        if (!(level.getBlockState(e.getPos()).getBlock() instanceof SignBlock)) return;
        if (offer(p, level, e.getPos())) e.setCanceled(true); // a stop's sign isn't edited by using it
    }

    /**
     * Stands the board of the coach stop at {@code sign} up for {@code p} (or cues "no" when the roads reach nowhere
     * yet). For anything that serves a stop: its signpost, the carter beside it. False if {@code sign} is no stop.
     */
    public static boolean offer(ServerPlayer p, ServerLevel level, BlockPos sign) {
        Optional<At> at = stop(level, sign);
        if (at.isEmpty()) return false;
        List<Fare> fares = fares(at.get().data(), at.get().town()).stream().map(Map.Entry::getKey).toList();
        if (fares.isEmpty()) {
            Cue.no(p, sign, Why.EMPTY);
        } else {
            show(p,sign,at.get().town().settlement.id,fares,null);
        }
        return true;
    }

    private static void show(ServerPlayer p,BlockPos point,UUID town,List<Fare> choices,Arrival story) {
        var quote=new Offer(UUID.randomUUID(),Characters.id(p),point.immutable(),town,choices,story,p.level().getGameTime()+1200);
        if (!ToClient.send(p,new Stop(quote.door,Purse.spendable(p),choices,quote.id))) return;
        offers.put(p,quote);
        for (Fare fare:choices) TownBook.mention(p,fare.town());
    }

    /** One adjoining stop, never a return or a second story ride. Road law and tolls still apply. */
    static boolean onward(UUID prior,UUID here,CoachFares.Trip trip) {
        return !trip.town().equals(prior) && !trip.town().equals(here)
                && departure(trip).equals(here);
    }

    static UUID departure(CoachFares.Trip trip) {
        var road=trip.last();
        return road.a.equals(trip.town()) ? road.b : road.a;
    }

    private static boolean story(ServerPlayer p,boolean apply) {
        var arrived=arrivals.get(p);
        if (arrived==null || !arrived.valid(p) || RIDING.containsKey(p.getUUID())) return false;
        if (!apply) return true;
        var data=SettlementData.get(p.server);
        var town=data.town(arrived.town).orElse(null);
        if (town==null) return false;
        var choices=new ArrayList<Fare>();
        for (var e:fares(data,town)) if (onward(arrived.prior,arrived.town,e.getValue())) {
            var full=e.getKey();
            choices.add(new Fare(full.town(),full.name(),full.blocks(),e.getValue().toll()));
        }
        if (choices.isEmpty()) return false;
        show(p,arrived.door,arrived.town,choices,arrived);
        return true;
    }

    private static void onRide(Ride ride, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p) || RIDING.containsKey(p.getUUID()) || !p.isAlive() || p.isSpectator()) return;
            ServerLevel level=p.serverLevel();
            var offer=offers.get(p);
            if (offer==null || !offer.id.equals(ride.quote()) || !offer.door.equals(ride.sign())
                    || !Characters.is(p,offer.owner) || level.getGameTime()>=offer.expires
                    || !offer.door.closerToCenterThan(p.position(),REACH)) return;
            offers.remove(p);
            var data=SettlementData.get(p.server);
            var from=data.town(offer.from).orElse(null);
            if (from==null || !from.dimension.equals(level.dimension().location().toString())) return;
            Arrival story=offer.story;
            if (story!=null) {
                if (arrivals.get(p)!=story || !story.valid(p)) return;
            } else if (stop(level,ride.sign()).filter(s->s.town()==from).isEmpty()) return;
            var go=fares(data,from).stream().map(Map.Entry::getValue)
                    .filter(t->t.town().equals(ride.town()) && (story==null || onward(story.prior,story.town,t))).findFirst();
            if (go.isEmpty()) return;
            long cost=story==null ? go.get().price() : go.get().toll();
            if (offer.choices.stream().noneMatch(f -> f.town().equals(ride.town()) && f.copper()==cost)) return;
            if (!CountingHouse.local() || !Purse.pay(p,cost)) {
                Cue.no(p,ride.sign(),Why.EMPTY);
                return;
            }
            arrivals.remove(p);
            if (story==null) from.settlement.market.addTreasury(go.get().fare());
            go.get().tolls().forEach(t -> t.keeper().addTreasury(t.copper()));
            data.setDirty();
            Transport.Link l = go.get().last();
            int end = l.b.equals(ride.town()) ? l.route.size() - 1 : 0;
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, RIDE_TICKS + 30, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RIDE_TICKS, 6, false, false));
            level.playSound(null, p.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 0.8f, 0.9f);
            RIDING.put(p.getUUID(), new Riding(level, l.route.x(end) + 0.5, l.route.z(end) + 0.5,
                    level.getGameTime() + RIDE_TICKS, offer.owner, departure(go.get()), ride.town(), story==null && !Purse.free(p)));
        });
    }

    /** Riders whose ride is over step down at the other town's road end. */
    private static void onTick(ServerTickEvent.Post e) {
        if (RIDING.isEmpty()) return;
        RIDING.entrySet().removeIf(r -> {
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(r.getKey());
            Riding ride = r.getValue();
            if (p == null || !p.isAlive() || !Characters.is(p,ride.owner) || ride.level()!=p.level()) return true;
            if (ride.level().getGameTime() < ride.due()) return false;
            int x = (int) Math.floor(ride.x()), z = (int) Math.floor(ride.z());
            ride.level().getChunk(x >> 4, z >> 4); // load the far end before reading its ground
            int y = ride.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            p.stopRiding();
            p.teleportTo(ride.level(), ride.x(), y, ride.z(), p.getYRot(), p.getXRot());
            if (ride.paid && ExileSkills.has(p,COMPANY) && p.position().distanceToSqr(ride.x,y,ride.z)<4) {
                arrivals.put(p,new Arrival(ride.owner,ride.start,ride.end,p.blockPosition(),p.level().getGameTime()+2400,
                        p.level().dimension().location().toString()));
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("Good Company · Alt + Use for one more stop"),true);
            }
            ride.level().playSound(null, BlockPos.containing(ride.x(), y, ride.z()), SoundEvents.HORSE_BREATHE,
                    SoundSource.NEUTRAL, 0.8f, 1f);
            return true;
        });
    }
}
