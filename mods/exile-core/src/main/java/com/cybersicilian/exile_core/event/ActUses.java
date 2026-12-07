package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Riding and using held in an act (#2497), from {@code data/<ns>/exile/act_uses/*.json}:
 * <pre>{ "act": 8, "shows": "minecraft:nether_star",
 *   "mount": ["iceandfire:fire_dragon", "#some:tag"], "item": ["iceandfire:dragon_flute"] }</pre>
 * A player under {@code act} ({@link Acts#of}) cannot mount a listed creature type or use a listed item; the refusal is
 * the Cue "it won't, and here is what it needs" showing {@code shows} at their eyes (as {@code DimensionLocks}). Taming,
 * feeding and fighting the creature stay open: only the ride and the call are held, because a flying mount unmakes
 * finite early. Creative and spectator players pass. Entries name ids or {@code #tags}; an id of an absent mod matches
 * nothing.
 */
public final class ActUses extends SimpleJsonResourceReloadListener {
    public static final ActUses INSTANCE = new ActUses();
    private static final long CUE_INTERVAL_TICKS = 40;

    /** One hold: the act it waits for, what it shows, and what it covers. */
    public record Hold(int act, Item shows, List<String> mounts, List<String> items) {}

    private volatile List<Hold> holds = List.of();

    private ActUses() { super(new Gson(), "exile/act_uses"); }

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        game.addListener(INSTANCE::onMount);
        game.addListener(INSTANCE::onUse);
        game.addListener(INSTANCE::onUseOnBlock);
        game.addListener(INSTANCE::onUseOnEntity);
    }

    private void onMount(EntityMountEvent event) {
        if (!event.isMounting() || !(event.getEntityMounting() instanceof ServerPlayer player)) return;
        for (Hold h : holds) {
            if (h.mounts().stream().anyMatch(k -> isType(event.getEntityBeingMounted().getType(), k)) && refused(player, h)) {
                event.setCanceled(true);
                cue(player, h);
                return;
            }
        }
    }

    private void onUse(PlayerInteractEvent.RightClickItem event) {
        Hold h = heldBack(event);
        if (h == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    /** An item used on a block ({@code useOn}: Ice and Fire's summoning crystal calls its dragon this way, #2497). */
    private void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        Hold h = heldBack(event);
        if (h == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    /** An item used on a creature (a crystal storing a dragon, a flute on one). */
    private void onUseOnEntity(PlayerInteractEvent.EntityInteract event) {
        Hold h = heldBack(event);
        if (h == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    /** The hold that refuses the item this player uses, cued; null when nothing holds it back. */
    private Hold heldBack(PlayerInteractEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return null;
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return null;
        for (Hold h : holds) {
            if (h.items().stream().anyMatch(k -> isItem(stack, k)) && refused(player, h)) {
                cue(player, h);
                return h;
            }
        }
        return null;
    }

    private static boolean refused(ServerPlayer player, Hold hold) {
        return !player.isCreative() && !player.isSpectator() && Acts.of(player) < hold.act();
    }

    private static boolean isType(EntityType<?> type, String key) {
        if (key.startsWith("#")) return type.is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(key.substring(1))));
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals(key);
    }

    private static boolean isItem(ItemStack stack, String key) {
        if (key.startsWith("#")) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1))));
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(key);
    }

    private static void cue(ServerPlayer player, Hold hold) {
        long now = player.level().getGameTime();
        if (now - player.getPersistentData().getLong("exile_core:act_use_cue") < CUE_INTERVAL_TICKS) return;
        player.getPersistentData().putLong("exile_core:act_use_cue", now);
        if (hold.shows() == net.minecraft.world.item.Items.AIR) Cue.no(player, Why.UNSKILLED);
        else Cue.want(player, player.getEyePosition(), new ItemStack(hold.shows()));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Hold> loaded = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Item shows = o.has("shows") ? BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(o, "shows")))
                        : net.minecraft.world.item.Items.AIR;
                loaded.add(new Hold(GsonHelper.getAsInt(o, "act"), shows, strings(o, "mount"), strings(o, "item")));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad act use {}: {}", file, ex.getMessage());
            }
        });
        holds = List.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} act uses", holds.size());
    }

    private static List<String> strings(JsonObject o, String field) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(o, field, new JsonArray())) out.add(e.getAsString());
        return List.copyOf(out);
    }
}
