package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.DETAIL;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.server.packs.resources.ResourceManager;

/** Extrude the visible outline of a die, including internal holes. Runs of aligned edges merge.
 * Reading alpha happens once at reload. No texture readback or mesh construction in the render loop. */
record ReliefProfile(double height, List<Edge> edges) {
    record Edge(double x, double y, double u, double v, int nx, int ny) {}
    private static final ReliefProfile FLAT = new ReliefProfile(0,List.of());
    private static volatile Map<Enum<?>, ReliefProfile> library = Map.of();

    static ReliefProfile of(Enum<?> key) { return library.getOrDefault(key, FLAT); }

    // Separate cuts keep a structural pipe in the drive from raising the same
    // artwork when it is printed on a scale or an inventory diagram.
    private static volatile Map<InstrumentSprite,ReliefProfile> drives=Map.of();
    static ReliefProfile drive(InstrumentSprite s) { return drives.getOrDefault(s,FLAT); }

    static double height(RackSprite s) {
        return switch(s) {
            case LEVER, EBONY, BALL, HANDLE, KNOB, WHEEL, THUMB, CRANK, PULL, PLUNGER, KEY_BIT -> 13;
            case LOW, HIGH, BLUE, BRONZE, IVORY_KNOB, KEY, KEY_DOWN, DANGER, ROCKER, WIND,
                    START, STOP, RESET, PADDLE, ARM, FINE, GATE, THROW, FOB -> 8;
            case WHITE_BASE, RAIL, FADER, PORCELAIN, MICA, SLIDE, PUMP, BUS, CONTACT, KEYBED, TRACK, KEYWAY, ENAMEL, COLLAR, GEAR, FLYWHEEL, BRACE, MARKER, IMPELLER, PAWL, SAW, WEIGHT, GUARD, HOOK,
                    HOT, COLD, HOPPER, LINK, BARREL, TOOTHED, TRIM, CROWN, PIN, FOIL, SPRING, STOPPER -> 3;
            default -> 0;
        };
    }

    static double height(InstrumentSprite s) {
        return switch(s) {
            case LEVER, KNOB, WOOD_HANDLE, VALVE, WHEEL, LOCATOR, PORCELAIN -> 11;
            case POINTER, HUB, SCREW, TURN, BOLT, CLIP, FAN, LENS, ROLLER, PISTON, SPROCKET,
                    GATE, PLATEN, SIEVE, TRAY, THROW, SHACKLE, ROD, FLYWHEEL, GLOBE,
                    BLADE, RAKE, SAW, LOUVRE, BELLOWS, BELTING, FABRIC, ANVIL -> 4;
            default -> 0;
        };
    }

    static void reload(ResourceManager resources,java.util.Set<InstrumentBook.Rig> rigs) {
        Map<Enum<?>, ReliefProfile> cuts = new HashMap<>();
        try (var in = resources.open(CabinetInk.FITTINGS); var sheet = NativeImage.read(in)) {
            for (var s : RackSprite.values()) {
                double height=height(s);
                if (height>0) cuts.put(s,cut(sheet,s.u,s.v,s.width,s.height,height,RackSprite.HEIGHT));
            }
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("Cannot read fitting outlines. Keeping their printed faces",e);
        }
        Map<InstrumentSprite,ReliefProfile> machinery=new java.util.EnumMap<>(InstrumentSprite.class);
        try (var in = resources.open(CabinetInk.SHEET); var sheet = NativeImage.read(in)) {
            DriveMask.reload(resources,rigs,sheet);
            for (var s : InstrumentSprite.values()) {
                double height=height(s);
                double depth=DriveCasting.stock(s);
                if (depth<=0) continue;
                var profile=cut(sheet,s.u,s.v,s.width,s.height,depth,InstrumentSprite.SIZE);
                machinery.put(s,profile);
                if (height>0) cuts.put(s,profile);
            }
        } catch (IOException | RuntimeException e) {
            DriveMask.install(Map.of(),Map.of());
            ExileCore.LOGGER.warn("Cannot read workshop outlines. Keeping their printed faces",e);
        }
        drives=Map.copyOf(machinery);
        library = Map.copyOf(cuts);
    }

    private static ReliefProfile cut(NativeImage sheet,int u,int v,int width,int height,double relief,int atlasHeight) {
        double sx=sheet.getWidth()/(double)InstrumentSprite.SIZE, sy=sheet.getHeight()/(double)atlasHeight;
        return trace(width,height,relief,(x,y)->{
            int px=(int)((u+(x+.5)*DETAIL)*sx),py=(int)((v+(y+.5)*DETAIL)*sy);
            return (sheet.getPixelRGBA(px,py)>>>24)>=130;
        });
    }

    static ReliefProfile trace(int w,int h,double rise,BiPredicate<Integer,Integer> full) {
        boolean[][] mask=new boolean[h+2][w+2];
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) mask[y+1][x+1]=full.test(x,y);
        var edges=new ArrayList<Edge>();
        for(int side:new int[]{-1,1}) {
            for(int y=0;y<h;y++) {
                int x=0;
                while(x<w) {
                    if (!mask[y+1][x+1] || mask[y+1+side][x+1]) { x++;continue; }
                    int a=x;
                    do x++; while(x<w && mask[y+1][x+1] && !mask[y+1+side][x+1]);
                    double b=(y+(side>0?1.:0.))/h;
                    edges.add(new Edge((double)a/w,b,(double)x/w,b,0,side));
                }
            }
            for(int x=0;x<w;x++) {
                int y=0;
                while(y<h) {
                    if (!mask[y+1][x+1] || mask[y+1][x+1+side]) { y++;continue; }
                    int a=y;
                    do y++; while(y<h && mask[y+1][x+1] && !mask[y+1][x+1+side]);
                    double b=(x+(side>0?1.:0.))/w;
                    edges.add(new Edge(b,(double)a/h,b,(double)y/h,side,0));
                }
            }
        }
        // Pathological cut-outs should degrade gracefully rather than multiply frame cost.
        return edges.size()>480 ? FLAT : new ReliefProfile(rise,List.copyOf(edges));
    }
}
