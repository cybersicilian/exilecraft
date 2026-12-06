package com.cybersicilian.exile_core.skills.passive;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * One flat-bonus row of a skill file as the kind that reads it sees it (docs/progression/passives.md, "How a row is
 * read"). The figure is never kept here: {@link com.cybersicilian.exile_core.skills.ExileSkills#bonus} reads it by
 * {@link #stat}, so a level change shows at once. Each kind uses only some of the filters; a filter left out matches
 * everything.
 *
 * @param entities the kind's creature filter: what a drop came from, what a hit lands on or came from, who notices
 *                 you, what you shoot
 * @param items    the kind's item filter: the tool held, what is eaten or drunk, what wears, a craft's output
 * @param trains   a drop row's {@code "blocks": "trains"}: any block whose break trains the stat's skill
 * @param per      an attribute's or effect time's sign and scale: the modifier is the bonus times this
 * @param perk     for a perk node's effect row ({@code "effects"} on a node): the node it needs, else null for a
 *                 skill's flat bonus row
 * @param value    a perk effect's figure while the node is held (a skill bonus row reads its figure by stat)
 */
public record Passive(String stat, Kind kind, List<Cue> when, @Nullable TagKey<Item> wearing, Scope scope,
                      @Nullable Match<Block> blocks, boolean trains, @Nullable Match<EntityType<?>> entities,
                      @Nullable Match<EntityType<?>> except, @Nullable Match<Item> items, boolean food,
                      @Nullable Match<DamageType> damage, @Nullable Match<MobEffect> effects, boolean harmful,
                      @Nullable ResourceLocation attribute, boolean add, double per, boolean regen, boolean ripe,
                      boolean noSilk, @Nullable String perk, double value) {

    /** Which part of Exile Core reads a row. {@link #CUSTOM} is a system's own reader, outside this package. */
    public enum Kind {
        CUSTOM, ATTRIBUTE, HARM, DAMAGE, DROPS, BREAK_SPEED, USE_SPEED, HEAL, UNSEEN, LAUNCH, STAMINA, WEAR, EFFECT_TIME, SAVE;

        static Kind of(String id) { return valueOf(id.toUpperCase(Locale.ROOT)); }
    }

    /** Whose bonus it is: yours, the best one near an ally (an aura), your tamed animals', or your mount's. */
    public enum Scope { SELF, ALLIES, PETS, MOUNT }

    /** A registry entry by id, or a tag of them ({@code "#ns:path"}). */
    public record Match<T>(@Nullable TagKey<T> tag, @Nullable ResourceLocation id) {
        static <T> Match<T> of(ResourceKey<? extends Registry<T>> registry, String text) {
            return text.startsWith("#") ? new Match<>(TagKey.create(registry, ResourceLocation.parse(text.substring(1))), null)
                    : new Match<>(null, ResourceLocation.parse(text));
        }

        public boolean test(Holder<T> holder) { return tag != null ? holder.is(tag) : holder.is(id); }
    }

    /** The row's reading, or null for a custom row (its own system reads the stat by name). */
    @Nullable
    public static Passive parse(JsonObject row) { return parse(row, null, 0); }

    /**
     * A perk node's effect row: the same fields as a bonus row, but with {@code "value"} as its figure, held while the
     * node is (docs/progression/passives.md, "Perk effects"). {@code index} tells two rows of one node apart.
     */
    public static Passive perk(JsonObject row, String nodeId, int index) {
        Passive p = parse(row, nodeId, index);
        if (p == null || p.kind() == Kind.SAVE) throw new IllegalArgumentException("a perk effect can't be " + (p == null ? "custom" : "save"));
        return p;
    }

    @Nullable
    private static Passive parse(JsonObject row, @Nullable String perk, int index) {
        String stat = perk != null ? perk + "/" + index : row.get("stat").getAsString();
        Kind kind = row.has("kind") ? Kind.of(row.get("kind").getAsString()) : Kind.CUSTOM;
        if (kind == Kind.CUSTOM) return null;
        List<Cue> when = new ArrayList<>();
        TagKey<Item> wearing = null;
        if (row.has("when")) for (JsonElement e : row.getAsJsonArray("when")) {
            String cue = e.getAsString();
            if (cue.startsWith("wearing:")) wearing = TagKey.create(Registries.ITEM, ResourceLocation.parse(cue.substring(9)));
            else when.add(Cue.of(cue));
        }
        String blocks = str(row, "blocks");
        String creatures = switch (kind) {
            case HARM -> str(row, "from");
            case DAMAGE -> str(row, "to");
            case UNSEEN -> str(row, "by");
            case LAUNCH -> str(row, "shots");
            case DROPS -> str(row, "mobs");
            default -> null;
        };
        String things = switch (kind) {
            case BREAK_SPEED -> str(row, "tool");
            case SAVE -> str(row, "outputs");
            case USE_SPEED, WEAR -> str(row, "items");
            default -> null;
        };
        String effects = str(row, "effects");
        String scope = switch (kind) {
            case HARM -> str(row, "to");
            case DAMAGE, STAMINA -> str(row, "by");
            case ATTRIBUTE -> str(row, "on");
            default -> null;
        };
        return new Passive(stat, kind, List.copyOf(when), wearing,
                scope == null || scope.startsWith("#") || scope.equals("self") ? Scope.SELF : Scope.valueOf(scope.toUpperCase(Locale.ROOT)),
                blocks == null || blocks.equals("trains") ? null : Match.of(Registries.BLOCK, blocks), "trains".equals(blocks),
                creatures == null || creatures.equals("allies") || creatures.equals("pets") ? null : Match.of(Registries.ENTITY_TYPE, creatures),
                str(row, "except") == null ? null : Match.of(Registries.ENTITY_TYPE, str(row, "except")),
                things == null || things.equals("food") ? null : Match.of(Registries.ITEM, things), "food".equals(things),
                str(row, "damage") == null ? null : Match.of(Registries.DAMAGE_TYPE, str(row, "damage")),
                effects == null || effects.equals("harmful") ? null : Match.of(Registries.MOB_EFFECT, effects), "harmful".equals(effects),
                str(row, "attribute") == null ? null : ResourceLocation.parse(str(row, "attribute")),
                "add".equals(str(row, "op")), row.has("per") ? row.get("per").getAsDouble() : 1.0,
                flag(row, "regen"), flag(row, "ripe"), flag(row, "no_silk"),
                perk, perk != null ? row.get("value").getAsDouble() : 0);
    }

    private static String str(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsString() : null; }

    private static boolean flag(JsonObject o, String k) { return o.has(k) && o.get(k).getAsBoolean(); }
}
