package com.cybersicilian.exile_core.compat.celestech;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * CelesTech's code-side tables held to Acts 8-9 (#941), {@code assets/exile_core/celestech_tables.json}, read once from
 * Exile Core's jar. Both sides read the same file from the classpath, so the Launch Platform's screen names the returns
 * the server delivers. Used by {@code mixin/compat/celestech} ({@code MissionReturnsMixin}, {@code BuildCostsMixin}); a
 * broken file leaves CelesTech's own values.
 */
public final class CelestechTables {
    static final String PATH = "/assets/" + ExileCore.MODID + "/celestech_tables.json";

    private record Tables(Map<String, String> returns, Map<ResourceLocation, ResourceLocation> materials) {}

    private static volatile Tables tables;

    private CelestechTables() {}

    /** The item id an asteroid mission brings home for CelesTech's mineral {@code mineral} (its enum name). */
    public static String missionReturn(String mineral, String original) {
        return tables().returns().getOrDefault(mineral.toLowerCase(Locale.ROOT), original);
    }

    /**
     * A multiblock's build or tier cost with every merged or cut id swapped for the pack's survivor, and stacks of the
     * same item joined (as CelesTech's own {@code juntar} does). An id whose survivor is not registered stays.
     */
    public static List<ItemStack> packMaterials(List<ItemStack> costs) {
        Map<ResourceLocation, ResourceLocation> swaps = tables().materials();
        Map<Item, ItemStack> joined = new LinkedHashMap<>();
        for (ItemStack stack : costs) {
            Item item = stack.getItem();
            ResourceLocation to = swaps.get(BuiltInRegistries.ITEM.getKey(item));
            if (to != null) item = BuiltInRegistries.ITEM.getOptional(to).orElse(item);
            ItemStack same = joined.get(item);
            if (same == null) joined.put(item, item == stack.getItem() ? stack.copy() : new ItemStack(item, stack.getCount()));
            else same.grow(stack.getCount());
        }
        return new ArrayList<>(joined.values());
    }

    private static Tables tables() {
        Tables t = tables;
        if (t == null) {
            synchronized (CelestechTables.class) {
                if (tables == null) tables = load();
                t = tables;
            }
        }
        return t;
    }

    private static Tables load() {
        try (InputStream in = CelestechTables.class.getResourceAsStream(PATH)) {
            if (in == null) throw new IllegalStateException("missing");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, String> returns = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("mission_returns").entrySet()) {
                returns.put(e.getKey(), e.getValue().getAsString());
            }
            Map<ResourceLocation, ResourceLocation> materials = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("pack_materials").entrySet()) {
                materials.put(ResourceLocation.parse(e.getKey()), ResourceLocation.parse(e.getValue().getAsString()));
            }
            return new Tables(Map.copyOf(returns), Map.copyOf(materials));
        } catch (Exception ex) {
            ExileCore.LOGGER.error("CelesTech tables {} unreadable, CelesTech keeps its own returns and costs: {}", PATH, ex.toString());
            return new Tables(Map.of(), Map.of());
        }
    }
}
