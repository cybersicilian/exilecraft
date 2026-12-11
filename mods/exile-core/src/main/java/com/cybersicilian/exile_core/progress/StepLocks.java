package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The core route's locks (Ian, 2026-12-10: the route has to do something in game), from
 * {@code data/<ns>/exile/step_locks/*.json}:
 * <pre>{ "locks": [ { "step": "Act 1, step 5: The Tinkers smeltery",
 *     "needs": [["exile_frontier:tolling_ring/heat", "exile_frontier:tolling_ring/coke_oven"], "exile_core:landfall/clay"],
 *     "items": ["tconstruct:smeltery_controller", "create:*_casing|#some:tag"] } ] }</pre>
 * Until the player has, for every entry of {@code needs} (a step's natural prerequisites), earned one of its advancements
 * (an entry is an id, or a list of ids for a step's several ways), a listed item can't
 * be placed, used, or taken from a crafting grid's result slot. The refusal is a Cue that names the step to do first.
 * Items use the pack's match grammar ({@link Match}). Creative and spectator players pass. The files are written by {@code tools/stages/build.py} from
 * {@code tools/stages/spine.json}; the general mechanism holds any advancement-keyed lock.
 */
public final class StepLocks extends SimpleJsonResourceReloadListener {
    public static final StepLocks INSTANCE = new StepLocks();
    private static final long CUE_INTERVAL_TICKS = 40;

    /** One lock: the step it belongs to, what opens it (every group, any one advancement of each), and the items it holds. */
    public record Lock(String step, List<List<ResourceLocation>> needs, List<String> items) {}

    private volatile List<Lock> locks = List.of();

    private StepLocks() { super(new Gson(), "exile/step_locks"); }

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        game.addListener(INSTANCE::onUse);
        game.addListener(INSTANCE::onUseOnBlock);
        game.addListener(INSTANCE::onUseOnEntity);
    }

    /** Whether this player may take this crafted stack (the grid result slot asks, server side only). */
    public static boolean mayTake(Player player, ItemStack stack) {
        if (!(player instanceof ServerPlayer sp) || stack.isEmpty()) return true;
        Lock lock = INSTANCE.lockFor(sp, stack);
        if (lock == null) return true;
        cue(sp, lock);
        return false;
    }

    private void onUse(PlayerInteractEvent.RightClickItem event) {
        if (refuse(event)) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
    }

    /** Placing a block is a use on a block, so this holds stations and machines. */
    private void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (refuse(event)) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
    }

    private void onUseOnEntity(PlayerInteractEvent.EntityInteract event) {
        if (refuse(event)) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
    }

    private boolean refuse(PlayerInteractEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return false;
        Lock lock = lockFor(player, event.getItemStack());
        if (lock == null) return false;
        cue(player, lock);
        return true;
    }

    /** The lock that still holds this stack for this player, or null. */
    private Lock lockFor(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || player.isCreative() || player.isSpectator()) return null;
        for (Lock lock : locks) {
            if (lock.items().stream().anyMatch(k -> Match.any(k, Match.item(stack))) && !lock.needs().stream().allMatch(g -> g.stream().anyMatch(n -> Progress.has(player, n))))
                return lock;
        }
        return null;
    }

    private static void cue(ServerPlayer player, Lock lock) {
        long now = player.level().getGameTime();
        if (now - player.getPersistentData().getLong("exile_core:step_lock_cue") < CUE_INTERVAL_TICKS) return;
        player.getPersistentData().putLong("exile_core:step_lock_cue", now);
        Cue.no(player, Why.UNSKILLED);
        player.displayClientMessage(Component.translatableWithFallback("exile_core.step_lock.first", "Do this first: %s", lock.step()), true);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Lock> loaded = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                for (JsonElement e : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "locks")) {
                    JsonObject o = e.getAsJsonObject();
                    List<List<ResourceLocation>> needs = new ArrayList<>();
                    for (JsonElement n : GsonHelper.getAsJsonArray(o, "needs")) {
                        List<ResourceLocation> group = new ArrayList<>();
                        if (n.isJsonArray()) for (JsonElement x : n.getAsJsonArray()) group.add(ResourceLocation.parse(x.getAsString()));
                        else group.add(ResourceLocation.parse(n.getAsString()));
                        if (!group.isEmpty()) needs.add(List.copyOf(group));
                    }
                    if (needs.isEmpty()) continue;   // a lock nothing can open would wall the route
                    loaded.add(new Lock(GsonHelper.getAsString(o, "step"), List.copyOf(needs), strings(o, "items")));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad step locks {}: {}", file, ex.getMessage());
            }
        });
        locks = List.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} step locks", locks.size());
    }

    private static List<String> strings(JsonObject o, String field) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(o, field, new JsonArray())) out.add(e.getAsString());
        return List.copyOf(out);
    }
}
