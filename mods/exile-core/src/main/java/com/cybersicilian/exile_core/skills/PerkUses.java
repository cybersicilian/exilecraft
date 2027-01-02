package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Item uses that need a perk, from {@code data/<ns>/exile/perk_uses/*.json}:
 * <pre>{ "horseman:copper_horn": { "perk": "farming.training", "on": "entity", "sneaking": true } }</pre>
 * {@code on} is {@code entity} (using the item on a mob), {@code use} (using it in the air), {@code block} (using it
 * on a block, which is how a block item is placed), {@code stack} (right-clicking it onto another item in an
 * inventory, how tackle clips onto a rod: Cold Water's permafrost hook, #1063) or {@code any} (the default: the first
 * three); {@code sneaking} limits the gate to the sneaking use. Without the perk the use does nothing, and the mob, block or player puffs smoke, as a
 * mob does that refuses to be tamed.
 */
public final class PerkUses extends SimpleJsonResourceReloadListener {
    public static final PerkUses INSTANCE = new PerkUses();

    /** What an item is used on. */
    enum Target { ENTITY, USE, BLOCK, STACK }

    /** One gate: the perk node id, which uses it covers, and whether only the sneaking use. */
    record Gate(String perk, Set<Target> on, boolean sneaking) {}

    private final Map<ResourceLocation, Gate> byItem = new HashMap<>();

    private PerkUses() { super(new Gson(), "exile/perk_uses"); }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(PerkUses::onEntity);
        NeoForge.EVENT_BUS.addListener(PerkUses::onUse);
        NeoForge.EVENT_BUS.addListener(PerkUses::onBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, PerkUses::onStack);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        byItem.clear();
        var profiles = new ObjectOpenHashSet<Gate>();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                    if (e.getKey().startsWith("_")) continue; // a note, such as "_comment"
                    JsonObject o = e.getValue().getAsJsonObject();
                    String on = GsonHelper.getAsString(o, "on", "any");
                    Set<Target> targets = on.equals("any") ? EnumSet.of(Target.ENTITY, Target.USE, Target.BLOCK)
                            : EnumSet.of(Target.valueOf(on.toUpperCase(Locale.ROOT)));
                    var gate = new Gate(GsonHelper.getAsString(o, "perk"), Collections.unmodifiableSet(targets),
                            GsonHelper.getAsBoolean(o, "sneaking", false));
                    byItem.put(ResourceLocation.parse(e.getKey()), profiles.addOrGet(gate));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad perk_uses file {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} perk-gated item uses", byItem.size());
    }

    /** The gate this use of the stack falls under, or null when the player may use it. */
    Gate blocked(ServerPlayer player, ItemStack stack, Target target) {
        Gate g = byItem.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (g == null || !g.on().contains(target) || g.sneaking() && !player.isSecondaryUseActive()) return null;
        return ExileSkills.has(player, g.perk()) ? null : g;
    }

    private static void onEntity(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || INSTANCE.blocked(p, e.getItemStack(), Target.ENTITY) == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        refuse(e.getTarget());
    }

    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || INSTANCE.blocked(p, e.getItemStack(), Target.USE) == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        refuse(p);
    }

    private static void onBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || INSTANCE.blocked(p, e.getItemStack(), Target.BLOCK) == null) return;
        e.setUseItem(TriState.FALSE);
        p.serverLevel().sendParticles(ParticleTypes.SMOKE, e.getPos().getX() + 0.5, e.getPos().getY() + 1.1,
                e.getPos().getZ() + 0.5, 7, 0.3, 0.1, 0.3, 0.02);
    }

    /** Right-clicking the item onto a different item in a slot (tackle onto a rod): nothing happens without the perk. */
    static void onStack(ItemStackedOnOtherEvent e) {
        ItemStack carried = e.getCarriedItem();
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || ItemStack.isSameItem(carried, e.getStackedOnItem()) || INSTANCE.blocked(p, carried, Target.STACK) == null) return;
        e.setCanceled(true);
        refuse(p);
    }

    /** The puff of smoke a mob gives when it won't be tamed. */
    private static void refuse(Entity at) {
        if (at.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.SMOKE, at.getX(), at.getY() + at.getBbHeight() * 0.75, at.getZ(), 7, 0.3, 0.3, 0.3, 0.02);
    }
}
