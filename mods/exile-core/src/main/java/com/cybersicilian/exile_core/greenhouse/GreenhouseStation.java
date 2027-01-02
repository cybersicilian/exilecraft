package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.multiblock.form.ControlPart;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.world.GrowRooms;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Read-only external service adapter. The green floor marker is one block outside the stove face.
 * The station owns its water, power and contacts; the greenhouse retains its own controls. */
public final class GreenhouseStation {
    private GreenhouseStation() {}

    public record Report(String text, int signal) {}

    public static boolean valid(ServerLevel level, BlockPos root, Direction outward) {
        return survey(level, root, outward) != null;
    }

    @Nullable
    public static Report report(ServerLevel level, BlockPos root, Direction outward, int zone) {
        if (zone < 0 || zone >= 4) return null;
        Survey survey = survey(level, root, outward);
        if (survey == null) return null;
        Zone selected = survey.zones[zone];
        StringBuilder text = new StringBuilder("Greenhouse • ").append(NAMES[zone]).append(" selected");
        for (int i = 0; i < 4; i++) {
            Zone z = survey.zones[i];
            text.append("\n").append(NAMES[i]).append(" • farmland ").append(z.farmland)
                    .append(", dry ").append(z.dry).append(", mean moisture ")
                    .append(z.farmland == 0 ? "n/a" : (z.moisture * 100 / (7 * z.farmland)) + "%")
                    .append(", lit grow lights ").append(z.lamps)
                    .append(", crops ").append(z.crops).append(", min block light ")
                    .append(z.crops == 0 ? "n/a" : Integer.toString(z.minLight))
                    .append(", vents open/total ").append(z.openVents).append('/').append(z.vents);
            if (z.sample != null) {
                RoomClimate.Reading climate = GreenhouseBehaviour.held(level, survey.house, z.sample);
                text.append(", climate ").append(climate.warmth().id()).append(" / ")
                        .append(climate.wetness().id()).append(" (")
                        .append(Math.round(climate.tempC())).append("°C, ")
                        .append(Math.round(climate.humidity() * 100)).append("% humidity)");
            }
        }
        int signal = selected.farmland == 0 ? 0 : (selected.dry * 15 + selected.farmland - 1) / selected.farmland;
        return new Report(text.toString(), signal);
    }

    /** The driest actual vanilla farmland below full moisture, or null. No water is spent here. */
    @Nullable
    public static BlockPos target(ServerLevel level, BlockPos root, Direction outward, int zone) {
        if (zone < 0 || zone >= 4) return null;
        Survey survey = survey(level, root, outward);
        return survey == null ? null : survey.zones[zone].target;
    }

    private static final String[] NAMES = {"Near Left", "Near Right", "Far Left", "Far Right"};
    private static final class Zone {
        int farmland, dry, moisture, lamps, crops, minLight = 15, vents, openVents, lowest = 7;
        BlockPos target, sample;
    }
    private record Survey(GreenhouseIndex.House house, Zone[] zones) {}

    @Nullable
    private static GreenhouseIndex.House attachedHouse(ServerLevel level, BlockPos root, Direction outward) {
        if (level == null || root == null || outward == null || !outward.getAxis().isHorizontal()
                || !level.getServer().isSameThread() || !level.isLoaded(root)
                || !level.getBlockState(root).is(Blocks.GREEN_CARPET)
                || !level.getBlockState(root).canSurvive(level,root)
                || !level.getBlockState(root.above()).isAir()) return null;
        BlockPos stove = root.relative(outward.getOpposite());
        if (!level.hasChunkAt(stove) || !level.shouldTickBlocksAt(stove)) return null;
        var master = FormedParts.loadedMaster(level, stove).orElse(null);
        if (master == null || master.isRemoved() || master.knownLayout().isEmpty() || !master.controllerPos().equals(stove)
                || !Greenhouses.GROUP.equals(master.spec().group())) return null;
        var control = ControlPart.of(master).orElse(null);
        if (control == null || !GreenhouseBehaviour.STOVE.equals(control.part())
                || control.worldFace(master.rotation()) != outward
                || control.offset(master.layout()).filter(BlockPos.ZERO::equals).isEmpty()) return null;
        var house = GreenhouseIndex.get(level).of(stove);
        if (house == null || !house.master().equals(stove)
                || house.burnsUntil() != master.data().getLong(GreenhouseBehaviour.BURNS_UNTIL)
                || !house.vents().equals(master.layout().cellsOf(GreenhouseBehaviour.VENT).stream()
                        .map(master::worldPos).toList())) return null;
        return house;
    }

