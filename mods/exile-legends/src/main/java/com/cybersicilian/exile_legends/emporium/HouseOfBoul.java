package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class HouseOfBoul {
    private HouseOfBoul() {}
    static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "house_of_boul"));
    static final DeferredHolder<EntityType<?>, EntityType<BoulDelegate>> DELEGATE =
            EmporiumInit.ENTITIES.register("boul_delegate", () -> EntityType.Builder
                    .<BoulDelegate>of(BoulDelegate::new, MobCategory.MISC).sized(0.5F, 1F)
                    .noSave().noSummon().clientTrackingRange(8).build("exile_legends:boul_delegate"));

    public static void init(IEventBus bus) {
        HouseFitting.register();
        HouseView.init(bus);
        bus.addListener((EntityAttributeCreationEvent e) ->
                e.put(DELEGATE.get(), RhevBoulEntity.createAttributes().build()));
        if (FMLEnvironment.dist == Dist.CLIENT) HouseClient.init(bus);
        bus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(HouseGameTest.class));
        HouseCases.init();
        var game = NeoForge.EVENT_BUS;
        game.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        game.addListener(HouseOfBoul::use);
        game.addListener((BlockEvent.BreakEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel l)) return;
            if (l.dimension() == LEVEL) e.setCanceled(true);
            else if (l == l.getServer().overworld()) {
                var arch = HouseData.get(l.getServer()).arch;
                if (arch != null && TwistedArch.FRAME.containsKey(e.getPos().subtract(arch))) e.setCanceled(true);
            }
        });
        game.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getLevel() instanceof ServerLevel l && l.dimension() == LEVEL) e.setCanceled(true);
        });
        game.addListener((ExplosionEvent.Detonate e) -> {
            if (e.getLevel().dimension() == LEVEL) e.getAffectedBlocks().clear();
            else if (e.getLevel() instanceof ServerLevel l && l == l.getServer().overworld()) {
                var arch = HouseData.get(l.getServer()).arch;
                if (arch != null) e.getAffectedBlocks().removeIf(pos -> TwistedArch.FRAME.containsKey(pos.subtract(arch)));
            }
        });
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel().dimension() == LEVEL && e.getHand() != InteractionHand.MAIN_HAND) {
            e.setCanceled(true);
            return;
        }
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || p instanceof FakePlayer || p.isSpectator() || !p.isAlive() || p.isPassenger()) return;
        ServerLevel here = p.serverLevel();
        BlockPos pos = e.getPos();
        if (here.dimension() == LEVEL) {
            var data = HouseData.get(p.server);
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            if (TwistedArch.touches(HouseRooms.EXIT, pos)) leave(p, data);
            else if (!BoulCity.use(p,data,pos) && !HouseAssignments.use(p,data,pos)) HouseCases.inspect(p, data, pos);
        } else if (here == p.server.overworld()) {
            var data = HouseData.get(p.server);
            if (TwistedArch.touches(data.arch, pos)) {
                var house = p.server.getLevel(LEVEL);
                if (house == null) return;
                boolean city=BoulCity.enabled(house);
                if (city) BoulCity.build(house);
                else HouseRooms.furnish(house,data);
                var trip = new HouseData.Journey(here.dimension().location().toString(), p.blockPosition(), p.getYRot(), null);
                if (travel(p,house,city ? BoulCity.ARRIVAL : HouseRooms.EXIT.north(2),trip,city ? -7 : 0)) {
                    if (city) BoulCity.arrive(p,data);
                    else HouseCases.arrive(p,data);
                }
            } else if (!HouseView.bargain(p,data,pos) && !HouseCases.deliver(p, data, pos)) return;
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
    }

    private static void tick(MinecraftServer server) {
        HouseData data = HouseData.get(server);
        if (data.performance != null) data.performance.tick(server, data);
        BoulCity.tick(server,data);
        HouseAssignments.tick(server,data);
        if (server.overworld().getGameTime() % 10 != 0) return;
        ServerLevel house = server.getLevel(LEVEL);
        if (house == null) return;
        TwistedArch.look(server.overworld(), data);
        if (house.players().isEmpty()) return;
        if (data.furnished && house.isLoaded(HouseRooms.ARCHIVE)) HouseRooms.furnish(house, data);
        if (house.isLoaded(BoulCity.ARCH)) TwistedArch.breathe(house,BoulCity.ARCH);
        if (house.isLoaded(HouseRooms.EXIT)) TwistedArch.breathe(house, HouseRooms.EXIT);
        for (var p : List.copyOf(house.players())) {
            // A disconnected witness never comes back to an empty stage. Rescue falls and orphaned arrivals too.
            if (p.isAlive() && !BoulCity.visiting(p,data) && !HouseAssignments.present(p,data) && data.rescue(p.getUUID(), p.blockPosition())) leave(p, data);
        }
    }

    static boolean travel(ServerPlayer p, ServerLevel house, BlockPos at, HouseData.Journey trip, float pitch) {
        var data = HouseData.get(p.server);
        Vec3 landing = safe(house, at);
        if (landing == null || !p.teleportTo(house, landing.x, landing.y, landing.z, Set.of(), 180F, pitch)) return false;
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        data.visits.put(p.getUUID(), trip);
        data.setDirty();
        house.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 0.5F);
        return true;
    }

    static void leave(ServerPlayer p, HouseData data) {
        var trip = data.visits.get(p.getUUID());
        PrivateFunction.shut(p.server, trip);
        ServerLevel to = trip == null ? null : EmporiumVisits.level(p.server, trip.dimension());
        Vec3 spot = to == null || to.dimension() == LEVEL ? null : safe(to, trip.from());
        if (spot == null) {
            to = p.server.overworld();
            BlockPos spawn = to.getSharedSpawnPos();
            spot = safe(to, spawn);
            for (int radius = 0; spot == null && radius <= 32; radius += 8) {
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var at = spawn.relative(dir, radius);
                    if (!to.getWorldBorder().isWithinBounds(at)) continue;
                    spot = safe(to, to.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at));
                    if (spot != null || radius == 0) break;
                }
            }
        }
        if (spot == null || !p.teleportTo(to, spot.x, spot.y, spot.z, Set.of(), trip == null ? 0 : trip.yaw(), 0)) return;
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        data.departed(p.getUUID());
        if (trip != null && trip.door() != null)
            to.playSound(null, p.blockPosition(), SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.8F);
    }

    static Vec3 safe(ServerLevel level, BlockPos start) {
        for (BlockPos at : BlockPos.withinManhattan(start, 4, 3, 4)) {
            if (level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at)
                    || !level.getFluidState(at).isEmpty() || !level.getFluidState(at.above()).isEmpty()) continue;
            Vec3 spot = DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, at, true);
            if (spot != null) return spot;
        }
        return null;
    }
}
