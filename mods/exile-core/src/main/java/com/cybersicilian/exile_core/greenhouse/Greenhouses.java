package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.Greenhouse;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.WaterSupply;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.world.GrowRooms;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * The formed greenhouse (#2381, docs/multiblocks.md): Act 3, glass and a stove, formed with any hammer from the sized
 * templates {@code exile_core:greenhouse_<w>x<d>} (group {@value #GROUP}, made by {@code tools/multiblocks/greenhouse.py}).
 * Its verb is to hold a climate, so crops inside grow out of season and are safe from frost.
 *
 * <p>One greenhouse ladder (#2490 M8), each rung a part or test of the same house, never a second kind: Act 3 the
 * formed greenhouse (glass and a stove: holds a climate); Act 6 grow lights (the grow room's LIT test, {@code GrowRooms});
 * Act 7 sealed and filtered (clean air in polluted country, {@code GrowRooms.cleanAir}); Act 9 sealed in vacuum (#1075,
 * the one seal check, {@code CleanRoom.sealed}) with hydroponic trays as its Act 9 upgrade part (#2348). Crops ask two
 * things here: {@link #climate} (frost, from {@code FieldWater.frostHolds}) and {@link #shelters} (out of season, from
 * Serene Seasons' glass test).</p>
 */
public final class Greenhouses {
    public static final String GROUP = "greenhouse";
    private static final GreenhouseBehaviour BEHAVIOUR = new GreenhouseBehaviour();

    private Greenhouses() {}

    /** Registers itself on the game bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID)
    public static final class GameEvents {
        private GameEvents() {}

        /** After every data load, each definition in the greenhouse group gets the behaviour (sizes are data, not code). */
        @SubscribeEvent
        public static void onTags(TagsUpdatedEvent e) {
            if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
            GrowRooms.installFormed(GreenhouseParts::judge);   // the lamp and sealed rungs, judged from the house (#2381)
            FormedItemFaces.register(BEHAVIOUR, (m, level, part) -> GreenhouseBehaviour.STOVE.equals(part)
                    ? GreenhouseBehaviour.fuel(m, level) : null);
            FormedFluidFaces.register(BEHAVIOUR, (m, level, part) -> "base".equals(part) ? WaterSupply.tank(m) : null);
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

    /**
     * Whether any rung of the ladder lets the crop at {@code pos} grow out of season: a formed greenhouse holding Warm
     * there, else a grow room that passes LIT ({@code GrowRooms.greenhouse}, which says yes on the client, where the
     * server decides).
     */
    public static boolean shelters(Level level, BlockPos pos) {
        return outOfSeason(level, pos) || GrowRooms.greenhouse(level, pos)
                || (level instanceof ServerLevel sl && com.cybersicilian.exile_core.skills.FarmPerks.smudgePotNear(sl, pos));
    }
}
