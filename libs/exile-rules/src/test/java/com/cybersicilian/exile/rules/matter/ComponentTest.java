package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.chemistry.Corrosion;
import com.cybersicilian.exile.rules.chemistry.Makeup;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComponentTest {
    static Material ingredient(String symbols, Material.Form form) {
        return Material.resolve("fixture:part",new Makeup(List.of(),List.of(symbols.split(" "))),form).orElseThrow();
    }

    @Test void sharedIngotsHaveIndependentResponses() {
        var iron=ingredient("Fe",Material.Form.METAL);
        var steel=ingredient("Fe C",Material.Form.METAL);
        var copper=ingredient("Cu",Material.Form.METAL);
        var bronze=ingredient("Cu Sn",Material.Form.METAL);
        assertTrue(steel.resilience()>iron.resilience());
        assertTrue(steel.work(false)>iron.work(false));
        assertTrue(steel.flex()>iron.flex());
        assertTrue(copper.thermalLoss()>bronze.thermalLoss());
        assertTrue(bronze.conductivity()<copper.conductivity());
        assertEquals(Corrosion.Kind.RESISTS,Corrosion.of(bronze.makeup().elements()));
        assertEquals(Corrosion.Kind.RUSTS,Corrosion.of(iron.makeup().elements()));
        assertTrue(Material.resolve("fixture:ore",Makeup.NONE,Material.Form.METAL).isEmpty());
        assertTrue(Material.resolve("fixture:ore",new Makeup(List.of(),List.of("H","O")),Material.Form.METAL).isEmpty());
    }

    @Test void partialBillsUseOnlyPaidKnownSlots() {
        var steel=ingredient("Fe C",Material.Form.METAL);
        var shell=new Assembly(4,java.util.Map.of("plate",2,"unknown",1));
        var half=shell.evaluate(id->"plate".equals(id)?java.util.Optional.of(steel):java.util.Optional.empty());
        assertEquals(.5,half.coverage());
        assertEquals(steel.insulation()*.5,half.insulation());
        assertEquals(steel.mass()*.5,half.mass());
        var full=new Assembly(4,java.util.Map.of("plate",4)).evaluate(id->java.util.Optional.of(steel));
        assertEquals(full.casingLoss()/2,half.casingLoss(),1e-10);
        assertEquals(full.shockMargin()/2,half.shockMargin(),1e-10);
        assertEquals(full.friction()/2,half.friction(),1e-10);
        assertEquals(Assembly.Response.UNKNOWN,shell.evaluate(id->java.util.Optional.empty()));
        assertThrows(IllegalArgumentException.class,()->new Assembly(4,java.util.Map.of("a",2,"b",3)));
        assertThrows(IllegalArgumentException.class,()->new Assembly(4,java.util.Map.of("a",-1)));
        assertThrows(IllegalArgumentException.class,()->new Assembly(0,java.util.Map.of()));
    }

    @Test void ambientAirDoesNotWetSealedOrInertParts() {
        var wood=ingredient("C H O",Material.Form.TIMBER);
        var glass=ingredient("Si O",Material.Form.GLASS);
        assertFalse(wood.dampFuel(.2,false));
        assertTrue(wood.dampFuel(.9,false));
        assertTrue(wood.dampFuel(.1,true));
        assertFalse(glass.dampFuel(.9,false));
        assertTrue(wood.thermalLoss()<glass.thermalLoss());
    }

    @Test void shapeLiquidAndConfinementActIndependently() {
        var rock=ingredient("Si O",Material.Form.ROCK);
        var full=rock.shell(1,false);
        var half=rock.shell(.5,false);
        var filled=rock.shell(.5,true);
        assertEquals(full.mass()/2,half.mass());
        assertEquals(full.insulation()/2,half.insulation());
        assertTrue(filled.mass()>half.mass() && filled.insulation()<half.insulation());
        assertEquals(0,filled.availablePores());
        assertThrows(IllegalArgumentException.class,()->rock.shell(Double.NaN,false));
        double base=rock.work(true);
        assertEquals(base,rock.fractureWork(true,false,true,true));
        assertEquals(base,rock.fractureWork(true,true,true,false));
        assertEquals(base,rock.fractureWork(true,true,false,true));
        assertTrue(rock.fractureWork(false,true,true,true)<base);
        var glass=ingredient("Si O",Material.Form.GLASS);
        assertEquals(glass.work(false),glass.fractureWork(true,true,true,true));
    }

    @Test void weatheringChangesWorkWithoutChangingBulkIdentity() {
        var m=new Makeup(List.of(),List.of("Cu"));
        var newWall=Material.resolve("minecraft:copper_block",m).orElseThrow();
        var oldWall=Material.resolve("minecraft:oxidized_copper",m).orElseThrow();
        assertTrue(oldWall.work(false)<newWall.work(false));
        assertEquals(oldWall.resilience(),newWall.resilience());
        assertEquals(oldWall.blast(false),newWall.blast(false));
        var grate=Material.resolve("minecraft:weathered_copper_grate",m,Material.Form.METAL).orElseThrow();
        var wax=Material.resolve("minecraft:waxed_weathered_copper_grate",m,Material.Form.METAL).orElseThrow();
        assertEquals(2,grate.oxide());
        assertEquals(grate.oxide(),wax.oxide());
        assertEquals(0,wax.conductivity());
        assertTrue(grate.conductivity()>wax.conductivity());
        assertEquals(grate.blast(false),wax.blast(false));
    }
}
