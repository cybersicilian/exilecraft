package com.cybersicilian.exile_core.food;

import org.jetbrains.annotations.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Vessels that cook on their own once loaded: a keg ferments for days after its brewer walks away, a cooking pot simmers
 * its meal while the cook is busy elsewhere. The brewer is the
 * last player to use the vessel (load it, open it, tap it), kept on its block entity; when a batch finishes, a mod hook
 * calls {@link #batchDone} and the brewer, if online, is credited through {@link Cooking#dishCooked} as at any
 * kitchen. Which blocks count is the block tag {@code exile_core:kitchen/vessels}; the hooks live in mixins.
 */
public final class Vessels {
    public static final TagKey<Block> VESSELS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kitchen/vessels"));

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(VESSELS)) return;
        BlockEntity be = event.getLevel().getBlockEntity(event.getPos());
        if (be == null || player.getUUID().equals(be.getData(ExileFood.VESSEL_COOK))) return;
        be.setData(ExileFood.VESSEL_COOK, player.getUUID());
        be.setChanged();
    }

    /** A batch finished in {@code vessel}: {@code result} (a copy is stamped) trains its brewer's Cooking. */
    public static void batchDone(BlockEntity vessel, ItemStack result) { batchDone(vessel, result, null); }

    /** As {@link #batchDone(BlockEntity, ItemStack)}, and also credits the brewer with niche {@code act} (Fermentation). */
    public static void batchDone(BlockEntity vessel, ItemStack result, @Nullable ResourceLocation act) {
        if (!(vessel.getLevel() instanceof ServerLevel level) || result.isEmpty()) return;
        ServerPlayer cook = brewer(vessel, level);
        if (cook == null) return;
        if (act != null) NicheActs.credit(cook, act, BuiltInRegistries.ITEM.getKey(result.getItem()), 0);
        Cooking.dishCooked(cook, result.copy(), level, null);
    }

    /**
     * The soft Cooking gate on a vessel's batch (#1085): Farmer's Delight's pot cooks on its own, so the gate the grid
     * crafts have ({@link RecipeSkills}, README rule 12) is paid as the meal finishes. True when a recipe_skills rule
     * names {@code recipe} and the brewer, below its level, botches it ({@link RecipeSkills.Rule#reach}): the vessel
     * knocks for the brewer ({@link RecipeSkills#botched}), who keeps the rule's XP, and the caller takes the meal back (the ingredients are spent). A batch with no
     * brewer online never botches.
     */
    public static boolean botches(BlockEntity vessel, ResourceLocation recipe) {
        if (!(vessel.getLevel() instanceof ServerLevel level)) return false;
        ServerPlayer cook = brewer(vessel, level);
        RecipeSkills.Rule rule = cook == null ? null : RecipeSkills.INSTANCE.rule(recipe);
        if (rule == null || (rule.allows(cook) && !rule.reach(cook).botches(level.random.nextDouble()))) return false;
        if (rule.xp() > 0) ExileXp.award(cook, rule.skill(), rule.xp());
        RecipeSkills.botched(cook, vessel.getBlockPos(), rule);
        return true;
    }

    /**
     * The recipe of machine type {@code type} that made {@code made} and that a recipe_skills rule names, for vessels
     * whose finishing hook sees only the dish (Farm & Charm's stove); null when none does.
     */
    @Nullable
    public static ResourceLocation machineRecipe(Level level, ResourceLocation type, ItemStack made) {
        RecipeType<?> want = BuiltInRegistries.RECIPE_TYPE.get(type);
        if (want == null) return null;
        for (RecipeHolder<?> h : level.getRecipeManager().getRecipes()) {
            if (h.value().getType() == want && h.value().getResultItem(level.registryAccess()).is(made.getItem())
                    && RecipeSkills.INSTANCE.rule(h.id()) != null) return h.id();
        }
        return null;
    }

    @Nullable
    private static ServerPlayer brewer(BlockEntity vessel, ServerLevel level) {
        UUID id = vessel.getData(ExileFood.VESSEL_COOK);
        return Util.NIL_UUID.equals(id) ? null : level.getServer().getPlayerList().getPlayer(id);
    }

    Vessels() {}
}
