package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dimension locks: a dimension carries no player who lacks an advancement, from
 * {@code data/<ns>/exile/dimension_locks/*.json}:
 * <pre>{ "dimension": "aether:the_aether", "advancement": "aether:exile/orrery_slain", "shows": "exile_frontier:orrery_gimbal" }</pre>
 * The lock is checked on travel, so it holds however the portal was lit or built (a mod whose own frame or lighting
 * can't be gated by data, such as the Aether's glowstone and water). An entity carrying players (a mount, a boat) is
 * refused while any of them is locked out; entities with no player aboard pass. A refusal is the Cue "it won't, and
 * here is what it needs", showing {@code shows} at the player's eyes, at most once every two seconds.
 * Leaving a dimension is never locked, and creative and spectator players pass (as {@code compat.portals.PortalGates}
 * lets them through see-through portals). A lock naming an advancement the server doesn't know refuses everyone and logs it.
 *
 * <p>A dimension the pack has cut is <b>closed</b>: <pre>{ "dimension": "irons_spellbooks:pocket_dimension", "closed": true }</pre>
 * It names no advancement and carries nobody in survival, whatever spell, frame or command would send them (#2375:
 * Cyberspace is the one pocket world). Its refusal is the "wrong place" mark, since nothing earns the way in.
 */
public final class DimensionLocks extends SimpleJsonResourceReloadListener {
    public static final DimensionLocks INSTANCE = new DimensionLocks();
    private static final long CUE_INTERVAL_TICKS = 40;

    /**
     * One lock: entering {@code dimension} needs {@code advancement}; {@code shows} is what the refusal shows. A
     * {@code closed} lock has no advancement (null) and lets nobody in.
     */
    public record Lock(ResourceLocation dimension, ResourceLocation advancement, Item shows, boolean closed) {}

    private volatile Map<ResourceLocation, Lock> locks = Map.of();
    private final Map<UUID, Long> lastCue = new HashMap<>();

    private DimensionLocks() { super(new Gson(), "exile/dimension_locks"); }

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        game.addListener(INSTANCE::onTravel);
    }

    /** The lock on entering this dimension, or null. */
    public Lock lockFor(ResourceKey<Level> dimension) { return locks.get(dimension.location()); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Lock> loaded = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                ResourceLocation dim = ResourceLocation.parse(GsonHelper.getAsString(o, "dimension"));
                boolean closed = GsonHelper.getAsBoolean(o, "closed", false);
                ResourceLocation adv = closed ? null : ResourceLocation.parse(GsonHelper.getAsString(o, "advancement"));
                Item shows = o.has("shows")
                        ? BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(o, "shows")))
                        : Items.AIR;
                loaded.put(dim, new Lock(dim, adv, shows, closed));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad dimension lock {}: {}", file, ex.getMessage());
            }
        });
        locks = Map.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} dimension locks", locks.size());
    }

    private void onTravel(EntityTravelToDimensionEvent event) {
        Lock lock = lockFor(event.getDimension());
        if (lock == null) return;
        Entity entity = event.getEntity();
        List<ServerPlayer> aboard = playersAboard(entity);
        List<ServerPlayer> lockedOut = aboard.stream().filter(p -> !unlocked(p, lock)).toList();
        if (lockedOut.isEmpty()) return;
        event.setCanceled(true);
        for (ServerPlayer p : lockedOut) cue(p, lock);
    }

    /** The entity itself if it is a player, and every player riding it or riding what rides it. */
    private static List<ServerPlayer> playersAboard(Entity entity) {
        List<ServerPlayer> out = new ArrayList<>();
        if (entity instanceof ServerPlayer p) out.add(p);
        for (Entity e : entity.getIndirectPassengers()) if (e instanceof ServerPlayer p) out.add(p);
        return out;
    }

    /** Whether this player has done the lock's advancement; nobody in survival has, for a closed dimension. */
    public static boolean unlocked(ServerPlayer player, Lock lock) {
        if (player.isCreative() || player.isSpectator()) return true;
        if (lock.closed()) return false;
        AdvancementHolder holder = player.server.getAdvancements().get(lock.advancement());
        if (holder == null) {
            ExileCore.LOGGER.error("Dimension lock on {} names unknown advancement {}", lock.dimension(), lock.advancement());
            return false;
        }
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private void cue(ServerPlayer player, Lock lock) {
        long now = player.level().getGameTime();
        Long last = lastCue.get(player.getUUID());
        if (last != null && now - last < CUE_INTERVAL_TICKS) return;
        lastCue.put(player.getUUID(), now);
        if (lock.closed()) Cue.no(player, Why.PLACE);
        else if (lock.shows() == Items.AIR) Cue.no(player, Why.UNSKILLED);
        else Cue.want(player, player.getEyePosition(), new ItemStack(lock.shows()));
    }
}
