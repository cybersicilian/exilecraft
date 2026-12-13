package com.cybersicilian.exile_core.compat.drill;

/**
 * Whether a Create mechanical drill carries a carbide drill head (#3295), kept by
 * {@code mixin/compat/create/DrillCarbideHeadMixin} on the drill's block entity and saved and sent with its own data.
 */
public interface CarbideHeadHolder {
    boolean exile$carbideHead();

    void exile$setCarbideHead(boolean fitted);
}
