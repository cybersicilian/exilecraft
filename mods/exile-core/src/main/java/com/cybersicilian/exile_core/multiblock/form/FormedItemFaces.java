package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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

    private static final Map<FormedBehaviour, Face> FACES = new ConcurrentHashMap<>();

    private FormedItemFaces() {}

    /** Gives {@code behaviour}'s machines item faces; call at common setup. */
    public static void register(FormedBehaviour behaviour, Face face) {
        FACES.put(behaviour, face);
    }

    /** Registers the provider on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void capabilities(RegisterCapabilitiesEvent e) {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FormRegistry.PART_BE.get(), (be, side) -> at(be.getLevel(), be.getBlockPos()));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FormRegistry.MASTER_BE.get(), (be, side) -> at(be.getLevel(), be.getBlockPos()));
        }
    }

    @Nullable
    static IItemHandler at(@Nullable Level level, BlockPos pos) {
        if (FACES.isEmpty() || !(level instanceof ServerLevel server)) return null;
        FormedMasterBlockEntity m = FormedParts.master(level, pos).orElse(null);
        if (m == null) return null;
        Face face = FormBehaviours.of(m.definition()).map(FACES::get).orElse(null);
        if (face == null) return null;
        BlockPos o = pos.subtract(m.controllerPos());
        String part = m.knownLayout().flatMap(l -> l.partAt(o.getX(), o.getY(), o.getZ())).map(FormLayout.PartCell::part).orElse("");
        return part.isEmpty() ? null : face.at(m, server, part);
    }
}
