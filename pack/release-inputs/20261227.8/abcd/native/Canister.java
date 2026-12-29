package trial;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

final class Canister extends BucketItem {
    final boolean lava;
    Canister(String key){
        super(key.equals("tank_lava")?Fluids.LAVA:key.equals("tank_water")?Fluids.WATER:Fluids.EMPTY,new Properties().stacksTo(16));
        lava=key.equals("tank_lava");
    }
    public int getBurnTime(ItemStack stack,RecipeType<?> recipe){return lava?20000:0;}
    public boolean hasCraftingRemainingItem(ItemStack stack){return !Arms.key(stack).equals("cgs:tank_empty");}
    public ItemStack getCraftingRemainingItem(ItemStack stack){
        return hasCraftingRemainingItem(stack)?new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("cgs:tank_empty"))):ItemStack.EMPTY;
    }
}
