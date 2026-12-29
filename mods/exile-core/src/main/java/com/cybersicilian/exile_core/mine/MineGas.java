package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile.rules.world.MineAir;
import com.cybersicilian.exile.rules.world.MineAir.Canary;
import com.cybersicilian.exile.rules.world.MineAir.Face;
import com.cybersicilian.exile.rules.world.MineAir.Flame;
import com.cybersicilian.exile.rules.world.MineAir.Pocket;
import com.cybersicilian.exile.rules.world.MineAir.Rules;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The deep mine's events (#321). A block mined underground samples the working: a seam, or any rock below the depth
 * line, lets gas into an unventilated working and moving air sweeps it out ({@link #sample}); a naked flame in hand
 * or close by then sets off firedamp past its threshold; a held Davy lamp shows the air; a caged canary near sings or
 * falls quiet; and a wide roof may warn of a fall. A naked flame set down in firedamp sets it off too. The surface
 * (open sky) is never sampled.
 */
public final class MineGas {
    /** How far from the face a naked flame still reaches the gas. */
    static final int FLAME_REACH = 4;

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onBreak(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !(e.getPlayer() instanceof ServerPlayer player)) return;
        if (player.isSpectator()) return;
        BlockPos face = e.getPos();
        Rules r = MineAirData.INSTANCE.rules();
        Pocket p = sample(level, face, e.getState(), r);
        if (MineAir.explodes(p, r)) {
            Vec3 flame = flameAt(level, player, face);
            if (flame != null) {
                ignite(level, face, flame, p, r);
                return;
            }
        }
        lamp(level, player, p, r);
        if (level.canSeeSky(face)) return;
        if (MineAir.canary(p, r) == Canary.SINGS && level.random.nextInt(Canaries.SONG_ODDS) == 0) {
            Canaries.sing(level, Canaries.near(level, player, face));
        }
        CaveIns.mined(level, face, r);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = e.getPos();
        BlockState placed = e.getPlacedBlock();
        if (placed.is(DeepMine.PROPS) && e.getEntity() instanceof ServerPlayer player
                && CaveIns.completesProp(level, at)) {
            GameplayDiscovery.PROPS.record(player);
        }
        if (!lit(placed) || level.canSeeSky(at)) return;
        Rules r = MineAirData.INSTANCE.rules();
        GasPockets gas = GasPockets.get(level);
        Pocket p = gas.at(level, at);
        if (!MineAir.explodes(p, r)) return;
        if (Ventilation.ventilated(level, at, r.ventReach())) {
            gas.set(level, at, Pocket.EMPTY);
            return;
        }
        ignite(level, at, Vec3.atCenterOf(at), p, r);
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level) CaveIns.tick(level);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent e) { CaveIns.clear(); }

    /**
     * The working's air after {@code mined} comes out at {@code face}: a seam anywhere, or any rock below the depth
     * line, lets gas into still air and moving air sweeps it clean; other rock leaves the pocket as it was.
     */
    public static Pocket sample(ServerLevel level, BlockPos face, BlockState mined, Rules r) {
        GasPockets gas = GasPockets.get(level);
        Pocket before = gas.at(level, face);
        Face kind = mined.is(DeepMine.SEAMS) ? Face.SEAM : Face.ROCK;
        // Ventilation only clears gas. When even still air would be clean the walk cannot
        // change the result. A pre-existing pocket above the depth line still needs the walk.
        Pocket still = MineAir.mined(before, kind, face.getY(), false, r);
        Pocket after = ventilate(still, () -> Ventilation.ventilated(level, face, r.ventReach()));
        gas.set(level, face, after);
        return after;
    }

    static Pocket ventilate(Pocket still, java.util.function.BooleanSupplier moving) {
        return still.equals(Pocket.EMPTY) || moving.getAsBoolean() ? Pocket.EMPTY : still;
    }

    /** The blast: firedamp burns all at once where the flame met it, and the working's pocket is spent. */
    static void ignite(ServerLevel level, BlockPos face, Vec3 flame, Pocket p, Rules r) {
        GasPockets.get(level).set(level, face, Pocket.EMPTY);
        level.explode(null, flame.x, flame.y, flame.z, MineAir.blast(p, r), true, Level.ExplosionInteraction.BLOCK);
    }

    /** Where a naked flame meets the gas: one in the miner's hand, else the nearest lit one within reach; null for none. */
    @Nullable
    static Vec3 flameAt(ServerLevel level, ServerPlayer player, BlockPos face) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).is(DeepMine.HELD_FLAMES)) return player.getEyePosition();
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -FLAME_REACH; dx <= FLAME_REACH; dx++) {
            for (int dy = -FLAME_REACH; dy <= FLAME_REACH; dy++) {
                for (int dz = -FLAME_REACH; dz <= FLAME_REACH; dz++) {
                    p.set(face.getX() + dx, face.getY() + dy, face.getZ() + dz);
                    if (lit(level.getBlockState(p))) return Vec3.atCenterOf(p);
                }
            }
        }
        return null;
    }

    /** A naked flame, burning: in the tag, and lit where the block can be out. */
    static boolean lit(BlockState s) {
        if (!s.is(DeepMine.FLAMES)) return false;
        return !s.hasProperty(BlockStateProperties.LIT) || s.getValue(BlockStateProperties.LIT);
    }

    /** A held Davy lamp shows the air at the face; flaring blue, it hisses. */
    static void lamp(ServerLevel level, ServerPlayer player, Pocket p, Rules r) {
        Flame flame = MineAir.lamp(p, r);
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = player.getItemInHand(hand);
            if (!s.is(DeepMine.DAVY_LAMP.get())) continue;
            if (DavyLampItem.setFlame(s, flame) && flame == Flame.BLUE) {
                level.playSound(null, player.blockPosition(), SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.4F);
            }
        }
    }
}
