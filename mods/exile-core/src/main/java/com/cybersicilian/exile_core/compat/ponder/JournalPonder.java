package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.client.GuideLessons;
import com.cybersicilian.exile_core.ledger.client.LedgerFilm;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.createmod.ponder.api.registration.StoryBoardEntry;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.registration.PonderLocalization;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Optional client adapter. Only the selected board gets a PonderLevel. The index lives with one Ledger. */
public final class JournalPonder implements LedgerFilm.Library {
    private final GuideLessons lessons = new GuideLessons();

    @Override
    public GuideLessons lessons() { return lessons; }

    private final Map<String, StoryBoardEntry> chapters = new HashMap<>(), processes = new HashMap<>();
    private final Map<ResourceLocation, List<StoryBoardEntry>> stations = new HashMap<>();
    private final Map<String, ArrayDeque<StoryBoardEntry>> pending = new HashMap<>();

    public JournalPonder() {
        for (var registration : PonderIndex.getSceneAccess().getRegisteredEntries()) {
            StoryBoardEntry entry = registration.getValue();
            stations.computeIfAbsent(entry.getComponent(), k -> new ArrayList<>()).add(entry);
            if (entry.getBoard() instanceof ProcessScene process) {
                processes.putIfAbsent(process.process(), entry);
                String key = entry.getNamespace() + ".ponder." + process.id();
                chapters.putIfAbsent(key, entry);
                lessons.register(entry.getComponent().toString(), key, process.family());
            } else {
                lessons.demonstration(entry.getComponent().toString());
                pending.computeIfAbsent(entry.getNamespace(), k -> new ArrayDeque<>()).add(entry);
            }
        }
    }

    private static String key(ResourceLocation id) {
        return id.getNamespace() + ".ponder." + id.getPath();
    }

    @Override
    public LedgerFilm.Clip find(LedgerFilm.Request request) {
        if (request.station() != null) {
            List<StoryBoardEntry> group = stations.get(request.station());
            if (group != null && request.demonstrationsOnly())
                group = group.stream().filter(entry -> !(entry.getBoard() instanceof ProcessScene)).toList();
            if (group != null && !group.isEmpty()) return new Player(group);
        } else if (request.process() != null) {
            StoryBoardEntry selected = processes.get(request.process());
            if (selected != null) return new Player(List.of(selected));
        } else {
            String chapter = request.chapter();
            int split = chapter.indexOf(".ponder.");
            var queue = split < 1 ? null : pending.get(chapter.substring(0, split));
            // A schematic can have several stories. Use Ponder's own language-generation path to
            // read scene.title(...), without placing a structure or retaining its instructions.
            long until = System.nanoTime() + 2_000_000;
            while (!chapters.containsKey(chapter) && queue != null && !queue.isEmpty()) {
                StoryBoardEntry entry = queue.removeFirst();
                PonderLocalization lang = new PonderLocalization();
                try {
                    PonderScene metadata = PonderSceneRegistry.compileScene(lang, entry, null);
                    chapters.putIfAbsent(key(metadata.getId()), entry);
                } catch (RuntimeException | LinkageError ex) {
                    // Some providers consult a real world after declaring their title.
                    if (lang.specific.size() == 1) chapters.putIfAbsent(key(lang.specific.keySet().iterator().next()), entry);
                    else ExileCore.LOGGER.debug("No journal metadata for {}", entry.getSchematicLocation(), ex);
                }
                if (System.nanoTime() >= until) return null;
            }
            StoryBoardEntry selected = chapters.get(chapter);
            if (selected != null) return new Player(List.of(selected));
        }
        throw new IllegalStateException("No installed storyboard for " + request);
    }

    private static final class Player implements LedgerFilm.Clip {
        private final List<StoryBoardEntry> entries;
        private int index;
        private PonderScene scene;
        private Canvas canvas;

        Player(List<StoryBoardEntry> entries) {
            this.entries = entries;
            change(0);
        }

        @Override
        public void change(int by) {
            release();
            index = Math.floorMod(index + by, entries.size());
            // compile() also calls begin(). Never compile all worlds belonging to a station at once.
            scene = PonderIndex.getSceneAccess().compile(List.of(entries.get(index))).getFirst();
            canvas = new Canvas(scene);
        }

        public String title() { return scene.getTitle(); }
        public int number() { return index + 1; }
        public int count() { return entries.size(); }
        public int position() { return scene.getCurrentTime(); }
        public int duration() { return scene.getTotalTime(); }
        public boolean finished() { return scene.isFinished(); }
        public void advance() {
            PonderUI.ponderTicks++;
            scene.tick();
        }
        public void restart() { scene.begin(); }
        public void render(GuiGraphics graphics, int w, int h, float partial) { canvas.paint(graphics, w, h, partial); }
        public void release() {
            if (scene != null) scene.deselect();
            canvas = null;
            scene = null;
        }
    }

    /**
     * Ponder's overlay elements require a PonderUI for their font and local coordinates. Use only
     * its single-scene renderer. This object is never installed, initialized or ticked as a screen.
     */
    private static final class Canvas extends PonderUI {
        Canvas(PonderScene scene) {
            super(new ArrayList<>(List.of(scene)));
            minecraft = Minecraft.getInstance();
            font = minecraft.font;
        }

        void paint(GuiGraphics parent, int w, int h, float partial) {
            PonderScene scene = getActiveScene();
            // The scene transform uses 30 units per block. Keep the isometric plate and timed
            // speech/input windows in one coordinate space, independent of the GUI scale.
            float span = 30f * scene.getScaleFactor() * scene.getBasePlateSize();
            float scale = Math.min(1f, Math.min(w / Math.max(420f, 1.55f * span), h / Math.max(300f, 1.15f * span)));
            width = Math.round(w / scale);
            height = Math.round(h / scale);
            GuiGraphics local = new GuiGraphics(minecraft, parent.bufferSource());
            local.pose().mulPose(new Matrix4f(parent.pose().last().pose()));
            local.pose().scale(scale, scale, 1);
            var camera = minecraft.getCameraEntity();
            var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            try {
                renderScene(local, 0, 0, 0, partial);
                scene.renderOverlay(this, local, partial);
                local.flush();
            } finally {
                // A broken third-party renderer must not leave the journal using its camera or projection.
                if (minecraft.getCameraEntity() != camera) minecraft.setCameraEntity(camera);
                RenderSystem.setProjectionMatrix(projection, VertexSorting.ORTHOGRAPHIC_Z);
                RenderSystem.enableDepthTest();
                RenderSystem.enableCull();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShaderColor(1, 1, 1, 1);
                Lighting.setupFor3DItems();
            }
        }
    }
}
