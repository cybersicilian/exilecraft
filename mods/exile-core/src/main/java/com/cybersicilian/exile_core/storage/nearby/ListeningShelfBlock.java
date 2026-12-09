package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.VibrationParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The listening shelf (#1589, Act 6 store cell; Ian's call in design-calls-acts-5-10.md): a sculk shelf you ask for
 * an item by using it on the shelf with that item in hand. Every container, stockpile cell and pack animal within
 * {@link #REACH} that holds it is answered: a sculk vibration runs from the shelf to it, and when it lands the store
 * clicks and breathes sculk souls, for everyone near to see and hear. So a base far larger than nearby storage's
 * reach ({@link NearbyReach#MAX}) finds a thing by ear. It only points: it opens nothing and moves nothing (remote
 * storage stays the Ender chest's Act 8 verb).
 */
public class ListeningShelfBlock extends Block {
    /** How far the shelf listens, each way. */
    public static final int REACH = 32;
    /** Ticks between asks, so a held click doesn't flood the base with vibrations. */
    private static final int ASK_GAP = 20;

    /** A store's answer on its way: where, and the game tick its vibration lands. Memory only, like a sound. */
    private record Answer(BlockPos at, long due) {}

    private static final Map<ServerLevel, Map<BlockPos, List<Answer>>> PENDING = new WeakHashMap<>();
    /** When each player last asked (not an item cooldown: the asked-for item stays usable). */
    private static final Map<Player, Long> LAST_ASK = new WeakHashMap<>();

    public ListeningShelfBlock(Properties props) { super(props); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        Long last = LAST_ASK.get(player);
        if (last != null && server.getGameTime() - last < ASK_GAP) return ItemInteractionResult.CONSUME;
        LAST_ASK.put(player, server.getGameTime());
        // none within reach holds it: the knock and the empty mark, besides the low click (#2549)
        if (ask(server, pos, stack).isEmpty() && player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.EMPTY);
        return ItemInteractionResult.CONSUME;
    }

    /** Asks the shelf at {@code pos} for {@code stack}'s item; returns where it answered. */
    public static List<BlockPos> ask(ServerLevel level, BlockPos pos, ItemStack stack) {
        List<BlockPos> found = NearbyStorage.find(level, pos, REACH,
                Set.of(BuiltInRegistries.ITEM.getKey(stack.getItem())), true);
        level.playSound(null, pos, SoundEvents.SCULK_CLICKING, SoundSource.BLOCKS, 0.8f, found.isEmpty() ? 0.6f : 1.2f);
        for (BlockPos at : found) {
            int ticks = Math.max(4, (int) Math.sqrt(pos.distSqr(at)));   // a vibration's own pace: a block a tick
            level.sendParticles(new VibrationParticleOption(new BlockPositionSource(at), ticks),
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
            PENDING.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(pos.immutable(), k -> new ArrayList<>())
                    .add(new Answer(at, level.getGameTime() + ticks));
        }
        if (!found.isEmpty()) level.scheduleTick(pos, level.getBlockState(pos).getBlock(), 1);
        return found;
    }

    /** Answers whose vibration has landed; keeps ticking while any are still on their way. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Map<BlockPos, List<Answer>> byShelf = PENDING.get(level);
        List<Answer> waiting = byShelf == null ? null : byShelf.get(pos);
        if (waiting == null) return;
        long now = level.getGameTime();
        waiting.removeIf(a -> {
            if (a.due() > now) return false;
            answer(level, a.at());
            return true;
        });
        if (waiting.isEmpty()) byShelf.remove(pos);
        else level.scheduleTick(pos, this, 1);
    }

    /** The store's answer when the vibration lands: a click and a breath of sculk souls. */
    private static void answer(ServerLevel level, BlockPos at) {
        if (!level.isLoaded(at)) return;
        level.playSound(null, at, SoundEvents.SCULK_CLICKING, SoundSource.BLOCKS, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.SCULK_SOUL, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.02);
    }
}
