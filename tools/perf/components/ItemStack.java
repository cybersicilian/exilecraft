package net.minecraft.world.item;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.world.level.ItemLike;

/** The four verify sites used by owo. Inventory, networking and validation are outside this fixture. */
public final class ItemStack {
    private final Item item;
    final PatchedDataComponentMap components;

    public ItemStack(ItemLike item, int count, PatchedDataComponentMap components) {
        this.item = item.asItem();
        this.components = components;
        this.item.verifyComponentsAfterLoad(this);
    }

    public Item getItem() { return item; }
    public DataComponentMap getComponents() { return components; }

    public void applyComponents(DataComponentPatch patch) {
        components.applyPatch(patch);
        item.verifyComponentsAfterLoad(this);
    }
    public void applyComponentsAndValidate(DataComponentPatch patch) {
        components.applyPatch(patch);
        item.verifyComponentsAfterLoad(this);
    }
    public void applyComponents(DataComponentMap map) {
        components.setAll(map);
        item.verifyComponentsAfterLoad(this);
    }
    public ItemStack copy() { return new ItemStack(item, 1, components.copy()); }
}
