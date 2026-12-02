package com.cybersicilian.exile_core.kit;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.IdSet;
import com.cybersicilian.exile_core.gear.Wares;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Starter kits: items a player is handed once, on login, from {@code data/<ns>/exile/starter_kits/*.json}. A file
 * is one kit, its id {@code <ns>:<path>}; its items are vanilla item stacks, components and all:
 * <pre>{ "items": [ { "id": "minecraft:written_book", "count": 1, "components": { ... } } ] }</pre>
 * A player gets every kit they have not had yet, so a kit added later reaches existing players on their next login;
 * the ids received are saved on the player ({@link #RECEIVED}) and kept through death, so dying never refills one.
 * Items go to open inventory slots ({@link InventoryLock}) and drop at the player's feet when there is no room.
 * Stacks are decoded at hand-out time against the live registries, so a kit naming a mod that is absent logs an
 * error and gives the rest.
 */
public final class StarterKits extends SimpleJsonResourceReloadListener {
    public static final StarterKits INSTANCE = new StarterKits();

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** The kits a player has received; kept through death. */
    public static final Supplier<AttachmentType<IdSet>> RECEIVED =
            ATTACHMENTS.register("starter_kits", () -> AttachmentType.serializable(IdSet::new).copyOnDeath().build());

    /** Kit id to its item stacks, still as JSON. Sorted, so kits are handed out in a stable order. */
    private volatile Map<String, List<JsonElement>> kits = Map.of();

    private StarterKits() { super(new Gson(), "exile/starter_kits"); }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player && !player.isSpectator()) INSTANCE.give(player);
        });
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, List<JsonElement>> loaded = new TreeMap<>();
        files.forEach((file, json) -> {
            try {
                List<JsonElement> items = new ArrayList<>();
                json.getAsJsonObject().getAsJsonArray("items").forEach(items::add);
                loaded.put(file.toString(), List.copyOf(items));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad starter kit {}: {}", file, ex.getMessage());
            }
        });
        kits = Map.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} starter kits", kits.size());
    }

    /** The ids of the kits loaded from data. */
    public java.util.Set<String> kitIds() { return kits.keySet(); }

    /** Hands this player every kit they have not received yet. */
    public void give(Player player) {
        IdSet received = player.getData(RECEIVED);
        boolean gave = false;
        for (Map.Entry<String, List<JsonElement>> kit : new TreeMap<>(kits).entrySet()) {
            if (received.has(kit.getKey())) continue;
            hand(player, kit.getValue(), kit.getKey());
            received.add(kit.getKey());
            gave = true;
        }
        if (gave) player.setData(RECEIVED, received);
    }

    /**
     * Hands over a kit's stacks now ({@code name} is for the log): what {@link #give} does for a starter kit, and how a
     * background's kit is given. An item with no components of its own comes as its maker makes it ({@link Wares}), of
     * {@code "materials"} where those fit: {@code {"id": "tconstruct:sword", "materials": ["tconstruct:flint"]}}.
     */
    public static void hand(Player player, List<JsonElement> items, String name) {
        RegistryOps<JsonElement> ops = player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (JsonElement json : items) {
            ItemStack.CODEC.parse(ops, json)
                    .resultOrPartial(err -> ExileCore.LOGGER.error("Starter kit {}: {}", name, err))
                    .ifPresent(stack -> made(stack, json).forEach(s -> {
                        if (!player.getInventory().add(s) && !s.isEmpty()) player.drop(s, false);
                    }));
        }
        if (player instanceof ServerPlayer sp) InventoryLock.evict(sp);
    }

    /** The stack as made: itself when its components say what it is, else from its maker, in as many stacks as it takes. */
    private static List<ItemStack> made(ItemStack stack, JsonElement json) {
        if (!stack.getComponentsPatch().isEmpty()) return List.of(stack);
        List<String> prefer = new ArrayList<>();
        if (json.getAsJsonObject().has("materials")) json.getAsJsonObject().getAsJsonArray("materials").forEach(m -> prefer.add(m.getAsString()));
        List<ItemStack> out = new ArrayList<>();
        for (int left = stack.getCount(); left > 0; left -= out.getLast().getCount()) {
            ItemStack one = Wares.make(stack.getItem(), left, prefer);
            if (one.isEmpty()) break;
            out.add(one);
        }
        return out;
    }
}
