package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Public altar status only. The caller must enforce read permission. */
public final class BloodAltarReadout {
    private BloodAltarReadout() {}
    private record Altar(Method tier, Method blood, Method capacity, Method active) {}
    private static final ClassValue<Optional<Altar>> ALTARS = new ClassValue<>() {
        @Override protected Optional<Altar> computeValue(Class<?> type) {
            if (!type.getName().equals("com.breakinblocks.neovitae.common.blockentity.AraVitaeTile")) return Optional.empty();
            try {
                return Optional.of(new Altar(type.getMethod("getTier"), type.getMethod("getCurrentBlood"),
                        type.getMethod("getCapacity"), type.getMethod("isActive")));
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)
                || !"neovitae:ara_vitae".equals(
                    BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString())) return null;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level || !pos.equals(entity.getBlockPos())) return null;
        var access = ALTARS.get(entity.getClass());
        if (access.isEmpty()) return null;
        try {
            var altar = access.get();
            Object tierValue = altar.tier().invoke(entity);
            Object bloodValue = altar.blood().invoke(entity);
            Object capacityValue = altar.capacity().invoke(entity);
            Object activeValue = altar.active().invoke(entity);
            if (!(tierValue instanceof Integer tier) || !(bloodValue instanceof Integer blood)
                    || !(capacityValue instanceof Integer capacity) || !(activeValue instanceof Boolean active)
                    || tier < 0 || blood < 0 || capacity <= 0 || blood > capacity) return null;
            return "Blood altar • Tier " + tier + " • Blood " + blood + "/" + capacity
                    + " • " + (active ? "Active" : "Idle");
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
