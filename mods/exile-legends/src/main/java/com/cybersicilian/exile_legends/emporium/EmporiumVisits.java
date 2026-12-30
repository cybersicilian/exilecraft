package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_legends.emporium.DoorRules.Door;
import com.cybersicilian.exile_legends.emporium.DoorRules.Verdict;
import com.cybersicilian.exile_legends.emporium.EmporiumData.Return;
import com.cybersicilian.exile_legends.emporium.EmporiumData.Visit;
import com.cybersicilian.exile_legends.emporium.EmporiumSettings.Settings;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Rhev Boul's visits. Opening a door that {@link DoorRules} allows may, by chance, open it on the Emporium instead: a
 * shop bell rings behind it and light leaks round its edges. Anyone who walks through it while it stands open is in
 * the shop; opening the shop's own door brings them back out in front of the door they came through. The door stays
 * the shop's until everyone has left (one that nobody goes through closes at the next day's turn), and then it is an
 * ordinary door for good.
 */
public final class EmporiumVisits {
    private EmporiumVisits() {}

    /** A visit nobody went into closes after a day. */
    private static final long UNVISITED_TICKS = 24000L;
    /** Rhev's intro: once per player, the first time they come in ({@code exile/scenes/rhev_boul_intro.json}). */
    static final ResourceLocation INTRO = ResourceLocation.fromNamespaceAndPath("exile_legends", "rhev_boul_intro");
    /** Shoppers just come in, waiting for Rhev to be behind his counter before the intro can play. */
    private static final Set<UUID> ARRIVING = new HashSet<>();

    static Door door(ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos lower = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        return new Door(level.dimension().location().toString(), lower.getX(), lower.getY(), lower.getZ());
    }

    /** A player is about to open a closed door (not the shop's own): it may be the shop's this time. */
    static void opening(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        MinecraftServer server = level.getServer();
        Settings s = EmporiumSettings.settings();
        EmporiumData data = EmporiumData.get(server);
        long today = WorldCalendar.today(server);
        if (Acts.of(player) < s.firstAct() || DoorRules.banned(data.bans.get(player.getUUID()), today)) return;
        Door door = door(level, pos, state);
        if (DoorRules.check(door, data.open(), data.used, data.last, data.lastDay, today) != Verdict.OK) return;
        boolean flamingo = DoorRules.nearFlamingo(door, data.flamingos, s.flamingoRange());
        if (level.getRandom().nextDouble() >= DoorRules.chance(s.chancePerDoor(), s.flamingoFactor(), flamingo)) return;
        open(player, level, door, today);
        PrivateFunction.invite(server, data.visit.seed);
    }

