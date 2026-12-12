package com.cybersicilian.exile_legends.hooks;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_frontier.foundry.CryoData;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The Chronicle's own hooks (Living world tab, idea 1): a boss falls (major), a player dies (minor, with their
 * Iteration when Frontier's Wake Hall knows it), a player wakes for the first time (major). Events only; nothing
 * here ticks.
 */
public final class ChronicleHooks {
    public static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    /** How far from a fallen boss a player counts as having been there. */
    private static final double WITNESS_RANGE = 48;

    private ChronicleHooks() {}

    public static boolean isBoss(LivingEntity e) {
        return e.getType().is(BOSSES) || Notables.BOSS_IDS.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
    }

    /** "the Tolling Ring" for an unnamed boss; a custom name as it stands. */
    public static String nameOf(LivingEntity e) {
        String name = e.getDisplayName().getString();
        return e.hasCustomName() ? name : Notables.withArticle(name);
    }

    /** Who gets the credit: the attacker, else whoever last hurt it. */
    public static Entity killer(LivingEntity victim, DamageSource source) {
        Entity killer = source.getEntity();
        if (killer == null) killer = victim.getKillCredit();
        return killer;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        if (victim instanceof ServerPlayer player) {
            playerDied(level, player, event.getSource());
        } else if (isBoss(victim)) {
            bossFell(level, victim, event.getSource());
        }
    }

    private static void bossFell(ServerLevel level, LivingEntity boss, DamageSource source) {
        BlockPos at = boss.blockPosition();
        Map<String, String> args = new HashMap<>();
        args.put("what", nameOf(boss));
        args.put("where", PlaceNames.of(level, at));
        List<UUID> people = new ArrayList<>();
        Entity killer = killer(boss, source);
        if (killer instanceof Player p) people.add(p.getUUID());
        for (Player p : level.getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(WITNESS_RANGE))) {
            if (!p.isSpectator() && !people.contains(p.getUUID())) people.add(p.getUUID());
        }
        String kind = "boss_fell";
        if (killer != null && killer != boss) {
            args.put("who", killer.getDisplayName().getString());
            kind = "boss_slain";
        }
        ChronicleData.record(level, kind, at, args, people, true);
    }

    private static void playerDied(ServerLevel level, ServerPlayer player, DamageSource source) {
        BlockPos at = player.blockPosition();
        Map<String, String> args = new HashMap<>();
        args.put("who", player.getDisplayName().getString());   // the character's name (docs/characters.md)
        args.put("how", source.getLocalizedDeathMessage(player).getString());
        args.put("where", PlaceNames.of(level, at));
        int iteration = iteration(level.getServer(), com.cybersicilian.exile_core.character.Characters.id(player));
        String kind = "player_died";
        if (iteration > 0) {
            args.put("iteration", Notables.ordinal(iteration));
            kind = "player_died_iteration";
        }
        // A one-pattern sleeper's death is final (#2193): its obituary is a major entry, never rebuilt by the pods.
        boolean lost = Characters.onePattern(player);
        if (lost) kind = "pattern_lost";
        ChronicleData.record(level, kind, at, args, List.of(player.getUUID()), lost);
    }

    /** The player's current Iteration from Frontier's Wake Hall, or 0 if it has none. */
    static int iteration(MinecraftServer server, UUID player) {
        return CryoData.get(server).iteration(player);
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        Chronicle chronicle = ChronicleData.get(level.getServer()).chronicle;
        UUID id = player.getUUID();
        if (!chronicle.page(Chronicle.ofKind("first_wake").and(Chronicle.about(id)), 0, 1).isEmpty()) return;
        BlockPos at = player.blockPosition();
        ChronicleData.record(level, "first_wake", at,
                Map.of("who", Characters.name(player), "where", PlaceNames.of(level, at)), List.of(id), true);
    }

    @SubscribeEvent
    public static void earned(net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if ("exile_core:smithing/starsteel".equals(event.getAdvancement().id().toString())) {
            com.cybersicilian.exile_commons.world.SettlementData.get(player.server).setFlag("realm/star_alloy");
        }
    }

    @SubscribeEvent
    public static void craftedStarAlloy(PlayerEvent.ItemCraftedEvent event) {
        checkStarAlloy(event.getEntity(), event.getCrafting());
    }

    @SubscribeEvent
    public static void smeltedStarAlloy(PlayerEvent.ItemSmeltedEvent event) {
        checkStarAlloy(event.getEntity(), event.getSmelting());
    }

    @SubscribeEvent
    public static void pickedStarAlloy(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post event) {
        checkStarAlloy(event.getPlayer(), event.getOriginalStack());
    }

    private static void checkStarAlloy(Player player, net.minecraft.world.item.ItemStack stack) {
        if (!(player instanceof ServerPlayer sp) || stack.isEmpty()) return;
        TagKey<net.minecraft.world.item.Item> starsteelTag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "ingots/starsteel"));
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (stack.is(starsteelTag) || "exile_tinkers:starsteel_ingot".equals(id)) {
            com.cybersicilian.exile_commons.world.SettlementData.get(sp.server).setFlag("realm/star_alloy");
        }
    }
}
