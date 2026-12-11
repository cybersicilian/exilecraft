package com.cybersicilian.terramity.entity.boss;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.block.PortBlocks;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Calling Gob (specs/gnomes.md §4): a gnome's red hat used on the golden gnome statue. The statue dulls to plain stone
 * for the five-second countdown (so it can't be used twice), everyone within 32 blocks sees Gob's title, and Gob drops
 * in from ten blocks up. The statue comes back golden, facing as it did (upstream turned it north).
 */
@EventBusSubscriber(modid = Terramity.MOD_ID)
public final class GobSummon {
    static final int COUNTDOWN = 100;

    private GobSummon() {}

    @SubscribeEvent
    static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        ItemStack held = event.getItemStack();
        if (!state.is(PortBlocks.get("golden_gnome_statue").get()) || !held.is(PortItems.RED_GNOME_HAT.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos().immutable();
        held.consume(1, event.getEntity());
        announce(level, pos);
        var facing = BlockStateProperties.HORIZONTAL_FACING;
        BlockState plain = PortBlocks.get("gnome_statue").get().defaultBlockState().setValue(facing, state.getValue(facing));
        level.setBlock(pos, plain, 3);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 50, 0, 0.5, 0, 0.03);
        level.playSound(null, pos, PortSounds.get("bottlepop"), SoundSource.NEUTRAL, 1F, 1F);
        Delayed.after(COUNTDOWN, () -> level.getBlockState(pos).is(plain.getBlock()), () -> {
            level.playSound(null, pos, PortSounds.get("hexed"), SoundSource.NEUTRAL, 1F, 1F);
            GobEntity.summonAt(level, pos);
            level.setBlock(pos, state, 3);
        });
    }

    private static void announce(ServerLevel level, BlockPos pos) {
        Component title = Component.literal("Gob").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD, ChatFormatting.ITALIC);
        Component subtitle = Component.literal("King of Gnomes").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(32))) {
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }
}