    public static boolean attached(ServerLevel level,BlockPos root,Direction outward) {
        return attachedHouse(level,root,outward)!=null;
    }

    @Nullable
    private static Survey survey(ServerLevel level,BlockPos root,Direction outward) {
        var house=attachedHouse(level,root,outward);
        if (house==null) return null;
        var stove=root.relative(outward.getOpposite());
        var master=FormedParts.loadedMaster(level,stove).orElse(null);
        if (master==null) return null;
        List<BlockPos> interior = new ArrayList<>();
        for (var cell : master.layout().interior()) {
            BlockPos p = stove.offset(cell.dx(), cell.dy(), cell.dz());
            if (!level.isLoaded(p) || !house.beds().isInside(p)) return null;
            interior.add(p);
        }
        if (interior.isEmpty()) return null;
        var actual = net.minecraft.world.level.levelgen.structure.BoundingBox.encapsulatingPositions(interior).orElseThrow();
        var indexed = house.beds();
        if (actual.minX() != indexed.minX() || actual.minY() != indexed.minY() || actual.minZ() != indexed.minZ()
                || actual.maxX() != indexed.maxX() || actual.maxY() != indexed.maxY() || actual.maxZ() != indexed.maxZ()) return null;
        // held() considers hot compost up to three blocks outside the indexed bounds.
        var box = house.beds();
        if (box.getXSpan()>9 || box.getZSpan()>9) return null;
        for (int x=(box.minX()-3)>>4;x<=(box.maxX()+3)>>4;x++)
            for (int z=(box.minZ()-3)>>4;z<=(box.maxZ()+3)>>4;z++)
                if (!level.hasChunkAt(new BlockPos(x<<4,box.minY(),z<<4))) return null;
        for (BlockPos vent : house.vents()) if (!level.isLoaded(vent)) return null;
        Zone[] zones = {new Zone(), new Zone(), new Zone(), new Zone()};
        int floor = interior.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        Direction left = outward.getOpposite().getCounterClockWise();
        BlockPos center = box.getCenter();
        for (BlockPos p : interior) {
            Zone z = zones[zone(p, center, outward, left)];
            var state = level.getBlockState(p);
            if (z.sample == null && p.getY() == floor) z.sample = p;
            if (state.is(RoomClimates.GROW_LIGHTS) && GrowRooms.lit(state)) z.lamps++;
            if (state.getBlock() instanceof CropBlock) {
                z.crops++;
                z.minLight = Math.min(z.minLight, level.getBrightness(LightLayer.BLOCK, p));
            }
            if (p.getY() == floor && state.is(Blocks.FARMLAND)) {
                int moisture = state.getValue(FarmBlock.MOISTURE);
                z.farmland++; z.moisture += moisture;
                if (moisture == 0) z.dry++;
                if (moisture < z.lowest || moisture == z.lowest && z.target != null && p.compareTo(z.target) < 0) {
                    z.lowest = moisture; z.target = p.immutable();
                }
            }
        }
        for (BlockPos p : house.vents()) {
            Zone z = zones[zone(p, center, outward, left)];
            z.vents++;
            var state = level.getBlockState(p);
            if (!state.hasProperty(BlockStateProperties.OPEN) || state.getValue(BlockStateProperties.OPEN)) z.openVents++;
        }
        return new Survey(house, zones);
    }

    private static int zone(BlockPos p, BlockPos center, Direction outward, Direction left) {
        int dx = p.getX() - center.getX(), dz = p.getZ() - center.getZ();
        int depth = dx * outward.getStepX() + dz * outward.getStepZ();
        int side = dx * left.getStepX() + dz * left.getStepZ();
        return (depth < 0 ? 2 : 0) + (side < 0 ? 1 : 0);
    }
}
