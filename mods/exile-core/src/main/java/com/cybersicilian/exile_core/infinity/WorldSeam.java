package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A reciprocal link between two formed arches. Neither end loads a distant dimension or reuses a stale address. */
final class WorldSeam {
    private static final String PENDING = "ExilePendingSeam";
    private static final String LINK = "SeamLink";
    private static final String TOKEN = "SeamToken";

    private WorldSeam() {}

    private static CompoundTag address(FormedMachine m) {
        var tag = new CompoundTag();
        tag.putString("dimension", m.level().dimension().location().toString());
        tag.putLong("pos", m.controllerPos().asLong());
        return tag;
    }

    private static FormedMasterBlockEntity resolve(MinecraftServer server, CompoundTag tag) {
        var id = ResourceLocation.tryParse(tag.getString("dimension"));
        if (id == null || !tag.contains("pos")) return null;
        var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) return null;
        var pos = BlockPos.of(tag.getLong("pos"));
        if (!level.hasChunkAt(pos)) return null;
        var master = FormedParts.loadedMaster(level, pos).orElse(null);
        return master != null && master.controllerPos().equals(pos)
                && (master.definition().equals(InfinityField.id("world_seam"))
                        || master.definition().equals(WorldEngine.ID)
                        || master.definition().equals(DimensionalManifold.ID)) ? master : null;
    }

    private static boolean installed(FormedMachine m) {
        if (m == null || !m.data().hasUUID(ownerKey(m))) return false;
        if (m.definition().equals(WorldEngine.ID)) return WorldEngine.operating(m, "seam", m.controllerPos());
        if (m.definition().equals(DimensionalManifold.ID)) return DimensionalManifold.installed(m);
        return InfinityField.poweredAt(m);
    }

    private static String ownerKey(FormedMachine m) {
        return m.definition().equals(WorldEngine.ID) ? WorldEngine.OWNER : InfinityField.OWNER;
    }

    static void pair(FormedMachine m, ServerPlayer operator) {
        var settings = operator.getPersistentData();
        if (!settings.contains(PENDING)) {
            settings.put(PENDING, address(m));
            operator.displayClientMessage(Component.translatable("exile_core.infinity.seam_first"), true);
            return;
        }
        var other = resolve(operator.serverLevel().getServer(), settings.getCompound(PENDING));
        boolean manifold = m.definition().equals(DimensionalManifold.ID);
        if (!installed(other) || other == m
                || manifold != other.definition().equals(DimensionalManifold.ID)
                || (manifold ? !DimensionalManifold.complementary(m, other) : other.level() == m.level())
                || !other.data().getUUID(ownerKey(other)).equals(m.data().getUUID(ownerKey(m)))) {
            settings.remove(PENDING);
            operator.displayClientMessage(Component.translatable("exile_core.infinity.seam_invalid"), true);
            return;
        }
        UUID token = UUID.randomUUID();
        bind(other, m, token);
        bind(m, other, token);
        settings.remove(PENDING);
        operator.displayClientMessage(Component.translatable("exile_core.infinity.seam_linked"), true);
    }

    private static void bind(FormedMachine source, FormedMachine target, UUID token) {
        source.data().put(LINK, address(target));
        source.data().putUUID(TOKEN, token);
        source.changed();
    }

    private static BlockPos threshold(FormedMachine m) {
        if (m.definition().equals(DimensionalManifold.ID)) return m.worldPos(m.layout().cellsOf("rail").getFirst()).above();
        if (!m.definition().equals(WorldEngine.ID)) return m.controllerPos().above();
        return m.worldPos(m.layout().cellsOf("seam").getFirst()).above(2);
    }

    static boolean connected(FormedMachine m) {
        return partner(m) != null;
    }

    static FormedMasterBlockEntity partner(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !m.data().hasUUID(TOKEN)) return null;
        var other = resolve(level.getServer(), m.data().getCompound(LINK));
        if (!installed(other) || !other.data().hasUUID(TOKEN)
                || !m.data().getUUID(TOKEN).equals(other.data().getUUID(TOKEN))
                || !address(m).equals(other.data().getCompound(LINK))) return null;
        return other;
    }

    static void travel(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !m.data().hasUUID(TOKEN)) return;
        BlockPos entry = threshold(m);
        if (!level.getBlockState(entry).isAir() || !level.getBlockState(entry.above()).isAir()) return;
        var visitors = level.getEntitiesOfClass(ServerPlayer.class, new AABB(entry).expandTowards(0, 1, 0),
                p -> !p.isSpectator() && !p.isPassenger() && !p.isVehicle() && !p.isOnPortalCooldown());
        if (visitors.isEmpty()) return;
        var other = partner(m);
        if (other == null) return;
        var target = (ServerLevel) other.level();
        Direction front = Direction.from2DDataValue(other.rotation());
        BlockPos exit = threshold(other).relative(front, 2);
        if (other.definition().equals(WorldEngine.ID)) exit = exit.below();
        if (!target.hasChunkAt(exit) || !target.getWorldBorder().isWithinBounds(exit)
                || !target.getBlockState(threshold(other)).isAir()
                || !target.getBlockState(threshold(other).above()).isAir()
                || !target.getBlockState(exit.below()).isFaceSturdy(target, exit.below(), Direction.UP)) return;
        Vec3 landing = Vec3.atBottomCenterOf(exit);
        for (var p : visitors) {
            if (!target.noCollision(p, p.getBoundingBox().move(landing.subtract(p.position())))) continue;
            var transfer = new DimensionTransition(target, landing, Vec3.ZERO, front.toYRot(),
                    p.getXRot(), DimensionTransition.DO_NOTHING);
            if (p.changeDimension(transfer) != null) p.setPortalCooldown();
        }
    }
}
