package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.city.Rect;
import com.cybersicilian.exile_wilderness.city.Side;
import com.cybersicilian.exile_wilderness.world.wayworks.Section;
import net.minecraft.world.level.block.state.BlockState;

/** Fit the compiled urban sections to occupied lots without changing the underlying room graph. */
final class CityRoofs {
    private CityRoofs() {}

    static Section local(String style, long seed) {
        return switch (style) {
            case "settler" -> Section.CROWN;
            case "starwatch" -> Section.WATCH;
            case "hollowed" -> Section.HOLLOW;
            case "adherent" -> Section.LIGHT;
            default -> Section.values()[Math.floorMod(seed,Section.values().length)];
        };
    }

    static Section forWork(Section local, String work) {
        return switch (work) {
            case "smithy", "war_forge" -> Section.FORGE;
            case "bakery" -> Section.CINDER;
            case "chapel" -> Section.LIGHT;
            case "herbarium" -> Section.ROOT;
            case "storeroom", "crypt" -> Section.WARREN;
            case "cottage" -> Section.HEARTH;
            case "stable" -> Section.FELL;
            case "market_hall" -> Section.TIDE;
            case "granary" -> Section.FEN;
            case "seminary" -> Section.SUN;
            default -> local;
        };
    }

    static void cover(CityCanvas c, Rect r, int y, Side front, Section section, BlockState roof, BlockState beam) {
        boolean right = (c.seed & 1) != 0;
        for (int x=r.x0(); x<=r.x1(); x++) for (int z=r.z0(); z<=r.z1(); z++) {
            int a = (int)Math.round(8.0*(x-r.x0())/Math.max(1,r.w()-1))-4;
            int b = (int)Math.round(8.0*(z-r.z0())/Math.max(1,r.d()-1))-4;
            int u = front.dz*a-front.dx*b, v = front.dx*a+front.dz*b;
            int rise = section.roof(u+4,v+4,right);
            for (int j=0; j<=rise; j++) {
                c.set(x,y+j,z,j == rise && (u == 0 || v == 0) ? beam : roof);
            }
        }
    }
}
