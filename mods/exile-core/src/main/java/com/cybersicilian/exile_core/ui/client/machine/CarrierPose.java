package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.world.phys.Vec3;

/** Signed primary stroke in the native model's units, controller pixel offsets,
 * then any additional rotation about the same local bearing. */
public record CarrierPose(float stroke,Vec3 offset,float pitch,float spin,boolean ownsModel) {
    public CarrierPose(float stroke,Vec3 offset,float pitch,float spin) {
        this(stroke,offset,pitch,spin,false);
    }

    /** The registered model remains available as the construction preview. */
    static CarrierPose replaced() { return new CarrierPose(0,Vec3.ZERO,0,0,true); }
    static final CarrierPose PARKED=new CarrierPose(0,Vec3.ZERO,0,0);

    static CarrierPose turned(double angle) {
        return new CarrierPose((float)angle,Vec3.ZERO,0,0);
    }
}
