package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_legends.emporium.DoorRules.Door;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * The curios Ian kept from the first list (2026-12-04), each sold only at the Emporium and each with one peculiar
 * verb: the lawn flamingo draws Rhev's door to doors near it, the disco ball sets townsfolk dancing and lifts their
 * mood for the day, and the kazoo makes farm animals follow you for half a minute.
 */
final class Curios {
    private Curios() {}

    /** A plastic lawn flamingo. Rhev's door is four times likelier to open within 32 blocks of one. */
    static final class LawnFlamingoBlock extends HorizontalDirectionalBlock {
        static final MapCodec<LawnFlamingoBlock> CODEC = simpleCodec(LawnFlamingoBlock::new);
        private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 15, 11);

        LawnFlamingoBlock(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

        @Override
        protected void onPlace(BlockState st, Level level, BlockPos pos, BlockState old, boolean moved) {
            super.onPlace(st, level, pos, old, moved);
            if (level instanceof ServerLevel s && !old.is(this)) mark(s, pos, true);
        }

        @Override
        protected void onRemove(BlockState st, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (level instanceof ServerLevel s && !now.is(this)) mark(s, pos, false);
            super.onRemove(st, level, pos, now, moved);
        }

        private static void mark(ServerLevel level, BlockPos pos, boolean placed) {
            EmporiumData data = EmporiumData.get(level.getServer());
            Door at = new Door(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
            if (placed ? data.flamingos.add(at) : data.flamingos.remove(at)) data.setDirty();
        }
    }

    /**
     * A mirrored disco ball, hung from a ceiling. Use it to set it turning: coloured light spins off it, townsfolk
     * within 12 blocks dance, and the town it hangs in has a party (a mood lift the next day). Use it again to stop.
     */
    static final class DiscoBallBlock extends Block {
        static final MapCodec<DiscoBallBlock> CODEC = simpleCodec(DiscoBallBlock::new);
        static final BooleanProperty LIT = BlockStateProperties.LIT;
        private static final VoxelShape SHAPE = Block.box(4, 4, 4, 12, 16, 12);
        private static final int RANGE = 12;
        /** How much a party lifts a town's mood the day after (MoodModifiers clamps the sum to 25). */
        static final double PARTY_MOOD = 5;

        DiscoBallBlock(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(LIT, false));
        }

        @Override
        protected MapCodec<? extends Block> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LIT); }

        @Override
        protected VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

        @Override
        protected boolean canSurvive(BlockState st, LevelReader level, BlockPos pos) {
            return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
        }

        @Override
        protected BlockState updateShape(BlockState st, Direction dir, BlockState other, net.minecraft.world.level.LevelAccessor level,
                                         BlockPos pos, BlockPos otherPos) {
            return dir == Direction.UP && !canSurvive(st, level, pos)
                    ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                    : super.updateShape(st, dir, other, level, pos, otherPos);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState st, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            boolean on = !st.getValue(LIT);
            level.setBlock(pos, st.setValue(LIT, on), 3);
            level.playSound(null, pos, on ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.AMETHYST_BLOCK_STEP,
                    SoundSource.BLOCKS, 1.0F, on ? 1.4F : 0.8F);
            if (on) level.scheduleTick(pos, this, 20);
            return InteractionResult.CONSUME;
        }

        @Override
        protected void tick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
            if (!st.getValue(LIT)) return;
            for (int i = 0; i < 6; i++) {
                Vector3f c = new Vector3f(r.nextFloat(), r.nextFloat(), r.nextFloat());
                double a = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * 6;
                level.sendParticles(new DustParticleOptions(c, 1.2F), pos.getX() + 0.5 + Math.cos(a) * d,
                        pos.getY() - 1 - r.nextDouble() * 3, pos.getZ() + 0.5 + Math.sin(a) * d, 1, 0, 0, 0, 0);
            }
            boolean anyone = false;
            for (TownspersonEntity t : level.getEntitiesOfClass(TownspersonEntity.class, new AABB(pos).inflate(RANGE))) {
                anyone = true;
                if (t.onGround() && r.nextInt(3) == 0) t.getJumpControl().jump();
                t.setYRot(t.getYRot() + 30F);
            }
            if (anyone) party(level, pos);
            level.scheduleTick(pos, this, 20);
        }

        private static void party(ServerLevel level, BlockPos pos) {
            SettlementData.get(level.getServer()).townAt(level, pos).ifPresent(town -> {
                EmporiumData data = EmporiumData.get(level.getServer());
                long today = WorldCalendar.today(level.getServer());
                Long had = data.parties.put(town.settlement.id, today);
                if (had == null || had != today) data.setDirty();
            });
        }

        /** The mood offset for MoodModifiers: a town that partied yesterday or today is in good spirits. */
        static double mood(Settlement town, Townsperson person) {
            MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server == null) return 0;
            Long day = EmporiumData.get(server).parties.get(town.id);
            return day != null && WorldCalendar.today(server) - day <= 1 ? PARTY_MOOD : 0;
        }
    }

    /** A kazoo. Play it, and the farm animals within 12 blocks follow you for 30 seconds. */
    static final class KazooItem extends Item {
        private static final int RANGE = 12, FOLLOW_TICKS = 600, COOLDOWN = 60;
        private static final Map<Animal, Follow> FOLLOWING = new WeakHashMap<>();

        private record Follow(ServerPlayer player, long until) {}

        KazooItem(Item.Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.PLAYERS, 1.0F, 1.8F);
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.6F, 1.2F);
            player.getCooldowns().addCooldown(this, COOLDOWN);
            if (level instanceof ServerLevel s && player instanceof ServerPlayer sp) {
                long until = s.getGameTime() + FOLLOW_TICKS;
                for (Animal a : s.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(RANGE), Animal::isAlive)) {
                    FOLLOWING.put(a, new Follow(sp, until));
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        /** Each half second: the herd keeps up with whoever played to it. */
        static void tick(MinecraftServer server) {
            if (FOLLOWING.isEmpty() || server.getTickCount() % 10 != 0) return;
            FOLLOWING.entrySet().removeIf(e -> {
                Animal a = e.getKey();
                Follow f = e.getValue();
                if (!a.isAlive() || f.player().isRemoved() || f.player().level() != a.level()
                        || a.level().getGameTime() > f.until()) return true;
                if (a.distanceToSqr(f.player()) > 9) a.getNavigation().moveTo(f.player(), 1.2);
                return false;
            });
        }
    }
}
