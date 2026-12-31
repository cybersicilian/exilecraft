package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Visible metal and stamped contact count of an installed facade. Read the synced
 * stack on this face, never the level of the controller or its upgrade slots. */
public enum PanelStock {
    PRIMITIVE(0xa56d40,1),
    BRASS(0xebaf56,2),
    BRONZE(0xc56a3c,3),
    STEEL(0xa3b4c8,4),
    COBALT(0x509ee2,5),
    DURATIUM(0x66d9c0,6);

    private final int metal,contacts;
    PanelStock(int metal,int contacts) {
        this.metal=metal;
        this.contacts=contacts;
    }
    public int metal() { return metal; }
    public int contacts() { return contacts; }

    static PanelStock of(PanelGrade grade) {
        return switch(grade) {
            case PRIMITIVE -> PRIMITIVE;
            case BRASS -> BRASS;
            case BRONZE -> BRONZE;
            case STEEL -> STEEL;
            case COBALT -> COBALT;
            case DURATIUM -> DURATIUM;
        };
    }

    public static PanelStock at(Level level,BlockPos pos,Direction face) {
        if(level.isLoaded(pos) && level.getBlockEntity(pos) instanceof FormedPartBlockEntity part && part.fitted()) {
            var module=part.rack().module(face);
            if(module!=null && module.role()==FrameSocket.Role.PANEL) return of(module.grade());
        }
        return BRASS;
    }
}
