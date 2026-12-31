package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hints.client.HowToKey;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.registration.StoryBoardEntry;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/**
 * Ponder scenes for the diegetic processes (#2544, docs/diegetic-tells.md layer 5): hold W on a process's item and its
 * scene plays the card's steps in a small world; hold H on its block in the world does the same ({@link HowToKey}). Client only; {@code client/ExileClient} adds it when Ponder is loaded
 * (Create ships it). Scenes come from assets/exile_core/ponder/scenes.json ({@link ProcessScene}), each tagged with its
 * process family, so Ponder's index groups them as the Ledger does. Two more files are written from data by
 * tools/diegetics: forms.json, every formed frame (data/exile_core/exile/multiblocks) built course by course and struck,
 * and rooms.json, every Commons room type walled in and furnished. A scene whose required mod is missing is left out; scenes with no registered item or block are reported.
 */
public final class ExilePonderPlugin implements PonderPlugin {
    private static final List<String> PATHS = List.of("scenes", "forms", "rooms", "skills");

    // Imported demonstrations can outlive the parts they teach. Leave the storyboards
    // registered for shared references, but omit their retired item entry points.
    private static final TagKey<Item> HIDDEN = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hidden_from_ponder"));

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
        public boolean has(String process) { return sceneAnchor(process) != null; }

        @Override
        public boolean open(@Nullable String process, BlockState at) {
            if (process != null && openFirst(process)) return true;
            return openItem(new ItemStack(at.getBlock()));
        }

        @Override
        public boolean hasItem(ItemStack stack) {
            return !stack.is(HIDDEN)
                    && PonderIndex.getSceneAccess().doScenesExistForId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }

        @Override
        public boolean openItem(ItemStack stack) {
            if (!hasItem(stack)) return false;
            ScreenOpener.transitionTo(PonderUI.of(stack.copyWithCount(1)));
            return true;
        }

        @Override
        @Nullable
        public String titled(String title) {
            for (ProcessScene s : scenes) {
                if (title.equals(s.title()) && s.id().startsWith("frame_") && present(s.components()).length > 0) return s.id();
            }
            return null;
        }

        /**
         * Opens {@code process}'s own scene first, then the other scenes of the item it hangs on, so a journal link to a
         * skill, a room or a frame plays that scene and not whichever of the item's scenes was registered first.
         */
        private boolean openFirst(String process) {
            Collection<Map.Entry<ResourceLocation, StoryBoardEntry>> all = PonderIndex.getSceneAccess().getRegisteredEntries();
            StoryBoardEntry wanted = null;
            for (Map.Entry<ResourceLocation, StoryBoardEntry> e : all) {
                if (e.getValue().getBoard() instanceof ProcessScene p && p.process().equals(process)) {
                    wanted = e.getValue();
                    break;
                }
            }
            if (wanted == null) return false;
            List<StoryBoardEntry> play = new ArrayList<>(List.of(wanted));
            for (Map.Entry<ResourceLocation, StoryBoardEntry> e : all) {
                if (e.getValue() != wanted && e.getValue().getComponent().equals(wanted.getComponent())) play.add(e.getValue());
            }
            ScreenOpener.transitionTo(new Opened(PonderIndex.getSceneAccess().compile(play)));
            return true;
        }

        @Nullable
        private ResourceLocation sceneAnchor(String process) {
            for (ProcessScene s : scenes) {
                ResourceLocation[] anchors = anchors(s.components());
                if (s.process().equals(process) && anchors.length > 0) return anchors[0];
            }
            return null;
        }
    }

    /** Ponder's screen on a list of scenes we chose and ordered (its constructor is protected). */
    private static final class Opened extends PonderUI {
        Opened(List<PonderScene> scenes) { super(scenes); }
    }

    @Override
    public String getModId() { return ExileCore.MODID; }

    @Override
    public void indexExclusions(IndexExclusionHelper helper) {
        helper.exclude(item -> item.asItem().builtInRegistryHolder().is(HIDDEN));
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (ProcessScene s : scenes) {
            ResourceLocation[] anchors = anchors(s.components());
            if (anchors.length > 0) helper.forComponents(anchors).addStoryBoard(s.id(), s, tag(s.family()));
            else ExileCore.LOGGER.error("Ponder scene {} has no registered item or block entry point: {}",
                    s.id(), s.components());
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

    /** Prefer item anchors; block-only anchors allow direct opening without creating obtainable items. */
    private static ResourceLocation[] anchors(List<ResourceLocation> components) {
        ResourceLocation[] items = present(components);
        if (items.length > 0) return items;
        return components.stream().filter(BuiltInRegistries.BLOCK::containsKey).toArray(ResourceLocation[]::new);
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
