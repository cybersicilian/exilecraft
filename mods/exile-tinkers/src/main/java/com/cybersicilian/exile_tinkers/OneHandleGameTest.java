package com.cybersicilian.exile_tinkers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.layout.LayoutSlot;
import slimeknights.tconstruct.library.tools.layout.StationSlotLayout;
import slimeknights.tconstruct.library.tools.layout.StationSlotLayoutLoader;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * One handle part in the pack (#209): Tinkers' tough handle is merged into the tool handle. Checked on the game test
 * server ({@code ./gradlew :exile-tinkers:runGameTestServer}) against the loaded data, not the JSON files: each
 * tool's definition and Tinker Station layout take the expected number of tool handles and no tough handle, and no
 * loaded recipe or the cast collector advancement still makes or asks for a tough handle or one of its casts.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class OneHandleGameTest {
    /** Tool -> tool handles it takes. Unchanged slot counts: a tool that took two tough handles takes two. */
    private static final Map<String, Integer> HANDLES = new LinkedHashMap<>();
    static {
        HANDLES.put("tconstruct:cleaver", 2);
        HANDLES.put("tconstruct:excavator", 2);
        HANDLES.put("tconstruct:scythe", 2);
        HANDLES.put("tconstruct:broad_axe", 1);
        HANDLES.put("tconstruct:sledge_hammer", 1);
        HANDLES.put("tconstruct:vein_hammer", 1);
        HANDLES.put("exile_tinkers:spear", 1);
        HANDLES.put("exile_tinkers:warhammer", 1);
    }

    private static final List<String> GONE = List.of("tconstruct:tough_handle", "tconstruct:tough_handle_cast",
            "tconstruct:tough_handle_sand_cast", "tconstruct:tough_handle_red_sand_cast");

    private OneHandleGameTest() {}

    @GameTest(template = "empty")
    public static void heavyToolsTakeToolHandles(GameTestHelper h) {
        Item handle = item("tconstruct:tool_handle"), tough = item(GONE.get(0));
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, Integer> e : HANDLES.entrySet()) {
            Item tool = item(e.getKey());
            ToolDefinition def = IModifiable.getToolDefinition(tool);
            if (def == null || !def.isDataLoaded()) {
                wrong.add(e.getKey() + ": no tool definition");
                continue;
            }
            List<IToolPart> parts = ToolPartsHook.parts(def);
            long handles = parts.stream().filter(p -> p.asItem() == handle).count();
            if (handles != e.getValue() || parts.stream().anyMatch(p -> p.asItem() == tough)) {
                wrong.add(e.getKey() + " parts: " + parts.stream().map(p -> key(p.asItem())).toList());
            }
            StationSlotLayout layout = StationSlotLayoutLoader.getInstance().get(BuiltInRegistries.ITEM.getKey(tool));
            List<LayoutSlot> slots = layout.getInputSlots();
            long fits = slots.stream().filter(s -> s.isValid(new ItemStack(handle))).count();
            if (fits != e.getValue() || slots.stream().anyMatch(s -> s.isValid(new ItemStack(tough)))) {
                wrong.add(e.getKey() + " station: " + fits + " of " + slots.size() + " slots take a tool handle");
            }
        }
        if (!wrong.isEmpty()) h.fail(String.join("; ", wrong));
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void nothingMakesAToughHandle(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        RegistryAccess access = server.registryAccess();
        List<Item> gone = GONE.stream().map(OneHandleGameTest::item).toList();
        List<String> found = new ArrayList<>();
        for (RecipeHolder<?> r : server.getRecipeManager().getRecipes()) {
            ItemStack out;
            try {
                out = r.value().getResultItem(access);
            } catch (RuntimeException ex) {
                continue;   // a recipe whose output is worked out per input has no fixed result to check
            }
            if (gone.contains(out.getItem())) found.add(r.id().toString());
        }
        AdvancementHolder casts = server.getAdvancements().get(ResourceLocation.parse("tconstruct:smeltery/cast_collector"));
        if (casts != null && casts.value().criteria().keySet().stream().anyMatch(k -> k.contains("tough_handle"))) {
            found.add("advancement tconstruct:smeltery/cast_collector");
        }
        if (!found.isEmpty()) h.fail("still makes or asks for a tough handle: " + found);
        else h.succeed();
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }

    private static String key(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }
}
