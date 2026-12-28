package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.wild.GrazerTrack;
import com.cybersicilian.exile.rules.wild.GrazerTrack.From;
import com.cybersicilian.exile.rules.wild.GrazerTrack.Window;
import com.cybersicilian.exile.rules.wild.RegionalPopulations.Abundance;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Last hoofprints at a salt lick. No animal identifiers, live bearings or periodic searches. Reads and arrivals
 * touch just one entry. A busy level keeps the last 512 sites in visit order, and signs go cold after two days.
 */
final class LickTracks extends SavedData {
    static final int MAX_SITES = 512;
    static final String KEY = "exile_core.tracks.";
    private static final Factory<LickTracks> FACTORY = new Factory<>(LickTracks::new, LickTracks::load);
    private final LinkedHashMap<Long, Sign> signs = new LinkedHashMap<>();
    // This SavedData belongs to one dimension. Remember only what this visitor actually read, in this session.
    // Do not retain the player, track living animals or add observations to the world's save.
    record Inspection(@Nullable Sign sign, @Nullable Abundance population, boolean fresh, boolean resting) {
        boolean previewBeforeSpending(@Nullable Inspection prior) {
            return prior == null && sign != null && !fresh && !resting && !sign.used();
        }
    }
    private final WeakHashMap<ServerPlayer, LinkedHashMap<Long, Inspection>> seen = new WeakHashMap<>();

