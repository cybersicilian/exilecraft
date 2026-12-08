package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.sky.LocalSky;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Charon's Obol (docs/bosses/24-vohr-ym-terat.md § Summon): the fare for the crossing. Tossed at night under the open
 * sky of the overworld, it calls Vohr Ym Terat onto the ground {@link #AHEAD} blocks before the player, her back to
 * them, for her reveal. One is used up per summon. Until her Masque Stage at the Vigil's shore is built, this is how she
 * is met; she drops one again.
 */
public class CharonsObolItem extends Item {
    /** How far before the player she rises. */
    static final double AHEAD = 9.0;

    public CharonsObolItem(Properties properties) {
        super(properties);
    }

    /** Night where {@code pos} is: the globe's local sun, or the vanilla clock where the sky is not local. */
    static boolean night(ServerLevel level, BlockPos pos) {
        int darken = LocalSky.darkenAt(level, pos.getX(), pos.getZ());
        return darken < 0 ? !level.isDay() : !Sky.isDay(darken);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (server.dimension() != Level.OVERWORLD || !night(server, player.blockPosition())
                || !server.canSeeSky(player.blockPosition().above())
                || !server.getEntitiesOfClass(VohrYmTeratEntity.class, player.getBoundingBox().inflate(128.0)).isEmpty()) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.6F, 1.4F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (call(server, player) == null) return InteractionResultHolder.fail(stack);
        stack.consume(1, player);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * She steps out of the dark {@link #AHEAD} blocks before {@code player} and the fight starts: the summon's own half,
     * after the night and the sky are checked. The operators' {@code /exile boss vohr_ym_terat} calls it too.
     */
    public static VohrYmTeratEntity call(ServerLevel server, Player player) {
        VohrYmTeratEntity her = FrontierRegistries.VOHR_YM_TERAT.get().create(server);
        if (her == null) return null;
        Vec3 ahead = player.position().add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(AHEAD));
        int y = server.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(ahead.x), (int) Math.floor(ahead.z));
        her.moveTo(ahead.x, y, ahead.z, player.getYRot(), 0.0F);
        her.setTarget(player);
        server.addFreshEntity(her);
        her.reveal(); // her reveal scene and theme, cut to her summon clip (docs/score-and-scenes.md)
        server.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.5F, 1.8F);
        server.playSound(null, BlockPos.containing(ahead), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 3.0F, 0.5F);
        server.sendParticles(VohrShadow.FX.get("ink"), ahead.x, y + 0.2, ahead.z, 60, 1.5, 0.1, 1.5, 0.02);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.vohr_ym_terat.summoned"), false);
        return her;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.charons_obol.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
