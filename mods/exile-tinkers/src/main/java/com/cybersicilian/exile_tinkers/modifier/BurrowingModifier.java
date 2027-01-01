package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * Burrowing, the corrodent teeth's verb (Alex's Caves, Act 6, #347): the teeth that chew the Forlorn Hollows open, set
 * in a bow or crossbow. Its arrows bore through up to five blocks no harder than deepslate before they stop, as Alex's
 * Caves' cut burrowing arrow did, so a shot opens a hole to look or crawl through. The teeth chew what they bore: it
 * drops nothing, so it is no way to mine. Blocks with contents, ores, unbreakable blocks and the rest of
 * {@code #exile_tinkers:unburrowable} hold; a player's arrow respects claims and spawn protection, and a
 * mob's respects mob griefing.
 */
public final class BurrowingModifier extends NoLevelsModifier implements ProjectileHitModifierHook {
    /** Blocks one arrow bores through. */
    static final int BLOCKS = 5;
    /** The hardest block it bores (deepslate). */
    static final float MAX_HARDNESS = 3.0F;
    public static final TagKey<Block> UNBURROWABLE = TagKey.create(Registries.BLOCK, ExileTinkers.id("unburrowable"));

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public boolean onProjectileHitsBlock(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
            Projectile projectile, BlockHitResult hit, @Nullable LivingEntity attacker) {
        int dug = persistentData.getInt(modifier.getId());
        if (projectile.level().isClientSide || dug >= BLOCKS || !burrow(projectile.level(), hit.getBlockPos(), attacker)) {
            return false;
        }
        persistentData.putInt(modifier.getId(), dug + 1);
        return true; // the impact is cancelled: the arrow flies on through the hole
    }

    /** Breaks the block at {@code pos} for {@code shooter} if an arrow can bore it; whether it did. */
    static boolean burrow(Level level, BlockPos pos, @Nullable Entity shooter) {
        BlockState state = level.getBlockState(pos);
        if (!borable(level, pos, state) || !allowed(level, pos, state, shooter)) {
            return false;
        }
        return level.destroyBlock(pos, false, shooter);
    }

    static boolean borable(Level level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        if (state.isAir() || hardness < 0 || hardness > MAX_HARDNESS || state.hasBlockEntity()
                || state.is(UNBURROWABLE)) return false;
        return com.cybersicilian.exile_core.matter.MaterialBlocks.workHardness(level,pos,state,hardness)<=MAX_HARDNESS;
    }

    private static boolean allowed(Level level, BlockPos pos, BlockState state, @Nullable Entity shooter) {
        if (shooter instanceof Player player) {
            return player.mayBuild() && level.mayInteract(player, pos)
                    && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
        }
        return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
}
