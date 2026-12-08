package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Struck under an open night sky, it calls the Tolling Ring. One is used up per summon. */
public class CrackedTuningForkItem extends Item {
    public CrackedTuningForkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        if (!com.cybersicilian.exile_core.sky.LocalSky.nightAt(server, player.blockPosition())) {   // the local sun's night (#2695)
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        if (!server.canSeeSky(player.blockPosition().above())) {
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        if (!server.getEntitiesOfClass(TollingRingEntity.class, player.getBoundingBox().inflate(128.0)).isEmpty()) {
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        if (call(server, player) == null) {
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * The Ring comes down over {@code player} and the fight starts: the summon's own half, after its night and sky are
     * checked. The operators' {@code /exile boss tolling_ring} calls it too ({@link BossCallTable}).
     */
    public static TollingRingEntity call(ServerLevel server, Player player) {
        TollingRingEntity ring = FrontierRegistries.TOLLING_RING.get().create(server);
        if (ring == null) {
            return null;
        }
        ring.moveTo(player.getX(), player.getY() + 14.0, player.getZ(), 0.0F, 0.0F);
        ring.setTarget(player);
        server.addFreshEntity(ring);
        ring.reveal(); // its reveal scene and theme, cut to its summon clip (docs/score-and-scenes.md)
        server.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 3.0F, 0.7F);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_frontier:fork_struck", "tolling_ring");
        }
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.tolling_ring.summoned"), false);
        return ring;
    }

    /** It won't wake here: it buzzes dead in your hands. When it is the place that's wrong, the lore line on the item says where. */
    private static void fizzle(Player player, boolean wantsRod) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        sp.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASEDRUM.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.8f);
        if (wantsRod) Cue.want(sp, Cue.hands(sp), new ItemStack(net.minecraft.world.item.Items.LIGHTNING_ROD));
        else Cue.no(sp, Why.PLACE);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.cracked_tuning_fork.lore").withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
    }
}
