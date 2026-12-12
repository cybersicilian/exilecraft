package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.gear.Wares;
import com.cybersicilian.exile_tinkers.prefab.LegendaryLoot;
import com.cybersicilian.exile_tinkers.prefab.Prefabs;
import com.cybersicilian.exile_tinkers.vessel.Vessels;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Tinkers builds where Apotheosis hands out gear (#2503; README rule 6, no vanilla gear). Two seams:
 * <ul>
 *   <li><b>Affix loot.</b> The pack's affix loot entries name bare Tinkers items ({@code exile_tinkers/affix_loot_entries},
 *       the vanilla ones are off). A bare Tinkers item is a broken shell, so {@link #built} makes it of the metal the
 *       world tier stands for ({@link #TIER_METAL}) before Apotheosis puts the rarity and affixes on it
 *       ({@code mixin/AffixLootBuildMixin}).</li>
 *   <li><b>Elites' and invaders' gear.</b> Apotheosis' gear sets name vanilla pieces. Tinkers' own mob equipment
 *       ({@code tinkering/mob_equipment}, gen_spawn_gear.py) swaps the vanilla spawn gear during the spawn; what is put on
 *       later, or on a mob no file names, is swapped here as the mob first joins the level ({@link #dress}). Each piece
 *       becomes the Tinkers piece the gear ledger names for it, of the metal its vanilla tier stood for (the same table
 *       as tools/progression/scrub_gear_loot.py), and keeps its affixes, rarity and gems.</li>
 * </ul>
 * Bows, crossbows and tridents stay vanilla on a mob, because its AI checks for the vanilla item; Frontier's cut drops
 * keep them from reaching a player (gen_spawn_gear.py says why).
 */
public final class TinkersBuilds {
    /** The vanilla tier a piece stood for, by its id's first word, to its Tinkers metal (scrub_gear_loot.py's TIER). */
    static final Map<String, String> METAL = Map.of("wooden", "wood", "stone", "rock", "iron", "iron", "golden", "rose_gold",
            "diamond", "cobalt", "netherite", "manyullyn", "leather", "copper", "chainmail", "iron", "turtle", "iron");
    /** The metal an affixed find is made of, by Apotheosis' world tier (which follows the act, {@link WorldTiers}). */
    static final Map<WorldTier, String> TIER_METAL = Map.of(WorldTier.HAVEN, "copper", WorldTier.FRONTIER, "iron",
            WorldTier.ASCENT, "steel", WorldTier.SUMMIT, "cobalt", WorldTier.PINNACLE, "manyullyn");

    /** Every prefab item, read once the registries are frozen. */
    @Nullable
    private static volatile Set<Item> PREFABS;

    private TinkersBuilds() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOW, TinkersBuilds::onJoin);
    }

    /** Whether {@code stack} is a Tinkers item that was never built: no materials, so no stats. */
    static boolean bare(ItemStack stack) {
        return stack.getItem() instanceof IModifiable
                && (!ToolStack.isInitialized(stack) || ToolStack.from(stack).getMaterials().isEmpty());
    }

    /** {@code stack} as found at {@code tier}: a bare Tinkers item is built of that tier's metal/crystal; anything else is itself. */
    public static ItemStack built(ItemStack stack, @Nullable WorldTier tier) {
        if (!bare(stack)) return stack;
        String metal = TIER_METAL.getOrDefault(tier == null ? WorldTier.FRONTIER : tier, "iron");
        String crystal = tier == null || tier == WorldTier.HAVEN ? "exile_tinkers:starglass" : "exile_tinkers:shardglass";
        ItemStack made = Wares.make(stack.getItem(), stack.getCount(), List.of("tconstruct:" + metal, crystal));
        keepApotheosis(stack, made);
        ApothBridge.sync(made);
        return made;
    }

    /** The Tinkers piece the gear ledger names for vanilla {@code path} (an id's path), or empty if it has none here. */
    static Optional<Item> piece(String path) {
        int cut = path.indexOf('_');
        String tier = cut < 0 ? "" : path.substring(0, cut);
        String kind = cut < 0 ? path : path.substring(cut + 1);
        String tool = switch (kind) {
            case "sword" -> "sword";
            case "pickaxe" -> "pickaxe";
            case "axe" -> "hand_axe";
            case "shovel" -> "mattock";
            case "hoe" -> "kama";
            case "helmet", "chestplate", "leggings", "boots" ->
                    (tier.equals("leather") || tier.equals("chainmail") ? "travelers_" : "plate_") + kind;
            default -> switch (path) {
                case "shield" -> "travelers_shield";
                case "mace" -> "sledge_hammer";
                default -> null;
            };
        };
        if (tool == null) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("tconstruct", tool));
    }

    /** The Tinkers build that stands in for vanilla gear {@code old}, or null if {@code old} isn't vanilla gear. */
    @Nullable
    public static ItemStack swap(ItemStack old) {
        if (old.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(old.getItem());
        if (!id.getNamespace().equals("minecraft")) return null;
        Optional<Item> piece = piece(id.getPath());
        if (piece.isEmpty()) return null;
        String metal = METAL.getOrDefault(id.getPath().substring(0, Math.max(0, id.getPath().indexOf('_'))), "iron");
        ItemStack made = Wares.make(piece.get(), old.getCount(), List.of("tconstruct:" + metal));
        keepApotheosis(old, made);
        ApothBridge.sync(made);
        return made;
    }

    /** Swaps every vanilla piece {@code mob} wears or holds for its Tinkers build; how many it swapped. */
    public static int dress(Mob mob) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack made = swap(mob.getItemBySlot(slot));
            if (made == null) continue;
            mob.setItemSlot(slot, made);
            n++;
        }
        return n;
    }

    /** A mob new to the world sheds its vanilla gear; one loaded from disk was dressed when it first came. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() && !e.getLevel().isClientSide() && e.getEntity() instanceof Mob mob) {
            dress(mob);
            gradeLegendaries(mob);
        }
    }

    /**
     * Grades the prefab pieces {@code mob} spawned in as found legendaries (Fine, Superior or Masterwork,
     * {@link LegendaryLoot#grade}): Immersive Armors' mob armour, now prefab sets (#3021,
     * {@code tinkering/mob_equipment/legendary_armor.json}), which Tinkers' mob equipment builds without a grade.
     * A piece already graded is left alone. How many it graded.
     */
    public static int gradeLegendaries(Mob mob) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = mob.getItemBySlot(slot);
            if (prefab(stack) && !graded(stack)) {
                LegendaryLoot.grade(stack, mob.getRandom());
                n++;
            }
        }
        return n;
    }

    private static boolean prefab(ItemStack stack) {
        if (!(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) return false;
        Set<Item> prefabs = PREFABS;
        if (prefabs == null) {
            prefabs = Prefabs.items().stream().map(i -> i.get().asItem()).collect(Collectors.toUnmodifiableSet());
            PREFABS = prefabs;
        }
        return prefabs.contains(stack.getItem());
    }

    private static boolean graded(ItemStack stack) {
        return ToolStack.from(stack).getModifiers().getModifiers().stream()
                .anyMatch(m -> m.getId().getPath().startsWith("quality_"));
    }

    /** Apotheosis' own data on {@code from} (rarity, affixes, sockets, gems), its name, and vessel found_deck go onto {@code to}. */
    private static void keepApotheosis(ItemStack from, ItemStack to) {
        if (from == to) return;
        for (TypedDataComponent<?> c : from.getComponents()) {
            ResourceLocation key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(c.type());
            if ((key != null && key.getNamespace().equals("apotheosis"))
                    || c.type() == DataComponents.CUSTOM_NAME
                    || c.type() == Vessels.FOUND_DECK.get()) {
                put(c, to);
            }
        }
    }

    private static <T> void put(TypedDataComponent<T> c, ItemStack to) {
        to.set(c.type(), c.value());
    }
}
