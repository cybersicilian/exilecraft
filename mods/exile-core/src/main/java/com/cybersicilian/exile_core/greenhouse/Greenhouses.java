package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.Greenhouse;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * The formed greenhouse (#2381, docs/multiblocks.md): Act 3, glass and a stove, formed with any hammer from the sized
 * templates {@code exile_core:greenhouse_<w>x<d>} (group {@value #GROUP}, made by {@code tools/multiblocks/greenhouse.py}).
 * Its verb is to hold a climate, so crops inside grow out of season and are safe from frost.
 *
 * <p>{@link #climate} is the one place crop growth asks about a greenhouse. It is asked by {@code FieldWater.frostHolds}
 * (frost) and by Serene Seasons' fertility ({@code ModFertilityMixin}, out of season); the food session's grow room
 * (#2359) asks it too when it lands.</p>
 */
public final class Greenhouses {
    public static final String GROUP = "greenhouse";
    private static final GreenhouseBehaviour BEHAVIOUR = new GreenhouseBehaviour();

    private Greenhouses() {}

    /** Registers itself on both buses, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void gameTests(RegisterGameTestsEvent e) { e.register(GreenhouseGameTest.class); }
    }

    @EventBusSubscriber(modid = ExileCore.MODID)
    public static final class GameEvents {
        private GameEvents() {}

        /** After every data load, each definition in the greenhouse group gets the behaviour (sizes are data, not code). */
        @SubscribeEvent
        public static void onTags(TagsUpdatedEvent e) {
            if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
            FormTable.INSTANCE.all().forEach((id, spec) -> { if (GROUP.equals(spec.group())) FormBehaviours.register(id, BEHAVIOUR); });
        }
    }

    /**
     * The climate a formed greenhouse holds at {@code pos}, or empty where none stands (server only; one map lookup
     * by chunk, so a crop tick outside greenhouses pays nothing). A present reading replaces the open air's and the
     * room scan's for the crop there.
     */
    public static Optional<RoomClimate.Reading> climate(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return Optional.empty();
        GreenhouseIndex.House h = GreenhouseIndex.get(server).at(pos);
        return h == null ? Optional.empty() : Optional.of(GreenhouseBehaviour.held(server, h, pos));
    }

    /** Whether a greenhouse lets the crop at {@code pos} grow whatever the season: it holds Warm there. */
    public static boolean outOfSeason(Level level, BlockPos pos) {
        return climate(level, pos).map(Greenhouse::outOfSeason).orElse(false);
    }
}
