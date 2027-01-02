package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.multiblock.service.ServicePorts;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import com.cybersicilian.exile_core.greenhouse.GreenhouseStation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.neoforged.neoforge.capabilities.Capabilities;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** An external frame carries real fittings. The native machine keeps its storage,
 * process, movement and safety controls. Contact lasts only while the witnessed
 * assembly, paid frame, unpowered isolator and sided port agree. */
final class ServicePosts {
    private ServicePosts() {}
    static final String LINK="link";
    static final String SUFFIX="/service/link";
    private static final Set<String> ROLES=Set.of("fluid","receiver");
    record Contact(BlockPos port,BlockPos target,Direction side) {}

    static void read(ResourceManager resources,BiConsumer<String,NativeFrames.Drawing> add) {
        var file=resources.getResource(ResourceLocation.parse("exile_core:exile/service_posts.json"));
        if (file.isEmpty()) return;
        try (var reader=file.get().openAsReader()) {
            var root=JsonParser.parseReader(reader).getAsJsonObject();
            var templates=root.getAsJsonObject("templates");
            var gson=new Gson();
            for (var entry:root.getAsJsonObject("stations").entrySet()) {
                var owner=entry.getKey();
                var site=gson.fromJson(root.getAsJsonObject("contracts").get(owner),ServiceSite.class);
                if (site==null || !owner.equals(site.owner())) throw new IllegalArgumentException("Service owner "+owner);
                var anchor=ResourceLocation.parse(site.anchor());
                if (!BuiltInRegistries.BLOCK.containsKey(anchor)) continue;
                var pattern=templates.getAsJsonObject(entry.getValue().getAsString()).deepCopy();
                var controller=new JsonArray();
                controller.add(site.anchor());
                pattern.getAsJsonObject("choices").add("C",controller);
                var plan=gson.fromJson(pattern,InterfacePlan.class);
                validate(plan,site);
                var sides=new java.util.HashMap<String,List<String>>();
                for (var role:plan.ports().keySet()) sides.put(role,List.of("west","east"));
                var work=new NativeFrames.Work("OBSERVE","none",List.of(),List.of(),-1,"",1,List.of());
                add.accept(owner+SUFFIX,new NativeFrames.Drawing(owner,"service",LINK,0,plan,sides,work,site));
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Cannot read service posts",ex);
        }
    }

    static void validate(InterfacePlan p,ServiceSite site) {
        var layers=p.layers();
        var origin=p.origin();
        if (!StationPanel.supports(site.owner())
                || !p.ports().keySet().equals(StationPanel.gardening(site.owner())?ROLES:Set.of("receiver"))
                || !"C".equals(p.controller()) || !"F".equals(p.frame()) || layers.isEmpty() || layers.size()>6
                || origin.z()!=0 || origin.y()!=0 || layers.getFirst().size()>32
                || layers.getLast().getLast().charAt(origin.x())!='F'
                || !p.choices().keySet().equals(Set.of("C")) || !p.choices().get("C").equals(List.of(site.anchor()))
                || !p.required().isEmpty() || !p.posts().isEmpty() || !p.structural().isEmpty()
                || !p.members().isEmpty() || layers.stream().flatMap(List::stream).anyMatch(s->!s.matches("[ CF]+"))
                || !ROLES.containsAll(p.ports().keySet()) || !Set.of("panel","signal").equals(p.controls())
                || !p.ports().values().stream().allMatch("controller"::equals))
            throw new IllegalArgumentException("Unsafe service post for "+site.owner());
    }

    static boolean is(FormedPartBlockEntity part) {
        var key=part.nativeDesign();
        var design=NativeFrames.get(key);
        return design!=null ? design.service() : key.contains(SUFFIX+"/");
    }

    static Direction outward(NativeFrames.Layout layout) {
        var side=Direction.SOUTH;
        for (int i=0;i<layout.turn();i++) side=side.getClockWise();
        return side;
    }

    static boolean anchor(ServerLevel level,BlockPos root,NativeFrames.Layout layout) {
        return layout.drawing().site().fault(level,root,outward(layout))==null;
    }

    static BlockPos isolator(BlockPos root,NativeFrames.Layout layout) {
        var layers=layout.drawing().plan().layers();
        return root.relative(outward(layout),layers.getFirst().size()-1).above(layers.size());
    }

    static Contact link(ServerLevel level,BlockPos root,NativeFrames.Layout layout) {
        if (!anchor(level,root,layout)) return null;
        var lever=isolator(root,layout);
        if (!level.hasChunkAt(lever)) return null;
        var state=level.getBlockState(lever);
        if (state.is(Blocks.LEVER) && state.getValue(LeverBlock.POWERED)) return null;
        var side=outward(layout);
        int gap=layout.drawing().plan().layers().getFirst().size()-1;
        for (int step=1;step<gap;step++) {
            var aisle=root.relative(side,step);
            if (!level.hasChunkAt(aisle) || !level.getBlockState(aisle).isAir()
                    || !level.getBlockState(aisle.above()).isAir()) return null;
        }
        if (StationPanel.GREENHOUSE.equals(layout.drawing().block()) && !GreenhouseStation.attached(level,root,side)) return null;
        if (StationPanel.RBMK.equals(layout.drawing().block()) && !RbmkStation.attached(level,root,side)) return null;
        var port=layout.drawing().site().port(root,side);
        return level.hasChunkAt(port) ? new Contact(port,root,side) : null;
    }

    static boolean permitted(ServerPlayer player,BlockPos root,NativeFrames.Layout layout) {
        var level=player.serverLevel();
        for (var at:List.of(root,layout.drawing().site().port(root,outward(layout)),isolator(root,layout)))
            if (!level.hasChunkAt(at) || !level.mayInteract(player,at)) return false;
        if (StationPanel.exteriorMarker(layout.drawing().block())) {
            var console=root.relative(outward(layout).getOpposite());
            if (!level.hasChunkAt(console) || !level.mayInteract(player,console)) return false;
        }
        for (var frame:layout.frames()) {
            var at=root.offset(frame);
            if (!level.hasChunkAt(at) || !level.mayInteract(player,at)) return false;
        }
        return true;
    }

    static boolean permittedFlow(ServerLevel level,BlockPos port,Role role) {
        if (!(level.getBlockEntity(port) instanceof ServicePorts.Directional d)) return true;
        return switch (role) {
            case INPUT,FLUID -> d.puts();
            case OUTPUT,DRAIN -> d.takes();
            default -> true;
        };
    }

    static boolean available(ServerLevel level,BlockPos root,NativeFrames.Layout layout,Role role) {
        if (link(level,root,layout)==null || !StationPanel.valid(level,root,layout)) return false;
        return switch (role) {
            case PANEL,SIGNAL,UPGRADE -> true;
            case RECEIVER -> true;
            case FLUID -> StationPanel.gardening(layout.drawing().block());
            default -> false;
        };
    }

    static boolean explain(ServerPlayer player,FormedPartBlockEntity part,Direction face) {
        if (!is(part) || !part.fitted() || part.rack().item(face).isEmpty()) return false;
        var level=player.serverLevel();
        var root=part.masterPos();
        var layout=NativeFrames.get(part.nativeDesign());
        if (layout==null || !permitted(player,root,layout)) return false;
        var fault=layout.drawing().site().fault(level,root,outward(layout));
        if (fault!=null) return tell(player,"check","⚠ %s",fault);
        if (link(level,root,layout)==null) {
            var top=isolator(root,layout);
            if (level.hasChunkAt(top) && level.getBlockState(top).is(Blocks.LEVER)
                    && level.getBlockState(top).getValue(LeverBlock.POWERED))
                return tell(player,"isolated","Switch off the lever on the crossbar to reconnect.");
            if (StationPanel.GREENHOUSE.equals(layout.drawing().block()))
                return tell(player,"stove_access","Check the formed stove, supported green carpet and clear two-block approach.");
            if (StationPanel.RBMK.equals(layout.drawing().block()))
                return tell(player,"console_access","Check the live console, dry lower slab and clear approach. Use the native console for safety.");
            return tell(player,"approach","Clear the two-block-high aisle and check the machine and loaded area.");
        }
        if (!layout.fits(level,root))
            return tell(player,"uprights","Restore all frame members at the required grade or higher.");
        var role=part.rack().role(face);
        if (StationPanel.REACTOR.equals(layout.drawing().block()) && role==Role.PANEL) {
            var problem=reactorPanelFault(level,root,layout,part.getBlockPos(),face);
            if (problem!=null) return tell(player,"reactor_monitor","⚠ %s",problem);
        }
        if (role.rated() && !available(level,root,layout,role))
            return tell(player,"direction","Check the machine port and its transfer direction.");
        return false;
    }

    // This reports only an unavailable monitor. It never substitutes for native safety controls.
    static String reactorPanelFault(ServerLevel level,BlockPos root,NativeFrames.Layout layout,BlockPos panel,Direction face) {
        if (!FrameSocket.clear(level,panel,face)) return "Clear the monitor face.";
        if (!ContainmentStation.valid(level,root,outward(layout)))
            return "Reactor monitor unavailable; check the native controller and loaded structure.";
        return null;
    }

    private static boolean tell(ServerPlayer player,String key,String text,Object... args) {
        player.displayClientMessage(Component.translatableWithFallback("exile_core.service.posts."+key,text,args),true);
        return true;
    }

    /** Do not forward arbitrary interaction to a machine, moving assembly or altar. */
    static boolean show(ServerPlayer player,NativeAccess access) {
        var root=access.part().masterPos();
        var layout=access.design();
        var level=access.level();
        if (!player.canInteractWithBlock(access.part().getBlockPos(),1) || !permitted(player,root,layout)) return false;
        var link=link(level,root,layout);
        if (link==null) return false;
        return StationPanel.open(player,access);
    }
}
