package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Storage has a grade (Ian, 2026-12-12, #3436; docs/plans/graded-storage-and-hearths.md § 1): a container made at a
 * bench comes out at the bench's grade, Rough to Masterwork ({@link ForgeQuality}, the station ladder's
 * {@code crafting/TierWork.grade}). Each grade adds a small step of slots and one trait, cumulative:
 *
 * The slots a container is registered with are its Plain size; Rough is one step less.
 *
 * <ul>
 *   <li>Rough: base slots; <b>draughty</b>, its food spoils at least at a warm room's rate.</li>
 *   <li>Plain: one step; the baseline.</li>
 *   <li>Fine: two steps; <b>sealed</b>, its food keeps at least at a cellar's rate wherever it stands.</li>
 *   <li>Superior: three steps; <b>faced</b>, its front shows what it holds most of.</li>
 *   <li>Masterwork: four steps; <b>carried</b>, it breaks into its item with its contents inside.</li>
 * </ul>
 *
 * The grade rides on the item ({@link #GRADE}) and on the block entity, which {@code KeepsState} carries back to the
 * item when it is broken. An item with no grade is Plain, so every container made before this keeps its size.
 */
public final class StorageGrade {
    private StorageGrade() {}

    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** A container's grade, as a {@link ForgeQuality} ordinal (0 Rough .. 4 Masterwork). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GRADE =
            COMPONENTS.registerComponentType("storage_grade", b -> b.persistent(Codec.intRange(0, 4)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The grade of an unmarked container. */
    public static final ForgeQuality DEFAULT = ForgeQuality.PLAIN;

    /** The grade at ordinal {@code i}, clamped. */
    public static ForgeQuality at(int i) {
        ForgeQuality[] all = ForgeQuality.values();
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }

    /** The grade an item carries: its component, else the kept block state's (KeepsState), else Plain. */
    public static ForgeQuality of(ItemStack stack) {
        Integer g = stack.get(GRADE.get());
        if (g != null) return at(g);
        net.minecraft.world.item.component.CustomData kept = stack.get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA);
        if (kept != null && kept.contains(KEY)) return at(kept.copyTag().getInt(KEY));
        return DEFAULT;
    }

    /** The block entity's save key for its grade. */
    public static final String KEY = "Grade";

    /** Whether this item is a graded container (one of our item stores, not a rack, shelf or ammo store). */
    public static boolean graded(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof StorageBoxBlock box && box.graded();
    }

    /** Marks a made container with the grade its bench gave it; a Plain one stays unmarked, so it stacks with old ones. */
    public static void stamp(ItemStack stack, ForgeQuality grade) {
        if (!graded(stack)) return;
        if (grade == DEFAULT) stack.remove(GRADE.get());
        else stack.set(GRADE.get(), grade.ordinal());
    }

    /**
     * The grade a store comes out at when its maker's skill is {@code level} and its recipe asks {@code needs}
     * ({@code exile/recipe_skills/pack_storage.json}): one grade rougher below the recipe's level, never under Rough. So
     * a chest made by hand at Construction 3 is Rough; a crate, which asks nothing, is Plain.
     */
    public static ForgeQuality made(ForgeQuality bench, int level, int needs) {
        return level >= needs ? bench : at(bench.ordinal() - 1);
    }

    /** Steps of slots a grade adds: none at Rough, one per grade above it. */
    public static int steps(ForgeQuality grade) { return grade.ordinal(); }

    /** The slots a container with {@code base} slots and {@code step} per grade has at {@code grade}. */
    public static int slots(int base, int step, ForgeQuality grade) { return base + step * steps(grade); }

    /** The most slots a container with this base and step can reach (Masterwork). */
    public static int most(int base, int step) { return slots(base, step, ForgeQuality.MASTERWORK); }

    /** Rough: food in it spoils at least at a warm room's rate. */
    public static boolean draughty(ForgeQuality g) { return g == ForgeQuality.ROUGH; }

    /** Fine and up: food in it keeps at least at a cellar's rate. */
    public static boolean sealed(ForgeQuality g) { return g.atLeast(ForgeQuality.FINE); }

    /** Superior and up: its front shows what it holds most of. */
    public static boolean faced(ForgeQuality g) { return g.atLeast(ForgeQuality.SUPERIOR); }

    /** Masterwork: broken, it keeps its contents inside its item. */
    public static boolean carried(ForgeQuality g) { return g == ForgeQuality.MASTERWORK; }

    /** The storage class food in a container of this grade ages at, given its room's. */
    public static Spoilage.Storage keeps(Spoilage.Storage room, ForgeQuality g) {
        if (draughty(g) && room.rate() < Spoilage.Storage.WARM.rate()) return Spoilage.Storage.WARM;
        if (sealed(g) && room.rate() > Spoilage.Storage.CELLAR.rate()) return Spoilage.Storage.CELLAR;
        return room;
    }

    /** The tooltip lines: the grade, then each trait it has (the slots line is the block's own). */
    public static void describe(ForgeQuality g, List<Component> lines) {
        lines.add(Component.translatable("exile_core.storage.grade." + g.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        if (draughty(g)) lines.add(Component.translatable("exile_core.storage.trait.draughty").withStyle(ChatFormatting.DARK_GRAY));
        if (sealed(g)) lines.add(Component.translatable("exile_core.storage.trait.sealed").withStyle(ChatFormatting.DARK_GRAY));
        if (faced(g)) lines.add(Component.translatable("exile_core.storage.trait.faced").withStyle(ChatFormatting.DARK_GRAY));
        if (carried(g)) lines.add(Component.translatable("exile_core.storage.trait.carried").withStyle(ChatFormatting.DARK_GRAY));
    }
}
