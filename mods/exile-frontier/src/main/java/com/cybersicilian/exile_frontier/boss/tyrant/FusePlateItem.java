package com.cybersicilian.exile_frontier.boss.tyrant;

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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Fulgurium fuse plate (docs/bosses/18-arc-tyrant.md § Summon and arena, Call; #3459): two Fulgurium ingots on
 * two of copper. Fit it into the Master Switch ({@link MasterSwitchBlock}) and hold use for {@link #CLOSE} ticks to throw
 * the switch closed: a real bolt hits the throne spire and the Arc Tyrant pulls itself out of the arc (its reveal;
 * nothing reaches it meanwhile). Let go early and the blade springs back: nothing is spent and nothing comes. One
 * plate is spent a call.
 */
public class FusePlateItem extends Item {
    public static final int CLOSE = 40;
    /** No second Tyrant within this of the switch; how far the closing hand may be from it. */
    static final double ALONE = 128.0, REACH = 6.0;
    /** How far up the throne it looks for a clear place to arrive. */
    private static final int RISE = 8;

    public FusePlateItem(Item.Properties properties) {
        super(properties);
    }

    /** How far the blade has come down, 0 to 1, with {@code remaining} ticks of the throw left. */
    static double thrown(int remaining) {
        return Math.min(1.0, Math.max(0.0, (CLOSE - remaining) / (double) CLOSE));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);
        if (player == null || !(state.getBlock() instanceof MasterSwitchBlock)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && (state.getValue(MasterSwitchBlock.CLOSED)
                || !server.getEntitiesOfClass(ArcTyrantEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty())) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(context.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return CLOSE;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK; // the arm braced against the blade
    }

    /** The switch {@code user} is closing: the one they look at within {@link #REACH}, or null. */
    private static @Nullable BlockPos masterSwitch(Level level, LivingEntity user) {
        Vec3 eye = user.getEyePosition(), to = eye.add(user.getLookAngle().scale(REACH));
        BlockHitResult hit = level.clip(new ClipContext(eye, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, user));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        return level.getBlockState(hit.getBlockPos()).getBlock() instanceof MasterSwitchBlock ? hit.getBlockPos() : null;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server)) return;
        BlockPos pos = masterSwitch(level, user);
        if (pos == null) { // the hand is off the blade: it springs back
            user.stopUsingItem();
            return;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        if (remaining % 4 == 0) { // sparks jump the closing gap, thicker as it narrows
            int n = 1 + (int) (thrown(remaining) * 4.0);
            server.sendParticles(TyrantRig.ARC, at.x, at.y + 0.3, at.z, n, 0.25, 0.25, 0.25, 0.0);
        }
        if (remaining == CLOSE / 2) TyrantRig.sound(server, at, TyrantRig.S_BREAKER_RETURN, 1.5F, 1.2F);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return stack;
        BlockPos pos = masterSwitch(level, user);
        if (pos == null || call(server, player, pos) == null) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, Why.PLACE);
            return stack;
        }
        stack.consume(1, player);
        return stack;
    }

    /**
     * The blade lands: the switch at {@code at} closes, a bolt hits the throne behind it and the Arc Tyrant comes
     * down it, the wheel centred on the throne's foot. Null if a Tyrant already stands near or none could be made.
     */
    public static @Nullable ArcTyrantEntity call(ServerLevel server, Player player, BlockPos at) {
        BlockState state = server.getBlockState(at);
        if (!(state.getBlock() instanceof MasterSwitchBlock)) return null;
        if (!server.getEntitiesOfClass(ArcTyrantEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()) return null;
        ArcTyrantEntity tyrant = FrontierRegistries.ARC_TYRANT.get().create(server);
        if (tyrant == null) return null;
        MasterSwitchBlock.close(server, at);
        BlockPos foot = MasterSwitchBlock.throne(at, state);
        BlockPos top = foot;
        for (int up = 0; up < RISE && !server.getBlockState(top).getCollisionShape(server, top).isEmpty(); up++) top = top.above();
        Vec3 stand = Vec3.atBottomCenterOf(top);
        float yaw = (float) (Math.atan2(player.getZ() - stand.z, player.getX() - stand.x) * (180.0 / Math.PI)) - 90.0F;
        tyrant.moveTo(stand.x, stand.y, stand.z, yaw, 0.0F);
        tyrant.setYHeadRot(yaw);
        tyrant.setCentre(foot);
        tyrant.setTarget(player);
        tyrant.setPersistenceRequired();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(server);
        if (bolt != null) { // the real bolt on the throne: seen and heard, and it burns nothing
            bolt.moveTo(stand);
            bolt.setVisualOnly(true);
            server.addFreshEntity(bolt);
        }
        server.addFreshEntity(tyrant);
        tyrant.reveal(); // it pulls itself out of the arc: untargetable while the rings light (ArcTyrantEntity.onReveal)
        TyrantRig.sound(server, Vec3.atCenterOf(at), TyrantRig.S_BREAKER_THROW, 4.0F, 0.7F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.arc_tyrant.summoned"), false);
        return tyrant;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.fulgurium_fuse_plate.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
