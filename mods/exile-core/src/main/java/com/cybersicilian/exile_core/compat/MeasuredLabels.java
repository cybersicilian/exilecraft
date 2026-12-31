package com.cybersicilian.exile_core.compat;

import java.util.regex.Pattern;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/**
 * The named screens in MeasuredLabelsMixin bypass translations. Their javac string
 * concatenations have no common renderer. Adapt only a complete, identified reading
 * as it is built, before line breaking and font measurement. Each replacement consumes
 * and returns one String. A change of recipe has no effect on other text or numbers.
 */
public final class MeasuredLabels {
    private static final Pattern RECIPE = Pattern.compile("\\u0001 (?:k?FE(?:/[ts])?|IF|OP(?:/t)?|su)\\b");
    private static final String CLIENT = "com/cybersicilian/exile_core/ui/client/MeasuredLiterals";

    private MeasuredLabels() {}

    public static int apply(ClassNode type) {
        int count = MonitorCaptions.apply(type);
        for (var method : type.methods) {
            for (var instruction : method.instructions.toArray()) {
                if (!reading(instruction)) continue;
                method.instructions.insert(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT,
                        "display", "(Ljava/lang/String;)Ljava/lang/String;", false));
                count++;
            }
        }
        return count;
    }

    private static boolean reading(AbstractInsnNode op) {
        if (op instanceof InvokeDynamicInsnNode call) {
            return call.bsm.getOwner().equals("java/lang/invoke/StringConcatFactory")
                    && call.bsm.getName().equals("makeConcatWithConstants") && call.bsmArgs.length > 0
                    && call.bsmArgs[0] instanceof String recipe && RECIPE.matcher(recipe).find();
        }
        if (op instanceof LdcInsnNode literal) return "0 FE/t".equals(literal.cst);
        if (!(op instanceof MethodInsnNode call) || !call.owner.equals("java/lang/String")
                || !call.name.equals("format")) return false;
        // The fabricator joins its time and draw with String.format instead of concat.
        for (int i = 0; i < 24 && (op = op.getPrevious()) != null; i++) {
            if (op instanceof LdcInsnNode literal && literal.cst instanceof String s) return s.equals("%.1f s, %d FE/t");
        }
        return false;
    }
}
