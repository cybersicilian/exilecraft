package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRegistry;
import com.cybersicilian.exile_frontier.boss.harrier.HarrierRegistry;
import com.cybersicilian.exile_frontier.boss.harrier.IronHarrierEntity;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRegistry;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The muster dais (docs/bosses/25-concord-engine.md § Summon and arena, #2074): the Muster Yard's plinth, at the head
 * of the yard, with three sockets. It takes the three engines' couplings, one each: the Leviathan's yoke pin, the
 * Foreman's slew ring and the Harrier's jess shackle ({@link #SET}, a bit a socket). With the third set the yard's
 * three bays open and the Concord is coupled over the cradle ({@link ConcordEngineEntity#call}); the couplings are
 * used up. It faces the yard, and that facing is how the yard reads which way it was turned
 * ({@link ConcordYard#ofDais}).
 *
 * <p>No text: a hand with none of the three is shown the couplings it still wants ({@link Cue#want}); a yard whose
 * Concord already stands, or a world where one of the three engines has never fallen, shakes its head ({@link Cue#no}).
 */
public class MusterDaisBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<MusterDaisBlock> CODEC = simpleCodec(MusterDaisBlock::new);
    /** Which sockets are filled: bit 0 the yoke pin, bit 1 the slew ring, bit 2 the jess shackle. */
    public static final IntegerProperty SET = IntegerProperty.create("set", 0, 7);
    private static final double ALONE = ConcordYard.HALF * 2.0 + 16.0;

    public MusterDaisBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SET, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    /** The three couplings, in socket order. */
    static List<Item> couplings() {
        return List.of(LeviathanRegistry.YOKE_PIN.get(), ForemanRegistry.SLEW_RING.get(), HarrierRegistry.JESS_SHACKLE.get());
    }

    /** The socket {@code stack} fits, or -1. */
    static int socket(ItemStack stack) {
        List<Item> all = couplings();
        for (int i = 0; i < all.size(); i++) if (stack.is(all.get(i))) return i;
        return -1;
    }

    /** Whether every engine has fallen in this world: the yard musters only what has been beaten apart. */
    static boolean engineFlags(ServerLevel level) {
        FoundryData data = FoundryData.get(level.getServer());
        return data.hasFlag(SapperLeviathanEntity.FLAG) && data.hasFlag(CraneForemanEntity.FLAG)
                && data.hasFlag(IronHarrierEntity.FLAG);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        int set = state.getValue(SET), socket = socket(stack);
        if (socket < 0 || (set >> socket & 1) != 0) { // the sockets still empty want their couplings
            List<ItemStack> wants = new ArrayList<>();
            List<Item> all = couplings();
            for (int i = 0; i < all.size(); i++) if ((set >> i & 1) == 0) wants.add(new ItemStack(all.get(i)));
            if (sp != null) Cue.want(sp, pos, wants.toArray(ItemStack[]::new));
            return ItemInteractionResult.FAIL;
        }
        Direction facing = state.getValue(FACING);
        boolean taken = !server.getEntitiesOfClass(ConcordEngineEntity.class, new AABB(pos).inflate(ALONE)).isEmpty();
        if (taken || !engineFlags(server)) {
            if (sp != null) {
                sp.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, pos, taken ? Why.BUSY : Why.MISSING);
            }
            return ItemInteractionResult.FAIL;
        }
        int now = set | 1 << socket;
        if (now == 7) {
            if (ConcordEngineEntity.call(server, player, pos, facing) == null) {
                if (sp != null) Cue.no(sp, pos, Why.PLACE);
                return ItemInteractionResult.FAIL;
            }
            now = 0; // the three are drawn down into the yard's hoists
        }
        stack.consume(1, player);
        server.setBlock(pos, state.setValue(SET, now), Block.UPDATE_ALL);
        server.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.7F);
        return ItemInteractionResult.CONSUME;
    }
}
