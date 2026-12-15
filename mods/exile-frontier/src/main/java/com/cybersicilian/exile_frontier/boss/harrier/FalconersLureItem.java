package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The falconer's lure (docs/bosses/15-iron-harrier.md § Summon and arena, #3001): brass and Resonance crystal pressed
 * round a line in a Create press. Swung, the Iron Harrier drops from its roost overhead and swings round it once,
 * close enough to feel (100 ticks, unhurt; its intro card stamps its name). One is spent per summon.
 *
 * <p>Until the Eyrie under the Tusk Steppe and its falconer's post land (the hangar's worldgen thread), the lure is
 * swung anywhere with open sky over a floor: the floor under the swinger is its deck, the stall line's rows counted
 * from it, and it drops from as high over it as the air is open (its roost, {@link HarrierFlight#ROOST} at most).
 */
public class FalconersLureItem extends Item {
    /** It needs this much open air over the deck to fly in; no second Harrier within {@link #ALONE}. */
    static final int MIN_AIR = 16;
    private static final double ALONE = 128.0;

    public FalconersLureItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (!server.getEntitiesOfClass(IronHarrierEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()
                || call(server, player) == null) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * The Harrier drops from its roost over the swinger and the fight starts: the summon's own half. The operators'
     * {@code /exile boss iron_harrier} calls it too. Null when there is no floor under them or too little open air.
     */
    public static @Nullable IronHarrierEntity call(ServerLevel server, Player player) {
        Vec3 deck = floor(server, player.position());
        if (deck == null) return null;
        int air = openAir(server, BlockPos.containing(deck));
        if (air < MIN_AIR) return null;
        return drop(server, player, deck, Math.min(HarrierFlight.ROOST, air - 6.0), null);
    }

    /**
     * The lure swung from the Eyrie's falconer's post: the Harrier drops from its roost under the iris, and the fight is
     * the Eyrie's (its lamps, iris, nets and mast).
     */
    public static @Nullable IronHarrierEntity callAt(ServerLevel server, Player player, HarrierEyrie eyrie) {
        return drop(server, player, eyrie.deck(), HarrierFlight.ROOST, eyrie);
    }

    private static @Nullable IronHarrierEntity drop(ServerLevel server, Player player, Vec3 deck, double drop,
            @Nullable HarrierEyrie eyrie) {
        IronHarrierEntity harrier = HarrierRegistry.IRON_HARRIER.get().create(server);
        if (harrier == null) return null;
        harrier.flight().deck(deck);
        harrier.bind(eyrie);
        harrier.moveTo(deck.x, deck.y + drop, deck.z, player.getYRot() + 180.0F, 0.0F);
        harrier.setTarget(player);
        server.addFreshEntity(harrier);
        harrier.reveal(); // its reveal and the summon clip: the drop from the roost and the swing round the lure
        server.sendParticles(HarrierRig.fx(HarrierRig.P_SOOT), deck.x, deck.y + drop, deck.z, 60, 3.0, 1.0, 3.0, 0.05);
        server.playSound(null, player.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.5F, 0.6F);
        HarrierRig.sound(server, deck.add(0.0, drop, 0.0), HarrierRig.S_HORN, 6.0F, 1.2F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.iron_harrier.summoned"), false);
        return harrier;
    }

    /** The floor under {@code at}: a sturdy top with three blocks of room over it, from the feet to eight below. */
    private static @Nullable Vec3 floor(ServerLevel level, Vec3 at) {
        for (int dy = 0; dy >= -8; dy--) {
            BlockPos pos = BlockPos.containing(at.x, at.y + dy, at.z);
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
            if (openAir(level, pos) >= 3) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }

    /** How many blocks of open air stand over {@code pos}, up to its roost and a little more. */
    private static int openAir(ServerLevel level, BlockPos pos) {
        int top = (int) HarrierFlight.ROOST + 6;
        for (int h = 0; h < top; h++) {
            BlockPos p = pos.above(h);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) return h;
        }
        return top;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.falconers_lure.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
