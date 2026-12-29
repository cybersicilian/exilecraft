package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.extensions.IAttributeExtension;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Direct skill-stat attributes ({@code exile_core:skill_stat.<skill>.<stat>}) and system-hook attributes
 * ({@code exile_core:skill_hook.<hook>}) attached to all {@link LivingEntity} types (#3425). Items, gems, and
 * elite mob templates grant these directly through Apotheosis without needing a full skill progression level.
 */
public final class SkillStats {
    public static final double MOST_STAT = 100.0;
    public static final double MOST_HOOK = 100.0;
    public static final String STAT_LINE = "attribute.exile_core.skill_stat.line";

    public static final String STAMINA_ON_HIT = "stamina_on_hit";
    public static final String STAMINA_ON_BLOCK = "stamina_on_block";
    public static final String STAMINA_ON_KILL = "stamina_on_kill";
    public static final String ADRENALINE_RATE = "adrenaline_rate";
    public static final String SKILL_XP_GAIN = "skill_xp_gain";
    public static final String WIELD_EASE = "wield_ease";
    public static final String REACH_EASE = "reach_ease";

    public static final List<String> HOOKS = List.of(
            STAMINA_ON_HIT,
            STAMINA_ON_BLOCK,
            STAMINA_ON_KILL,
            ADRENALINE_RATE,
            SKILL_XP_GAIN,
            WIELD_EASE,
            REACH_EASE);

    private static final Set<String> PERCENT_HOOKS = Set.of(ADRENALINE_RATE, SKILL_XP_GAIN);
    private static final Set<String> COUNT_STATS = Set.of(
            "agility.safe_fall",
            "construction.reach",
            "cooking.quality",
            "falling.safe_fall",
            "fishing.power",
            "gemcutting.quality",
            "gunsmithing.quality",
            "reading.reach",
            "smithing.quality",
            "swimming.breath");

    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, ExileCore.MODID);
    private static final Map<String, DeferredHolder<Attribute, Attribute>> BY_STAT = new LinkedHashMap<>();
    private static final Map<String, DeferredHolder<Attribute, Attribute>> BY_HOOK = new LinkedHashMap<>();

    // Only the player needs these server-computed values for local movement, mining and menu prediction.
    // They are separate from gear stats so refreshing them can never feed a previous value back in.
    public static final Map<String, DeferredHolder<Attribute, Attribute>> PREDICTED = Map.of(
            "helm.boat_ship_speed", predicted("helm"),
            "undertaking.speed_opening_graves", predicted("undertaking"),
            "enchanting.shelf_power", predicted("enchanting"),
            "siegecraft.reload", predicted("siegecraft"));

    private static DeferredHolder<Attribute, Attribute> predicted(String skill) {
        return ATTRIBUTES.register("skill_effect." + skill, () ->
                new RangedAttribute("attribute.exile_core.skill_effect." + skill, 0, 0, MOST_STAT).setSyncable(true));
    }

    public static double predicted(LivingEntity player, String stat) {
        if (player == null) return 0;
        if (player instanceof net.minecraft.server.level.ServerPlayer p) return ExileSkills.bonus(p, stat);
        AttributeInstance a = player.getAttribute(PREDICTED.get(stat));
        return a == null ? 0 : a.getValue();
    }

    private SkillStats() {}

    public static void init(IEventBus modBus) {
        for (String stat : skillStats()) {
            BY_STAT.put(stat, ATTRIBUTES.register(statPath(stat), () -> new StatAttr(stat, !COUNT_STATS.contains(stat))));
        }
        for (String hook : HOOKS) {
            BY_HOOK.put(hook, ATTRIBUTES.register(hookPath(hook), () -> new HookAttr(hook, PERCENT_HOOKS.contains(hook))));
        }
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent e) -> {
            for (var attr : PREDICTED.values()) e.add(EntityType.PLAYER, attr);
            for (EntityType<? extends LivingEntity> type : e.getTypes()) {
                for (DeferredHolder<Attribute, Attribute> h : BY_STAT.values()) {
                    if (!e.has(type, h)) e.add(type, h);
                }
                for (DeferredHolder<Attribute, Attribute> h : BY_HOOK.values()) {
                    if (!e.has(type, h)) e.add(type, h);
                }
            }
        });
        ExileXp.boost(player -> 1.0 + Math.max(0.0, hook(player, SKILL_XP_GAIN)));
        ExileCore.LOGGER.info("Exile Core: {} skill stat attributes, {} hook attributes", BY_STAT.size(), BY_HOOK.size());
    }

    public static String statPath(String stat) { return "skill_stat." + stat; }

    public static String hookPath(String hook) { return "skill_hook." + hook; }

    public static ResourceLocation statId(String stat) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, statPath(stat));
    }

    public static ResourceLocation hookId(String hook) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, hookPath(hook));
    }

    public static List<String> stats() { return List.copyOf(BY_STAT.keySet()); }

    public static List<String> hooks() { return List.copyOf(BY_HOOK.keySet()); }

    public static Optional<Holder<Attribute>> statAttribute(String stat) {
        DeferredHolder<Attribute, Attribute> h = BY_STAT.get(stat);
        return h == null || !h.isBound() ? Optional.empty() : Optional.of(h);
    }

    public static Optional<Holder<Attribute>> hookAttribute(String hook) {
        DeferredHolder<Attribute, Attribute> h = BY_HOOK.get(hook);
        return h == null || !h.isBound() ? Optional.empty() : Optional.of(h);
    }

    public static double stat(LivingEntity entity, String stat) {
        if (entity == null || stat == null) return 0.0;
        Holder<Attribute> h = statAttribute(stat).orElse(null);
        if (h == null) return 0.0;
        AttributeInstance inst = entity.getAttribute(h);
        return inst == null ? 0.0 : inst.getValue();
    }

    public static double hook(LivingEntity entity, String hook) {
        if (entity == null || hook == null) return 0.0;
        Holder<Attribute> h = hookAttribute(hook).orElse(null);
        if (h == null) return 0.0;
        AttributeInstance inst = entity.getAttribute(h);
        return inst == null ? 0.0 : inst.getValue();
    }

    private static List<String> skillStats() {
        TreeSet<String> ids = new TreeSet<>();
        try {
            Path dir = ModList.get().getModFileById(ExileCore.MODID).getFile()
                    .findResource("data", ExileCore.MODID, "exile", "skills");
            if (Files.isDirectory(dir)) {
                try (Stream<Path> files = Files.list(dir)) {
                    files.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().forEach(f -> {
                        try (Reader r = Files.newBufferedReader(f)) {
                            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                            if (o.has("bonuses") && o.get("bonuses").isJsonArray()) {
                                for (JsonElement el : o.getAsJsonArray("bonuses")) {
                                    JsonObject b = el.getAsJsonObject();
                                    if (b.has("stat")) {
                                        String stat = b.get("stat").getAsString();
                                        if (stat.matches("[a-z][a-z0-9_]*\\.[a-z0-9_]+")) ids.add(stat);
                                    }
                                }
                            }
                        } catch (IOException | RuntimeException ex) {
                            ExileCore.LOGGER.warn("Exile Core: unreadable bonuses in {} ({})", f.getFileName(), ex.toString());
                        }
                    });
                }
            }
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("Exile Core: skill bonus files unreadable ({})", e.toString());
        }
        return List.copyOf(ids);
    }

    static final class StatAttr extends RangedAttribute {
        private final String stat;
        private final boolean percent;

        StatAttr(String stat, boolean percent) {
            super("attribute.exile_core.skill_stat." + stat, 0.0, -MOST_STAT, MOST_STAT);
            this.stat = stat;
            this.percent = percent;
            setSyncable(true);
        }

        @Override
        public MutableComponent toComponent(AttributeModifier modifier, TooltipFlag flag) {
            if (!percent || modifier.operation() != AttributeModifier.Operation.ADD_VALUE) {
                return super.toComponent(modifier, flag);
            }
            double pct = modifier.amount() * 100.0;
            String figure = (pct >= 0 ? "+" : "") + IAttributeExtension.FORMAT.format(pct) + "%";
            return Component.translatableWithFallback(STAT_LINE, "%s %s", figure,
                            Component.translatableWithFallback(getDescriptionId(), SkillTable.bonusText(stat)))
                    .withStyle(modifier.amount() >= 0 ? ChatFormatting.BLUE : ChatFormatting.RED);
        }
    }

    static final class HookAttr extends RangedAttribute {
        private final boolean percent;

        HookAttr(String hook, boolean percent) {
            super("attribute.exile_core.skill_hook." + hook, 0.0, -MOST_HOOK, MOST_HOOK);
            this.percent = percent;
            setSyncable(true);
        }

        @Override
        public MutableComponent toComponent(AttributeModifier modifier, TooltipFlag flag) {
            if (!percent || modifier.operation() != AttributeModifier.Operation.ADD_VALUE) {
                return super.toComponent(modifier, flag);
            }
            double pct = modifier.amount() * 100.0;
            String figure = (pct >= 0 ? "+" : "") + IAttributeExtension.FORMAT.format(pct) + "%";
            return Component.translatableWithFallback(STAT_LINE, "%s %s", figure, Component.translatable(getDescriptionId()))
                    .withStyle(modifier.amount() >= 0 ? ChatFormatting.BLUE : ChatFormatting.RED);
        }
    }
}
