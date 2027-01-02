package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Tiny optional integration boundary. The assembler's native truth stays
 * authoritative. A renamed property or an unavailable mod fails closed. */
final class NativeFormation {
    private NativeFormation() {}

    private record Methods(Method formed,Method height) {}
    private static final ClassValue<Methods> CELESTECH=new ClassValue<>() {
        @Override protected Methods computeValue(Class<?> type) {
            Method formed=null,height=null;
            if (type.getName().startsWith("com.crist.celestech.")) {
                try {
                    formed=type.getMethod("isFormado");
                    if (type.getName().equals("com.crist.celestech.banco.BancoBE")) height=type.getMethod("alto");
                } catch (ReflectiveOperationException ignored) {
                    return new Methods(null,null);
                }
            }
            return new Methods(formed,height);
        }
    };

    static boolean ready(NativeFrames.Drawing design,BlockEntity owner,BlockState state) {
        if (design.kind().equals("oritech")) {
            var property=state.getBlock().getStateDefinition().getProperty("machine_assembled");
            return property instanceof BooleanProperty flag && state.getValue(flag)
                    && (!FrameBenefits.external(design.block()) || OritechCores.attached(owner));
        }
        var methods=CELESTECH.get(owner.getClass());
        try {
            return methods.formed!=null && Boolean.TRUE.equals(methods.formed.invoke(owner))
                    && (methods.height==null ? design.height()==0 : Integer.valueOf(design.height()).equals(methods.height.invoke(owner)));
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }
}