    /** Opens the shop behind {@code door} for {@code player}; the door rules are the caller's to check. */
    static void open(ServerPlayer player, ServerLevel level, Door door, long today) {
        MinecraftServer server = level.getServer();
        EmporiumData data = EmporiumData.get(server);
        data.visit = new Visit(door, player.getUUID(), level.getGameTime(), level.getRandom().nextLong() | 1L, Acts.of(player));
        data.used.add(door);
        data.last = door;
        data.lastDay = today;
        data.setDirty();
        ServerLevel shop = server.getLevel(EmporiumRoom.DIMENSION);
        if (shop != null && !data.built) {
            EmporiumRoom.build(shop);
            data.built = true;
            data.furnished = true;
        }
        BlockPos at = new BlockPos(door.x(), door.y(), door.z());
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 1.6F);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8F, 1.9F);
    }

    /** Every tick: glow at the open door, take in whoever walks through it, close up when the shop is empty. */
    static void tick(MinecraftServer server) {
        EmporiumData data = EmporiumData.get(server);
        Visit v = data.visit;
        if (v == null) return;
        ServerLevel shop = server.getLevel(EmporiumRoom.DIMENSION);
        ServerLevel at = level(server, v.door.dimension());
        long now = server.overworld().getGameTime();
        if (at != null && at.isLoaded(pos(v.door))) {
            BlockState st = at.getBlockState(pos(v.door));
            if (!(st.getBlock() instanceof DoorBlock)) {
                if (shop == null || shop.players().isEmpty()) close(data);
            } else {
                if (now % 10 == 0) glow(at, v.door);
                if (st.getValue(DoorBlock.OPEN)) {
                    for (ServerPlayer p : java.util.List.copyOf(at.players())) {
                        BlockPos b = p.blockPosition();
                        if (b.getX() == v.door.x() && b.getZ() == v.door.z() && Math.abs(b.getY() - v.door.y()) <= 1) {
                            enter(p, st, v, data);
                            if (data.visit != v) return;
                        }
                    }
                }
            }
        }
        if (now % 20 == 0 && shop != null) keepShop(server, shop, data, v, now);
    }

    private static void keepShop(MinecraftServer server, ServerLevel shop, EmporiumData data, Visit v, long now) {
        if (!shop.players().isEmpty()) {
            if (!data.furnished) {
                EmporiumRoom.furnish(shop);
                data.furnished = true;
                data.setDirty();
            }
            RhevBoulEntity rhev = EmporiumRoom.rhev(shop);
            if (rhev != null && rhev.stockSeed != v.seed) {
                ServerPlayer shopper = server.getPlayerList().getPlayer(v.opener);
                if (shopper == null) shopper = shop.players().get(0);
                rhev.restock(RhevStock.stock(shop, shopper, v.act, v.seed), v.seed);
            }
            if (rhev != null) {
                rhev.showStock(shop);
                for (var customer : shop.players()) {
                    if (MeatLabRoom.LAB.contains(customer.position())) MeatLabRoom.technician(shop);
                    else BoulMarket.refresh(rhev, customer);
                }
                if (!ARRIVING.isEmpty()) introduce(server, shop, rhev);
                else rhev.patter(now);
            }
            return;
        }
        if (v.entered || now - v.openedAt > UNVISITED_TICKS) close(data);
    }

    /** Plays Rhev's intro to everyone who just came in and hasn't seen it, then he greets them. */
    private static void introduce(MinecraftServer server, ServerLevel shop, RhevBoulEntity rhev) {
        for (UUID id : Set.copyOf(ARRIVING)) {
            ARRIVING.remove(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || p.level() != shop) continue;
            if (!Scenes.exists(INTRO) || Scenes.seen(p, INTRO)) {
                rhev.welcome();
                continue;
            }
            Scenes.Anchor anchor = Scenes.Anchor.at(new Vec3(EmporiumRoom.COUNTER_SPOT.getX() + 0.5,
                    EmporiumRoom.COUNTER_SPOT.getY(), EmporiumRoom.COUNTER_SPOT.getZ() + 0.5), 0F);
            Scenes.playWhenSafe(p, INTRO, x -> anchor, (x, started) -> { },
                    x -> { if (rhev.isAlive()) Cue.say(rhev, rhev.line("intro", 4)); });
        }
    }

    private static void glow(ServerLevel level, Door door) {
        for (int dy = 0; dy < 2; dy++) {
            level.sendParticles(ParticleTypes.WAX_ON, door.x() + 0.5, door.y() + dy + 0.5, door.z() + 0.5, 3, 0.45, 0.45, 0.45, 0.0);
        }
    }

    private static void enter(ServerPlayer player, BlockState door, Visit v, EmporiumData data) {
        MinecraftServer server = player.getServer();
        ServerLevel shop = server == null ? null : server.getLevel(EmporiumRoom.DIMENSION);
        if (shop == null) return;
        if (DoorRules.banned(data.bans.get(player.getUUID()), WorldCalendar.today(server))) {
            Cue.no(player, Why.TURNED);   // a banned face is turned away: the knock at their hands, no line in chat
            return;
        }
        // Back out the way they came: the side of the door they faced it from.
        Direction facing = door.getValue(DoorBlock.FACING);
        Vec3 axis = new Vec3(facing.getStepX(), 0, facing.getStepZ());
        Vec3 look = player.getLookAngle();
        double side = Math.signum(look.x * axis.x + look.z * axis.z);
        if (side == 0) side = 1;
        Vec3 back = axis.scale(-side);
        float yaw = (float) (Mth.atan2(back.z, back.x) * Mth.RAD_TO_DEG) - 90F;
        if (PrivateFunction.intercept(player, v, pos(v.door).offset((int) back.x, 0, (int) back.z), yaw)) {
            close(data);
            return;
        }
        arrive(player,shop,v,data,new Return(v.door.dimension(),v.door.x()+.5+back.x*1.2,
                v.door.y(),v.door.z()+.5+back.z*1.2,yaw));
    }

    // The Exchange cannot roll a door or pre-empt a private invitation. A solo opener can take
    // the long way around while their ordinary visit is still waiting for its first shopper.
    static boolean exchangeAllowed(Visit visit, UUID shopper, long now, boolean occupied, boolean reserved) {
        if (visit==null || !visit.door.dimension().equals("minecraft:overworld")) return false;
        if (visit.entered) return occupied;
        return !reserved && visit.opener.equals(shopper) && now>=visit.openedAt && now-visit.openedAt<=UNVISITED_TICKS;
    }

    static boolean exchangeOpen(ServerPlayer p) {
        var server=p.server;
        var data=EmporiumData.get(server);
        var v=data.visit;
        if (v==null || !data.built || !BoulCity.enabled(p.serverLevel())
                || DoorRules.banned(data.bans.get(p.getUUID()),WorldCalendar.today(server))
                || Acts.of(p)<EmporiumSettings.settings().firstAct()) return false;
        var shop=server.getLevel(EmporiumRoom.DIMENSION);
        var house=HouseData.get(server);
        if (shop==null || !BoulCity.visiting(p,house) || !house.files.containsKey(
                com.cybersicilian.exile_core.character.Characters.id(p))) return false;
        boolean reserved=HouseRules.privateDoor(v.seed) && !house.spent && house.invitation==v.seed;
        var world=server.overworld();
        if (!exchangeAllowed(v,p.getUUID(),world.getGameTime(),!shop.players().isEmpty(),reserved)) return false;
        // Do not force a remote chunk to load. The existing visit remains authoritative while unloaded.
        var door=pos(v.door);
        if (!world.isLoaded(door)) return true;
        var state=world.getBlockState(door);
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
    }

    static void fromExchange(ServerPlayer p) {
        var room=WardRooms.plan(BoulCity.Ward.MARKET);
        if (p.level().dimension()!=HouseOfBoul.LEVEL || !room.contains(p.blockPosition())) return;
        if (!exchangeOpen(p)) {
            HouseAssignments.read(p,"The shutters are down.");
            return;
        }
        var data=EmporiumData.get(p.server);
        var shop=p.server.getLevel(EmporiumRoom.DIMENSION);
        var at=room.base.offset(0,1,-8);
        arrive(p,shop,data.visit,data,new Return(HouseOfBoul.LEVEL.location().toString(),
                at.getX()+.5,at.getY(),at.getZ()+.5,0));
    }

    private static void arrive(ServerPlayer player, ServerLevel shop, Visit v, EmporiumData data, Return back) {
        BlockPos in=EmporiumRoom.ARRIVE;
        if (!player.teleportTo(shop,in.getX()+.5,in.getY(),in.getZ()+.5,Set.<RelativeMovement>of(),180F,0F)) return;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        data.returns.put(player.getUUID(),back);
        v.entered=true;
        data.setDirty();
        ARRIVING.add(player.getUUID());
        shop.playSound(null,in,SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.BLOCKS,1.0F,1.6F);
    }

    /** Back out in front of the door they came through; where they respawn when that's gone. */
    static void leave(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        EmporiumData data = EmporiumData.get(server);
        Return r=data.returns.get(player.getUUID());
        ServerLevel to=r==null ? null : level(server,r.dimension());
        Vec3 landing=r==null ? null : new Vec3(r.x(),r.y(),r.z());
        float yaw=r==null ? player.getYRot() : r.yaw();
        if (to!=null && to.dimension()==HouseOfBoul.LEVEL) {
            // The outer arch trip belongs to HouseData and survives this nested shop visit.
            var house=HouseData.get(server);
            var trip=house.visits.get(player.getUUID());
            var market=WardRooms.plan(BoulCity.Ward.MARKET);
            if (trip==null || trip.door()!=null || !market.contains(BlockPos.containing(landing))) to=null;
            else {
                WardRooms.build(to,market);
                landing=HouseOfBoul.safe(to,BlockPos.containing(landing));
                if (landing==null) landing=HouseOfBoul.safe(to,market.entry);
                if (landing==null) {
                    HouseOfBoul.leave(player,house);
                    if (EmporiumRoom.inside(player.serverLevel())) return;
                    forget(player,data);
                    return;
                }
            }
        }
        if (to==null) {
            to=server.getLevel(player.getRespawnDimension());
            if (to==null || EmporiumRoom.inside(to) || to.dimension()==HouseOfBoul.LEVEL) to=server.overworld();
            var at=to.dimension()==player.getRespawnDimension() ? player.getRespawnPosition() : null;
            landing=Vec3.atBottomCenterOf(at==null ? to.getSharedSpawnPos() : at);
        }
        if (!player.teleportTo(to,landing.x,landing.y,landing.z,Set.<RelativeMovement>of(),yaw,0F)) return;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        forget(player,data);
    }

    private static void forget(ServerPlayer player,EmporiumData data) {
        BoulMarket.forget(player);
        ARRIVING.remove(player.getUUID());
        data.returns.remove(player.getUUID());
        data.setDirty();
    }

    /** A player came back into a world where they were last in the shop, and the shop has since shut: out they go. */
    static void loggedIn(ServerPlayer player) {
        if (EmporiumRoom.inside(player.serverLevel()) && player.getServer() != null
                && !EmporiumData.get(player.getServer()).open()) {
            leave(player);
        }
    }

    /** Keep the seasonal ban, but leave the grave on the accessible side of the door. */
    static void struck(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ARRIVING.remove(player.getUUID());
        EmporiumData data = EmporiumData.get(server);
        data.bans.put(player.getUUID(), WorldCalendar.today(server) + EmporiumSettings.settings().banDays());
        data.setDirty();
        if (EmporiumRoom.inside(player.serverLevel())) leave(player);
    }

    private static void close(EmporiumData data) {
        data.visit = null;
        data.setDirty();
    }

    static BlockPos pos(Door d) {
        return new BlockPos(d.x(), d.y(), d.z());
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** For the status command: a line on where the shop stands. */
    static Component status(MinecraftServer server) {
        EmporiumData d = EmporiumData.get(server);
        long today = WorldCalendar.today(server);
        String line = d.visit != null
                ? "Open behind the door at " + d.visit.door + (d.visit.entered ? ", shoppers inside" : ", nobody in yet")
                : d.last == null ? "Has never opened. Any door may be the first."
                : "Closed. Last opened on day " + d.lastDay + " at " + d.last + "; may open again "
                        + (today - d.lastDay >= DoorRules.WEEK ? "now" : "in " + (DoorRules.WEEK - (today - d.lastDay)) + " days");
        return Component.literal(line + " (" + d.used.size() + " doors used, " + d.flamingos.size() + " flamingos, "
                + d.bans.size() + " banned)");
    }

    static boolean isLevel(Level level) {
        return level.dimension() == EmporiumRoom.DIMENSION;
    }
}
