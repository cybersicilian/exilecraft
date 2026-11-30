package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.BlockInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Zanite's trait (#633): a piton. Use a zanite tool on a block while falling and it bites in: the fall stops and
 * the fall distance is forgiven. Held against a wall it lets you down in steps, so a slip off an Aether island is
 * survivable if there is rock to reach. A verb, not a number: falling is the only input, and it costs a point of
 * durability per bite. It does nothing standing, gliding or swimming, and is distinct from the warhammer's Smash
 * (which turns a fall into a blow).
 */
public final class ClingModifier extends NoLevelsModifier implements BlockInteractionModifierHook {
    /** Blocks fallen before a bite holds; less than this is a hop, not a fall. */
    static final float MIN_FALL = 1.0F;
    /** Sideways speed kept on a bite, so the climber stays against the wall. */
    static final double KEEP_HORIZONTAL = 0.2;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.BLOCK_INTERACT);
    }

    /** Whether this player is falling in a way a bite can stop. */
    static boolean falling(Player player) {
        return !player.onGround() && !player.isFallFlying() && !player.isInWater() && !player.getAbilities().flying
                && player.getDeltaMovement().y < 0 && player.fallDistance >= MIN_FALL;
    }

    @Override
    public InteractionResult beforeBlockUse(IToolStackView tool, ModifierEntry modifier, UseOnContext context, InteractionSource source) {
        Player player = context.getPlayer();
        if (player == null || source != InteractionSource.RIGHT_CLICK || tool.isBroken() || !falling(player)) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.getCollisionShape(level, pos).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            bite(player);
            ToolDamageUtil.damageAnimated(tool, 1, player, context.getHand());
            Vec3 at = context.getClickLocation();
            level.playSound(null, at.x, at.y, at.z, state.getSoundType(level, pos, player).getHitSound(), SoundSource.PLAYERS, 1.0F, 0.8F);
            if (level instanceof ServerLevel server) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.05);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Stops the fall: no downward speed, little sideways, and the distance fallen forgiven. */
    static void bite(Player player) {
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x * KEEP_HORIZONTAL, 0, v.z * KEEP_HORIZONTAL);
        player.resetFallDistance();
        player.hurtMarked = true;
    }
}
