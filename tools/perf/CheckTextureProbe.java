package com.cybersicilian.exile_core.client.perf;

import java.nio.file.Files;
import java.nio.file.Path;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Small offline fixture. No Minecraft application, window or GL context. */
public final class CheckTextureProbe {
    private static ClassNode node(String name) throws Exception {
        var node = new ClassNode();
        try (var stream = ClassLoader.getSystemResourceAsStream(name + ".class")) {
            new ClassReader(stream).accept(node, 0);
        }
        return node;
    }

    static void passive() throws Exception {
        String manager = "net/minecraft/client/renderer/texture/TextureManager";
        int calls = 0, reads = 0;
        for (var method : node("com/cybersicilian/exile_core/client/perf/ClientFrameTrace").methods)
            for (var op : method.instructions)
                if (op instanceof MethodInsnNode call && call.owner.equals(manager)) {
                    assert call.name.equals("getTexture") && call.desc.contains("ResourceLocation;L");
                    calls++;
                }
        for (var method : node(manager).methods) {
            if (!method.name.equals("getTexture") || !method.desc.contains("ResourceLocation;L")) continue;
            for (var op : method.instructions) {
                if (op instanceof MethodInsnNode call) {
                    assert call.owner.equals("java/util/Map") && call.name.equals("getOrDefault");
                    reads++;
                }
            }
        }
        assert calls == 1 && reads == 1;
    }

    public static void main(String[] args) throws Exception {
        passive();
        String prefix = "superbwarfare:textures/crosshair/";
        String first = prefix + "a.png";
        for (String bad : new String[]{"", "foo:bar", first + "," + first, first + ",", prefix + "../b.png",
                prefix + "b.png," + first, "a".repeat(16385)}) {
            try {
                new ClientFrameTrace.Probe(bad);
                throw new AssertionError(bad);
            } catch (IllegalArgumentException expected) {}
        }
        var probe = new ClientFrameTrace.Probe(first + "," + prefix + "b.png," + prefix + "c.png," + prefix + "d.png");
        Object shared = new Object();
        assert probe.snapshot(id -> switch (id.getPath().charAt("textures/crosshair/".length())) {
            case 'a' -> null;
            case 'b' -> "fallback";
            default -> shared;
        }, Object.class).equals("-?S=");
        assert probe.snapshot(id -> null, Object.class).equals("----");
        Path file = Files.createTempFile("texture-probe-", ".jfr");
        try (var r = new Recording()) {
            r.start();
            probe.record(41, id -> null);
            probe.record(42, id -> "unverified");
            r.stop();
            r.dump(file);
            var rows = RecordingFile.readAllEvents(file).stream()
                    .filter(e -> e.getEventType().getName().equals("exilecraft.CompactTextures")).toList();
            assert rows.size() == 2 && rows.getFirst().getLong("sequence") == 41;
            assert rows.getFirst().getString("status").equals("----");
            assert rows.getLast().getString("status").equals("????");
            assert rows.getFirst().getString("catalog").length() == 64;
        } finally { Files.deleteIfExists(file); }
        if (args.length == 2) {
            // Use the actual play settings and an installed class without initializing that mod.
            try (var r = new Recording(jdk.jfr.Configuration.create(Path.of(args[0])))) {
                r.start();
                Class.forName("dev.tr7zw.skinlayers.accessor.HttpTextureAccessor", false,
                        CheckTextureProbe.class.getClassLoader());
                var live = new ClientFrameTrace.Probe(System.getProperty("exilecraft.diagnostic.textureKeys"));
                for (int seq = 1; seq <= 2; seq++) {
                    var frame = new FrameEvents.Frame();
                    frame.sequence = seq;
                    frame.scene = seq == 1 ? "title" : "game";
                    frame.world = seq == 1 ? "none" : "remote";
                    frame.visit = seq - 1;
                    frame.clockNanos = System.nanoTime();
                    frame.commit();
                    var state = new FrameEvents.State();
                    state.sequence = seq;
                    state.sampleJvm();
                    state.compact = true;
                    state.mods = "fixture";
                    state.graphics = "fixture";
                    state.shaders = "off";
                    state.commit();
                    live.record(seq, id -> null);
                }
                r.stop();
                r.dump(Path.of(args[1]));
            }
        }
        System.out.println("PASS passive lookup, bounded input, aliases, missing/replaced entries and JFR");
    }
}
