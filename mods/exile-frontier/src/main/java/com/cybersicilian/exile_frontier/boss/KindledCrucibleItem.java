package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Keeper's Crucible metal, rekindled with magma cream. Poured into the great furnace's mouth in the Regent's Forge
 * ({@link RegentCourt}, the Nether's polar axis under the roof hollow at (0, 0)), it calls the Slag Regent out of the
 * furnace. One is used up per summon; anywhere else it gutters.
 */
public class KindledCrucibleItem extends Item {
    private static final double SUMMON_DISTANCE = 8.0;

    public KindledCrucibleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.FAIL;
        if (!(context.getLevel() instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!RegentCourt.isMouthTarget(server, player, context.getClickedPos())
                || !server.getEntitiesOfClass(SlagRegentEntity.class, player.getBoundingBox().inflate(128.0)).isEmpty()) {
            fizzle(player, false);
            return InteractionResult.FAIL;
        }
        if (wake(server, player, RegentCourt.emerge(server), RegentCourt.centre(server), RegentCourt.vents(server)) == null) {
            return InteractionResult.FAIL;
        }
        Vec3 mouth = RegentCourt.mouth(server);
        server.sendParticles(ParticleTypes.LAVA, mouth.x, mouth.y, mouth.z, 30, 0.8, 0.8, 0.3, 0.05);
        server.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 50, 0.8, 0.8, 0.3, 0.05);
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel) fizzle(player, false);
        return InteractionResultHolder.fail(player.getItemInHand(hand));
    }

    /**
     * The operators' {@code /exile boss slag_regent} ({@link BossCallTable}): in the built Forge the Regent climbs out
     * of its furnace as a pour would call it; anywhere else it bursts up beside {@code player} with stand-in stacks.
     */
    public static SlagRegentEntity call(ServerLevel server, Player player) {
        if (RegentCourt.inCourt(server, player)) {
            return wake(server, player, RegentCourt.emerge(server), RegentCourt.centre(server), RegentCourt.vents(server));
        }
        BlockPos at = findStand(server, player);
        return wake(server, player, at, at, null);
    }

    /**
     * The Regent stands at {@code at} and the fight starts, leashed to {@code centre}: it breathes through the court's
     * {@code vents}, or, given none, through four stand-in stacks stamped round it ({@link RegentFlues#build}).
     */
    static SlagRegentEntity wake(ServerLevel server, Player player, BlockPos at, BlockPos centre,
            @org.jetbrains.annotations.Nullable java.util.List<BlockPos> vents) {
        SlagRegentEntity regent = FrontierRegistries.SLAG_REGENT.get().create(server);
        if (regent == null) {
            return null;
        }
        float yaw = (float) (Mth.atan2(player.getZ() - (at.getZ() + 0.5), player.getX() - (at.getX() + 0.5))
                * Mth.RAD_TO_DEG) - 90.0F;
        regent.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        regent.setArena(centre);
        if (vents == null) {
            regent.flues().build(server, at); // stand-in stacks (#1130), away from the Forge
        } else {
            regent.flues().set(vents); // the court's own stacks, which outlive the fight
        }
        regent.setTarget(player);
        server.addFreshEntity(regent);
        regent.reveal(); // its reveal scene and theme, cut to its summon clip (docs/score-and-scenes.md)

        server.sendParticles(ParticleTypes.EXPLOSION, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 3, 0.8, 1.0, 0.8, 0.0);
        server.sendParticles(ParticleTypes.LAVA, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 60, 1.2, 1.5, 1.2, 0.2);
        server.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 80, 1.0, 2.0, 1.0, 0.08);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 2.0, at.getZ() + 0.5, 40, 1.0, 1.5, 1.0, 0.03);
        server.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
        server.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.0F, 0.6F);
        server.playSound(null, at, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 4.0F, 0.4F);
        server.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3.0F, 0.3F);
        server.playSound(null, at, SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 4.0F, 0.4F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.slag_regent.summoned"), false);
        return regent;
    }

    /**
     * A spot {@link #SUMMON_DISTANCE} blocks from the player, the way they're looking first, with solid floor
     * and room for the Regent to stand. Falls back to the player's own spot.
     */
    private static BlockPos findStand(ServerLevel level, Player player) {
        Vec3 look = player.getLookAngle();
        double base = Math.abs(look.x) + Math.abs(look.z) < 1.0E-4 ? 0.0 : Math.atan2(look.z, look.x);
        // Closer in if there's no room that far out (the landing itself is only nine blocks across).
        for (double distance : new double[]{SUMMON_DISTANCE, 6.0, 3.5}) {
            for (int k = 0; k < 8; k++) {
                // The look direction, then alternating either side of it.
                double a = base + Math.PI / 4.0 * ((k + 1) / 2) * (k % 2 == 0 ? 1 : -1);
                double x = player.getX() + Math.cos(a) * distance;
                double z = player.getZ() + Math.sin(a) * distance;
                for (int dy = 3; dy >= -6; dy--) {
                    BlockPos pos = BlockPos.containing(x, player.getY() + dy, z);
                    if (canStand(level, pos)) {
                        return pos;
                    }
                }
            }
        }
        return player.blockPosition();
    }

    private static boolean canStand(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        for (int h = 0; h < 4; h++) {
            BlockPos p = pos.above(h);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** It won't wake here: it gutters in your hands. When it is the place that's wrong, the lore line on the item says where. */
    private static void fizzle(Player player, boolean wantsRod) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        sp.playNotifySound(net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.8f);
        if (wantsRod) Cue.want(sp, Cue.hands(sp), new ItemStack(net.minecraft.world.item.Items.LIGHTNING_ROD));
        else Cue.no(sp, Why.PLACE);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.kindled_crucible.lore").withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
    }
}
