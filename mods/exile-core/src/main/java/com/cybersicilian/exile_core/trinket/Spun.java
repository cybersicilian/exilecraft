package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gadget.Aloft;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Spinneret Belt ({@link Pieces}): sneak while falling and the belt spins a floor of web under its wearer, three
 * blocks square, which holds for twenty seconds and then frays to nothing. The web is a block of its own
 * ({@code exile_core:spun_web}): a thin sheet at the top of its space, with no item and no drops.
 */
public final class Spun {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);

    public static final DeferredBlock<Block> WEB = BLOCKS.register("spun_web", () -> new Web(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL).strength(0.2f).sound(SoundType.WOOL).noOcclusion().noLootTable()
            .pushReaction(PushReaction.DESTROY)));

    /** The least fall, in blocks, at which a sneak spins: a hop with sneak held spins nothing. */
    static final float MIN_FALL = 1;

    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private Spun() {}

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        NeoForge.EVENT_BUS.addListener(Spun::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> NEXT.remove(e.getEntity().getUUID()));
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || p.onGround() || p.fallDistance < MIN_FALL) return;
        spin(p);
    }

    /**
     * Spins the web under {@code p} if they wear the belt, it has rested and they have the breath: every open space
     * in the square under their feet takes a sheet. True when at least one was spun.
     */
    public static boolean spin(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        if (!Pieces.wears(p, Verb.WEB) || NEXT.getOrDefault(p.getUUID(), 0L) > now || p.isSpectator() || p.isPassenger()
                || p.isInWater() || Aloft.mode(p) != com.cybersicilian.exile.rules.gadget.Wings.Mode.NONE) return false;
        // far enough under a falling body that it is still there when the body arrives
        double lead = Math.min(3, Math.max(0, -p.getDeltaMovement().y) * 2);
        BlockPos centre = BlockPos.containing(p.getX(), p.getY() - 1 - lead, p.getZ());
        int r = Trinkets.WEB_RADIUS;
        boolean room = false;
        for (BlockPos at : BlockPos.betweenClosed(centre.offset(-r, 0, -r), centre.offset(r, 0, r))) {
            if (level.getBlockState(at).canBeReplaced() && level.getFluidState(at).isEmpty()) room = true;
        }
        if (!room || !Stamina.spend(p, Trinkets.WEB_COST)) return false;
        BlockState web = WEB.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(centre.offset(-r, 0, -r), centre.offset(r, 0, r))) {
            if (!level.getBlockState(at).canBeReplaced() || !level.getFluidState(at).isEmpty()) continue;
            level.setBlockAndUpdate(at, web);
            level.scheduleTick(at.immutable(), WEB.get(), Trinkets.WEB_TICKS);
        }
        NEXT.put(p.getUUID(), now + Trinkets.WEB_COOLDOWN);
        level.playSound(null, centre, SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.8f, 1.3f);
        return true;
    }

    /** A sheet of spun web: it frays when its tick comes due. */
    static final class Web extends Block {
        private static final VoxelShape SHEET = Block.box(0, 14, 0, 16, 16, 16);

        Web(Properties props) { super(props); }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHEET; }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            level.destroyBlock(pos, false);
        }
    }
}
