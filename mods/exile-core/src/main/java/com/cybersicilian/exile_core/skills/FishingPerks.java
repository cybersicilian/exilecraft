package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Fishing perk nodes that work on any rod, Tide's or vanilla's (#819, #820), beside the catch gates in
 * {@link Fishing}:
 * <ul>
 *   <li>Clean Gut ({@code fishing.clean_gut}): every fish also gives one of each item in
 *       {@code #exile_core:fishing/gut_yield} (fish meal, fish oil).</li>
 *   <li>Sea Legs ({@code fishing.sea_legs}): without it, a line cast from a boat under way snaps.</li>
 *   <li>Salvage Hook ({@code fishing.salvage_hook}): a catch also brings up every dropped item lying in the water
 *       within {@value #SALVAGE_REACH} blocks of the hook, anyone's, the angler's own included (#1062).</li>
 *   <li>Wreck Diver ({@code fishing.wreck_diver}): a crate on the line also brings up a roll of the shipwreck
 *       tables ({@code exile_core:gameplay/fishing/wreck_diver}).</li>
 * </ul>
 * Trophy Mounts and Cold Water are data ({@code exile/perk_uses/tide.json}, {@code exile/furniture/tide.json}): a fish
 * display is placed, and the permafrost hook (it chills the water so cold-water fish bite) clipped on, only with the node.
 */
public final class FishingPerks {
    public static final String CLEAN_GUT = "fishing.clean_gut";
    public static final String SEA_LEGS = "fishing.sea_legs";
    public static final String WRECK_DIVER = "fishing.wreck_diver";
    public static final String SALVAGE_HOOK = "fishing.salvage_hook";
    /** How far from the hook Salvage Hook reaches for things lying in the water. */
    public static final int SALVAGE_REACH = 3;
    /** Cold Water: Tide's permafrost hook clips onto a rod only with it ({@code exile/perk_uses/tide.json}, #1063). */
    public static final String COLD_WATER = "fishing.cold_water";
    public static final TagKey<Item> GUT_YIELD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fishing/gut_yield"));
    public static final ResourceKey<LootTable> WRECK_HAUL = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gameplay/fishing/wreck_diver"));
    private static final ResourceLocation TIDE_BOBBER = ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "fishing_bobber");
    private static final int CHECK_TICKS = 10;
    /** Where each fishing boater's boat was at the last check. */
    private static final Map<ServerPlayer, Vec3> BOAT_AT = new WeakHashMap<>();

    private FishingPerks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(FishingPerks::onFished);
        NeoForge.EVENT_BUS.addListener(FishingPerks::onTick);
    }

    private static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (ItemStack stack : event.getDrops()) {
            FishingRules.Catch kind = Fishing.kindOf(stack);
            if (kind == FishingRules.Catch.FISH && ExileSkills.has(player, CLEAN_GUT)) {
                for (int n=stack.getCount();n>0;n--) give(player, gutYield());
            }
            if (kind == FishingRules.Catch.CRATE && ExileSkills.has(player, WRECK_DIVER)) give(player, wreckHaul(player));
        }
        if (ExileSkills.has(player, SALVAGE_HOOK)) give(player, salvage(event.getHookEntity()));
    }

    /** One of each item in {@code #exile_core:fishing/gut_yield}. */
    public static List<ItemStack> gutYield() {
        return BuiltInRegistries.ITEM.getTag(GUT_YIELD)
                .map(set -> set.stream().map(Holder::value).map(ItemStack::new).toList()).orElse(List.of());
    }

    /** One roll of the Wreck Diver's haul table at the angler. */
    public static List<ItemStack> wreckHaul(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withLuck(player.getLuck())
                .create(LootContextParamSets.CHEST);
        return level.getServer().reloadableRegistries().getLootTable(WRECK_HAUL).getRandomItems(params);
    }

    /** Takes up every dropped item lying in water within {@link #SALVAGE_REACH} blocks of {@code hook}. */
    public static List<ItemStack> salvage(Entity hook) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemEntity lost : hook.level().getEntitiesOfClass(ItemEntity.class, hook.getBoundingBox().inflate(SALVAGE_REACH),
                e -> e.isAlive() && e.level().getFluidState(e.blockPosition()).is(FluidTags.WATER))) {
            out.add(lost.getItem().copy());
            lost.discard();
        }
        return out;
    }

    private static void give(ServerPlayer player, List<ItemStack> stacks) {
        stacks.forEach(player.getInventory()::placeItemBackInInventory);
    }

    /** Without Sea Legs, a line out from a boat under way snaps. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_TICKS != 0) return;
        if (!(player.getVehicle() instanceof Boat boat) || player.fishing == null) {
            BOAT_AT.remove(player);
            return;
        }
        // A rowed boat moves on the client; the server sees only its positions, so speed is measured between checks.
        Vec3 was = BOAT_AT.put(player, boat.position());
        double speed = was == null ? 0 : boat.position().subtract(was).horizontalDistance() / CHECK_TICKS;
        if (FishingRules.lineSnaps(true, speed, ExileSkills.has(player, SEA_LEGS))) snapLine(player);
    }

    /** Takes the player's line in, vanilla's hook and Tide's both, with the sound of a line breaking. */
    public static void snapLine(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (Entity hook : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(64),
                p -> p.getOwner() == player && BuiltInRegistries.ENTITY_TYPE.getKey(p.getType()).equals(TIDE_BOBBER))) {
            hook.discard();
        }
        if (player.fishing != null) player.fishing.discard();
        level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 0.5F);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.4F, 1.6F);
    }
}
