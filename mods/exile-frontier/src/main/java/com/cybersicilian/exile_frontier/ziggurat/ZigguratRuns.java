package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun;
import com.cybersicilian.exile.rules.ziggurat.ZigguratTrials;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The run (docs/ziggurat.md, {@link ZigguratRun}): gathering at the gate, sealing, waking each floor as the party
 * reaches it, clearing it when its trials are done ({@link TrialRooms}: its monsters and wards gone, its stones
 * crossed, its glyphs lit), leaving by the Egress Stone, and collapse on a death.
 * Ticks twice a second for loaded ziggurats with a player near.
 */
public final class ZigguratRuns {
    /** The gate stays open this long after the first step inside, so a party can follow. */
    static final int GATHER_TICKS = 200;
    private static final int NEAR = 160;
    /** Keeps the whole ziggurat (and every monster in it) loaded while a climb is under way; refreshed each pass. */
    private static final TicketType<ChunkPos> RUN_TICKET =
            TicketType.create("exile_frontier_ziggurat_run", Comparator.comparingLong(ChunkPos::toLong), 100);

    private ZigguratRuns() {
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long time = level.getGameTime();
        if (time % 10 != 0) {
            return;
        }
        ZigguratData data = ZigguratData.get(level.getServer());
        for (Ziggurat zg : data.all()) {
            if (!zg.built || !playerNear(level, zg) || !level.isLoaded(zg.at(0, 0, 0))) {
                continue;
            }
            switch (zg.run.state()) {
                case DORMANT -> dormant(level, zg, data, time);
                case GATHERING -> gathering(level, zg, data, time);
                case RUNNING -> running(level, zg, data, time);
                case COLLAPSED -> {
                    if (!zg.razed && !ZigguratBuilder.busy(zg)) {
                        ZigguratBuilder.raze(level, zg);
                    }
                }
                default -> {
                }
            }
        }
        ZigguratMonsters.bars(level);
    }

    private static boolean playerNear(ServerLevel level, Ziggurat zg) {
        for (ServerPlayer p : level.players()) {
            if (Math.abs(p.getX() - zg.x) < NEAR && Math.abs(p.getZ() - zg.z) < NEAR) {
                return true;
            }
        }
        return false;
    }

    private static boolean playing(ServerPlayer p) {
        return !p.isCreative() && !p.isSpectator();
    }

