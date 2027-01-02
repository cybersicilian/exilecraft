package com.cybersicilian.exile_core.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Identifies the actual registered job that paid for saved work. Never supplies a recipe,
 * inventory, or energy. In particular, a temporary package recipe cannot use this path.
 */
public final class WiredRecipe {
    private WiredRecipe() {}

    public static CompoundTag describe(ServerLevel level,RecipeHolder<?> match) {
        if (match==null || level.getRecipeManager().byKey(match.id())
                .filter(h->h.value()==match.value()).isEmpty()) return null;
        var ops=level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        try {
            var body=Recipe.CODEC.encodeStart(ops,match.value()).result();
            if (body.isEmpty()) return null;
            var tag=new CompoundTag();
            tag.putString("id",match.id().toString());
            tag.put("recipe",body.get());
            return tag;
        } catch (RuntimeException unsupported) {
            // A provider can expose a recipe for which no persistent encoding exists.
            return null;
        }
    }

    public static boolean matches(CompoundTag saved,CompoundTag actual,int progress) {
        return progress>0 && saved!=null && actual!=null && saved.getInt("paid")==progress
                && !actual.getString("id").isBlank() && saved.getString("id").equals(actual.getString("id"))
                && actual.contains("recipe") && actual.get("recipe").equals(saved.get("recipe"));
    }

    public static CompoundTag checkpoint(CompoundTag job,int progress) {
        var copy=job.copy();
        copy.putInt("paid",progress);
        return copy;
    }
}
