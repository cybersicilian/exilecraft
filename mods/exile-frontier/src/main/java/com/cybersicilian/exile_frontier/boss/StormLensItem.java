package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Held up to a lightning rod on a mountain peak in a thunderstorm, it calls the Gale Orrery: in the overworld, or at a
 * storm-watch in the Welkin under one of its thunderheads (#2044). One is used up per summon. The rod can be the one you are looking at or one right beside you.
 */
public class StormLensItem extends Item {
    /** How high the peak has to be: well above the hills, where the Orrery drifts. */
    public static final int MIN_Y = 140;

    /**
     * The Welkin (exile-wilderness, #1608), whose storm-watches are the Orrery's posts (#2044). Named by id, since
     * frontier doesn't depend on wilderness; its thunderheads answer {@link Sky#thunderingAt} there through
     * {@code WelkinSky}, the level's own {@link Sky.Source}.
     */
    static final ResourceKey<Level> WELKIN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "welkin"));

    public StormLensItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        if (!skyOf(server)) {
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        if (!Sky.thunderingAt(server, player.blockPosition())) {
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        if (player.getY() < MIN_Y) {
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        BlockPos rod = findRod(server, player);
        if (rod == null) {
            fizzle(player, true);
            return InteractionResultHolder.fail(stack);
        }
        if (!server.getEntitiesOfClass(GaleOrreryEntity.class, player.getBoundingBox().inflate(128.0)).isEmpty()) {
            fizzle(player, false);
            return InteractionResultHolder.fail(stack);
        }
        if (call(server, player, rod) == null) {
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * The Orrery sinks out of the storm over {@code rod} and the fight starts: the summon's own half, after the storm,
     * the height and the rod are checked. The operators' {@code /exile boss gale_orrery} calls it too
     * ({@link BossCallTable}), with the rod beside them or, failing one, where they stand.
     */
    public static GaleOrreryEntity call(ServerLevel server, Player player, BlockPos rod) {
        GaleOrreryEntity orrery = FrontierRegistries.GALE_ORRERY.get().create(server);
        if (orrery == null) {
            return null;
        }
        orrery.moveTo(rod.getX() + 0.5, rod.getY() + 14.0, rod.getZ() + 0.5, 0.0F, 0.0F);
        orrery.setTarget(player);
        server.addFreshEntity(orrery);
        orrery.reveal(); // its reveal scene and theme, cut to its summon clip (docs/score-and-scenes.md)
        server.playSound(null, rod, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 4.0F, 0.6F);
        server.playSound(null, rod, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3.0F, 0.5F);
        server.sendParticles(BossParticles.of("gale_orrery").get("static"), rod.getX() + 0.5, rod.getY() + 1.0, rod.getZ() + 0.5,
                40, 0.3, 1.0, 0.3, 0.2);
        server.sendParticles(BossParticles.of("gale_orrery").get("stormcloud"), rod.getX() + 0.5, rod.getY() + 14.0, rod.getZ() + 0.5,
                80, 3.0, 1.0, 3.0, 0.05);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.gale_orrery.summoned"), false);
        return orrery;
    }

    /** A sky the Orrery drifts in: the overworld's storms or the Welkin's thunderheads. */
    static boolean skyOf(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD || level.dimension() == WELKIN;
    }

    /** The lightning rod the player is looking at, or failing that one within two blocks of them. */
    static BlockPos findRod(ServerLevel level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.BLOCK && level.getBlockState(hit.getBlockPos()).is(Blocks.LIGHTNING_ROD)) {
            return hit.getBlockPos();
        }
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 2, 2))) {
            if (level.getBlockState(pos).is(Blocks.LIGHTNING_ROD)) {
                return pos.immutable();
            }
        }
        return null;
    }

    /** It won't wake here: it clouds over in your hands. When it is the place that's wrong, the lore line on the item says where. */
    private static void fizzle(Player player, boolean wantsRod) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        sp.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.8f);
        if (wantsRod) Cue.want(sp, Cue.hands(sp), new ItemStack(net.minecraft.world.item.Items.LIGHTNING_ROD));
        else Cue.no(sp, Why.PLACE);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.storm_lens.lore").withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
    }
}
