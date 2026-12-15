package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.block.PortBlocks;
import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.item.PortItems;
import com.cybersicilian.terramity.registry.PortSounds;
import com.cybersicilian.terramity.util.Delayed;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Spire keys (specs/trial-spire.md §4.1-4.2). A key in either hand used on a spire keyhole opens its whole door
 * group (every keyhole within the 8-block cube about it) after 15 ticks; on the Guardian's padlock it calls the Trial
 * Guardian ten blocks up after 25. Each use spends one key. Upstream let every key stack another Guardian; here a
 * padlock calls none while one already stands within 48 blocks.
 */
@EventBusSubscriber(modid = Terramity.MOD_ID)
public final class SpireLocks {
    static final int ARENA = 48;

    private SpireLocks() {}

    @SubscribeEvent
    static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        boolean padlock = state.is(PortBlocks.get("guardians_padlock").get());
        if (!padlock && !state.is(PortBlocks.get("spire_keyhole").get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Player player = event.getEntity();
        ItemStack key = heldKey(player);
        BlockPos pos = event.getPos().immutable();
        if (key == null) {
            locked(level, pos); // no spire key in hand: the lock rattles and holds
            return;
        }
        if (padlock && !level.getEntitiesOfClass(TrialGuardianEntity.class, new AABB(pos).inflate(ARENA)).isEmpty()) {
            locked(level, pos); // the Guardian already stands: the padlock calls no second one, and the key is kept
            return;
        }
        key.consume(1, player);
        level.playSound(null, pos, PortSounds.get("unlock"), SoundSource.NEUTRAL, 1.5F, padlock ? 0.9F : 1F);
        if (padlock) summon(level, pos);
        else Delayed.after(15, () -> true, () -> open(level, pos));
    }

    /** A lock that will not turn: a rattle and a puff of dust at it. The pack shows no action-bar text. */
    private static void locked(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.35, 0.35, 0.35, 0.01);
    }

    private static ItemStack heldKey(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(PortItems.SPIRE_KEY.get())) return stack;
        }
        return null;
    }

    private static void open(ServerLevel level, BlockPos pos) {
        Block keyhole = PortBlocks.get("spire_keyhole").get();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(3, 3, 3))) {
            BlockState s = level.getBlockState(p);
            if (s.is(keyhole)) {
                level.levelEvent(2001, p, Block.getId(s));
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private static void summon(ServerLevel level, BlockPos pos) {
        Component title = Component.literal("Trial Guardian").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD, ChatFormatting.ITALIC);
        Component subtitle = Component.literal("Bulwark of the spire").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(32))) {
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
        Delayed.after(25, () -> true, () -> {
            BlockPos at = pos.above(10);
            PortEntities.TRIAL_GUARDIAN.get().spawn(level, at, MobSpawnType.MOB_SUMMONED);
            level.playSound(null, at, PortSounds.get("hexed"), SoundSource.NEUTRAL, 3F, 0.9F);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 60, 0.5, 0, 0.5, 0.2);
        });
    }
}
