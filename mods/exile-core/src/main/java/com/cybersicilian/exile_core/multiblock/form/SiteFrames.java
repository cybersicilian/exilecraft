package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.Facing;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import net.neoforged.neoforge.items.IItemHandler;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost.Input;
import com.cybersicilian.exile_core.wiring.WireSignals;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A building or commissioned post keeps its working world blocks. A complete course of
 * structural members can carry attachments. No conversion to a formed machine takes place. */
public final class SiteFrames {
    private SiteFrames() {}
    public interface Owner {
        Binding frameSite();
        void checkSiteSoon();
        default IItemHandler siteInventory() { return null; }
    }
    private record Orientation(List<BlockPos> members, MultiblockPattern.Bounds bounds) {}
    private record Design(InterfacePlan plan, MultiblockDefinition variant, List<Orientation> rotations,
                          List<BlockMatcher> controllers) {}
    private static volatile Map<ResourceLocation,Design> designs=Map.of();
    // Server thread only. Store immutable positions, never references back to levels or controllers.
    private static final Map<ServerLevel,Map<BlockPos,Set<BlockPos>>> occupied=new WeakHashMap<>();

    static void reload(ResourceManager manager,Map<ResourceLocation,MultiblockDefinition> definitions) {
        var result=new HashMap<ResourceLocation,Design>();
        FramePlans.read(manager,definitions,"site_frames").forEach((id,p)->{
            var base=definitions.get(id);
            if (!safe(base,p)) {
                ExileCore.LOGGER.warn("Incompatible structural course for {}, keeping native construction",id);
                return;
            }
            var variant=FramePlans.compile(base,p);
            var pattern=variant.pattern();
            var rotations=IntStream.range(0,4).mapToObj(r->new Orientation(
                    pattern.cellsOf(p.frame().charAt(0),r).stream().map(c->new BlockPos(c.dx(),c.dy(),c.dz())).toList(),
                    pattern.bounds(r))).toList();
            result.put(id,new Design(p,variant,rotations,p.choices().get(p.controller()).stream()
                    .map(BlockMatcher::parse).toList()));
        });
        designs=Map.copyOf(result);
    }

    private static boolean safe(MultiblockDefinition def, InterfacePlan p) {
        boolean signal=def.id().getPath().equals("storehouse") && !def.properties().has("fortification")
                && p.controls().equals(Set.of("panel","signal"));
        if ((!signal && !p.controls().equals(Set.of("panel"))) || !p.layers().equals(def.pattern().layers()) || !p.posts().isEmpty() || !p.members().isEmpty()
                || !def.id().getNamespace().equals(ExileCore.MODID)) return false;
        if (def.properties().has("fortification")) {
            var fort=def.section("fortification");
            if (!Set.of("N","Q","F").contains(p.frame()) || fort.getAsJsonObject("upgrades").has(p.frame())) return false;
            boolean supply=!Set.of("gate","seismic","watch").contains(fort.get("job").getAsString());
            return supply ? p.ports().equals(Map.of("input","magazine")) : p.ports().isEmpty();
        }
        String store=switch(def.id().getPath()) {
            case "factory_hall" -> "room";
            case "storehouse" -> "counter";
            default -> "";
        };
        return !store.isEmpty() && p.frame().equals("F") && p.ports().equals(Map.of("input",store,"output",store));
    }

    public static MultiblockDefinition variant(ResourceLocation id) {
        var design=designs.get(id);
        return design==null ? null : design.variant();
    }

