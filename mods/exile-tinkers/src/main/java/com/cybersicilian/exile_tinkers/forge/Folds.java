package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.FoldPattern;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Folding (#302; design doc "Heat and shape", Smithing 30): one ingot of a second metal laid on a piece before the
 * first blow is folded into it, and the part comes off the anvil patterned with its layers ({@link FoldPattern}, drawn
 * through the part's marks). A smith with the Damascus perk ({@link Smith#DAMASCUS}) also gives it the fold's trait, a
 * modifier on the tool it goes into ({@code exile_tinkers:fold_<id>}).
 *
 * <p>Rows are data, {@code exile/forging/folds/<id>.json}, read with the rest of {@link ForgeTable}: {@code metal} (the
 * forging metal row folded) and {@code with} (the ingot tags it folds with). The row's id names its pattern, so
 * {@code folds/damascus.json} folds as Damascus.
 */
public final class Folds {
    public record Fold(ResourceLocation id, ResourceLocation metal, List<TagKey<Item>> with) {
        public boolean folds(ForgeTable.Metal base, ItemStack held) {
            return base.id().equals(metal) && with.stream().anyMatch(held::is);
        }

        public FoldPattern pattern() {
            return FoldPattern.of(id.getPath());
        }
    }

    private static volatile List<Fold> folds = List.of();

    private Folds() {
    }

    /** A {@code folds/<id>.json} row. */
    static Fold parse(ResourceLocation file, JsonObject json) {
        List<TagKey<Item>> with = new ArrayList<>();
        for (JsonElement e : json.getAsJsonArray("with")) {
            with.add(TagKey.create(Registries.ITEM, ResourceLocation.parse(e.getAsString())));
        }
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(file.getNamespace(),
                file.getPath().substring("folds/".length()));
        return new Fold(id, ResourceLocation.parse(json.get("metal").getAsString()), List.copyOf(with));
    }

    static void set(List<Fold> rows) {
        folds = List.copyOf(rows);
    }

    /** The fold {@code held} makes with a piece of {@code base}, if it is one of its partners. */
    public static Optional<Fold> with(ForgeTable.Metal base, ItemStack held) {
        return held.isEmpty() ? Optional.empty() : folds.stream().filter(f -> f.folds(base, held)).findFirst();
    }

    /** The trait a fold gives the tool, {@code exile_tinkers:fold_<id>}. */
    public static ModifierId modifier(ResourceLocation fold) {
        return new ModifierId(ExileTinkers.id("fold_" + fold.getPath()));
    }
}
