package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.data.ActXpTable;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Making something at a station pays the station's {@code exile/act_xp} row (#1030), so a new station is a data row,
 * not code, wherever its mod already reports the craft:
 * <ul>
 *   <li>{@link #crafted}: any recipe a mod credits to a player through vanilla's {@code triggerRecipeCrafted} (the hook
 *   behind the "recipe crafted" advancement trigger) pays the row named by its <b>recipe type</b>, with the recipe id as
 *   the subject. Botania's mana pool, petal apothecary, runic altar and terra plate all report this way; the crafting
 *   table and furnace do too, and their types simply have no row (crafting XP is {@code recipe_skills}' job).</li>
 *   <li>{@link #near}: a station that runs on its own (a blood altar) pays the nearest player tending it.</li>
 * </ul>
 * Stations that report nothing (Ars' apparatus, scribe's table and ritual brazier) call {@link ActXpTable#award}
 * from a compat mixin. Fake players train nothing ({@link com.cybersicilian.exile_core.data.ExileXp#award}).
 */
public final class StationActs {
    /** How far from a self-running station its tender may stand. */
    public static final double TENDING = 8;

    private StationActs() {}

    /** From {@code mixin.RecipeCraftedActMixin}. */
    public static long crafted(ServerPlayer player, RecipeHolder<?> recipe) {
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType());
        return type == null ? 0 : ActXpTable.award(player, type, recipe.id(), 0);
    }

    /** Pays {@code act} to the nearest survival player within {@link #TENDING} blocks of {@code pos}, if any. */
    public static long near(ServerLevel level, BlockPos pos, ResourceLocation act, @Nullable ResourceLocation subject, int lvl) {
        var p = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, TENDING,
                EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        return p instanceof ServerPlayer sp ? ActXpTable.award(sp, act, subject, lvl) : 0;
    }
}