    /** Players (not creative or spectating) standing in any of the ziggurat's rooms. */
    private static List<ServerPlayer> inRooms(ServerLevel level, Ziggurat zg) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (playing(p) && zg.roomFloor(p.blockPosition()) > 0) {
                out.add(p);
            }
        }
        return out;
    }

    private static void dormant(ServerLevel level, Ziggurat zg, ZigguratData data, long time) {
        List<ServerPlayer> in = inRooms(level, zg);
        if (in.isEmpty()) {
            return;
        }
        zg.run.begin();
        zg.sealAt = time + GATHER_TICKS;
        zg.party.clear();
        in.forEach(p -> zg.party.add(p.getUUID()));
        level.playSound(null, zg.foot(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 3.0F, 0.4F);
        in.forEach(p -> send(p, "ziggurat.exile_frontier.gathering", "ziggurat.exile_frontier.gathering.sub"));
        data.changed();
    }

    private static void gathering(ServerLevel level, Ziggurat zg, ZigguratData data, long time) {
        List<ServerPlayer> in = inRooms(level, zg);
        zg.party.clear(); // whoever is inside when the gate seals is the party
        in.forEach(p -> zg.party.add(p.getUUID()));
        if (in.isEmpty()) {
            zg.run.stand();
            data.changed();
            return;
        }
        if (time < zg.sealAt) {
            return;
        }
        List<BlockPos> gate = zg.gate();
        AABB doorway = new AABB(gate.get(0)).minmax(new AABB(gate.get(gate.size() - 1)));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, doorway)) {
            putOut(level, zg, e); // nobody is walled up in the doorway
        }
        BlockState seal = ZigguratRegistry.ZIGGURAT_SEAL.get().defaultBlockState();
        gate.forEach(p -> level.setBlockAndUpdate(p, seal));
        zg.run.seal();
        level.playSound(null, zg.foot(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 3.0F, 0.3F);
        wake(level, zg, 1);
        data.changed();
    }

    private static void running(ServerLevel level, Ziggurat zg, ZigguratData data, long time) {
        ChunkPos centre = new ChunkPos(zg.at(0, 0, 0));
        level.getChunkSource().addRegionTicket(RUN_TICKET, centre, 3, centre);
        ZigguratRun run = zg.run;
        boolean partyOnline = false, partyInside = false;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (zg.party.contains(p.getUUID())) {
                partyOnline = true;
                partyInside |= p.level() == level && zg.within(p.blockPosition());
            }
        }
        if (partyOnline && !partyInside) {
            forsake(level, zg); // they got out some other way: the climb is over
            data.changed();
            return;
        }
        for (ServerPlayer p : level.players()) {
            int floor = zg.roomFloor(p.blockPosition());
            if (!playing(p) || floor == 0) {
                continue;
            }
            if (!zg.party.contains(p.getUUID())) {
                putOut(level, zg, p); // the gate is sealed: nobody else belongs inside
            } else if (run.canWake(floor)) {
                wake(level, zg, floor);
                data.changed();
            } else if (floor > run.reached()) {
                move(level, p, Vec3.atBottomCenterOf(zg.standOn(run.reached())));
            }
        }
        int floor = run.reached();
        if (run.cleared() < floor && TrialRooms.progress(level, zg, floor, time)) {
            clear(level, zg, floor);
            data.changed();
        }
    }

    /** A floor wakes: the stone below goes dark, and its trials begin; a fighting floor's monsters and wards rise. */
    static void wake(ServerLevel level, Ziggurat zg, int floor) {
        if (floor > 1) {
            zg.run.wake(floor);
            egressLit(level, zg, floor - 1, false);
        }
        zg.trialsDone = 0;
        List<ServerPlayer> party = party(level, zg);
        List<ZigguratTrials.Trial> trials = TrialRooms.trials(zg, floor);
        if (trials.contains(ZigguratTrials.Trial.COMBAT)) {
            ZigguratMonsters.wake(level, zg, floor, Math.max(1, party.size()));
            ZigguratWards.place(level, zg, floor);
            level.playSound(null, zg.egress(floor), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.0F, 1.4F);
        } else {
            zg.wards.clear();
            level.playSound(null, zg.egress(floor), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2.0F, 0.5F);
        }
        // The subtitle names what the floor asks: its theme when it fights, then each other trial.
        MutableComponent sub = Component.empty();
        for (ZigguratTrials.Trial t : trials) {
            if (!sub.getSiblings().isEmpty()) {
                sub.append(" \u00b7 ");
            }
            sub.append(t == ZigguratTrials.Trial.COMBAT ? Component.translatable(zg.theme)
                    : Component.translatable("ziggurat.exile_frontier.trial." + t.name().toLowerCase(Locale.ROOT)));
        }
        for (ServerPlayer p : party) {
            send(p, Component.translatable("ziggurat.exile_frontier.floor", floor), sub);
        }
    }

    /** The floor is still: its stair's seal crumbles, its stone lights and a reward waits by it. */
    static void clear(ServerLevel level, Ziggurat zg, int floor) {
        zg.run.clear(floor);
        if (floor < ZigguratPlan.FLOORS) {
            zg.stairSeal(floor).forEach(p -> level.destroyBlock(p, false));
        }
        egressLit(level, zg, floor, true);
        BlockPos chest = zg.rewardSpot(floor);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        RandomizableContainer.setBlockEntityLootTable(level, level.random, chest, loot(floor));
        zg.chests.add(chest.immutable());
        level.playSound(null, zg.egress(floor), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 1.2F);
        String sub = floor == ZigguratPlan.FLOORS ? "ziggurat.exile_frontier.conquered" : "ziggurat.exile_frontier.cleared.sub";
        for (ServerPlayer p : party(level, zg)) {
            send(p, Component.translatable("ziggurat.exile_frontier.cleared", floor), Component.translatable(sub));
        }
    }

    /** A cleared floor's reward: its terrace's band, or the apex's own table on the last floor. */
    static ResourceKey<LootTable> loot(int floor) {
        String path = floor == ZigguratPlan.FLOORS ? "chests/ziggurat/apex" : "chests/ziggurat/band_" + ZigguratPlan.lootBand(floor);
        return ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id(path));
    }

    private static void egressLit(ServerLevel level, Ziggurat zg, int floor, boolean lit) {
        BlockPos p = zg.egress(floor);
        BlockState s = level.getBlockState(p);
        if (s.is(ZigguratRegistry.EGRESS_STONE.get())) {
            level.setBlockAndUpdate(p, s.setValue(EgressStoneBlock.LIT, lit));
        }
    }

    /** A party member used an Egress Stone: if it is lit, everyone leaves and the ziggurat is spent. */
    public static void egress(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ZigguratData data = ZigguratData.get(level.getServer());
        Ziggurat zg = data.at(pos).orElse(null);
        int floor = zg == null ? 0 : ZigguratPlan.floorAt(pos.getY() - zg.baseY);
        if (zg == null || floor != zg.run.reached() || !zg.party.contains(player.getUUID()) || !zg.run.leave()) {
            level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1.0F, 0.5F);
            return;
        }
        spend(level, zg, "ziggurat.exile_frontier.left");
        data.changed();
    }

    /** The party escaped without the Egress: spent all the same. */
    static void forsake(ServerLevel level, Ziggurat zg) {
        if (zg.run.forsake()) {
            spend(level, zg, "ziggurat.exile_frontier.forsaken");
        }
    }

    /** Everyone inside is put out, and nothing is left to fight or find: an abandoned ziggurat is a plain ruin. */
    private static void spend(ServerLevel level, Ziggurat zg, String title) {
        ZigguratMonsters.purge(level, zg);
        List<BlockPos> seals = new ArrayList<>(zg.gate());
        for (int f = 1; f < ZigguratPlan.FLOORS; f++) {
            seals.addAll(zg.stairSeal(f));
        }
        for (BlockPos p : seals) {
            if (level.getBlockState(p).is(ZigguratRegistry.ZIGGURAT_SEAL.get())) {
                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
        for (Ziggurat.WardSpot w : zg.wards) {
            if (ZigguratWards.standing(level, w)) {
                level.removeBlock(w.pos(), false);
            }
        }
        zg.wards.clear();
        for (int f = 1; f <= ZigguratPlan.FLOORS; f++) {
            if (TrialRooms.trials(zg, f).contains(ZigguratTrials.Trial.PARKOUR)) {
                TrialRooms.settle(level, zg, f); // no floor of a ruin gives way underfoot
            }
            if (level.getBlockState(zg.egress(f)).is(ZigguratRegistry.EGRESS_STONE.get())) {
                level.setBlockAndUpdate(zg.egress(f), Blocks.CHISELED_SANDSTONE.defaultBlockState());
            }
        }
        ZigguratBuilder.empty(level, zg);
        for (ServerPlayer p : level.players()) {
            if (playing(p) && zg.within(p.blockPosition())) {
                putOut(level, zg, p);
                send(p, Component.translatable(title), Component.translatable(title + ".sub"));
            }
        }
        level.playSound(null, zg.foot(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 4.0F, 0.6F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !playing(player)
                || player.level().dimension() != Level.OVERWORLD) {
            return;
        }
        ServerLevel level = player.serverLevel();
        ZigguratData data = ZigguratData.get(level.getServer());
        Ziggurat zg = data.at(player.blockPosition()).orElse(null);
        if (zg == null || !zg.run.isLive() || !zg.within(player.blockPosition())) {
            return;
        }
        // Everything they carry is gone for good: cleared before anything can drop or be kept.
        player.getInventory().clearContent();
        collapse(level, zg, player);
        data.changed();
    }

    /** Someone died inside: the others are put out alive, and the ziggurat sinks into the sand. */
    static void collapse(ServerLevel level, Ziggurat zg, ServerPlayer dead) {
        zg.run.die();
        ZigguratMonsters.purge(level, zg);
        for (ServerPlayer p : level.players()) {
            if (p != dead && zg.within(p.blockPosition())) {
                putOut(level, zg, p);
                send(p, Component.translatable("ziggurat.exile_frontier.collapse"),
                        Component.translatable("ziggurat.exile_frontier.collapse.sub", dead.getDisplayName()));
            }
        }
        level.playSound(null, zg.foot(), SoundEvents.WITHER_DEATH, SoundSource.BLOCKS, 4.0F, 0.4F);
        ZigguratBuilder.raze(level, zg);
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Level.OVERWORLD) {
            return;
        }
        ServerLevel level = p.serverLevel();
        ZigguratData.get(level.getServer()).at(p.blockPosition()).ifPresent(zg -> {
            boolean belongs = zg.run.isLive() && zg.party.contains(p.getUUID());
            if (!belongs && zg.within(p.blockPosition())) {
                putOut(level, zg, p);
            }
        });
    }

    private static List<ServerPlayer> party(ServerLevel level, Ziggurat zg) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (zg.party.contains(p.getUUID())) {
                out.add(p);
            }
        }
        return out;
    }

    /** Sets someone down outside the gate, on whatever ground is there. */
    static void putOut(ServerLevel level, Ziggurat zg, LivingEntity e) {
        BlockPos foot = zg.foot();
        int y = Math.max(foot.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, foot.getX(), foot.getZ()));
        move(level, e, new Vec3(foot.getX() + 0.5, y, foot.getZ() + 0.5));
    }

    private static void move(ServerLevel level, LivingEntity e, Vec3 to) {
        if (e instanceof ServerPlayer p) {
            p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        } else {
            e.teleportTo(to.x, to.y, to.z);
        }
        e.resetFallDistance();
    }

    private static void send(ServerPlayer p, String title, String sub) {
        send(p, Component.translatable(title), Component.translatable(sub));
    }

    private static void send(ServerPlayer p, Component title, Component sub) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
