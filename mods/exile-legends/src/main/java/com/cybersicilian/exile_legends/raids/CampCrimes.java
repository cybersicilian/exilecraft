package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The crime perks that live on raid leaders' camps (#1553, docs/progression/skills-niche-6.md), saved with the
 * overworld. A camp's faction is its leader's {@link RaidForce}.
 * <ul>
 *   <li><b>Plundering, Trophy:</b> a force's camp flies its banner (a black banner marked with the force). Broken, it
 *       comes away whole. Hung inside a town by a plunderer who holds Trophy, that force is drawn against the town half
 *       as often ({@link #wards}, read where the town's force is chosen). One banner of a force counts per town.</li>
 *   <li><b>Plundering, Dread Name:</b> every first take from a store in a leader's camp is counted against that camp's
 *       force for the character who took it ({@link #plundered}). A character with three takes from a force and the
 *       perk finds its next camp empty: the fire lit, the store full, the leader and guards gone ({@link #dreads},
 *       read by {@link RaidLairs#build}).</li>
 *   <li><b>Plundering 99, First Pick:</b> a camp whose leader is dead ({@link #inFallenCamp}); Core's
 *       {@code crime/Stores} adds the find.</li>
 *   <li><b>Bounty Hunting, Stakeout:</b> a hunter with the perk who crouches {@value #NEAR} to {@value #FAR} blocks
 *       from a built camp at dusk for {@value #WAIT} seconds draws its captain out: it leaves its guards and walks to
 *       where the hunter waited, and goes back after {@value #OUT} seconds or at once if nobody is there.</li>
 * </ul>
 * Nothing here ticks per player: the stakeout check runs once a second over the escaped leaders whose camps are built.
 */
public final class CampCrimes extends SavedData {
    private static final String NAME = "exile_legends_camp_crimes";
    public static final String TROPHY = "plundering.trophy", DREAD_NAME = "plundering.dread_name",
            STAKEOUT = "bounty_hunting.stakeout";
    /** Custom-data key: the force a camp banner was taken from. */
    static final String TAG = "exile_legends_camp_banner";
    /** Takes from one force that make a Dread Name. */
    public static final int DREAD_TAKES = 3;
    static final int NEAR = 16, FAR = 48, WAIT = 10, OUT = 120;
    /** Dusk, by the sun over the camp: from the last of the afternoon to full dark. */
    static final long DUSK_FROM = 11500, DUSK_TO = 14000;
    /** On a captain drawn out: the game time it turns back, and where it is walking to. */
    static final String OUT_UNTIL = "exile_legends_rode_out_until", OUT_TO = "exile_legends_rode_out_to";

    /** A character's takes from each force's camps. */
    private final Map<UUID, Map<String, Integer>> takes = new HashMap<>();
    /** Camp banners hung in each town by a Trophy holder: where, and whose. */
    private final Map<UUID, Map<Long, String>> banners = new HashMap<>();
    /** Seconds each hunter has waited by a camp this dusk; not saved. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static CampCrimes get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(CampCrimes::new, CampCrimes::load, null), NAME);
    }

    /** Hooks the perks in; called from {@link RaidsInit}. */
    static void register(IEventBus game) {
        CrimeActs.onPlunder(CampCrimes::plundered);
        CrimeActs.provideFallenCamps(CampCrimes::inFallenCamp);
        game.addListener(CampCrimes::onPlace);
        game.addListener(CampCrimes::onBreak);
        game.addListener(CampCrimes::onServerTick);
        game.addListener((ServerStoppedEvent e) -> WAITING.clear());
    }

    // ---- Dread Name --------------------------------------------------------------------------------------------

    /** A first take of plunder at {@code pos}: counted against the force whose leader's camp it lies in, if any. */
    static void plundered(ServerPlayer p, BlockPos pos) {
        RaidLairs.leaderOfCamp(p.serverLevel(), pos).ifPresent(l -> get(p.server).took(Characters.id(p), l.force));
    }

    /** Counts one take from {@code force} for {@code character}; returns the new count. */
    int took(UUID character, String force) {
        int n = takes.computeIfAbsent(character, k -> new HashMap<>()).merge(force, 1, Integer::sum);
        setDirty();
        return n;
    }

    public int takes(UUID character, String force) {
        return takes.getOrDefault(character, Map.of()).getOrDefault(force, 0);
    }

    /** Whether {@code force} abandons a camp when {@code p} rides up: Dread Name, and three takes from it. */
    public static boolean dreads(ServerPlayer p, String force) {
        return ExileSkills.has(p, DREAD_NAME) && get(p.server).takes(Characters.id(p), force) >= DREAD_TAKES;
    }

    // ---- First Pick --------------------------------------------------------------------------------------------

    /** Whether {@code pos} lies in the camp of a raid leader who is dead. */
    public static boolean inFallenCamp(ServerLevel level, BlockPos pos) {
        return RaidLairs.leaderOfCamp(level, pos).map(l -> l.status == RaidLeader.Status.DEAD).orElse(false);
    }

    // ---- Trophy ------------------------------------------------------------------------------------------------

    /** The camp banner of {@code force}: its mark is kept on the block when hung and on the item when broken. */
    public static ItemStack stack(String force) {
        ItemStack s = new ItemStack(Items.BLACK_BANNER);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(mark(force)));
        String name = RaidsInit.Forces.INSTANCE.get(force).map(RaidForce::name).orElse(force);
        s.set(DataComponents.CUSTOM_NAME, Component.translatableWithFallback("item.exile_legends.camp_banner",
                "Camp Banner of the %s", name));
        s.set(DataComponents.RARITY, Rarity.UNCOMMON);
        return s;
    }

    private static CompoundTag mark(String force) {
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, force);
        return tag;
    }

    /** The force of a camp banner standing or hung at {@code be}, if it is one. */
    static Optional<String> hung(BlockEntity be) {
        if (!(be instanceof BannerBlockEntity banner)) return Optional.empty();
        CustomData data = banner.components().get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TAG)) return Optional.empty();
        return Optional.of(data.copyTag().getString(TAG));
    }

    /** Stands a force's banner at its camp, where there is room; a nameless band flies none. */
    static void raise(ServerLevel level, BlockPos camp, String force) {
        if (force.isEmpty()) return;
        BlockPos at = RaidManager.surface(level, camp.offset(-3, 0, 2));
        if (!level.getBlockState(at).canBeReplaced() || !level.getBlockState(at.below()).isSolid()) return;
        level.setBlock(at, Blocks.BLACK_BANNER.defaultBlockState(), 3);
        if (level.getBlockEntity(at) instanceof BannerBlockEntity banner) {
            banner.setComponents(DataComponentMap.builder().set(DataComponents.CUSTOM_DATA, CustomData.of(mark(force))).build());
            banner.setChanged();
        }
    }

    /** A camp banner broken comes away as itself: vanilla's banner drop would lose its mark. */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        Optional<String> force = hung(level.getBlockEntity(pos));
        if (force.isEmpty()) return;
        event.setCanceled(true);
        level.removeBlock(pos, false);
        if (!event.getPlayer().isCreative()) Block.popResource(level, pos, stack(force.get()));
    }

    /** A camp banner hung inside a town by a Trophy holder is noted against that town. */
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = event.getPos();
        Optional<String> force = hung(level.getBlockEntity(pos));
        if (force.isEmpty() || !ExileSkills.has(p, TROPHY)) return;
        SettlementData.get(level.getServer()).townAt(level, pos).ifPresent(t -> get(level.getServer()).hang(t.settlement.id, pos, force.get()));
    }

    void hang(UUID town, BlockPos pos, String force) {
        banners.computeIfAbsent(town, u -> new HashMap<>()).put(pos.asLong(), force);
        setDirty();
    }

    /**
     * Whether a camp banner of {@code force} hangs at {@code town}. A noted banner whose chunk is loaded and no longer
     * holds it is forgotten (taken down, broken or burnt).
     */
    public static boolean wards(MinecraftServer server, UUID town, String force) {
        CampCrimes data = get(server);
        Map<Long, String> hung = data.banners.get(town);
        if (hung == null || hung.isEmpty()) return false;
        ServerLevel level = SettlementData.get(server).town(town).map(t -> RaidManager.level(server, t.dimension)).orElse(null);
        boolean wards = false;
        for (Iterator<Map.Entry<Long, String>> it = hung.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, String> e = it.next();
            BlockPos pos = BlockPos.of(e.getKey());
            if (level != null && level.isLoaded(pos) && !hung(level.getBlockEntity(pos)).map(e.getValue()::equals).orElse(false)) {
                it.remove();
                data.setDirty();
                continue;
            }
            if (e.getValue().equals(force)) wards = true;
        }
        return wards;
    }

    // ---- Stakeout ----------------------------------------------------------------------------------------------

    /** Once a second: captains drawn out by a waiting hunter, and captains whose time out is up. */
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        RaidData data = RaidData.get(server);
        java.util.Set<UUID> waited = new java.util.HashSet<>();
        for (RaidLeader l : data.leaders.values()) {
            if (l.status != RaidLeader.Status.ESCAPED || !l.hasLair || !l.lairBuilt) continue;
            UUID id = data.leaderEntities.get(l.id);
            ServerLevel level = RaidManager.level(server,
                    SettlementData.get(server).town(l.town).map(t -> t.dimension).orElse("minecraft:overworld"));
            if (id == null || level == null) continue;
            Entity e = level.getEntity(id);
            if (!(e instanceof PathfinderMob chief) || !chief.isAlive()) continue;
            BlockPos camp = new BlockPos(l.lairX, chief.blockPosition().getY(), l.lairZ);
            CompoundTag tag = chief.getPersistentData();
            if (tag.contains(OUT_UNTIL)) {
                out(level, chief, camp, tag);
                continue;
            }
            long t = LocalSky.tickOfDayAt(level, camp);
            if (t < DUSK_FROM || t > DUSK_TO || chief.getTarget() != null) continue;
            for (ServerPlayer p : level.players()) {
                if (!watching(p, camp)) continue;
                waited.add(p.getUUID());
                if (WAITING.merge(p.getUUID(), 1, Integer::sum) < WAIT) continue;
                WAITING.remove(p.getUUID());
                rideOut(level, chief, p.blockPosition());
                break;
            }
        }
        WAITING.keySet().retainAll(waited); // a hunter who stood up or walked off starts again
    }

    /** Whether {@code p} is staking out the camp: holds the perk, crouches, and keeps its distance. */
    static boolean watching(ServerPlayer p, BlockPos camp) {
        if (p.isSpectator() || !p.isCrouching() || !ExileSkills.has(p, STAKEOUT)) return false;
        double dx = p.getX() - camp.getX(), dz = p.getZ() - camp.getZ(), d = dx * dx + dz * dz;
        return d >= NEAR * NEAR && d <= FAR * FAR;
    }

    /** The captain leaves its camp and guards for {@code to}. */
    static void rideOut(ServerLevel level, PathfinderMob chief, BlockPos to) {
        chief.clearRestriction();
        CompoundTag tag = chief.getPersistentData();
        tag.putLong(OUT_UNTIL, level.getGameTime() + OUT * 20L);
        tag.putLong(OUT_TO, to.asLong());
        chief.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.0);
    }

    /** A captain out of its camp keeps walking to where the hunter waited; when its time is up it is the camp's again. */
    private static void out(ServerLevel level, PathfinderMob chief, BlockPos camp, CompoundTag tag) {
        if (level.getGameTime() >= tag.getLong(OUT_UNTIL)) {
            tag.remove(OUT_UNTIL);
            tag.remove(OUT_TO);
            chief.restrictTo(camp, 12);
            if (chief.getTarget() == null) chief.getNavigation().moveTo(camp.getX() + 0.5, camp.getY(), camp.getZ() + 0.5, 1.0);
            return;
        }
        BlockPos to = BlockPos.of(tag.getLong(OUT_TO));
        if (chief.getTarget() == null && chief.getNavigation().isDone() && !chief.blockPosition().closerThan(to, 4)) {
            chief.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.0);
        }
    }

    // ---- saving ------------------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag who = new ListTag();
        takes.forEach((character, byForce) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("character", character);
            CompoundTag f = new CompoundTag();
            byForce.forEach(f::putInt);
            c.put("forces", f);
            who.add(c);
        });
        tag.put("takes", who);
        ListTag towns = new ListTag();
        banners.forEach((town, hung) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("town", town);
            ListTag list = new ListTag();
            hung.forEach((pos, force) -> {
                CompoundTag b = new CompoundTag();
                b.putLong("pos", pos);
                b.putString("force", force);
                list.add(b);
            });
            c.put("banners", list);
            towns.add(c);
        });
        tag.put("banners", towns);
        return tag;
    }

    private static CampCrimes load(CompoundTag tag, HolderLookup.Provider registries) {
        CampCrimes d = new CampCrimes();
        tag.getList("takes", Tag.TAG_COMPOUND).forEach(x -> {
            CompoundTag c = (CompoundTag) x;
            CompoundTag f = c.getCompound("forces");
            Map<String, Integer> byForce = new HashMap<>();
            for (String force : f.getAllKeys()) byForce.put(force, f.getInt(force));
            d.takes.put(c.getUUID("character"), byForce);
        });
        tag.getList("banners", Tag.TAG_COMPOUND).forEach(x -> {
            CompoundTag c = (CompoundTag) x;
            Map<Long, String> hung = new HashMap<>();
            c.getList("banners", Tag.TAG_COMPOUND).forEach(y -> {
                CompoundTag b = (CompoundTag) y;
                hung.put(b.getLong("pos"), b.getString("force"));
            });
            d.banners.put(c.getUUID("town"), hung);
        });
        return d;
    }
}
