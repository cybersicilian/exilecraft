package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Read a native side setting only; the caller has already authorized the target. */
public final class FluidSideReadout {
    private FluidSideReadout() {}
    private record Access(Method side, Method dummy) {}
    private static final ClassValue<Optional<Access>> ACCESS = new ClassValue<>() {
        @Override protected Optional<Access> computeValue(Class<?> type) {
            String name = type.getName();
            boolean pump = name.equals("blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity");
            if (!pump && !name.equals("blusunrize.immersiveengineering.common.blocks.wooden.WoodenBarrelBlockEntity")
                    && !name.equals("blusunrize.immersiveengineering.common.blocks.metal.MetalBarrelBlockEntity"))
                return Optional.empty();
            try {
                return Optional.of(new Access(type.getMethod("getSideConfig", Direction.class),
                        pump ? type.getMethod("isDummy") : null));
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        String expected = switch (id) {
            case "immersiveengineering:fluid_pump" -> "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity";
            case "immersiveengineering:wooden_barrel" -> "blusunrize.immersiveengineering.common.blocks.wooden.WoodenBarrelBlockEntity";
            case "immersiveengineering:metal_barrel" -> "blusunrize.immersiveengineering.common.blocks.metal.MetalBarrelBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level || !pos.equals(owner.getBlockPos())
                || owner.getBlockState() != level.getBlockState(pos) || !owner.getClass().getName().equals(expected)) return null;
        var access = ACCESS.get(owner.getClass());
        if (access.isEmpty()) return null;
        try {
            var methods = access.get();
            if (methods.dummy() != null) {
                Object dummy = methods.dummy().invoke(owner);
                if (!(dummy instanceof Boolean isDummy) || isDummy) return null;
            }
            Object value = methods.side().invoke(owner, side);
            if (!(value instanceof Enum<?> mode)
                    || !mode.getDeclaringClass().getName().equals("blusunrize.immersiveengineering.api.IEEnums$IOSideConfig")) return null;
            return switch (mode.name()) {
                case "NONE", "INPUT", "OUTPUT" -> "Fluid side " + side.getName() + " • " + mode.name().toLowerCase(Locale.ROOT);
                default -> null;
            };
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
