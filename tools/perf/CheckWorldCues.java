package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Made;
import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Suppress only the static vanilla sound lookup, which needs a bootstrapped registry. */
public final class CheckWorldCues {
    static void prepare(Path root) throws Exception {
        String file = "com/cybersicilian/exile_core/cue/Cue.class";
        try (var in = CheckWorldCues.class.getClassLoader().getResourceAsStream(file)) {
            var node = new ClassNode();
            new ClassReader(in).accept(node,0);
            int hits = 0;
            for (var method : node.methods) if (method.name.equals("<clinit>")) {
                for (var op : method.instructions.toArray()) {
                    if (op instanceof FieldInsnNode field && field.getOpcode() == Opcodes.GETSTATIC
                            && field.owner.equals("net/minecraft/sounds/SoundEvents")) {
                        method.instructions.set(op, new InsnNode(Opcodes.ACONST_NULL));
                        hits++;
                    }
                }
            }
            assert hits == 1 : hits;
            var writer = new ClassWriter(0);
            node.accept(writer);
            Files.createDirectories(root.resolve(file).getParent());
            Files.write(root.resolve(file),writer.toByteArray());
        }
    }

    static void absent(Path log, String... excluded) throws Exception {
        String text = Files.readString(log);
        for (String name : excluded)
            assert !text.contains("exile_core.cue.client." + name + " source:") : name;
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("prepare")) {
            prepare(Path.of(args[1]));
            return;
        }
        Path log = Path.of(args[0]);
        var cues = new WorldCues();
        cues.bind();
        cues.clear();
        assert Files.readString(log).contains("exile_core.cue.client.WorldCues source:");
        absent(log,"CueRenderer","TellRenderer","MadeRenderer","HandedRenderer","SpeechRenderer","TalkScreen");
        for (int i=0; i<2; i++) {
            for (int j=0; j<12; j++) Made.onShow.accept(null);
            assert MadeRenderer.LIVE.size()==8;
            cues.clear();
            assert MadeRenderer.LIVE.isEmpty();
        }
        assert Files.readString(log).contains("exile_core.cue.client.MadeRenderer source:");
        absent(log,"CueRenderer","TellRenderer","HandedRenderer","SpeechRenderer","TalkScreen");
        System.out.println("Six cue classes deferred, first use and two queue resets passed");
    }
}
