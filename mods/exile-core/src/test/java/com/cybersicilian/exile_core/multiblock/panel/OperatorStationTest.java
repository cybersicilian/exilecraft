package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Hardware;
import net.minecraft.nbt.CompoundTag;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.multiblock.form.ControlPart;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class OperatorStationTest {
    private static FormLayout installed(int turn, boolean kept) {
        var wood = List.of(BlockMatcher.parse("#minecraft:logs"));
        var base = List.of(BlockMatcher.parse("minecraft:cobblestone"));
        var pattern = new MultiblockPattern(List.of(List.of("BaB"), List.of("SCS")), 'C',
                Map.of('B',base, 'a',wood, 'S',wood), Set.of(), List.of());
        var spec = new FormSpec(null,null,Map.of('C',"plate",'S',"frame",'a',"bed",'B',"bed"),
                null, kept ? Set.of('S') : Set.of());
        return new FormLayout(pattern,turn,spec);
    }

    private static ControlPart parsed(String value) {
        return ControlPart.parse(JsonParser.parseString("{\"control\":" + value + "}").getAsJsonObject()).orElseThrow();
    }

    @Test void theFirstPostFollowsTheTemplateWithoutReplacingTheWorkingPart() {
        var control = parsed("{\"part\":\"plate\",\"station\":\"frame\",\"face\":\"south\"}");
        var cells = List.of(BlockPos.ZERO.west(),BlockPos.ZERO.north(),BlockPos.ZERO.east(),BlockPos.ZERO.south());
        var faces = List.of(Direction.SOUTH,Direction.WEST,Direction.NORTH,Direction.EAST);
        for (int turn=0;turn<4;turn++) {
            var layout = installed(turn,false);
            var at = cells.get(turn);
            assertEquals(faces.get(turn),control.worldFace(turn));
            assertEquals(at,control.stationOffset(layout,false).orElseThrow());
            assertEquals(BlockPos.ZERO,control.offset(layout).orElseThrow());
            assertTrue(control.accessOnly(layout,BlockPos.ZERO,at));
            assertFalse(control.accessOnly(layout,at,at));
            assertFalse(control.accessOnly(layout,BlockPos.ZERO,cells.get((turn+2)%4)));
            assertFalse(control.accessOnly(layout,cells.get((turn+2)%4),at));
            assertEquals(BlockPos.ZERO,control.stationOffset(layout,true).orElseThrow());
            assertEquals(BlockPos.ZERO,control.stationOffset(installed(turn,true),false).orElseThrow());
        }
    }

    @Test void legacySitesAndMissingPartsRetainTheOriginalRules() {
        var layout = installed(0,false);
        var old = parsed("\"plate\"");
        assertEquals(new ControlPart("plate",Direction.SOUTH),old);
        assertEquals(old,parsed("{\"part\":\"plate\"}"));
        assertEquals(BlockPos.ZERO,old.stationOffset(layout,false).orElseThrow());
        assertEquals(BlockPos.ZERO,new ControlPart("plate",Direction.SOUTH,"missing")
                .stationOffset(layout,false).orElseThrow());
        assertTrue(new ControlPart("missing",Direction.SOUTH,"frame").stationOffset(layout,false).isEmpty());
        for (var bad : List.of("\" \"","null","false","5","{}","[]"))
            assertThrows(RuntimeException.class, () -> parsed("{\"part\":\"plate\",\"station\":"+bad+"}"));
    }

    @Test void plateFittingsRoundTripOrRemainUnknown() {
        for (int feed=-1;feed<=1;feed++) for(int eject=-1;eject<=1;eject++)
            for(int amount=-1;amount<=255;amount++) {
                var hardware=new Hardware(feed,eject,amount);
                var frame=new MachinePlates.Glance(MachinePanel.Kind.WORKING,31,1,2,"",
                        MachinePlates.Knob.REDSTONE,true,hardware);
                var tag=new CompoundTag();
                frame.write(tag);
                assertEquals(frame,MachinePlates.Glance.load(tag));
            }
        assertEquals(Hardware.NONE,Hardware.unpack(0));
        assertEquals(Hardware.NONE,Hardware.unpack(-1));
        assertEquals(Hardware.NONE,Hardware.unpack(0x2001));
        assertEquals(Hardware.NONE,new Hardware(2,-3,256));
    }
}
