package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_frontier.foundry.CryoData;
import com.cybersicilian.exile_frontier.foundry.CryopodBlock;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The Archon's Key (docs/bosses/22-archon.md § Drops; #3223, #3224): the tuning key he kept for the twelve pods. Used
 * on any Wake Hall pod it <b>sets the pods to the Recurrence</b>: the pod takes the key, every pod in the hall answers
 * with its hiss, and the world remembers ({@link #PODS_SET}). Until then the Stellar Cannon's chargers refuse a
 * Starseed ({@code Recurrence.loadStarseed}); after it a Starseed set there starts the run, and that run's last rung
 * wakes its group in the Cold Room's pods.
 *
 * <p>It answers before the pod does ({@link #onItemUseFirst}): a pod used by hand opens the sleepers' register.
 */
public class ArchonKeyItem extends Item {
    /** The world's pods are set to the Recurrence. */
    public static final String PODS_SET = "recurrence/pods_set";
    /** The hint fired when the pods are set: what the key did, and what the Cannon asks next. */
    public static final String HINT = "exile_frontier:archon_key";

    public ArchonKeyItem(Properties properties) {
        super(properties);
    }

    /** Whether this world's pods are set to the Recurrence. */
    public static boolean podsSet(MinecraftServer server) {
        return FoundryData.get(server).hasFlag(PODS_SET);
    }

    /** The Wake Hall pod (its lower block) that {@code pos} is half of, or null: the Cold Room's prototypes don't count. */
    static BlockPos hallPod(MinecraftServer server, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CryopodBlock) || level.dimension() != Level.OVERWORLD) return null;
        BlockPos lower = state.getValue(CryopodBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        for (CryoData.Pod pod : CryoData.get(server).pods()) {
            if (pod.at().equals(lower)) return lower;
        }
        return null;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockState(context.getClickedPos()).getBlock() instanceof CryopodBlock)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pod = hallPod(server.getServer(), level, context.getClickedPos());
        if (pod == null) {
            Cue.no(player, context.getClickedPos(), Why.PLACE); // a prototype: the key turns only in the hall's own pods
            return InteractionResult.CONSUME;
        }
        if (podsSet(server.getServer())) {
            Cue.no(player, pod, Why.FULL); // already set
            return InteractionResult.CONSUME;
        }
        set(server, pod);
        stack.consume(1, player);
        ExileHints.fire(player, HINT, "set");
        return InteractionResult.CONSUME;
    }

    /** Sets the pods: the flag, and every pod in the hall hissing in turn from the one the key went into. */
    public static void set(ServerLevel level, BlockPos from) {
        MinecraftServer server = level.getServer();
        FoundryData.get(server).setFlag(PODS_SET);
        List<CryoData.Pod> pods = CryoData.get(server).pods();
        for (CryoData.Pod pod : pods) {
            BlockPos at = pod.at();
            float pitch = at.equals(from) ? 0.7F : 1.0F + 0.02F * (float) Math.sqrt(at.distSqr(from));
            level.playSound(null, at, FrontierRegistries.CRYOPOD_HISS.get(), SoundSource.BLOCKS, 1.5F, pitch);
            level.sendParticles(ParticleTypes.SNOWFLAKE, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 16, 0.4, 0.8, 0.4, 0.02);
        }
        level.playSound(null, from, FrontierRegistries.CRYOPOD_UNSEAL.get(), SoundSource.BLOCKS, 2.0F, 0.6F);
        Cue.done(level, from);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY));
    }
}
