package com.cybersicilian.exile_frontier.boss.selenarch;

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
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Air Lure (docs/bosses/26-selenarch.md § Summon and arena): a sealed canister of breathable air from a
 * life-support line, with a prometheum valve and a horn-ring chime. Opened under the open sky, it hisses out a white
 * plume, and the Selenarch, which has scented no air in a thousand orbits, climbs out {@link #AHEAD} blocks before the
 * player over {@code SelenarchRig.RISE_TICKS} ticks, horns first, for its reveal. One is spent per summon.
 *
 * <p>Opened at the Shelf's tether stone (within {@code SelenarchShelf.FIND} blocks), the stone is the arena's centre and
 * the ram climbs out of the crater at the Lip the player faces ({@link #LIP_IN} blocks in from it). Opened anywhere
 * else under the open sky (slice 1), where it was opened is the centre and the ram rises {@link #AHEAD} blocks ahead.
 */
public class AirLureItem extends Item {
    /** How far before the player the ram rises. */
    static final double AHEAD = 14.0;
    /** On the Shelf, how far in from the Lip it climbs up. */
    static final double LIP_IN = 5.0;
    /** No second ram within this many blocks. */
    private static final double ALONE = 128.0;

    public AirLureItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        BlockPos at = player.blockPosition();
        if (!server.canSeeSky(at.above())
                || !server.getEntitiesOfClass(SelenarchEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.6F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (call(server, player) == null) return InteractionResultHolder.fail(stack);
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * The ram comes up on the Shelf near {@code player} (or ahead of them, off it) and the fight starts: the summon's own
     * half, after the sky is checked. The operators' {@code /exile boss selenarch} calls it too.
     */
    public static SelenarchEntity call(ServerLevel server, Player player) {
        BlockPos at = player.blockPosition();
        SelenarchEntity ram = FrontierRegistries.SELENARCH.get().create(server);
        if (ram == null) return null;
        BlockPos tether = SelenarchShelf.tetherNear(server, at);
        BlockPos centre = tether != null ? tether : at;
        Vec3 facing = Vec3.directionFromRotation(0.0F, player.getYRot());
        Vec3 from = tether != null ? Vec3.atBottomCenterOf(tether) : player.position();
        double reach = tether != null ? SelenarchShelf.MESA_R - LIP_IN : AHEAD;
        Vec3 ahead = ram.ground(from.add(facing.scale(reach)));
        ram.moveTo(ahead.x, ahead.y, ahead.z, player.getYRot() + 180.0F, 0.0F);
        ram.setCentre(centre);
        ram.setTarget(player);
        server.addFreshEntity(ram);
        ram.reveal(); // its reveal and the rise clip (docs/score-and-scenes.md)
        // the plume: white against the black sky, with the valve's hiss and the horn-ring chime
        server.sendParticles(SelenarchRig.fx(SelenarchRig.P_BREATH), at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5,
                80, 0.3, 3.0, 0.3, 0.04);
        server.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.5F, 0.5F);
        server.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.6F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.selenarch.summoned"), false);
        return ram;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.air_lure.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
