package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Bonus skill levels from gear (Ian, 2026-12-05: "extend the apothic modifiers to actually give flat level bonuses to
 * skills as well (which can go above 99 to increase the scaling passive bonuses)"). One attribute per skill,
 * {@code exile_core:skill_level.<skill>}, on every player, so anything that grants attributes grants levels with no
 * code of its own: Apotheosis affixes and gems, Curios, Tinkers modifiers, an item's own attribute modifiers (Rhev
 * Boul's knacks, docs/emporium.md).
 *
 * <p>Bonus levels feed the skill's flat bonus only ({@link ExileSkills#bonus}, {@code FlatBonus.scale(level, bonus)}),
 * on past 99, up to {@link #MOST} on top. Perks, gates, XP and the character level read the trained level.
 *
 * <p>The attributes are registered at start-up for every skill file in Exile Core's own jar
 * ({@code data/exile_core/exile/skills}), so a niche skill added there gets one with no code. A skill that only a
 * datapack adds has none (registries close before datapacks load).
 */
public final class SkillLevels {
    /** The most bonus levels a skill takes from gear, all sources together. */
    public static final int MOST = 50;
    /** The lang key of a modifier's line: "+3 Mining". */
    public static final String LINE = "attribute.exile_core.skill_level.line";

    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, ExileCore.MODID);
    private static final Map<String, DeferredHolder<Attribute, Attribute>> BY_SKILL = new LinkedHashMap<>();

    private SkillLevels() {}

    public static void init(IEventBus modBus) {
        for (String id : skillIds()) BY_SKILL.put(id, ATTRIBUTES.register(path(id), () -> new Levels(id)));
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent e) -> {
            for (EntityType<? extends LivingEntity> type : e.getTypes()) {
                for (DeferredHolder<Attribute, Attribute> h : BY_SKILL.values()) {
                    if (!e.has(type, h)) e.add(type, h);
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} skill level attributes", BY_SKILL.size());
    }

    /** The registry path of a skill's attribute: {@code skill_level.<skill>}. */
    public static String path(String skillId) { return "skill_level." + skillId; }

    /** The attribute id of a skill's bonus levels, for data (affixes, modifiers). */
    public static ResourceLocation id(String skillId) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path(skillId));
    }

    /** The skills that take bonus levels, in id order. */
    public static List<String> skills() { return List.copyOf(BY_SKILL.keySet()); }

    /** The attribute of a skill's bonus levels, if it has one. */
    public static Optional<Holder<Attribute>> attribute(String skillId) {
        DeferredHolder<Attribute, Attribute> h = BY_SKILL.get(skillId);
        return h == null || !h.isBound() ? Optional.empty() : Optional.of(h);
    }

    /** The bonus levels {@code entity} has in a skill from what it wears and holds, 0 to {@link #MOST}. */
    public static int of(LivingEntity entity, Skill skill) {
        Holder<Attribute> h = attribute(skill.id()).orElse(null);
        if (h == null) return 0;
        AttributeInstance inst = entity.getAttribute(h);
        if (inst == null) return 0;
        return (int) Math.max(0, Math.min(MOST, Math.floor(inst.getValue() + 1e-6)));
    }

    /** Skill ids from Exile Core's skill files; the core skills if the folder can't be read. */
    private static List<String> skillIds() {
        TreeSet<String> ids = new TreeSet<>();
        for (Skill s : Skill.core()) ids.add(s.id());
        try {
            Path dir = ModList.get().getModFileById(ExileCore.MODID).getFile()
                    .findResource("data", ExileCore.MODID, "exile", "skills");
            if (Files.isDirectory(dir)) {
                try (Stream<Path> files = Files.list(dir)) {
                    files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".json"))
                            .map(n -> n.substring(0, n.length() - 5)).filter(n -> n.matches("[a-z][a-z0-9_]*"))
                            .forEach(ids::add);
                }
            }
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("Exile Core: skill files unreadable, bonus levels for core skills only ({})", e.toString());
        }
        return List.copyOf(ids);
    }

    /** A skill's bonus levels: whole levels, 0 to {@link #MOST}, and a tooltip line that names the skill. */
    static final class Levels extends RangedAttribute {
        private final String skill;

        Levels(String skill) {
            super("attribute.exile_core.skill_level", 0, 0, MOST);
            this.skill = skill;
            setSyncable(true);
        }

        @Override
        public MutableComponent toComponent(AttributeModifier modifier, TooltipFlag flag) {
            double amount = modifier.amount();
            if (modifier.operation() != AttributeModifier.Operation.ADD_VALUE) {
                return super.toComponent(modifier, flag);
            }
            String figure = (amount >= 0 ? "+" : "") + net.neoforged.neoforge.common.extensions.IAttributeExtension.FORMAT.format(amount);
            return Component.translatable(LINE, figure, SkillTable.name(skill))
                    .withStyle(amount >= 0 ? ChatFormatting.BLUE : ChatFormatting.RED);
        }
    }
}
