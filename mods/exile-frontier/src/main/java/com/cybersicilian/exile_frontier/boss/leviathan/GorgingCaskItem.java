package com.cybersicilian.exile_frontier.boss.leviathan;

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
 * The gorging cask (docs/bosses/13-sapper-leviathan.md § Summon and arena, #2999): sixteen raw meat and a bronze hoop
 * packed in a Create mixer. Rolled toward the stall, it tumbles into the yard, the spoil heaves, plates grind, and the
 * Leviathan's head rises out of the floor at its anchor's end (100 ticks, unhurt, its intro card stamping its name).
 * One is spent per summon; a repeat takes a new cask.
 *
 * <p>In the Stall under the Stonewood Barrens it is rolled into the feed chute ({@link FeedChuteBlock},
 * {@link #callAt}). Away from the Stall (an operator's call, a test) it is rolled anywhere with floor ahead: its anchor is set {@link #AHEADS} blocks before the player (the first with floor),
 * the yard lying back toward them, so the one who rolled it stands near the end of its reach.
 */
public class GorgingCaskItem extends Item {
    /** How far ahead the anchor may be set, farthest first. */
    static final double[] AHEADS = {30.0, 22.0, 16.0};
    /** No second worm within this many blocks. */
    private static final double ALONE = 128.0;

    public GorgingCaskItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (!server.getEntitiesOfClass(SapperLeviathanEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()
                || call(server, player) == null) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.MUD_STEP, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * The worm rises at its anchor's end and the fight starts: the summon's own half. The operators'
     * {@code /exile boss sapper_leviathan} calls it too. Null when there is no floor ahead to chain it to.
     */
    public static @Nullable SapperLeviathanEntity call(ServerLevel server, Player player) {
        Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
        Vec3 anchor = null;
        for (double ahead : AHEADS) {
            anchor = floor(server, player.position().add(look.scale(ahead)));
            if (anchor != null) break;
        }
        if (anchor == null) return null;
        return wake(server, player, anchor, player.position(), null);
    }

    /**
     * The cask rolled down the Stall's feed chute: the worm rises at its anchor in the east wall, the yard lying west of
     * it, and the fight is the hangar's (who is in the vault, the spoil, the anchor's slab).
     */
    public static @Nullable SapperLeviathanEntity callAt(ServerLevel server, Player player, LeviathanStall stall) {
        Vec3 anchor = stall.anchor();
        return wake(server, player, anchor, anchor.add(stall.yardward()), stall);
    }

    private static @Nullable SapperLeviathanEntity wake(ServerLevel server, Player player, Vec3 anchor, Vec3 toward,
            @Nullable LeviathanStall stall) {
        SapperLeviathanEntity worm = LeviathanRegistry.SAPPER_LEVIATHAN.get().create(server);
        if (worm == null) return null;
        worm.chain().anchor(anchor, toward);
        worm.bind(stall);
        Vec3 rest = worm.chain().rest();
        Vec3 out = worm.chain().out();
        worm.moveTo(rest.x, anchor.y, rest.z, 0.0F, 0.0F);
        worm.face(rest.add(out));
        worm.setTarget(player);
        server.addFreshEntity(worm);
        worm.reveal(); // its reveal and the summon clip: the head rising out of the spoil
        server.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), rest.x, anchor.y + 0.5, rest.z, 80, 3.0, 0.6, 3.0, 0.3);
        server.sendParticles(LeviathanRig.fx(LeviathanRig.P_DUST), rest.x, anchor.y + 0.5, rest.z, 60, 4.0, 0.6, 4.0, 0.05);
        server.playSound(null, player.blockPosition(), SoundEvents.BARREL_CLOSE, SoundSource.PLAYERS, 1.5F, 0.5F);
        LeviathanRig.sound(server, rest, LeviathanRig.S_BURST, 5.0F, 0.6F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.sapper_leviathan.summoned"), false);
        return worm;
    }

    /** The floor under {@code at}: a sturdy top with three blocks of room over it, from three above to six below. */
    private static @Nullable Vec3 floor(ServerLevel level, Vec3 at) {
        for (int dy = 3; dy >= -6; dy--) {
            BlockPos pos = BlockPos.containing(at.x, at.y + dy, at.z);
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
            boolean room = true;
            for (int h = 0; h < 3 && room; h++) {
                BlockPos p = pos.above(h);
                room = level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
            }
            if (room) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.gorging_cask.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
