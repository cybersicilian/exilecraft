package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile_core.multiblock.service.ServiceBook;
import com.cybersicilian.exile_core.multiblock.service.ServiceLink;
import com.cybersicilian.exile_core.multiblock.service.ServiceYards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Shared by the installation gesture, routed admission, production and panel diagnostics.
 * No selection through connector tier, adjacent inventory or the nearest other machine. */
final class RackFit {
    private RackFit() {}

    static ResourceLocation family(FormedMachine m) {
        return m.spec().group().isEmpty()?m.definition()
                :ResourceLocation.fromNamespaceAndPath(m.definition().getNamespace(),m.spec().group());
    }
    static boolean accepts(FormedMasterBlockEntity m,FrameTool tool) {
        var family=family(m);
        var spec=tool.spec;
        if (tool.rack() || !spec.matches(family) && !spec.matches(m.definition())) return false;
        if (tool.connector() || spec.bay()) return true;
        if (tool.capacitor()) return RackBanks.electrical(m);
        if (spec.trim()) {
            var original=ResourceLocation.parse(spec.source());
            var tuned=original.withPrefix("tuned_");
            for (var state:m.originals().values()) {
                var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
                if (id.equals(original) || id.equals(tuned)) return true;
            }
            return false;
        }
        var profile=Fittings.of(m);
        if (spec.service()) return profile.accepts(spec.kind()) && service(family,tool);
        // A legacy profile with no explicit whitelist is not permission for generic upgrades.
        return !profile.accepts().isEmpty() && profile.acceptsLoose(spec.kind());
    }
    private static boolean service(ResourceLocation family,FrameTool tool) {
        var module=ServiceBook.forFrame(family,ResourceLocation.parse(tool.spec.source()));
        return module!=null && module.kind().equals(tool.spec.kind());
    }

    static boolean accepts(ServerLevel level,BlockPos host,FrameTool tool) {
        if (!level.hasChunkAt(host) || tool.rack()) return false;
        if (level.getBlockEntity(host) instanceof FormedMasterBlockEntity m) return accepts(m,tool);
        var station=RackGrid.serviceFamily(level,host);
        if (station!=null) return StationTools.accepts(station,tool);
        var family=ServiceLink.host(level,host);
        if (family==null || !tool.spec.matches(family)) return false;
        if (tool.connector() || tool.spec.bay()) return true;
        if (DockInterlock.accepts(family.toString(),tool) || AssemblerCells.accepts(family.toString(),tool)) return true;
        // A native API must consume the effect. Never invent an extra native reactor,
        // kinetic network, inventory, yield roll or processing lane on a service rail.
        if (tool.spec.service()) return service(family,tool);
        return false;
    }

    static boolean attached(ServerLevel level,FormedPartBlockEntity part,Direction side) {
        var root=part.masterPos();
        var at=part.getBlockPos();
        if (!level.hasChunkAt(root) || !level.hasChunkAt(at) || level.getBlockEntity(at)!=part
                || part.isRemoved() || !part.fitted() || part.rack().annex()) return false;
        if (FormedParts.isFormed(part.getBlockState())) {
            var master=FormedParts.loadedMaster(level,at).orElse(null);
            return master!=null && master.controllerPos().equals(root) && master.knownLayout().isPresent()
                    && FrameSocket.allows(master,at,FrameSocket.Role.UPGRADE,side);
        }
        if (!MachineFrame.staged(part.getBlockState())) return false;
        if (part.nativeDesign().isEmpty()) {
            var site=SiteFrames.resolve(level,at,side,FrameSocket.Role.UPGRADE);
            return site!=null && site.origin().equals(root);
        }
        var plan=NativeFrames.get(part.nativeDesign());
        return plan!=null && plan.allows(at.subtract(root),side,FrameSocket.Role.UPGRADE)
                && plan.anchor(level,root) && plan.fits(level,root);
    }

    /** A station anchor may be a carpet or a slab. Its registered frame owns
     * the yard, never the block below it or the native installation behind it. */
    static ResourceLocation extensionFamily(ServerLevel level,BlockPos host) {
        var station=RackGrid.serviceFamily(level,host);
        return station==null ? ServiceLink.host(level,host)
                : StationPanel.supports(station) ? ResourceLocation.parse(station) : null;
    }

    static int sections(ServerLevel level,BlockPos host,BlockPos at,Direction side,FrameTool tool) {
        if (!level.hasChunkAt(host) || !level.hasChunkAt(at)) return 0;
        if (!tool.spec.yard() && !tool.spec.bay()) return 1;
        var family=extensionFamily(level,host);
        if (family==null) return 0;
        if (tool.spec.yard()) {
            var yard=ServiceYards.atFace(level,host,family,at,side,tool.spec.rule());
            return yard.built()?Math.max(1,yard.sections()):0;
        }
        if (!tool.spec.bay()) return 1;
        if (level.getBlockEntity(host) instanceof FormedMachine m)
            return "bridge".equals(tool.spec.rule())?Bays.line(m).size()-1:Bays.count(m,tool.spec.rule());
        var state=level.getBlockState(host);
        var front=state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.SOUTH;
        return Bays.count(level,host,front,family,tool.spec.rule());
    }

    static Fault check(ServerLevel level,BlockPos host,BlockPos at,Direction side,FrameTool tool) {
        if (!level.hasChunkAt(host) || !level.hasChunkAt(at) || !level.hasChunkAt(at.relative(side))) return Fault.UNLOADED;
        if (!accepts(level,host,tool)) return Fault.WRONG_HOST;
        if (!FrameSocket.clear(level,at,side)) return Fault.BLOCKED;
        return sections(level,host,at,side,tool)==0 ? Fault.NEEDS_HARDWARE : Fault.NONE;
    }
}
