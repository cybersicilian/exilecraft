package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile.rules.multiblock.form.FittingExamples;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Two optional hook-ups, relative to the same trimmed drawing that builders use.
 * A client receives only unlocked examples. These are hints, never permission to fit a face. */
public record MountBook(Map<ResourceLocation,Kit> kits) implements CustomPacketPayload {
    private static final int MAX_DRAWINGS = 512;
    public record Point(int x, int y, int z, Direction side, Role role) {
        public Point {
            if (x < 0 || x >= 512 || y < 0 || y >= 512 || z < 0 || z >= 512
                    || !side.getAxis().isHorizontal() || role == Role.FRAME || role.legacy())
                throw new IllegalArgumentException("Invalid fitting example");
        }
        public Direction turn(Direction facing) {
            return switch (facing) {
                case EAST -> side.getClockWise();
                case SOUTH -> side.getOpposite();
                case WEST -> side.getCounterClockWise();
                default -> side;
            };
        }
    }
    public record Kit(PanelGrade grade,List<List<Point>> routes) {
        public Kit {
            if (routes.isEmpty() || routes.size() > 2) throw new IllegalArgumentException("Expected one or two layouts");
            routes = routes.stream().map(List::copyOf).toList();
            for (var route : routes) {
                if (route.isEmpty() || route.size() > 16) throw new IllegalArgumentException("Too many fittings");
                var occupied = new HashSet<Long>();
                for (var p : route) {
                    long key = (((long)p.x()*512+p.y())*512+p.z())*4+p.side().get2DDataValue();
                    if (!occupied.add(key)) throw new IllegalArgumentException("Duplicate fitting position");
                }
            }
        }
    }

    public MountBook {
        if (kits.size() > MAX_DRAWINGS) throw new IllegalArgumentException("Too many machine plans");
        kits = Map.copyOf(kits);
    }

    public static final Type<MountBook> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"mount_book"));
    public static final StreamCodec<FriendlyByteBuf,MountBook> CODEC = StreamCodec.of(MountBook::write,MountBook::read);
    public static volatile Consumer<Map<ResourceLocation,Kit>> onList = kits -> {};
    @Override public Type<MountBook> type() { return TYPE; }

    public static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(
                TYPE,CODEC,(packet,ctx) -> ctx.enqueueWork(() -> onList.accept(packet.kits()))));
    }

    /** Match the same collision shape the server tests at installation time. */
    public static boolean clear(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos at, Direction side) {
        return FrameSocket.clear(world,at,side);
    }

    public static Kit kit(FrameGuide guide) {
        var plan = FrameDrawings.profile(guide.id());
        if (plan == null || plan.arrangements().isEmpty()) return null;
        var def = FrameDrawings.resolve(guide.id()).orElse(null);
        if (def == null) return null;
        var bounds = def.pattern().bounds(0);
        var routes = new ArrayList<List<Point>>();
        for (var path : FittingExamples.forPlan(plan)) {
            var points = new ArrayList<Point>();
            for (var fitting : path) {
                var cell = fitting.at(0);
                var normal = fitting.normal(0);
                var face = Direction.fromDelta(normal.x(),0,normal.z());
                var role = Role.valueOf(fitting.role().toUpperCase(Locale.ROOT));
                if (face == null || !plan.allows(cell,0,fitting.role(),normal.x(),normal.z())) return null;
                if (RetrofitPlans.is(guide.id()) && !RetrofitPlans.allows(guide.id(),cell,face,role)) return null;
                int x = cell.x()-bounds.minX(), y = cell.y()-bounds.minY(), z = cell.z()-bounds.minZ();
                if (x<0 || x>=guide.width() || y<0 || y>=guide.height() || z<0 || z>=guide.depth()) return null;
                var material = guide.palette().get(guide.layers().get(y).get(z).charAt(x));
                if (material == null || !plan.grades().stream().anyMatch(grade ->
                        material.chosen().equals("exile_core:"+grade+"_machine_frame"))) return null;
                points.add(new Point(x,y,z,face,role));
            }
            routes.add(points);
        }
        return new Kit(PanelGrade.valueOf(plan.minimum_grade().toUpperCase(Locale.ROOT)),routes);
    }

    public static void offer(ServerPlayer player,FrameGuide.Listing listing) {
        if (!ToClient.canReceive(player,TYPE)) return;
        Map<ResourceLocation,Kit> data = new HashMap<>();
        for (var guide : listing.rows()) {
            if (data.size() >= MAX_DRAWINGS) break;
            if (guide.id().toString().length() > 192) continue;
            try {
                var kit = kit(guide);
                if (kit != null) data.put(guide.id(),kit);
            } catch (IllegalArgumentException ex) {
                ExileCore.LOGGER.warn("Skipping invalid mounting hint for {}",guide.id(),ex);
            }
        }
        ToClient.send(player,new MountBook(data));
    }

    private static void write(FriendlyByteBuf b,MountBook book) {
        b.writeVarInt(book.kits.size());
        book.kits.forEach((id,kit) -> {
            b.writeResourceLocation(id);
            b.writeEnum(kit.grade());
            b.writeVarInt(kit.routes().size());
            for (var path : kit.routes()) {
                b.writeVarInt(path.size());
                for (var p : path) {
                    b.writeVarInt(p.x()); b.writeVarInt(p.y()); b.writeVarInt(p.z());
                    b.writeEnum(p.side()); b.writeEnum(p.role());
                }
            }
        });
    }

    private static int bounded(FriendlyByteBuf b,int limit) {
        int n=b.readVarInt();
        if (n<0 || n>limit) throw new IllegalArgumentException("Invalid mount list length");
        return n;
    }

    private static MountBook read(FriendlyByteBuf b) {
        Map<ResourceLocation,Kit> data = new HashMap<>();
        for (int n=bounded(b,MAX_DRAWINGS); n>0; n--) {
            var id=ResourceLocation.parse(b.readUtf(192));
            var grade=b.readEnum(PanelGrade.class);
            var routes=new ArrayList<List<Point>>();
            for (int r=bounded(b,2); r>0; r--) {
                var points=new ArrayList<Point>();
                for (int i=bounded(b,16); i>0; i--)
                    points.add(new Point(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readEnum(Direction.class),b.readEnum(Role.class)));
                routes.add(points);
            }
            if (data.put(id,new Kit(grade,routes))!=null) throw new IllegalArgumentException("Duplicate frame guide");
        }
        return new MountBook(data);
    }
}