    // The calendar dates evidence. Only elapsed game ticks end a rest, even through sleep or /time.
    private final LinkedHashMap<Herd, Rest> rests = new LinkedHashMap<>();
    private record Rest(long start, long duration) {}
    private record Herd(long region, ResourceLocation species) {}
    record Sign(ResourceLocation species, GrazerTrack track, boolean used) {
        Sign(ResourceLocation species, GrazerTrack track) { this(species, track, false); }
        Sign spent() { return new Sign(species, track, true); }
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(LickTracks::inspect);
        NeoForge.EVENT_BUS.addListener(LickTracks::tooltip);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LickTracks::onBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LickTracks::onPlace);
    }

    static LickTracks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "exile_core_lick_tracks");
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getState().is(SaltLicks.LICK)) {
            get(level).forget(e.getPos().asLong());
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getPlacedBlock().is(SaltLicks.LICK)) {
            get(level).forget(e.getPos().asLong());
        }
    }

    private static void tooltip(ItemTooltipEvent e) {
        if (e.getEntity() != null && e.getItemStack().getItem() instanceof BlockItem item
                && item.getBlock().defaultBlockState().is(SaltLicks.LICK)) {
            e.getToolTip().add(Component.translatable(KEY + "tip").withStyle(ChatFormatting.GRAY));
            e.getToolTip().add(Component.translatable(KEY + "rest.tip").withStyle(ChatFormatting.GRAY));
        }
    }

    static void visit(ServerLevel level, BlockPos pos, PathfinderMob animal, From from) {
        if (get(level).recordVisit(level, pos, animal, from, level.getDayTime())) {
            level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                    3, 0.24, 0.03, 0.24, 0.01);
        }
    }

    boolean recordVisit(ServerLevel level, BlockPos pos, PathfinderMob animal, From from, long when) {
        if (animal.level() != level || !animal.getType().is(SaltLicks.GRAZERS) || !SaltLicks.wild(animal)
                || !SaltLicks.atDawnOrDusk(when) || !SaltLicks.reached(animal, pos)) return false;
        ResourceLocation species = BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType());
        if (resting(pos, species, level.getGameTime())) return false;
        return remember(pos.asLong(), new Sign(species, new GrazerTrack(when, from)));
    }

    private static void inspect(PlayerInteractEvent.RightClickBlock e) {
        var player = e.getEntity();
        boolean offering = player.getMainHandItem().is(Items.WHEAT);
        if (e.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                || (!offering && !player.getMainHandItem().isEmpty()) || !player.getOffhandItem().isEmpty()
                || !LoadedBlockGrid.ready(e.getLevel(), e.getPos()) || !e.getLevel().getBlockState(e.getPos()).is(SaltLicks.LICK)) return;
        if (e.getLevel() instanceof ServerLevel level && player instanceof ServerPlayer who) {
            LickTracks data = get(level);
            Component report = offering ? data.offer(level, e.getPos(), who) : data.read(level, e.getPos(), who);
            Cue.read(who, List.of(report));
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
    }

    private Inspection snapshot(ServerLevel level, BlockPos pos) {
        long now = level.getDayTime();
        Sign sign = find(pos.asLong(), now);
        if (sign != null) {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(sign.species());
            if (type.isPresent() && type.get().is(SaltLicks.GRAZERS)) {
                return new Inspection(sign, AnimalPopulations.abundance(level, pos, sign.species()),
                        now - sign.track().when() < GrazerTrack.DAY, resting(pos, sign.species(), level.getGameTime()));
            }
            forget(pos.asLong());
        }
        return new Inspection(null, null, false, false);
    }

    Component read(ServerLevel level, BlockPos pos, ServerPlayer who) {
        long now = level.getDayTime();
        Inspection current = snapshot(level, pos);
        var pages = seen.computeIfAbsent(who, ignored -> new LinkedHashMap<>());
        pages.remove(pos.asLong());
        pages.put(pos.asLong(), current);
        if (pages.size() > MAX_SITES) pages.pollFirstEntry();
        Sign sign = current.sign();
        if (sign == null) return Component.translatable(KEY + "none");
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(sign.species());
        GrazerTrack track = sign.track();
        var population = current.population();
        var message = Component.translatable(KEY + (now - track.when() < GrazerTrack.DAY ? "fresh" : "old"),
                type.get().getDescription(), Component.translatable(KEY + "from." + track.from().id()),
                Component.translatable(KEY + (Window.at(track.when()) == Window.DAWN ? "dawn" : "dusk")),
                Component.translatable("exile_core.ledger.bestiary.abundance." + population.id()));
        if (current.resting())
            return message.append(Component.translatable(KEY + "rest.active"));
        if (canRest(sign, population, now)) message.append(Component.translatable(KEY
                + (current.fresh() ? "rest.hint" : "rest.faded.hint")));
        return message;
    }

    Component offer(ServerLevel level, BlockPos pos, ServerPlayer who) {
        if (!LoadedBlockGrid.ready(level, pos) || !level.getBlockState(pos).is(SaltLicks.LICK)
                || who.level() != level || !who.isAlive() || who.isSpectator() || who.isCreative()
                || !who.getAbilities().mayBuild || who instanceof FakePlayer
                || !who.getMainHandItem().is(Items.WHEAT) || !who.getOffhandItem().isEmpty()
                || InventoryLock.isLocked(who, who.getInventory().selected)) return Component.translatable(KEY + "rest.hand");
        long day = level.getDayTime(), ticks = level.getGameTime();
        var pages = seen.get(who);
        Inspection prior = pages == null ? null : pages.get(pos.asLong());
        Inspection current = snapshot(level, pos);
        if (current.previewBeforeSpending(prior)) return read(level, pos, who);
        if (prior != null && !prior.equals(current)) {
            // Refresh the observation, not the sign. A second deliberate offer can act on this new reading.
            return Component.translatable(KEY + "rest.changed").append(read(level, pos, who));
        }
        Sign sign = current.sign();
        if (sign == null) return Component.translatable(KEY + "none");
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(sign.species());
        if (type.isEmpty() || !type.get().is(SaltLicks.GRAZERS)) return Component.translatable(KEY + "none");
        if (current.resting()) return Component.translatable(KEY + "rest.already");
        if (!begin(pos, current.population(), day, ticks)) return Component.translatable(KEY + "rest.declined");
        if (pages != null) pages.remove(pos.asLong());
        who.getMainHandItem().shrink(1);
        who.getInventory().setChanged();
        who.containerMenu.broadcastChanges();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
                5, 0.32, 0.04, 0.32, 0.01);
        return Component.translatable(KEY + (current.fresh()
                ? "rest.start" : "rest.faded.start"), type.get().getDescription());
    }

    private static boolean canRest(Sign sign, Abundance abundance, long day) {
        return !sign.used() && sign.track().readable(day)
                && (abundance == Abundance.THINNING || abundance == Abundance.SCARCE);
    }

    private static boolean live(Rest rest, long ticks) {
        return rest.start() >= 0 && ticks >= rest.start() && ticks - rest.start() < rest.duration();
    }

    boolean resting(BlockPos pos, ResourceLocation species, long ticks) {
        Herd herd = new Herd(AnimalPopulationData.region(pos), species);
        Rest rest = rests.get(herd);
        if (rest == null) return false;
        if (live(rest, ticks)) return true;
        rests.remove(herd);
        setDirty();
        return false;
    }

    boolean begin(BlockPos pos, Abundance abundance, long day, long ticks) {
        Sign sign = find(pos.asLong(), day);
        if (ticks < 0 || sign == null || !canRest(sign, abundance, day)) return false;
        Herd herd = new Herd(AnimalPopulationData.region(pos), sign.species());
        if (rests.entrySet().removeIf(entry -> !live(entry.getValue(), ticks))) setDirty();
        if (rests.size() >= MAX_SITES || rests.containsKey(herd)) return false;
        long duration = day - sign.track().when() < GrazerTrack.DAY ? GrazerTrack.DAY : GrazerTrack.DAY / 2;
        rests.put(herd, new Rest(ticks, duration));
        // One decision covers the whole grazing ground. Spending the evidence keeps frozen dates and
        // adjacent calcite blocks from selling the same pause again. The original bearing and time survive.
        signs.replaceAll((site, seen) -> seen.species().equals(herd.species())
                && AnimalPopulationData.region(BlockPos.of(site)) == herd.region() ? seen.spent() : seen);
        setDirty();
        return true;
    }

    boolean remember(long site, Sign sign) {
        Sign old = signs.get(site);
        if (old != null && old.species().equals(sign.species()) && old.track().equals(sign.track())) return false;
        put(site, sign);
        setDirty();
        return true;
    }

    private void put(long site, Sign sign) {
        signs.remove(site);
        signs.put(site, sign);
        if (signs.size() > MAX_SITES) signs.pollFirstEntry();
    }

    private void forget(long site) {
        if (signs.remove(site) != null) setDirty();
    }

    @Nullable Sign find(long site, long now) {
        Sign sign = signs.get(site);
        if (sign != null && !sign.track().readable(now)) {
            forget(site);
            return null;
        }
        return sign;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        signs.forEach((site, sign) -> {
            CompoundTag row = new CompoundTag();
            row.putLong("site", site);
            row.putLong("when", sign.track().when());
            row.putString("species", sign.species().toString());
            row.putString("from", sign.track().from().id());
            if (sign.used()) row.putBoolean("used", true);
            entries.add(row);
        });
        tag.put("visits", entries);
        ListTag pauses = new ListTag();
        rests.forEach((herd, rest) -> {
            CompoundTag row = new CompoundTag();
            row.putLong("region", herd.region());
            row.putString("species", herd.species().toString());
            row.putLong("start", rest.start());
            row.putLong("duration", rest.duration());
            pauses.add(row);
        });
        tag.put("rests", pauses);
        return tag;
    }

    static LickTracks load(CompoundTag tag, HolderLookup.Provider registries) {
        LickTracks data = new LickTracks();
        ListTag entries = tag.getList("visits", Tag.TAG_COMPOUND);
        for (int i = Math.max(0, entries.size() - MAX_SITES); i < entries.size(); i++) {
            CompoundTag row = entries.getCompound(i);
            if (!row.contains("site", Tag.TAG_LONG) || !row.contains("when", Tag.TAG_LONG)) continue;
            ResourceLocation species = ResourceLocation.tryParse(row.getString("species"));
            long when = row.getLong("when");
            if (species == null || !SaltLicks.atDawnOrDusk(when)) continue;
            for (From from : From.values()) {
                if (!from.id().equals(row.getString("from"))) continue;
                data.put(row.getLong("site"), new Sign(species, new GrazerTrack(when, from), row.getBoolean("used")));
                break;
            }
        }
        ListTag pauses = tag.getList("rests", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(pauses.size(), MAX_SITES); i++) {
            CompoundTag row = pauses.getCompound(i);
            if (!row.contains("region", Tag.TAG_LONG) || !row.contains("start", Tag.TAG_LONG)) continue;
            ResourceLocation type = ResourceLocation.tryParse(row.getString("species"));
            long start = row.getLong("start");
            long duration = row.contains("duration", Tag.TAG_LONG) ? row.getLong("duration") : GrazerTrack.DAY;
            if (type != null && start >= 0 && (duration == GrazerTrack.DAY || duration == GrazerTrack.DAY / 2))
                data.rests.putIfAbsent(new Herd(row.getLong("region"), type), new Rest(start, duration));
        }
        return data;
    }
}
