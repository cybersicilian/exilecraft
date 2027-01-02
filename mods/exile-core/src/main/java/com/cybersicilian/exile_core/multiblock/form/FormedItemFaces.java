package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Item faces on formed machines' cells (#2600, after the silo's {@code food/silo/SiloItems}, #2597): hoppers, chutes,
 * funnels and belts reach a formed machine's working parts. Formed cells are the form system's own block entities,
 * shared by every formed machine, so one provider answers for all of them: it finds the cell's machine and part, and
 * asks the {@link Face} its behaviour registered. A cell whose behaviour registered none (or whose face answers null)
 * gets null, so the next provider (the silo's) still answers for its own. Server side only. Forming and unforming
 * replace the blocks, which drops any cached face.
 */
public final class FormedItemFaces {
    /** A machine's item face at one of its parts, or null where that part has none. Read the machine's data fresh. */
    @FunctionalInterface
    public interface Face {
        @Nullable IItemHandler at(FormedMasterBlockEntity m, ServerLevel level, String part);
    }

    private record Ports(Face face, String outlet) {}
    private static final Map<FormedBehaviour, Ports> FACES = new ConcurrentHashMap<>();

    private FormedItemFaces() {}

    /** Gives {@code behaviour}'s machines item faces; call at common setup. */
    public static void register(FormedBehaviour behaviour, Face face) {
        register(behaviour, face, "");
    }

    /** Opt in a specific product face for fixed belts. The underlying handler still decides what can leave. */
    public static void register(FormedBehaviour behaviour, Face face, String outlet) {
        FACES.put(behaviour, new Ports(face, outlet));
    }

    /** A belt end may use a fixed working face, including a retained station. Resolve the
     * public sided capability first so claims, crate markings and machine valves still apply. */
    @Nullable
    public static IItemHandler fixedInput(ServerLevel level, BlockPos pos, Direction side) {
        return fixed(level, pos, side, false);
    }

    /** Automatic pickup is limited to declared product faces. In particular, an adjacent
     * belt must never empty a retained supply chest, a crafting shelf or an operator's tools. */
    @Nullable
    public static IItemHandler fixedOutput(ServerLevel level, BlockPos pos, Direction side) {
        return fixed(level, pos, side, true);
    }

    @Nullable
    private static IItemHandler fixed(ServerLevel level, BlockPos pos, Direction side, boolean output) {
        if (!level.isLoaded(pos)) return null;
        var cell = level.getBlockEntity(pos);
        if (cell == null || cell.isRemoved()) return null;
        var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (handler == null) return null;
        var master = FormedParts.loadedMaster(level, pos).orElseGet(() -> KeptUse.owner(cell).orElse(null));
        if (master == null || master.knownLayout().isEmpty()) return null;
        if (!master.frameOffsets().isEmpty()) {
            var plan = FramePlans.get(master.definition(), master.spec());
            if (plan == null || plan.ports().containsKey(output ? "output" : "input")) return null;
        }
        if (!output) return handler;
        if (!MachineSettings.running(master) || !MachineSettings.ejects(master)) return null;
        var behaviour = FormBehaviours.of(master.definition()).orElse(null);
        var ports = behaviour == null ? null : FACES.get(behaviour);
        if (ports != null && atPart(master, pos, ports.outlet())) return handler;
        if (behaviour instanceof StockMachine machine && atPart(master, pos, machine.ports(master).outlet()))
            return handler;
        for (var port : Fittings.of(master).ports()) {
            // A shared hatch (kiln, bloomery or work crate) enforces its own extraction rules.
            if ((port.link() == Link.ITEM_OUT || port.link() == Link.ITEMS) && atPart(master, pos, port.part()))
                return handler;
        }
        return null;
    }

    private static boolean atPart(FormedMasterBlockEntity master, BlockPos pos, String name) {
        if (name.isEmpty()) return false;
        for (var cell : master.layout().cellsOf(name))
            if (master.worldPos(cell).equals(pos)) return true;
        return false;
    }

    /** Registers the provider on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void capabilities(RegisterCapabilitiesEvent e) {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FormRegistry.PART_BE.get(), (be, side) -> routed(be,side));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FormRegistry.MASTER_BE.get(), (be, side) ->
                    FormedConnection.external(be.getLevel(),be.getBlockPos()) ? at(be.getLevel(),be.getBlockPos()) : null);
        }
    }

    @Nullable
    private static IItemHandler routed(FormedPartBlockEntity be, Direction side) {
        var level=be.getLevel();
        if (MachineFrame.staged(be.getBlockState()))
            return be.nativeDesign().isEmpty()?SitePort.items(be,side):NativeAccess.items(be,side);
        if (!(be.getBlockState().getBlock() instanceof FrameSocket))
            return FormedConnection.external(level,be.getBlockPos()) ? at(level,be.getBlockPos()) : null;
        var port=FramePort.resolve(level,be.getBlockPos(),side,FrameSocket.Role.INPUT,FrameSocket.Role.OUTPUT);
        if (port==null) return null;
        var handler=port.items();
        return handler==null ? null : new LivePorts.Items(new LivePorts.Bound<>(handler,port::open), () -> port.role()==FrameSocket.Role.INPUT,
                () -> port.role()==FrameSocket.Role.OUTPUT, port.rates());
    }

    @Nullable
    static IItemHandler at(@Nullable Level level, BlockPos pos) {
        var link = FormedConnection.at(level, pos);
        if (link == null) return null;
        Ports ports = FACES.get(link.behaviour());
        var handler = ports == null ? null : ports.face().at(link.master(), link.level(), link.part());
        if (handler == null && link.behaviour() instanceof StockMachine processor)
            handler = processor.ports(link.master()).face(link.part());
        return handler == null ? null : new LivePorts.Items(new LivePorts.Bound<>(handler, link::open),
                () -> MachineSettings.feeds(link.master()), () -> MachineSettings.ejects(link.master()), link.master().governor());
    }
}
