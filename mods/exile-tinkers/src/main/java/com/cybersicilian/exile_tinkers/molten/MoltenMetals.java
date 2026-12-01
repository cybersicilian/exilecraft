package com.cybersicilian.exile_tinkers.molten;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import slimeknights.mantle.registration.deferred.FluidDeferredRegister;
import slimeknights.mantle.registration.object.FlowingFluidObject;

/**
 * A molten fluid for every pack metal that has an ingot and none of its own (#1494, #1519): bellbronze, scorchsteel,
 * cinderite, enderite, the Undergarden's, Botania's and Create's metals, pyrium, wrought iron, lithium, titanium and its
 * alloy, prometheum. One row of {@code /exile_tinkers/molten_metals.json} is
 * one fluid, registered the way Tinkers registers its own (Mantle's fluid register: still and flowing fluid, a burning
 * fluid block, a bucket, the {@code c:molten_<metal>} common tag, and a texture from {@code mantle/fluid_texture}: Tinkers'
 * molten texture tinted). The smeltery melting and casting recipes, tags, models and lang are data, written by
 * {@code mods/exile-tinkers/tools/gen_molten.py} from the same table; Create's melt and pour pick the fluids up from
 * their tags ({@code fit_wave_1201_molten.py}). The fluids cast ingots, nuggets and blocks only: tool parts of these
 * metals stay the anvil's (forging). Only titanium alloy alloys as a fluid (its table row names the smeltery alloy).
 */
public final class MoltenMetals {
    private static final FluidDeferredRegister FLUIDS = new FluidDeferredRegister(ExileTinkers.MODID);

    /** Every molten metal, in table order. */
    public static final List<FlowingFluidObject<BaseFlowingFluid>> ALL = table().stream().map(MoltenMetals::register).toList();

    private MoltenMetals() {
    }

    public static void register(IEventBus modBus) {
        FLUIDS.register(modBus);
    }

    private static FlowingFluidObject<BaseFlowingFluid> register(JsonObject row) {
        String name = "molten_" + row.get("metal").getAsString();
        // Tinkers' hot fluid: its fluid temperature is the melting heat plus 300, as Tinkers' own are.
        FluidType.Properties type = FluidType.Properties.create().density(2000).viscosity(10000)
                .temperature(row.get("temperature").getAsInt() + 300).lightLevel(12)
                .descriptionId("fluid." + ExileTinkers.MODID + "." + name)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
                .motionScale(0.0023333333333333335D).canSwim(false).canDrown(false)
                .pathType(PathType.LAVA).adjacentPathType(null);
        return FLUIDS.register(name).type(type).burningBlock(MapColor.FIRE, 12, 10, 5f).bucket().commonTag().flowing();
    }

    private static List<JsonObject> table() {
        try (InputStream in = MoltenMetals.class.getResourceAsStream("/exile_tinkers/molten_metals.json")) {
            if (in == null) throw new IllegalStateException("exile_tinkers/molten_metals.json is missing from the jar");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("metals").asList().stream().map(JsonElement::getAsJsonObject).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
