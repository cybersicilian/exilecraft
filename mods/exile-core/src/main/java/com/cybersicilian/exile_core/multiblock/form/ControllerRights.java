package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/** The monitor, inventory and building permissions are separate on CelesTech networks.
 * Cache only the public API. Chips, locks, trust and ownership can change between two clicks. */
final class ControllerRights {
    private ControllerRights() {}
    enum Action { READ, OPERATE, FIT }

    private record Api(Method allowed, Object monitor, Object inventory, Object operate, Object build) {
        boolean permits(Player who, BlockEntity controller, Object permission) throws ReflectiveOperationException {
            return Boolean.TRUE.equals(allowed.invoke(null,who,controller,permission));
        }
    }
    private static final ClassValue<Api> RIGHTS=new ClassValue<>() {
        protected Api computeValue(Class<?> type) {
            try {
                var loader=type.getClassLoader();
                var controller=Class.forName("com.crist.celestech.multibloque.ControladorBE",false,loader);
                if (!controller.isAssignableFrom(type)) return null;
                var policy=Class.forName("com.crist.celestech.seguridad.SeguridadRed",false,loader);
                var key=Class.forName("com.crist.celestech.seguridad.PermisoSeguridad",false,loader);
                return new Api(policy.getMethod("tienePermiso",Player.class,controller,key),
                        key.getField("VER_MONITOR").get(null), key.getField("INVENTARIOS").get(null),
                        key.getField("OPERAR_MAQUINA").get(null),key.getField("CONSTRUCCION").get(null));
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
                return null;
            }
        }
    };

    static boolean permits(ServerPlayer who, BlockPos root, Action action) {
        ServerLevel level=who.serverLevel();
        if (!level.hasChunkAt(root) || !level.mayInteract(who,root)) return false;
        var id=BuiltInRegistries.BLOCK.getKey(level.getBlockState(root).getBlock());
        if (!id.getNamespace().equals("celestech")) return true;
        var be=level.getBlockEntity(root);
        if (be==null || be.isRemoved() || be.getLevel()!=level || !root.equals(be.getBlockPos())) return false;
        // Plain tanks and the intake are sided devices outside ControladorBE's security domain.
        String type=be.getClass().getName();
        if (action==Action.READ && (id.getPath().equals("air_intake") && type.equals("com.crist.celestech.aire.TomaAireBE")
                || type.equals("com.crist.celestech.tanque.TanqueBE") &&
                   (id.getPath().startsWith("fluid_tank_") || id.getPath().startsWith("gas_tank_")))) return true;
        try {
            var api=RIGHTS.get(be.getClass());
            if (api==null) return false;
            if (id.getPath().equals("security_console"))
                return action==Action.READ && Boolean.TRUE.equals(be.getClass().getMethod("puedeAdministrar",Player.class).invoke(be,who));
            if (action==Action.FIT) return api.permits(who,be,api.build);
            if (!api.permits(who,be,api.monitor)) return false;
            if (action==Action.READ) return !id.getPath().equals("matter_compactor") || api.permits(who,be,api.inventory);
            return api.permits(who,be,api.operate) && api.permits(who,be,api.inventory);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
