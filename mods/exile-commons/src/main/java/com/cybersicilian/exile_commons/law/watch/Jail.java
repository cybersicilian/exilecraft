package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile.rules.crime.CrimeUnlocks;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.lockpick.LockItems;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The cell (docs/crime/watch.md § The cell). "Come along" takes a wanted player there, takes the town's marked goods
 * off them, locks the door and starts the sentence, in real seconds counted while they are online and inside. Served:
 * the door opens and the slate is clean. Leaving early by any road (a picked lock, a pearl, Tunnel) is breaking out:
 * more heat, and the jailer calls the watch. Dying puts them back in the cell; its bed is no spawn point. While they
 * are in it the cell holds one more prisoner ({@link Inmates}). Doing Time's Shiv (45): crouch-using the cell's bed
 * pulls a slat from its frame, a crude blade, once a sentence. Escape Artist (99): at each dawn after the first night
 * the lock gives to their hand ({@link #slip}); walking out is still a breakout.
 */
final class Jail {
    /** Ticks between counts of a prisoner's time. */
    static final int STEP_TICKS = 20;
    /** How far from the cell its jailer (the nearest guard of the town) may be. */
    static final double JAILER_RANGE = 32;
    private static final int FADE_TICKS = 40;
    /** What the jailer asks for a loaf (Doing Time's Commissary), in garnet beads. */
    static final long COMMISSARY_COPPER = 4;
    /** Doing Time's branch perks that act in the cell (docs/progression/skills-niche-6.md). */
    static final String CELLMATE = "doing_time.cellmate", FILE_IN_A_CAKE = "doing_time.file_in_a_cake",
            CONNECTIONS = "doing_time.connections";
    static final int CELLMATE_TICKS = 600;
    static final long CONNECTIONS_LEAD_TICKS = 6000;
    /** No town's id: Connections may lead to the fence of the very town that held them. */
    private static final UUID NOWHERE = new UUID(0L, 0L);

    private Jail() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.tickCount % STEP_TICKS == 0) {
                step(p, STEP_TICKS);
            }
        });
        NeoForge.EVENT_BUS.addListener(Jail::onRespawn);
        NeoForge.EVENT_BUS.addListener(Jail::onSetSpawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Jail::onBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Jail::onUse);
        NeoForge.EVENT_BUS.addListener(Jail::onCake);
    }

    static boolean serving(ServerLevel level, UUID who) {
        return WatchData.get(level.getServer()).sentence(who).isPresent();
    }

    /** Seconds {@code p} would serve for {@code st}: Doing Time's bonus and Model Prisoner shorten it. */
    static int sentenceFor(ServerPlayer p, Standing st) {
        return WatchRules.sentenceSeconds(st.sentenceSeconds(), ExileSkills.bonus(p, "doing_time.sentence_length"),
                Watch.level(p, "doing_time") >= WatchRules.MODEL_PRISONER);
    }

    // ---- The town's goods -----------------------------------------------------------------------------------------

    /** The stacks in {@code p}'s pack bearing the mark of {@code town} or one of its people. */
    static List<ItemStack> stolenHere(ServerPlayer p, SettlementData.Town town) {
        List<ItemStack> out = new ArrayList<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ownedHere(s, town)) out.add(s);
        }
        return out;
    }

    /** Takes {@code town}'s marked goods off {@code p}, cleaned, into the town's storage; what it can't hold is lost. */
    static void confiscate(ServerLevel level, ServerPlayer p, SettlementData.Town town) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !ownedHere(s, town)) continue;
            TownStock.put(level, town, Law.launder(s.copy()), false);
            inv.setItem(i, ItemStack.EMPTY);
        }
    }

    private static boolean ownedHere(ItemStack s, SettlementData.Town town) {
        return Law.stolenFrom(s).filter(o -> o.equals(town.settlement.id) || town.settlement.person(o).isPresent()).isPresent();
    }

    // ---- In and out -------------------------------------------------------------------------------------------------

    /** "Come along": the goods taken, a moment's dark, the cell, the door shut and locked. False when there's no cell. */
    static boolean arrest(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        ServerLevel level = p.serverLevel();
        Optional<Cells.Cell> found = Cells.find(level, town);
        if (found.isEmpty()) return false;
        Cells.Cell cell = found.get();
        if (!(level.getBlockState(cell.doors().get(0)).getBlock() instanceof DoorBlock)) {
            Cells.forget();   // the door is gone since the town was looked over
            return false;
        }
        UUID who = Characters.id(p);
        UUID townId = town.settlement.id;
        Standing st = Law.standing(level, townId, who);
        int seconds = sentenceFor(p, st);
        confiscate(level, p, town);
        Cue.say(guard, Challenge.line("come"));
        p.stopRiding();
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, FADE_TICKS, 0, false, false));
        BlockPos in = cell.inside();
        p.teleportTo(level, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, p.getYRot(), p.getXRot());
        for (BlockPos d : cell.doors()) {
            swing(level, d, false);
            Locks.fit(level, d, new LockRecord(townId, LockTier.IRON, false, false, level.random.nextLong()));
        }
        level.playSound(null, cell.doors().get(0), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.8f);
        WatchData.get(level.getServer()).jail(who, new WatchData.Sentence(townId, level.dimension().location().toString(),
                in, cell.min(), cell.max(), cell.doors(), seconds, st.heat()));
        Watch.unhunt(townId, who);
        Inmates.tend(level.getServer());   // the cell's other prisoner is there as the dark lifts
        ExileHints.fire(p, Watch.HINT, "cell", com.cybersicilian.exile_core.hints.HintTip.Where.of(level.getBlockState(cell.doors().get(0)), cell.doors().get(0)));
        return true;
    }

    /**
     * One count of a prisoner's time ({@code ticks} of it): served time grows while they are inside; outside the cell
     * they broke out; served, or cleared some other way, they go free. A picked iron door swings open (no hand opens one).
     */
    static void step(ServerPlayer p, int ticks) {
        ServerLevel level = p.serverLevel();
        WatchData data = WatchData.get(level.getServer());
        UUID who = Characters.id(p);
        WatchData.Sentence s = data.sentence(who).orElse(null);
        if (s == null || !p.isAlive()) return;
        if (Law.standing(level, s.town, who).clean() && (!s.dungeon() || Law.warrant(level, s.court, who) <= 0)) {   // pardoned, or the heat went some other way
            release(p, s, false);
            return;
        }
        if (!level.dimension().location().toString().equals(s.dimension) || !s.holds(p.blockPosition())) {
            escape(p, s);
            return;
        }
        s.servedTicks += ticks;
        data.setDirty();
        cellmate(p, s);
        slip(p, s);
        for (BlockPos d : s.doors) {
            if (Locks.passUntil(level, p, d) > 0 && !openByHand(level, d)) swing(level, d, true);
        }
        if (WatchRules.served(s.seconds, s.servedTicks)) release(p, s, true);
    }

    /** Time served (or the slate cleared): the door opens, the lock comes off, the jailer says so. */
    private static void release(ServerPlayer p, WatchData.Sentence s, boolean served) {
        ServerLevel level = p.serverLevel();
        UUID who = Characters.id(p);
        WatchData.get(level.getServer()).free(who);
        Inmates.tend(level.getServer());   // the cell empties: its other prisoner goes too
        if (served) {
            Law.clear(level, s.town, who, LawEnds.Clearance.SERVED);
            if (s.dungeon()) Law.clearWarrant(level, s.court, who);   // the court that held them is answered too
            NicheActs.credit(p, Watch.SERVE_TIME, null, WatchRules.hoursServed(s.seconds));
        }
        if (unlock(level, s)) {
            BlockPos door = s.doors.get(0);
            swing(level, door, true);
            Locks.grantPass(level, p, door, level.getGameTime() + Locks.PASS_TICKS);   // a town's night lock lets them out
        } else {
            outside(level, s).ifPresent(at -> p.teleportTo(level, at.x, at.y, at.z, p.getYRot(), p.getXRot()));
        }
        jailer(level, s).ifPresent(g -> Cue.say(g, Challenge.line("served")));
        if (served) connections(p, s);
    }

    /**
     * Cellmate (Doing Time 15): half a minute into a sentence the cell's other prisoner ({@link Inmates}) passes on one
     * rumour of the realm, once a sentence; asked sooner (used), they tell it then.
     */
    private static void cellmate(ServerPlayer p, WatchData.Sentence s) {
        if (s.servedTicks >= CELLMATE_TICKS && (s.servedTicks-CELLMATE_TICKS) % 100 < STEP_TICKS) rumour(p, s);
    }

    /**
     * Tells {@code p} this sentence's rumour if they have Cellmate and haven't had it ({@link Watch#cellmate} finds it;
     * with nothing new to tell, nothing is said). The cell's prisoner says it; in a cell with no room for one it comes
     * as a knock on the wall and a note, as it did before there were prisoners. True when a rumour was told.
     */
    static boolean rumour(ServerPlayer p, WatchData.Sentence s) {
        if (s.cellmateTold || !s.holds(p) || !ExileSkills.has(p, CELLMATE)) return false;
        Optional<net.minecraft.network.chat.Component> line = Watch.cellmate.apply(p, s.inside);
        if (line.isEmpty()) return false;
        s.cellmateTold = true;
        WatchData.get(p.server).setDirty();
        Optional<TownspersonEntity> inmate = Inmates.in(p.serverLevel(), s);
        if (inmate.isPresent()) {
            Cue.say(inmate.get(), line.get());
        } else {
            p.serverLevel().playSound(null, s.inside, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.NEUTRAL, 0.5f, 0.6f);
            Cue.read(p, List.of(line.get()));
        }
        return true;
    }

    /**
     * Escape Artist (Doing Time 99): no cell holds them past one night. At each dawn after the day they were put in,
     * the lock gives: the doors let them through for {@link Locks#PASS_TICKS}, as a filed lock does. Walking out is
     * still a breakout. True when the lock gave.
     */
    static boolean slip(ServerPlayer p, WatchData.Sentence s) {
        ServerLevel level = p.serverLevel();
        long day = Watch.day(level);
        if (s.sinceDay < 0) s.sinceDay = day;
        if (s.doors.isEmpty() || !CrimeUnlocks.slips(Watch.level(p, "doing_time"), s.sinceDay, day, s.slipDay)) return false;
        s.slipDay = day;
        BlockPos door = s.doors.get(0);
        level.playSound(null, door, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.7f, 1.5f);
        for (BlockPos d : s.doors) Locks.grantPass(level, p, d, level.getGameTime() + Locks.PASS_TICKS);
        Cue.mark(p, door);
        return true;
    }

    /**
     * Shiv (Doing Time 45): a prisoner crouch-using the cell's bed pulls a slat from its frame and has a crude blade
     * (Improvised Weapons' shiv, as a broken bottle makes), once a sentence. True when a blade was made.
     */
    static boolean shiv(ServerPlayer p, WatchData.Sentence s, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        if (!p.isSecondaryUseActive() || !s.holds(pos)
                || !(level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.BedBlock)
                || !CrimeUnlocks.shivs(Watch.level(p, "doing_time"), s.shivMade)) return false;
        s.shivMade = true;
        ItemStack blade = com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks.makeBrokenBottleShiv();
        if (!p.getInventory().add(blade)) p.drop(blade, false);
        level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.6f, 1.4f);
        return true;
    }

    /**
     * Connections (Doing Time 90): served out, they leave knowing where the nearest fence keeps shop: the compass
     * leads there for five minutes, as Know a Guy's does. A breakout or a pardon teaches nothing.
     */
    private static void connections(ServerPlayer p, WatchData.Sentence s) {
        if (!ExileSkills.has(p, CONNECTIONS)) return;
        com.cybersicilian.exile_commons.law.LawPerks.nearestFenced(p.serverLevel(), s.inside, NOWHERE).ifPresent(town -> {
            com.cybersicilian.exile_commons.law.fence.FenceJob.post(p,town.settlement.id);
            BlockPos destination = com.cybersicilian.exile_commons.law.fence.Fences.fenceIn(p.serverLevel(), town.settlement.id)
                    .map(p.serverLevel()::getEntity).filter(TownspersonEntity.class::isInstance)
                    .map(TownspersonEntity.class::cast).filter(TownspersonEntity::isAlive)
                    .map(TownspersonEntity::blockPosition).orElse(town.square());
            com.cybersicilian.exile_core.skills.NavigationPerks.lead(p, destination, CONNECTIONS_LEAD_TICKS);
            Cue.read(p, List.of(net.minecraft.network.chat.Component.translatable(
                    "exile_commons.law_talk.know_a_guy.done", town.settlement.name)));
        });
    }

    /**
     * File in a Cake (Doing Time 60): a prisoner who uses a cake baked with a file in it (crouch-use a placed cake to
     * bake one) eats it and files the lock: the cell door lets them through for {@link Locks#PASS_TICKS}. Walking out is
     * still a breakout, so the heat stays and the watch still wants them.
     */
    private static void onCake(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        ItemStack held = e.getItemStack();
        if (!com.cybersicilian.exile_core.skills.OddJobsWaveSixPerks.hasFileInCake(held)) return;
        ServerLevel level = p.serverLevel();
        WatchData.Sentence s = WatchData.get(level.getServer()).sentence(Characters.id(p)).orElse(null);
        if (s == null || !s.holds(p)
                || !com.cybersicilian.exile_core.skills.OddJobsWaveSixPerks.bakedFor(p,held)) return;
        var doors = s.doors.stream().filter(d -> level.hasChunkAt(d)
                && level.getBlockState(d).getBlock() instanceof DoorBlock
                && Locks.at(level,d).filter(l -> !l.player() && !l.nightly() && l.owner().equals(s.keeper)).isPresent())
                .toList();
        if (doors.isEmpty() || doors.stream().anyMatch(d -> Locks.passUntil(level,p,d) > 0)) return;
        if (!ExileSkills.has(p, FILE_IN_A_CAKE)) {
            Cue.no(p, Why.UNSKILLED);
            return;
        }
        held.shrink(1);
        p.getFoodData().eat(2, 0.1f);
        BlockPos door = doors.get(0);
        level.playSound(null, door, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.6f, 1.6f);
        for (BlockPos d : doors) Locks.grantPass(level, p, d, level.getGameTime() + Locks.PASS_TICKS);
        Cue.mark(p, door);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /** Left the cell before the time was up: half the heat again, the watch told where they are, Doing Time trained. */
    private static void escape(ServerPlayer p, WatchData.Sentence s) {
        UUID who = Characters.id(p);
        MinecraftServer server = p.getServer();
        WatchData.get(server).free(who);
        Inmates.tend(server);
        ServerLevel cellLevel = cellLevel(server, s);
        if (cellLevel != null) {
            unlock(cellLevel, s);
            jailer(cellLevel, s).ifPresent(g -> Cue.say(g, Challenge.line("escaped")));
        }
        ServerLevel level = p.serverLevel();
        int heat = WatchRules.escapeHeat(s.heat);
        Law.addHeat(level, s.town, who, heat, Optional.empty());
        if (s.dungeon()) Law.addWarrant(level, s.court, who, heat);   // the court remembers its dungeon broken
        Watch.call(s.keeper, who, level.getGameTime());
        NicheActs.credit(p, Watch.BREAK_OUT, null, 0);
    }

    /** Takes the cell's locks off unless another prisoner is still in it; false when one is. */
    private static boolean unlock(ServerLevel level, WatchData.Sentence s) {
        boolean shared = WatchData.get(level.getServer()).sentences().values().stream()
                .anyMatch(o -> o != s && o.doors.equals(s.doors) && o.dimension.equals(s.dimension));
        if (shared) return false;
        for (BlockPos d : s.doors) {
            Locks.at(level, d).filter(l -> !l.player() && !l.nightly() && l.owner().equals(s.keeper))
                    .ifPresent(l -> Locks.remove(level, d));
        }
        return true;
    }

    /** The open side of the cell's first door, to set a released prisoner down when the door stays locked. */
    private static Optional<Vec3> outside(ServerLevel level, WatchData.Sentence s) {
        BlockPos door = s.doors.get(0);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = door.relative(d);
            if (!s.holds(at) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                return Optional.of(Vec3.atBottomCenterOf(at));
            }
        }
        return Optional.empty();
    }

    // ---- Events -----------------------------------------------------------------------------------------------------

    /** A prisoner who died wakes in the cell again; the sentence goes on. */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.isEndConquered() || !(e.getEntity() instanceof ServerPlayer p)) return;
        WatchData.get(p.getServer()).sentence(Characters.id(p)).ifPresent(s -> {
            ServerLevel cell = cellLevel(p.getServer(), s);
            if (cell != null) p.teleportTo(cell, s.inside.getX() + 0.5, s.inside.getY(), s.inside.getZ() + 0.5, p.getYRot(), p.getXRot());
        });
    }

    /** Sleeping in the cell's bed passes the night but sets no spawn there. */
    private static void onSetSpawn(PlayerSetSpawnEvent e) {
        BlockPos at = e.getNewSpawn();
        if (at == null || e.isForced() || !(e.getEntity() instanceof ServerPlayer p)) return;
        WatchData.get(p.getServer()).sentence(Characters.id(p)).filter(s -> s.holds(at)).ifPresent(s -> e.setCanceled(true));
    }

    /** A prisoner can't break the cell; with Tunnel (Doing Time 70) one wall block a night gives. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative() || !(e.getLevel() instanceof ServerLevel level)) return;
        WatchData data = WatchData.get(level.getServer());
        WatchData.Sentence s = data.sentence(Characters.id(p)).orElse(null);
        BlockPos pos = e.getPos();
        if (s == null || !s.holds(pos) || !level.dimension().location().toString().equals(s.dimension)) return;
        long day = Watch.day(level);
        if (s.wall(pos) && Watch.level(p, "doing_time") >= WatchRules.TUNNEL && LocalSky.isNightAt(level, pos) && s.tunnelDay != day) {
            s.tunnelDay = day;
            data.setDirty();
            return;
        }
        e.setCanceled(true);
        Cue.no(p, pos, Why.OWNED);
    }

    /** A prisoner's hand on the cell door shows how much of the sentence is left, as a clock dial. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || LockItems.isPick(e.getItemStack())) return;
        ServerLevel level = p.serverLevel();
        WatchData.get(level.getServer()).sentence(Characters.id(p)).ifPresent(s -> {
            if (shiv(p, s, e.getPos())) {
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                e.setCanceled(true);
                return;
            }
            BlockPos door = Locks.key(level, e.getPos());
            if (s.doors.contains(door)) {
                Cue.glance(p, door, Cue.Gauge.TIME, WatchRules.servedShare(s.seconds, s.servedTicks), new ItemStack(Items.CLOCK));
            }
        });
    }

    // ---- Helpers ----------------------------------------------------------------------------------------------------

    /** The nearest guard to the cell of the town that keeps it (a dungeon's seat). */
    static Optional<TownspersonEntity> jailer(ServerLevel level, WatchData.Sentence s) {
        return SettlementData.get(level.getServer()).town(s.keeper)
                .flatMap(t -> Watch.guards(level, t, Vec3.atCenterOf(s.inside), JAILER_RANGE).stream().findFirst());
    }

    @Nullable
    private static ServerLevel cellLevel(MinecraftServer server, WatchData.Sentence s) {
        ResourceLocation id = ResourceLocation.tryParse(s.dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    private static boolean openByHand(ServerLevel level, BlockPos door) {
        return level.getBlockState(door).getBlock() instanceof DoorBlock d && d.type().canOpenByHand();
    }

    /** Opens or shuts a door, with its own sound. */
    static void swing(ServerLevel level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock door && door.isOpen(state) != open) door.setOpen(null, level, state, pos, open);
    }
}
