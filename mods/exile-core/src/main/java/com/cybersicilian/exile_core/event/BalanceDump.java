package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * {@code /exile balance dump} (operators, #2250): every registered living entity's native attributes (its defaults,
 * before any modifier) to {@code exile-balance/attributes.json} in the server folder, schema
 * {@code exile.attributes/1}. Run once per mod change; {@code tools/progression/mob_budgets.py --dump} reads it, writes
 * each creature's multipliers and fails on a hostile mob with no role or outside its window.
 */
final class BalanceDump {
    private static final Map<String, Holder<Attribute>> READ = Map.of(
            "max_health", Attributes.MAX_HEALTH, "attack_damage", Attributes.ATTACK_DAMAGE, "armor", Attributes.ARMOR,
            "armor_toughness", Attributes.ARMOR_TOUGHNESS, "movement_speed", Attributes.MOVEMENT_SPEED,
            "follow_range", Attributes.FOLLOW_RANGE, "knockback_resistance", Attributes.KNOCKBACK_RESISTANCE);

    private BalanceDump() {}

    static void init(IEventBus game) {
        game.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("balance").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("dump").executes(BalanceDump::dump)))));
    }

    @SuppressWarnings("unchecked")
    private static int dump(CommandContext<CommandSourceStack> c) {
        JsonArray rows = new JsonArray();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!DefaultAttributes.hasSupplier(type)) continue;
            AttributeSupplier attrs = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            JsonObject row = new JsonObject();
            row.addProperty("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            row.addProperty("category", type.getCategory().getName());
            row.addProperty("boss", type.is(Tags.EntityTypes.BOSSES) || type.is(PartyScaling.SCALED));
            MobBudgets.INSTANCE.roleOf(type).ifPresent(role -> row.addProperty("role", role));
            READ.forEach((name, attr) -> {
                if (attrs.hasAttribute(attr)) row.addProperty(name, attrs.getBaseValue(attr));
            });
            rows.add(row);
        }
        JsonObject root = new JsonObject();
        root.addProperty("schema", "exile.attributes/1");
        root.add("entities", rows);
        Path file = c.getSource().getServer().getServerDirectory().resolve("exile-balance").resolve("attributes.json")
                .toAbsolutePath().normalize();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root),
                    StandardCharsets.UTF_8);
        } catch (IOException ex) {
            ExileCore.LOGGER.error("Balance dump failed", ex);
            c.getSource().sendFailure(Component.literal("Could not write " + file + ": " + ex.getMessage()));
            return 0;
        }
        int n = rows.size();
        c.getSource().sendSuccess(() -> Component.literal(n + " living entities written to " + file), false);
        return n;
    }
}
