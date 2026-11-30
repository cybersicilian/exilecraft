package com.jamming_dino.jd_resource_nodes;

import com.jamming_dino.jd_resource_nodes.strain.Purity;
import net.minecraft.util.StringRepresentable;

public enum ResourceNodeTier implements StringRepresentable {
    IMPURE("impure"),
    NORMAL("normal"),
    PURE("pure");

    private final String name;

    ResourceNodeTier(String name) {
        this.name = name;
    }

    // Friendsgiving fork (FORK.md, change 1): the yield is the strain rule's data (upstream's 1/2/4 by default).
    public int getDropCount() {
        return ResourceNodesConfig.strain().yield(purity());
    }

    public Purity purity() {
        return switch (this) {
            case IMPURE -> Purity.IMPURE;
            case NORMAL -> Purity.NORMAL;
            case PURE -> Purity.PURE;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}