    /** A historical drawing remains readable for loaded sites and recovery. A plain
     * pile of frames cannot commission a retired building. A paid fitting can predate
     * the first completed survey, so check its saved controller and actual face. */
    public static boolean admitted(ServerLevel world,BlockPos origin,ResourceLocation id,int turn) {
        var design=designs.get(id);
        if (design==null || turn<0 || turn>=4 || !world.hasChunkAt(origin)) return false;
        if (FrameBenefits.structural(id)) return true;
        if (!(world.getBlockEntity(origin) instanceof Owner owner)) return false;
        if (owner.frameSite().keeps(id,turn)) return true;
        for (var offset:design.rotations().get(turn).members()) {
            var at=origin.offset(offset);
            if (!world.hasChunkAt(at) || !MachineFrame.staged(world.getBlockState(at))) continue;
            if (!(world.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || part.isRemoved() || !part.fitted() || !part.masterPos().equals(origin)
                    || !part.nativeDesign().isEmpty() || part.rack().annex()) continue;
            for (var face:part.rack().faces()) {
                var role=part.rack().role(face);
                if (role!=Role.FRAME && design.plan().allows(FramePlans.offset(offset),turn,
                        role.getSerializedName(),face.getStepX(),face.getStepZ())) return true;
            }
        }
        return false;
    }

    public static InterfacePlan plan(ResourceLocation id) {
        var design=designs.get(id);
        return design==null ? null : design.plan();
    }

    /** A paid attachment installed before the first survey is inert. Recheck the complete
     * rack, rotation and proposed controller before commissioning it. Do not take fittings from
     * another drawing, including formed machines which happen to have the right frame grade. */
    public static boolean fits(ServerLevel world,BlockPos origin,ResourceLocation id,int turn) {
        var design=designs.get(id);
        if (design==null) return false;
        for (var offset:design.rotations().get(turn).members()) {
            var pos=origin.offset(offset);
            if (!world.isLoaded(pos)) return false;
            var state=world.getBlockState(pos);
            if (!(state.getBlock() instanceof MachineFrame frame)) continue; // battle damage is judged by the fort
            if (!design.plan().grades().contains(MachineFrame.GRADES[frame.grade])) return false;
            if (state.getValue(MachineFrame.BOUND)) return false;
            if (!MachineFrame.staged(state)) continue;
            if (!(world.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                    || !part.masterPos().equals(origin) || !part.fitted() || part.rack().annex()
                    || !part.nativeDesign().isEmpty()) return false;
            for (var face:part.rack().faces()) {
                var role=part.rack().role(face);
                if (role!=Role.FRAME && !design.plan().allows(FramePlans.offset(offset),turn,
                        role.getSerializedName(),face.getStepX(),face.getStepZ())) return false;
            }
        }
        return true;
    }

    /** Called only on a player's installation gesture. An uncommissioned drawing
     * must be complete. Once the controller owns it, use the indexed binding. */
    static BlockPos prepare(ServerLevel world,BlockPos pos,Direction side,Role role) {
        var active=occupied.getOrDefault(world,Map.of()).get(pos);
        if (active!=null) {
            var binding=resolve(world,pos,side,role);
            return binding==null ? null : binding.origin();
        }
        BlockPos selected=null;
        var block=world.getBlockState(pos).getBlock();
        if (!(block instanceof MachineFrame frame)) return null;
        for (var design:designs.values()) {
            if (!FrameBenefits.structural(design.variant().id())) continue;
            var p=design.plan();
            if (!p.grades().contains(MachineFrame.GRADES[frame.grade]) ||
                    !p.controls().contains(role.getSerializedName()) && !p.ports().containsKey(role.getSerializedName())) continue;
            for (int r=0;r<4;r++) for (var offset:design.rotations().get(r).members()) {
                var origin=pos.subtract(offset);
                if (!world.isLoaded(origin) || !(world.getBlockEntity(origin) instanceof Owner owner)
                        || owner.frameSite().design!=null) continue;
                if (!p.allows(FramePlans.offset(offset),r,role.getSerializedName(),side.getStepX(),side.getStepZ())) continue;
                var state=world.getBlockState(origin);
                if (!BlockMatcher.anyMatches(design.controllers(),MultiblockService.info(state))
                        || !MultiblockService.loaded(world,origin,design.variant())) continue;
                int first=state.getBlock() instanceof MultiblockControllerBlock
                        ? Facing.valueOf(state.getValue(MultiblockControllerBlock.FACING).name()).rotation() : 0;
                var match=design.variant().pattern().match(MultiblockService.lookup(world,origin),first);
                if (match.isEmpty() || match.get().rotation()!=r || !fits(world,origin,design.variant().id(),r)) continue;
                if (selected!=null && !selected.equals(origin)) return null;
                selected=origin;
            }
        }
        return selected;
    }

    /** Rebuilt from a complete survey on load. An interrupted survey suspends all live views. */
    public static final class Binding {
        private final BlockEntity controller;
        private Design design;
        private int turn;
        private ResourceLocation savedCourse;
        private int savedTurn;

        /** Room saves before this field recorded formation and turn only. Try their
         * own rotation once the original pattern fails. A positive native match
         * retires the hint, even over an unload. A broken paid site remains repairable. */
        public void loadCourse(CompoundTag tag,ResourceLocation id,boolean formed,int rotation) {
            savedCourse=(tag.contains("framedCourse") ? tag.getBoolean("framedCourse") : formed) ? id : null;
            savedTurn=rotation;
        }
        public void saveCourse(CompoundTag tag) {
            tag.putBoolean("framedCourse",savedCourse!=null);
        }
        private boolean keeps(ResourceLocation id,int rotation) {
            return id.equals(savedCourse) && savedTurn==rotation;
        }

        private long revision;
        private boolean surveyed;
        private boolean suspended;
        private Set<Long> chunks=Set.of();
        public Binding(BlockEntity be) { controller=be; }
        public IItemHandler direct(IItemHandler inventory) {
            if (inventory==null || design!=null) return null;
            long version=revision;
            return new LivePorts.Items(
                    new LivePorts.Bound<>(inventory,
                            ()->design==null && revision==version && !controller.isRemoved()));
        }

        void suspend() {
            if (suspended || design==null) return;
            suspended=true;
            revision++;
            ((Owner)controller).checkSiteSoon();
        }

        public void close() { surveyed=false; update(null,0); }
        public void select(ResourceLocation id,int rotation) {
            if (!java.util.Objects.equals(savedCourse,id) || id!=null && savedTurn!=rotation) {
                savedCourse=id;
                savedTurn=rotation;
                controller.setChanged();
            }
            surveyed=controller.getLevel() instanceof ServerLevel && (id==null || designs.containsKey(id));
            update(id,rotation);
        }
        private void update(ResourceLocation id,int rotation) {
            var next=id==null ? null : designs.get(id);
            if (design==next && !suspended && (next==null || turn==rotation)) return;
            if (!(controller.getLevel() instanceof ServerLevel world)) return;
            var origin=controller.getBlockPos();
            SiteWatch.clear(world,origin,chunks);
            chunks=Set.of();
            suspended=false;
            var index=occupied.computeIfAbsent(world,k->new HashMap<>());
            var changed=new HashSet<BlockPos>();
            if (design!=null) for (var offset:design.rotations().get(turn).members()) {
                var pos=origin.offset(offset);
                var group=index.get(pos);
                if (group!=null && group.remove(origin) && group.isEmpty()) index.remove(pos);
                changed.add(pos);
            }
            design=next;
            revision++;
            turn=rotation;
            if (next!=null) for (var offset:next.rotations().get(turn).members()) {
                var pos=origin.offset(offset);
                index.computeIfAbsent(pos,k->new HashSet<>()).add(origin);
                changed.add(pos);
            }
            if (next!=null) {
                var pattern=next.variant().pattern();
                chunks=SiteWatch.track(world,origin,pattern.cells(turn).stream().filter(c->
                        !pattern.keys().get(c.key()).contains(BlockMatcher.ANY)).toList());
            }
            if (world.isLoaded(origin)) world.invalidateCapabilities(origin);
            for (var pos:changed) if (world.isLoaded(pos) && MachineFrame.staged(world.getBlockState(pos)))
                world.invalidateCapabilities(pos);
        }

        /** Never derive legacy mode from a missing binding. The caller also checks
         * that the full building is loaded. Revalidate every paid socket before use. */
        public Input signalInput() {
            if (!surveyed || suspended || controller.isRemoved()
                    || !(controller.getLevel() instanceof ServerLevel world) || !world.isLoaded(origin())
                    || !world.shouldTickBlocksAt(origin()) || world.getBlockEntity(origin())!=controller)
                return Input.UNAVAILABLE;
            if (design==null) return Input.LEGACY;
            if (design!=designs.get(design.variant().id())) return Input.UNAVAILABLE;
            boolean high=false;
            for (var offset:design.rotations().get(turn).members()) {
                var pos=origin().offset(offset);
                if (!world.isLoaded(pos) || !world.shouldTickBlocksAt(pos)
                        || !(world.getBlockState(pos).getBlock() instanceof MachineFrame)) return Input.UNAVAILABLE;
                if (!MachineFrame.staged(world.getBlockState(pos))) continue;
                if (!(world.getBlockEntity(pos) instanceof FormedPartBlockEntity part) || part.isRemoved()
                        || !part.fitted() || !origin().equals(part.masterPos())) return Input.UNAVAILABLE;
                for (var face:part.rack().faces()) if (part.rack().role(face)==Role.SIGNAL) {
                    if (resolve(world,pos,face,Role.SIGNAL)!=this) return Input.UNAVAILABLE;
                    var measured=WireSignals.measure(world,pos,face);
                    if (measured.isEmpty()) return Input.UNAVAILABLE;
                    if (measured.getAsInt()>0) high=true;
                }
            }
            return high ? Input.HIGH : Input.LOW;
        }

        private boolean accepts(ServerLevel world,BlockPos pos,Direction face,Role role) {
            if (suspended || design==null || design!=designs.get(design.variant().id()) || controller.isRemoved()
                    || controller.getLevel()!=world || !world.isLoaded(pos) || face==null
                    || !(world.getBlockState(pos).getBlock() instanceof MachineFrame frame)
                    || world.getBlockState(pos).getValue(MachineFrame.BOUND)) return false;
            var origin=controller.getBlockPos();
            var bounds=design.rotations().get(turn).bounds();
            var plan=design.plan();
            return world.isLoaded(origin) && world.getBlockEntity(origin)==controller
                    && world.hasChunksAt(origin.offset(bounds.minX(),0,bounds.minZ()),origin.offset(bounds.maxX(),0,bounds.maxZ()))
                    && plan.grades().contains(MachineFrame.GRADES[frame.grade])
                    && (plan.controls().contains(role.getSerializedName()) || plan.ports().containsKey(role.getSerializedName()))
                    && plan.allows(FramePlans.offset(pos.subtract(origin)),turn,role.getSerializedName(),
                                    face.getStepX(),face.getStepZ());
        }

        BlockPos origin() { return controller.getBlockPos(); }
        BlockEntity owner() { return controller; }
        long revision() { return revision; }
    }

    static Binding resolve(ServerLevel world,BlockPos pos,Direction side,Role role) {
        var origins=occupied.getOrDefault(world,Map.of()).get(pos);
        if (origins==null || origins.size()!=1) return null;
        var origin=origins.iterator().next();
        if (!world.isLoaded(origin) || !(world.getBlockEntity(origin) instanceof Owner owner)) return null;
        var binding=owner.frameSite();
        return binding.origin().equals(origin) && binding.accepts(world,pos,side,role) ? binding : null;
    }

    static boolean open(ServerPlayer actor,FormedPartBlockEntity part,Direction side) {
        if (!part.fitted()) return false;
        var role=part.rack().role(side);
        if (role!=Role.PANEL && role!=Role.SIGNAL) return false;
        var world=actor.serverLevel();
        var link=resolve(world,part.getBlockPos(),side,role);
        return link!=null && link.origin().equals(part.masterPos()) && world.mayInteract(actor,link.origin())
                && MachinePanels.openFitted(actor,link.origin(),part.getBlockPos(),side);
    }

    /** The client sees the synced rack and offset. Only the server can validate the current survey. */
    public static boolean inReach(Player actor,BlockPos origin) {
        var world=actor.level();
        if (!world.isLoaded(origin) || !(world.getBlockEntity(origin) instanceof Owner)
                || !world.mayInteract(actor,origin)) return false;
        int x=actor.getBlockX()>>4, z=actor.getBlockZ()>>4;
        for (int cx=x-1;cx<=x+1;cx++) for (int cz=z-1;cz<=z+1;cz++) {
            var chunk=world.getChunkSource().getChunkNow(cx,cz);
            if (chunk==null) continue;
            for (var be:chunk.getBlockEntities().values()) {
                if (!(be instanceof FormedPartBlockEntity part) || !part.fitted() || !MachineFrame.staged(part.getBlockState())
                        || !part.masterPos().equals(origin)) continue;
                var pos=part.getBlockPos();
                if (actor.distanceToSqr(pos.getCenter())>MachinePanels.REACH*MachinePanels.REACH
                        || !world.mayInteract(actor,pos)) continue;
                for (var side:part.rack().faces()) if ((part.rack().role(side)==Role.PANEL || part.rack().role(side)==Role.SIGNAL)
                        && (!(world instanceof ServerLevel server) || resolve(server,pos,side,part.rack().role(side))!=null)) return true;
            }
        }
        return false;
    }
}
