package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hints.client.HowToKey;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/**
 * Ponder scenes for the diegetic processes (#2544, docs/diegetic-tells.md layer 5): hold W on a process's item and its
 * scene plays the card's steps in a small world; hold H on its block in the world does the same ({@link HowToKey}). Client only; {@code client/ExileClient} adds it when Ponder is loaded
 * (Create ships it). Scenes come from assets/exile_core/ponder/scenes.json ({@link ProcessScene}), each tagged with its
 * process family, so Ponder's index groups them as the Ledger does. Two more files are written from data by
 * tools/diegetics: forms.json, every formed frame (data/exile_core/exile/multiblocks) built course by course and struck,
 * and rooms.json, every Commons room type walled in and furnished. A scene whose mod is missing, or an item that isn't
 * there, is left out.
 */
public final class ExilePonderPlugin implements PonderPlugin {
    private static final List<String> PATHS = List.of("scenes", "forms", "rooms");

    private final List<ProcessScene> scenes;

    private ExilePonderPlugin(List<ProcessScene> scenes) { this.scenes = scenes; }

    public static void init() {
        ExilePonderPlugin plugin = new ExilePonderPlugin(load());
        PonderIndex.addPlugin(plugin);
        HowToKey.watchWith(plugin.new Scenes());
    }

    /** Hold H on a block: its process's scene, or else the block's own (Create's machines have theirs). */
    private final class Scenes implements HowToKey.Watch {
        @Override
        public boolean has(String process) { return sceneItem(process) != null; }

        @Override
        public boolean open(@Nullable String process, BlockState at) {
            ResourceLocation item = process == null ? null : sceneItem(process);
            if (item == null) item = BuiltInRegistries.ITEM.getKey(at.getBlock().asItem());
            if (!PonderIndex.getSceneAccess().doScenesExistForId(item)) return false;
            ScreenOpener.transitionTo(PonderUI.of(new ItemStack(BuiltInRegistries.ITEM.get(item))));
            return true;
        }

        @Nullable
        private ResourceLocation sceneItem(String process) {
            for (ProcessScene s : scenes) {
                ResourceLocation[] items = present(s.components());
                if (s.process().equals(process) && items.length > 0) return items[0];
            }
            return null;
        }
    }

    @Override
    public String getModId() { return ExileCore.MODID; }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (ProcessScene s : scenes) {
            ResourceLocation[] items = present(s.components());
            if (items.length > 0) helper.forComponents(items).addStoryBoard(s.id(), s, tag(s.family()));
        }
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        Map<String, List<ResourceLocation>> byFamily = new LinkedHashMap<>();
        for (ProcessScene s : scenes) {
            for (ResourceLocation item : present(s.components())) byFamily.computeIfAbsent(s.family(), f -> new ArrayList<>()).add(item);
        }
        for (Map.Entry<String, List<ResourceLocation>> e : byFamily.entrySet()) {
            helper.registerTag(tag(e.getKey())).title(e.getKey()).description("")
                    .item(BuiltInRegistries.ITEM.get(e.getValue().getFirst())).addToIndex().register();
            MultiTagBuilder.Tag<ResourceLocation> members = helper.addToTag(tag(e.getKey()));
            for (ResourceLocation item : e.getValue()) members = members.add(item);
        }
    }

    private static ResourceLocation tag(String family) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, family);
    }

    private static ResourceLocation[] present(List<ResourceLocation> items) {
        return items.stream().filter(BuiltInRegistries.ITEM::containsKey).toArray(ResourceLocation[]::new);
    }

    private static List<ProcessScene> load() {
        List<ProcessScene> out = new ArrayList<>();
        for (String name : PATHS) read("/assets/exile_core/ponder/" + name + ".json", out);
        return List.copyOf(out);
    }

    private static void read(String path, List<ProcessScene> out) {
        try (InputStream in = ExilePonderPlugin.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing " + path);
            JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonObject("scenes");
            for (Map.Entry<String, com.google.gson.JsonElement> e : all.entrySet()) {
                ProcessScene s = ProcessScene.fromJson(e.getKey(), e.getValue().getAsJsonObject());
                if (s.requires() == null || ModList.get().isLoaded(s.requires())) out.add(s);
            }
        } catch (Exception e) {
            ExileCore.LOGGER.error("Ponder scenes not read from {}", path, e);
        }
    }
}
