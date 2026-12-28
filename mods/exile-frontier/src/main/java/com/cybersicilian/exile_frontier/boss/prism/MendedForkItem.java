package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * The Mended Fork (docs/bosses/19-prism-choir.md § Summon; #3199): a Cracked Tuning Fork made whole with Prismium.
 * Used on the tuning stone at the Belfry's centre it lodges there and rings, and the Prism Choir comes down over
 * the stone; anywhere else it buzzes dead, as the Cracked Tuning Fork does off its night. The Long Noon stands at
 * noon, so it rings at any hour. It is spent only on a kill: a fight that resets gives it back from the stone
 * ({@link TuningStoneBlock#giveBack}).
 */
public class MendedForkItem extends Item {
    /** One Choir this close already, and the fork will not lodge. */
    static final double ONE_NEAR = 128.0;
    /** How far over the stone the Choir is set down: it lifts itself to its own height from there. */
    static final int OVER = 6;

    public MendedForkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof TuningStoneBlock)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        // An older world's Long Noon hall is the first, small one: it takes the Belfry's size before the fight (#3454).
        if (com.cybersicilian.exile_frontier.reach.Reach.of(server).orElse(null) == com.cybersicilian.exile_frontier.reach.Reach.LONG_NOON) {
            com.cybersicilian.exile_frontier.reach.LongNoonHall.ensure(server, pos.below());
        }
        BlockState stone = server.getBlockState(pos);
        if (!(stone.getBlock() instanceof TuningStoneBlock)) {
            fizzle(player, Why.PLACE);
            return InteractionResult.FAIL;
        }
        if (!TuningStoneBlock.ready(stone)
                || !server.getEntitiesOfClass(PrismChoirEntity.class, new AABB(pos).inflate(ONE_NEAR)).isEmpty()) {
            // Resting after a reset, or a fork is lodged and the Choir is here already.
            fizzle(player, stone.getValue(TuningStoneBlock.REST) > 0 ? Why.TIME : Why.BUSY);
            return InteractionResult.FAIL;
        }
        if (call(server, player, pos) == null) {
            fizzle(player, Why.BUSY);
            return InteractionResult.FAIL;
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }

    /** Anywhere but on the stone it buzzes dead in the hand. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) fizzle(sp, Why.PLACE);
        return InteractionResultHolder.fail(stack);
    }

    /**
     * The fork lodges in the stone at {@code stone} and the Choir comes down over it: the summon's own half, after
     * the stone is checked.
     */
    public static @Nullable PrismChoirEntity call(ServerLevel server, Player player, BlockPos stone) {
        return call(server, player, stone, server::addFreshEntity);
    }

    static @Nullable PrismChoirEntity call(ServerLevel server, Player player, BlockPos stone,
                                          java.util.function.Predicate<PrismChoirEntity> spawn) {
        PrismChoirEntity choir = FrontierRegistries.PRISM_CHOIR.get().create(server);
        if (choir == null) return null;
        choir.moveTo(stone.getX() + 0.5, stone.getY() + OVER, stone.getZ() + 0.5, 0.0F, 0.0F);
        choir.setStone(stone);
        choir.setTarget(player);
        // Commit the fork only after the world accepts the Choir. A rejected spawn must not consume it.
        if (!spawn.test(choir)) return null;
        // Spawn hooks may have changed the stone while accepting the entity.
        if (choir.isRemoved() || !TuningStoneBlock.lodge(server, stone)) {
            choir.discard();
            return null;
        }
        choir.reveal(); // its reveal scene and theme, cut to its descend clip
        server.playSound(null, stone, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F, 1.2F);
        return choir;
    }

    /** How far {@code /exile boss prism_choir} looks for a tuning stone, across and up or down. */
    static final int STONE_REACH = 24, STONE_RISE = 6;

    /**
     * The Choir for {@code /exile boss} (#3454): over the nearest ready tuning stone within {@link #STONE_REACH}
     * blocks, as a lodged fork calls it (the stone is lodged, so a reset gives a fork back); with no stone near, over
     * where the caller stands, the Belfry's mirrors rising round that spot on whatever floor is there.
     */
    public static @Nullable PrismChoirEntity callNear(ServerLevel server, ServerPlayer player) {
        BlockPos from = player.blockPosition(), stone = null;
        for (BlockPos p : BlockPos.betweenClosed(from.offset(-STONE_REACH, -STONE_RISE, -STONE_REACH),
                from.offset(STONE_REACH, STONE_RISE, STONE_REACH))) {
            if (TuningStoneBlock.ready(server.getBlockState(p)) && (stone == null || p.distSqr(from) < stone.distSqr(from))) {
                stone = p.immutable();
            }
        }
        if (stone != null) return call(server, player, stone);
        PrismChoirEntity choir = FrontierRegistries.PRISM_CHOIR.get().create(server);
        if (choir == null) return null;
        choir.moveTo(from.getX() + 0.5, from.getY() + OVER, from.getZ() + 0.5, 0.0F, 0.0F);
        choir.setTarget(player);
        choir.setPersistenceRequired();
        if (!server.addFreshEntity(choir)) return null;
        choir.reveal();
        server.playSound(null, from, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F, 1.2F);
        return choir;
    }

    private static void fizzle(ServerPlayer player, Why why) {
        player.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 0.6F, 0.8F);
        Cue.no(player, why);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.mended_fork.lore")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
