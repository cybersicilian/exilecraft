package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Where a rescued resident lives before you give them a home (Ian, 2026-12-06: "They should take residence in a
 * residential wing off of the crypod hall until you give them a place to live"). A rescued resident is one whose
 * definition is {@code bound} (held captive somewhere: the Archivist, the Mechanist, the Delver). Once their arrival
 * flag is set they lodge at a bed a content mod names ({@link #setBeds}; Exile Frontier's is the Wake Hall's lodge),
 * never in a town by the daily step. Talking to a lodger stands a board up by them with every town ({@link
 * LodgingNetwork}); pick one with a free bedroom and they move in there, taking it. After that they are done here.
 *
 * <p>Their trade is unlocked by the rescue: from then on other towns get one of their own now and then (the
 * {@link SpecialistArrivals} "seldom" rule), so the rescued one is the first, not the only.
 *
 * <p>A lodger killed is lost, as anyone is; their trade stays unlocked. A world whose rescued resident already
 * lives in a town (freed before the lodge existed) counts them as placed.
 */
public final class Lodgings extends SavedData {
    private static final String NAME = "exile_commons_lodgings";
    /** Ticks between sweeps for newly freed residents. */
    static final int SWEEP_TICKS = 200;
    /** How near a lodger the player must stand when they pick a town. */
    static final double REACH = 8;

    /** Where lodgers sleep, in the overworld; the world spawn until a content mod says otherwise. */
    private static Function<ServerLevel, List<BlockPos>> beds = level -> List.of(level.getSharedSpawnPos());

    /** Rescued residents lodging now: resident id to the lodger's entity. */
    private final Map<String, UUID> lodging = new LinkedHashMap<>();
    /** Residents who have left the lodge (placed in a town, or lost): never lodged again. */
    private final Set<String> done = new HashSet<>();

    /** One town on a lodger's board: its name, how far (-1 in another dimension), its free beds, what it lacks. */
    public record Choice(UUID town, String name, int blocks, int beds, String lacks) {
        public boolean open() {
            return lacks.isEmpty();
        }
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % SWEEP_TICKS == 0) sweep(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(Lodgings::onDeath);
    }

    /** Lets a content mod name the lodge's beds (in the overworld); lodgers take them in turn. Returns the provider it replaced. */
    public static Function<ServerLevel, List<BlockPos>> setBeds(Function<ServerLevel, List<BlockPos>> provider) {
        Function<ServerLevel, List<BlockPos>> was = beds;
        beds = Objects.requireNonNull(provider);
        return was;   // so a GameTest can put it back
    }

    public static Lodgings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Lodgings::new, Lodgings::load, null), NAME);
    }

    /** Is this a rescued resident, one who lodges before they settle? */
    public static boolean rescued(ResidentDefinition def) {
        return def.bound().isPresent();
    }

    /** Has this rescued resident been freed (their arrival flag set)? Their trade is unlocked from then on. */
    public static boolean freed(ServerLevel level, ResidentDefinition def) {
        return def.arrival().flag().map(flag -> SpecialistArrivals.flag(level, flag)).orElse(false);
    }

    /** The entity lodging for this resident, if they lodge now. */
    Optional<UUID> lodger(String id) {
        return Optional.ofNullable(lodging.get(id));
    }

    /** Forgets a resident entirely, lodging or done (for a GameTest to run again in the same world). */
    void forget(String id) {
        lodging.remove(id);
        done.remove(id);
        setDirty();
    }

    /** Is this resident lodging now? */
    public boolean lodging(String id) {
        return lodging.containsKey(id);
    }

    /** Lodges every rescued resident who is free and has not lodged yet. Content mods may call it after a rescue. */
    public static void sweep(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Lodgings lodge = get(server);
        SettlementData towns = SettlementData.get(server);
        for (Map.Entry<ResourceLocation, ResidentDefinition> entry : ResidentDefinitions.inArrivalOrder()) {
            String id = entry.getKey().toString();
            ResidentDefinition def = entry.getValue();
            if (!rescued(def) || lodge.lodging.containsKey(id) || lodge.done.contains(id) || !freed(level, def)) continue;
            if (livesInATown(towns, id)) {
                lodge.done.add(id);
                lodge.setDirty();
                continue;
            }
            lodge.lodge(level, entry.getKey(), def);
        }
    }

    private static boolean livesInATown(SettlementData towns, String id) {
        for (SettlementData.Town town : towns.towns()) {
            if (town.settlement.people.stream().anyMatch(p -> id.equals(p.specialist))) return true;
        }
        return false;
    }

    private void lodge(ServerLevel level, ResourceLocation id, ResidentDefinition def) {
        List<BlockPos> spots = beds.apply(level);
        if (spots.isEmpty()) return;
        BlockPos bed = spots.get(lodging.size() % spots.size());
        if (!level.hasChunkAt(bed)) return; // the next sweep, once someone is near
        TownspersonEntity lodger = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (lodger == null) return;
        lodger.moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
        lodger.become(id, def, bed);
        lodger.setPersistenceRequired();
        level.addFreshEntity(lodger);
        lodging.put(id.toString(), lodger.getUUID());
        setDirty();
    }

    /** A player talks to a lodger: their board of towns goes up. False when this isn't a lodger. */
    public static boolean interact(ServerLevel level, TownspersonEntity entity, ServerPlayer player) {
        Lodgings lodge = get(level.getServer());
        if (!lodge.lodging.containsValue(entity.getUUID())) return false;
        PacketDistributor.sendToPlayer(player, new LodgingNetwork.Board(entity.getUUID(), entity.blockPosition(),
                choices(level, entity)));
        return true;
    }

    /** Every town, open ones first, nearest first. */
    static List<Choice> choices(ServerLevel level, TownspersonEntity lodger) {
        ResidentDefinition def = lodger.residentId().map(ResidentDefinitions::get).orElse(null);
        List<Choice> out = new ArrayList<>();
        String here = level.dimension().location().toString();
        for (SettlementData.Town town : SettlementData.get(level.getServer()).towns()) {
            int blocks = town.dimension.equals(here) ? (int) Math.sqrt(town.center.distSqr(lodger.blockPosition())) : -1;
            out.add(new Choice(town.settlement.id, town.settlement.name, blocks, Math.max(0, town.settlement.freeBedrooms),
                    lacks(town, def, lodger.person())));
        }
        out.sort(Comparator.comparing((Choice c) -> !c.open()).thenComparingInt(c -> c.blocks() < 0 ? Integer.MAX_VALUE : c.blocks()));
        return out.size() > LodgingNetwork.MOST_TOWNS ? out.subList(0, LodgingNetwork.MOST_TOWNS) : out;
    }

    /** What the town lacks for them, as a lang key; empty when they can move in. */
    static String lacks(SettlementData.Town town, ResidentDefinition def, String id) {
        if (town.settlement.people.stream().anyMatch(p -> id.equals(p.specialist))) return "exile_commons.lodging.lacks.taken";
        if (town.settlement.freeBedrooms <= 0) return "exile_commons.lodging.lacks.bedroom";
        if (def != null && !def.room().equals("bedroom")) {
            RoomType room = RoomType.byId(def.room());
            if (room == null || town.settlement.rooms.getOrDefault(room, 0) <= 0) return "exile_commons.lodging.lacks.room";
        }
        return "";
    }

    /** The player picked {@code town} on the lodger's board: they move in there now, if it still has room. */
    static void place(ServerPlayer player, UUID lodgerId, UUID townId) {
        ServerLevel level = player.serverLevel();
        Lodgings lodge = get(level.getServer());
        String id = lodge.lodging.entrySet().stream().filter(e -> e.getValue().equals(lodgerId))
                .map(Map.Entry::getKey).findFirst().orElse(null);
        if (id == null || !(level.getEntity(lodgerId) instanceof TownspersonEntity lodger)
                || lodger.distanceToSqr(player) > REACH * REACH) return;
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> town = data.town(townId);
        ResidentDefinition def = ResidentDefinitions.get(ResourceLocation.parse(id));
        if (town.isEmpty() || def == null || !lacks(town.get(), def, id).isEmpty()) {
            Cue.no(player, lodger, Why.TURNED);
            return;
        }
        if (!town.get().settlement.settle(new Townsperson(UUID.randomUUID(), id))) {
            Cue.no(player, lodger, Why.TURNED);
            return;
        }
        data.setDirty();
        lodge.lodging.remove(id);
        lodge.done.add(id);
        lodge.setDirty();
        Cue.say(lodger, Component.translatable("exile_commons.lodging.sets_out", town.get().settlement.name));
        player.displayClientMessage(Component.translatable("exile_commons.lodging.placed", def.name(),
                town.get().settlement.name), true);
        lodger.discard(); // they turn up at the town's centre, where the daily step spawns its newcomers
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof TownspersonEntity entity) || !(entity.level() instanceof ServerLevel level)) return;
        Lodgings lodge = get(level.getServer());
        String id = lodge.lodging.entrySet().stream().filter(e -> e.getValue().equals(entity.getUUID()))
                .map(Map.Entry::getKey).findFirst().orElse(null);
        if (id == null) return;
        lodge.lodging.remove(id);
        lodge.done.add(id); // lost; the trade stays unlocked
        lodge.setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag now = new CompoundTag();
        lodging.forEach((id, uuid) -> now.putUUID(id, uuid));
        tag.put("lodging", now);
        ListTag gone = new ListTag();
        done.forEach(id -> gone.add(StringTag.valueOf(id)));
        tag.put("done", gone);
        return tag;
    }

    private static Lodgings load(CompoundTag tag, HolderLookup.Provider registries) {
        Lodgings out = new Lodgings();
        CompoundTag now = tag.getCompound("lodging");
        for (String id : now.getAllKeys()) out.lodging.put(id, now.getUUID(id));
        for (Tag t : tag.getList("done", Tag.TAG_STRING)) out.done.add(t.getAsString());
        return out;
    }
}
