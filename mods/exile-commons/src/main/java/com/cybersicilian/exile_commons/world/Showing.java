package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Aesthetics;
import com.cybersicilian.exile_commons.room.CommonsRoomTyper;
import com.cybersicilian.exile_commons.room.RoomViews;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * A showing (docs/houses.md, The Realtor): a townsperson follows a player home, as a pet would, and looks over each
 * room of it the player stands in with them. They look round, say what they make of it, and that is the room's
 * assessment. It ends when every room has been seen, when the player can't pay for the next, or after
 * {@link #LASTS_TICKS}. Priority 1 with MOVE, so {@link FolkDay} leaves them to it.
 */
public final class Showing extends Goal {
    static final int LASTS_TICKS = 10 * 60 * 20, LOOK_TICKS = 60;
    private static final double CATCH_UP = 16;

    @Nullable private UUID tenantTour;

    private final TownspersonEntity realtor;
    @Nullable private UUID client;
    private long fee, until;
    @Nullable private Houses.Viewing seeing;
    @Nullable private Aesthetics.Verdict verdict;
    private int rooms, looked, turn, nextLook;
    private double lookX, lookY, lookZ;
    private final Set<BlockPos> seen = new HashSet<>();

    Showing(TownspersonEntity realtor) {
        this.realtor = realtor;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Sets off with the player to see {@code rooms} rooms, for {@code fee} copper each. */
    public void begin(ServerPlayer player, int rooms, long fee) {
        tenantTour = null;
        client = player.getUUID();
        this.rooms = rooms;
        this.fee = fee;
        seen.clear();
        until = realtor.level().getGameTime() + LASTS_TICKS;
        seeing = null;
    }

    /** Share the following goal without a realtor's fee, appraisal, teleport or access to their private rooms. */
    void tour(ServerPlayer player) {
        begin(player, 1, 0);
        tenantTour = Characters.id(player);
        nextLook = 0;
    }

    boolean touring(ServerPlayer player) { return with(player) && Characters.id(player).equals(tenantTour); }

    public void end() { client = null; tenantTour = null; }

    public boolean on() { return client != null; }

    public boolean with(ServerPlayer player) { return player.getUUID().equals(client); }

    @Nullable private ServerPlayer player() {
        return client != null && realtor.level().getPlayerByUUID(client) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() ? p : null;
    }

    @Override public boolean canUse() {
        if (client != null && (realtor.level().getGameTime() > until || player() == null)) end();
        return client != null;
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void stop() {
        realtor.getNavigation().stop();
        seeing = null;
    }

    @Override public void tick() {
        ServerPlayer p = player();
        if (p == null) return;
        if (seeing != null) {
            lookOver(p);
            return;
        }
        double away = realtor.distanceTo(p);
        if (tenantTour != null && (!touring(p) || away > CATCH_UP || !Tenancies.mayTour(p, realtor))) {
            end();
            return;
        }
        if (away > CATCH_UP) catchUp(p);
        else if (away > (tenantTour == null ? 3 : 1.6) && --turn <= 0) {
            turn = 10;
            realtor.getNavigation().moveTo(p, 0.75);
        } else if (away <= (tenantTour == null ? 3 : 1.6)) realtor.getNavigation().stop();
        realtor.getLookControl().setLookAt(p);
        if (away <= 8 && --nextLook <= 0) {
            nextLook = 20;
            if (tenantTour != null) {
                if (away <= 4 && Tenancies.judge(p, realtor)) end();
                return;
            }
            Houses.viewing(p).filter(v -> inside(v.bounds()) && !seen.contains(v.room().start())).ifPresent(v -> start(p, v));
        }
    }

    private boolean inside(int[] b) {
        BlockPos at = realtor.blockPosition();
        return at.getX() >= b[0] && at.getX() <= b[3] && at.getY() >= b[1] && at.getY() <= b[4] && at.getZ() >= b[2] && at.getZ() <= b[5];
    }

    private void start(ServerPlayer p, Houses.Viewing v) {
        if (!Purse.pay(p, fee)) {
            Cue.no(p, realtor, Why.EMPTY);
            Cue.say(realtor, line("short"));
            end();
            return;
        }
        ServerLevel level = (ServerLevel) realtor.level();
        realtor.town(level).ifPresent(t -> {
            t.settlement.market.addTreasury(fee);
            SettlementData.get(level.getServer()).setDirty();
        });
        seeing = v;
        seen.add(v.room().start());
        verdict = null;
        looked = 0;
        appraise(p, v).thenAcceptAsync(said -> {
            if (seeing == v) verdict = said;
        }, level.getServer());
    }

    /** Asks the judge about a room of the player's home and records the answer, even if they have left since. */
    static CompletableFuture<Aesthetics.Verdict> appraise(ServerPlayer p, Houses.Viewing v) {
        MinecraftServer server = p.server;
        UUID owner = Characters.id(p);
        int[] b = v.bounds();
        return CommonsRoomTyper.APPRAISER.appraise(v.summary(), v.score(), v.room().type(),
                new RoomViews.Place(v.dimension(), b[0], b[1], b[2], b[3], b[4], b[5])).thenApplyAsync(said -> {
                    Houses.assess(server, owner, v, said);
                    return said;
                }, server);
    }

    /** Looks about the room until they have made up their mind, then says so. */
    private void lookOver(ServerPlayer p) {
        realtor.getNavigation().stop();
        if (--turn <= 0) {
            turn = 15 + realtor.getRandom().nextInt(15);
            double a = realtor.getRandom().nextDouble() * Math.PI * 2;
            lookX = realtor.getX() + Math.cos(a) * 4;
            lookY = realtor.getEyeY() + realtor.getRandom().nextDouble() * 2.4 - 1;
            lookZ = realtor.getZ() + Math.sin(a) * 4;
        }
        realtor.getLookControl().setLookAt(lookX, lookY, lookZ);
        if (++looked < LOOK_TICKS || verdict == null) return;
        realtor.getLookControl().setLookAt(p);
        MutableComponent said = line("grade." + verdict.grade().id());
        if (verdict.praise() != Aesthetics.Aspect.NONE) said.append(" ").append(line("praise." + verdict.praise().id()));
        if (verdict.fault() != Aesthetics.Aspect.NONE) said.append(" ").append(line("fault." + verdict.fault().id()));
        Cue.say(realtor, said);
        Cue.motes((ServerLevel) realtor.level(), realtor.getEyePosition(), verdict.grade().ordinal() >= Aesthetics.Grade.HANDSOME.ordinal()
                ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.WAX_ON, 2 + 2 * verdict.grade().ordinal(), 0.5);
        seeing = null;
        turn = 0;
        nextLook = 80; // let them hear it before moving on
        if (seen.size() >= rooms || Houses.unseen(p) <= 0) end();
    }

    private static MutableComponent line(String key) { return Component.translatable("exile_commons.verb.appraise." + key); }

    private void catchUp(ServerPlayer p) {
        if (!p.onGround() || realtor.level().getGameTime() % 10 != 0) return;
        for (int i = 0; i < 10; i++) {
            BlockPos to = p.blockPosition().offset(realtor.getRandom().nextInt(7) - 3, realtor.getRandom().nextInt(3) - 1,
                    realtor.getRandom().nextInt(7) - 3);
            if (WalkNodeEvaluator.getPathTypeStatic(realtor, to) != PathType.WALKABLE
                    || !realtor.level().noCollision(realtor, realtor.getBoundingBox().move(to.subtract(realtor.blockPosition())))) continue;
            realtor.moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, realtor.getYRot(), realtor.getXRot());
            realtor.getNavigation().stop();
            return;
        }
    }
}
