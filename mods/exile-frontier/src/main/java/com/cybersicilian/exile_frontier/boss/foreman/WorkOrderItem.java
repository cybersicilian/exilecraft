package com.cybersicilian.exile_frontier.boss.foreman;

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
 * A work order (docs/bosses/14-crane-foreman.md § Summon and arena, #3000): a sheet of titanium alloy stamped in a
 * Create press. Hung on the tally board at the Raising Yard's west stair, the bay door grinds up and the Foreman crawls
 * out to the middle of the yard (100 ticks, unhurt, its intro card stamping its name). One is spent per summon.
 *
 * <p>In the Raising Yard the order is hung on the tally board ({@link TallyBoardBlock}, {@link #callAt}). Away from it
 * (an operator's fight) it is held up anywhere with floor ahead: the Foreman comes out {@link #AHEADS} blocks before
 * the player (the first with floor), its yard centred there.
 */
public class WorkOrderItem extends Item {
    static final double[] AHEADS = {14.0, 10.0, 7.0};
    private static final double ALONE = 128.0;

    public WorkOrderItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (!server.getEntitiesOfClass(CraneForemanEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()
                || call(server, player) == null) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /** The Foreman crawls out ahead of {@code player} and the fight starts; {@code /exile boss crane_foreman} too. */
    public static @Nullable CraneForemanEntity call(ServerLevel server, Player player) {
        Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
        Vec3 at = null;
        for (double ahead : AHEADS) {
            at = floor(server, player.position().add(look.scale(ahead)));
            if (at != null) break;
        }
        if (at == null) return null;
        return out(server, player, at, player.getYRot() + 180.0F, null);
    }

    /**
     * The work order hung on the Raising Yard's tally board, which faces {@code east}: the Foreman comes out to
     * {@code middle}, the yard's own, facing the board, and the fight is the yard's.
     */
    public static @Nullable CraneForemanEntity callAt(ServerLevel server, Player player, Vec3 middle, Direction east) {
        Vec3 at = floor(server, middle);
        if (at == null) return null;
        return out(server, player, at, east.getOpposite().toYRot(), east);
    }

    private static @Nullable CraneForemanEntity out(ServerLevel server, Player player, Vec3 at, float yaw,
            @Nullable Direction east) {
        CraneForemanEntity crane = ForemanRegistry.CRANE_FOREMAN.get().create(server);
        if (crane == null) return null;
        if (east != null) crane.yard().build(east);
        crane.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        crane.setCentre(at);
        crane.setTarget(player);
        crane.setPersistenceRequired();
        server.addFreshEntity(crane);
        crane.yard().raise(server, at); // its stacks and frames
        crane.reveal(); // its reveal and the summon clip: unfolding from the bay
        server.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 1.0F, 0.6F);
        ForemanRig.sound(server, at, ForemanRig.S_WHISTLE, 5.0F, 0.8F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.crane_foreman.summoned"), false);
        return crane;
    }

    /** The floor under {@code at}: a sturdy top with eight blocks of room over it, from three above to six below. */
    private static @Nullable Vec3 floor(ServerLevel level, Vec3 at) {
        for (int dy = 3; dy >= -6; dy--) {
            BlockPos pos = BlockPos.containing(at.x, at.y + dy, at.z);
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
            boolean room = true;
            for (int h = 0; h < 8 && room; h++) {
                BlockPos p = pos.above(h);
                room = level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
            }
            if (room) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.work_order.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
