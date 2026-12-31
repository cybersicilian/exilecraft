package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** All resource packs may contribute assemblies. F3+T swaps the validated book as a unit. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class InstrumentAssets extends SimpleJsonResourceReloadListener {
    private static final String ROOT = "exile_instruments";
    private static volatile InstrumentBook book;

    private InstrumentAssets() { super(new Gson(), ROOT); }

    @SubscribeEvent
    static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new InstrumentAssets());
    }

    static InstrumentBook current() {
        if (book == null) {
            book = InstrumentBook.parse(bundled("cabinet"), Map.of("exile_core:default", bundled("assemblies/default")),
                    sound -> true);
        }
        return book;
    }

    private static JsonObject bundled(String name) {
        String path = "/assets/exile_core/" + ROOT + "/" + name + ".json";
        try (var stream = InstrumentAssets.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException ex) {
            throw new IllegalStateException("Missing bundled machine instruments", ex);
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        try {
            Map<String,JsonObject> assemblies = new TreeMap<>();
            for (var entry : files.entrySet()) {
                var key = entry.getKey();
                if (key.getPath().startsWith("assemblies/"))
                    assemblies.put(key.getNamespace() + ":" + key.getPath().substring(11), entry.getValue().getAsJsonObject());
            }
            var root = files.get(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cabinet"));
            if (root == null) throw new IllegalArgumentException("Missing cabinet.json");
            var candidate = InstrumentBook.parse(root.getAsJsonObject(), assemblies,
                    id -> BuiltInRegistries.SOUND_EVENT.containsKey(ResourceLocation.parse(id)));
            var rigs = new java.util.HashSet<>(candidate.machines().values());
            rigs.addAll(candidate.hosts().values());
            rigs.addAll(candidate.signatures().values());
            rigs.add(candidate.fallback());
            for (var rig : rigs) for (var layer : rig.layers()) {
                if (layer.sprite()==null && resources.getResource(ResourceLocation.parse(layer.art())).isEmpty())
                    throw new IllegalArgumentException("Missing " + layer.art() + " for " + rig.id());
            }
            var sheets=new java.util.HashSet<net.minecraft.resources.ResourceLocation>();
            for(var rig:rigs) for(var era:MachinePanel.Era.values()) {
                sheets.add(candidate.craft().select(era,rig.id()).sheet());
                var finish=candidate.housing().select(era,rig.id()).skin();
                sheets.add(finish.backing());
                if (!finish.grain().equals(SurfaceMesh.WHITE)) sheets.add(finish.grain());
            }
            for (var site : candidate.working().sites().values()) sheets.addAll(site.metals().sheets());
            for(var sheet:sheets) if (resources.getResource(sheet).isEmpty())
                throw new IllegalArgumentException("Missing instrument sheet "+sheet);
            for (var image:candidate.media().textures()) if (resources.getResource(image).isEmpty())
                throw new IllegalArgumentException("Missing medium texture "+image);
            ReliefProfile.reload(resources,rigs);
            book = candidate;
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Keeping previous machine instruments after invalid resource reload", ex);
            current();
        }
    }

    static InstrumentBook.Rig resolve(InstrumentBook book, Minecraft mc, MachinePanel panel) {
        String key=panel.name().getContents() instanceof TranslatableContents t ? t.getKey() : "";
        return resolve(book,mc,panel.at(),key);
    }

    static InstrumentBook.Rig resolve(InstrumentBook book, Minecraft mc, BlockPos origin, String key) {
        if (mc == null || mc.level == null || !mc.level.isLoaded(origin)) return book.host("",key,"");
        var entity=mc.level.getBlockEntity(origin);
        if (entity instanceof FormedMasterBlockEntity be)
            return book.find(be.definition().toString(), be.body().look().signature().map(s -> s.part()).orElse(""));
        var controller = mc.level.getBlockState(origin).getBlock();
        var type = entity==null ? null : BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
        return book.host(BuiltInRegistries.BLOCK.getKey(controller).toString(), key, type==null?"":type.toString());
    }
}
