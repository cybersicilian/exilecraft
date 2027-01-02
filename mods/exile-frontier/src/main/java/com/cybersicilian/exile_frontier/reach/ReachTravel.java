package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Going to a Reach and coming back (#2378; docs/progression/acts/act-10-reaches.md § The door). A stabilized rift sends
 * a player to the Reach's landing at its origin, where a lodestone stands (set the first time anyone lands); the
 * player's way home is saved on them. A use on the landing's lodestone sends them back to where they left. A Reach is
 * one biome about 2,048 blocks across: past {@link #BOUND} from the landing a player is turned back.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ReachTravel {
    /** How far from the landing a Reach reaches, each way. */
    static final int BOUND = 1024;
    static final String FROM = ExileFrontier.MOD_ID + ".reach_from";
    private static final String KEY = "exile_frontier.reach.";

    private ReachTravel() {}

    /** Record the home and spend the plate charge only after the player actually arrives. */
    public static boolean enter(ServerPlayer player, Reach reach) {
        if (preflight(player, reach, true) != Entry.READY) return false;
        ServerLevel to = player.server.getLevel(reach.dimension);
        var body = player.getDimensions(Pose.STANDING);
        ReachLanding.Arrival arrival = ReachLanding.arrive(to, body);
        if (arrival == null) return false;
        BlockPos landing = arrival.marker();
        BlockPos feet = arrival.feet();
        CompoundTag from = new CompoundTag();
        from.putString("dim", player.level().dimension().location().toString());
        from.putDouble("x", player.getX());
        from.putDouble("y", player.getY());
        from.putDouble("z", player.getZ());
        ReachLanding.stamp(from, to, landing);
        if (!move(player, to, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5)) return false;
        player.getPersistentData().put(FROM, from);
        // A smaller, local response at the actual return marker, only after arrival.
        to.sendParticles(ParticleTypes.REVERSE_PORTAL, landing.getX() + 0.5, landing.getY() + 1.0,
                landing.getZ() + 0.5, 12, 0.26, 0.32, 0.26, 0.02);
        to.playSound(null, landing, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.22f, 1.4f);
        ReachResidents.arrived(to, reach, landing);
        Cue.mark(player, landing);
        ExileHints.fire(player, "exile_frontier:reach_guide", "landing",
                new HintTip.Where(Component.translatable(KEY + "landing", landing.getY()), HintTip.Anchor.block(landing)));
        return true;
    }

    enum Entry { READY, NO_LEVEL, ALREADY_BOUND, UNSAFE_HOME }

    /** Read-only checks shared by the plate's inspection and the actual crossing. */
    static Entry preflight(ServerPlayer player, Reach reach, boolean load) {
        ServerLevel to = player.server.getLevel(reach.dimension);
        if (to == null) {
            if (load) {
                ExileFrontier.LOG.warn("No level for the Reach {}; is its dimension data loaded?", reach.id);
            }
            return Entry.NO_LEVEL;
        }
        // A second door cannot overwrite the one way home.
        if (player.serverLevel() == to || (Reach.of(player.level()).isPresent()
                && player.getPersistentData().contains(FROM))) return Entry.ALREADY_BOUND;
        if (!ReturnFooting.safe(player.serverLevel(), player.position(), player.getDimensions(Pose.STANDING), player, load)) {
            return Entry.UNSAFE_HOME;
        }
        return Entry.READY;
    }

    private static boolean move(ServerPlayer player, ServerLevel to, double x, double y, double z) {
        if (player.serverLevel() == to) return false;
        player.stopRiding();
        player.teleportTo(to, x, y, z, player.getYRot(), player.getXRot());
        if (player.serverLevel() != to || !(player.distanceToSqr(x, y, z) <= 0.01)) return false;
        player.resetFallDistance();
        return true;
    }

    static boolean validHome(CompoundTag from) {
        if (from.getString("dim").isBlank() || ResourceLocation.tryParse(from.getString("dim")) == null) return false;
        for (String key : new String[]{"x", "y", "z"}) {
            if (!from.contains(key, Tag.TAG_ANY_NUMERIC) || !Double.isFinite(from.getDouble(key))) return false;
        }
        return Math.abs(from.getDouble("x")) < 30000000 && Math.abs(from.getDouble("z")) < 30000000
                && Math.abs(from.getDouble("y")) < 20000000;
    }

    /** Preserve the original departure if a level is unavailable or the teleport is refused. */
    static boolean returnHome(ServerPlayer player) { return returnHome(player, ReachTravel::move); }

    @FunctionalInterface
    interface Transfer {
        boolean move(ServerPlayer player, ServerLevel to, double x, double y, double z);
    }

    static boolean returnHome(ServerPlayer player, Transfer transfer) {
        CompoundTag from = player.getPersistentData().getCompound(FROM);
        ServerLevel home = null;
        if (validHome(from)) {
            ResourceLocation id = ResourceLocation.tryParse(from.getString("dim"));
            if (id == null) return false;
            home = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            if (home == null) return false; // An unavailable dimension can come back.
        }
        var body = player.getDimensions(Pose.STANDING);
        double y = from.getDouble("y");
        Vec3 feet;
        if (home != null && home != player.serverLevel()
                && y >= home.getMinBuildHeight() && y < home.getMaxBuildHeight()) {
            Vec3 exact = new Vec3(from.getDouble("x"), y, from.getDouble("z"));
            boolean recover = player.isShiftKeyDown() && player.getMainHandItem().isEmpty()
                    && player.getOffhandItem().isEmpty();
            feet = ReturnFooting.choose(home, exact, body, recover);
        } else {
            // No usable address. Even the old spawn fallback needs a safe, supported arrival.
            home = player.server.overworld();
            feet = ReturnFooting.choose(home, Vec3.atBottomCenterOf(home.getSharedSpawnPos()), body, true);
        }
        if (feet == null) return false;
        boolean arrived = transfer.move(player, home, feet.x, feet.y, feet.z);
        if (arrived) player.getPersistentData().remove(FROM);
        return arrived;
    }

    public static void leave(ServerPlayer player) { returnHome(player); }

    @SubscribeEvent
    public static void useLodestone(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)
                || player.isSpectator() || player.isRemoved() || !player.isAlive() || e.getLevel() != player.level()
                || !player.getMainHandItem().isEmpty() || player.getOffhandItem().is(Items.COMPASS)
                || Reach.of(player.level()).isEmpty()) return;
        ServerLevel source = player.serverLevel();
        BlockPos at = e.getPos();
        if (!player.canInteractWithBlock(at, 1.0)) return;
        CompoundTag trip = player.getPersistentData().getCompound(FROM);
        var intent = ReachLanding.use(source, trip, at, player.isShiftKeyDown() && player.getOffhandItem().isEmpty());
        if (intent == ReachLanding.Return.PASS) return;
        if (intent == ReachLanding.Return.HINT) {
            Cue.mark(player, at);
            Cue.read(player, List.of(Component.translatable(KEY + "recover")));
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
        e.setCanceled(true);
        boolean moved = returnHome(player);
        e.setCancellationResult(moved ? InteractionResult.SUCCESS : InteractionResult.FAIL);
        if (moved) flash(source, at);
        else {
            Cue.no(player, at, Why.PLACE);
            ExileHints.fire(player, "exile_frontier:reach_guide", "retry", HintTip.Where.of(source.getBlockState(at), at));
        }
    }

    /** The Reach's edge: a player past {@link #BOUND} is set back inside. */
    @SubscribeEvent
    public static void bound(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        if (Reach.of(player.level()).isEmpty()) return;
        double x = player.getX(), z = player.getZ();
        if (Math.abs(x) <= BOUND && Math.abs(z) <= BOUND) return;
        double edge = BOUND - 4;
        player.teleportTo(Mth.clamp(x, -edge, edge), player.getY(), Mth.clamp(z, -edge, edge));
        Cue.no(player, Why.PLACE);   // the Reach's edge
    }

    static void flash(ServerLevel level, BlockPos at) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 48, 0.6, 1.0, 0.6, 0.05);
        level.playSound(null, at, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.3f, 1.4f);
    }
}
