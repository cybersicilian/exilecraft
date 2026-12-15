package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Winding Key (docs/bosses/16-escapement.md § Summon; #3453): made at a Create mechanical crafter from four spring
 * steel (Tensium) and two precision mechanisms. Put it in the keyhole at the Great Dial's arbor
 * ({@link DialKeyholeBlock}) and hold use for {@link #WIND} ticks to wind the clock: a ratchet clicks every
 * {@link #CLICK} ticks and a brass hand sweeps the keyhole from 12 back to 12. On the last click the arbor opens and
 * the Escapement climbs out of the shaft (its reveal: 80 ticks, nothing reaches it). Let go early and the spring runs
 * down: nothing is spent and nothing comes. One key is spent per summon.
 */
public class WindingKeyItem extends Item {
    public static final int WIND = 100, CLICK = 20;
    /** No second clock within this of the keyhole; how far the winding hand may be from it. */
    static final double ALONE = 128.0, REACH = 6.0;
    /** The sweeping hand drawn round the keyhole while it is wound: its length. */
    private static final double HAND = 2.5;

    public WindingKeyItem(Item.Properties properties) {
        super(properties);
    }

    /** How far round the sweep stands, 0 to 1, with {@code remaining} ticks of the wind left. */
    static double swept(int remaining) {
        return Math.min(1.0, Math.max(0.0, (WIND - remaining) / (double) WIND));
    }

    /** Whether a ratchet click sounds with {@code remaining} ticks left: every {@link #CLICK}, five in a full wind. */
    static boolean clicks(int remaining) {
        int wound = WIND - remaining;
        return wound > 0 && wound % CLICK == 0;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !(level.getBlockState(pos).getBlock() instanceof DialKeyholeBlock)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && (level.getBlockState(pos).getValue(DialKeyholeBlock.OPEN)
                || !com.cybersicilian.exile_frontier.reach.StillworkDial.arbor(server, pos)
                || !server.getEntitiesOfClass(EscapementEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty())) {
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
        return WIND;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BRUSH; // the hand held out and turning, as a brush is worked
    }

    /** The keyhole {@code user} is winding: the one they look at within {@link #REACH}, or null. */
    private static @Nullable BlockPos keyhole(Level level, LivingEntity user) {
        Vec3 eye = user.getEyePosition(), to = eye.add(user.getLookAngle().scale(REACH));
        BlockHitResult hit = level.clip(new ClipContext(eye, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, user));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        return level.getBlockState(hit.getBlockPos()).getBlock() instanceof DialKeyholeBlock ? hit.getBlockPos() : null;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server)) return;
        BlockPos pos = keyhole(level, user);
        if (pos == null) { // the key is out of the keyhole: the spring runs down
            user.stopUsingItem();
            return;
        }
        Vec3 arbor = Vec3.atCenterOf(pos).add(0.0, 0.6, 0.0);
        if (clicks(remaining)) {
            EscapementRig.sound(server, arbor, EscapementRig.S_WINDING, 2.0F, 0.8F + (float) swept(remaining) * 0.6F);
        }
        if (remaining % 2 == 0) { // the inlaid hand sweeps from 12 back to 12
            Vec3 along = GreatDial.along(swept(remaining) * Math.PI * 2.0);
            for (double r = 0.5; r <= HAND; r += 0.5) {
                Vec3 at = arbor.add(along.scale(r));
                server.sendParticles(EscapementRig.BRASS, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return stack;
        BlockPos pos = keyhole(level, user);
        if (pos == null || wind(server, player, pos) == null) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, Why.PLACE);
            return stack;
        }
        stack.consume(1, player);
        return stack;
    }

    /**
     * The last click: the arbor at {@code keyhole} opens and the Escapement climbs out of it, the dial centred there.
     * Null if the keyhole is not the Great Dial's own, a clock already stands near or none could be made.
     */
    public static @Nullable EscapementEntity wind(ServerLevel server, Player player, BlockPos keyhole) {
        if (!com.cybersicilian.exile_frontier.reach.StillworkDial.arbor(server, keyhole)) return null;
        if (!server.getEntitiesOfClass(EscapementEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()) return null;
        EscapementEntity clock = com.cybersicilian.exile_frontier.registry.FrontierRegistries.ESCAPEMENT.get().create(server);
        if (clock == null) return null;
        DialKeyholeBlock.open(server, keyhole);
        Vec3 at = Vec3.atBottomCenterOf(keyhole);
        float yaw = (float) (Math.atan2(player.getZ() - at.z, player.getX() - at.x) * (180.0 / Math.PI)) - 90.0F;
        clock.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        clock.setYHeadRot(yaw);
        clock.setCentre(keyhole);
        clock.setTarget(player);
        clock.setPersistenceRequired();
        server.addFreshEntity(clock);
        clock.reveal(); // it climbs out of the shaft: 80 ticks, untargetable (EscapementEntity.onReveal)
        EscapementRig.sound(server, at, EscapementRig.S_LOCK, 4.0F, 1.0F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.escapement.summoned"), false);
        return clock;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.winding_key.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
