import java.lang.invoke.MethodHandles;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replay the actual injected method and Moonlight conversion with tiny stand-ins for the item registry. */
final class CheckIngredients {
    interface ICustomIngredient {}
    interface SwapInput { Ingredient exile$uncachedInput(); }
    record Swap(Ingredient inner) implements ICustomIngredient, SwapInput {
        public Ingredient exile$uncachedInput() { return inner; }
    }
    interface Value {}
    record TagKey(Named entries) {}
    record TagValue(TagKey tag) implements Value {}
    record ItemValue(ItemStack item) implements Value {}
    interface DefaultedRegistry { Optional<Named> getTag(TagKey key); }
    static class BuiltInRegistries {
        static final DefaultedRegistry ITEM = key -> Optional.ofNullable(key.entries());
    }
    interface Holder { Object value(); }
    record Named(int size, Item first) {
        public Holder get(int index) { assert index == 0 && size > 0; return () -> first; }
    }
    static class Ingredient {
        ICustomIngredient custom;
        Value[] values;
        boolean isCustom() { return custom != null; }
        ICustomIngredient getCustomIngredient() { return custom; }
        Value[] getValues() { assert !isCustom(); return values; }
    }
    interface ItemLike {}
    record Item(int id) implements ItemLike {}
    static class Items { static final Item AIR = new Item(0), BARRIER = new Item(1), WOOD = new Item(2); }
    record DataComponentPatch(boolean isEmpty) {}
    record ItemStack(Item getItem, DataComponentPatch getComponentsPatch) {
        boolean isEmpty() { return getItem == Items.AIR; }
        ItemStack transmuteCopy(ItemLike item) { return new ItemStack((Item)item, getComponentsPatch); }
    }
    static class BlockType {
        static Item changeItemType(Item input, BlockType from, BlockType to) {
            return input.id == 2 ? new Item(3) : null;
        }
    }
    static class BlockTypeRegistry {
        BlockType getBlockTypeOf(ItemLike item) { return ((Item)item).id == 4 ? new BlockType() : null; }
    }
    static class Conversion {
        BlockTypeRegistry registry = new BlockTypeRegistry();
        BlockType fromType, toType;
    }

    // Keep the original control flow, changing only references to game types.
    private static Class<?> replay(ClassNode source, Class<?> parent, String method) throws Exception {
        String name = "Replay" + parent.getSimpleName();
        var out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        var writer = new ClassRemapper(out, new Remapper() {
            @Override public String map(String key) {
                if (source.name.equals(key) && parent == Conversion.class) return name;
                if (key.startsWith("net/") || key.endsWith("/SwapInput"))
                    return "CheckIngredients$" + key.substring(1 + Math.max(key.lastIndexOf('/'),key.lastIndexOf('$')));
                return key;
            }
            @Override public Object mapValue(Object value) {
                if (value instanceof String s && s.endsWith(".BlockTypeSwapIngredientImpl")) return Swap.class.getName();
                return super.mapValue(value);
            }
        });
        out.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, name, null, Type.getInternalName(parent), null);
        var init = out.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD,0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, Type.getInternalName(parent), "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0,0);
        init.visitEnd();
        var m = source.methods.stream().filter(v -> v.name.endsWith(method)).findFirst().orElseThrow();
        m.access = Opcodes.ACC_PUBLIC;
        m.name = "run";
        m.accept(writer);
        out.visitEnd();
        return MethodHandles.lookup().defineClass(out.toByteArray());
    }

    static void verifyConversion(ClassNode source) throws Exception {
        var type = replay(source, Conversion.class, "convertItems");
        var conversion = type.getConstructor().newInstance();
        var run = type.getDeclaredMethod("run",List.class);
        for (int size = 0; size <= 5; size++) for (int code = 0; code < Math.pow(3,size); code++) {
            var inputs = new ArrayList<ItemStack>();
            for (int n = code, i = 0; i < size; i++, n /= 3)
                inputs.add(new ItemStack(new Item(2+n%3),new DataComponentPatch(true)));
            var outputs = (List<?>)run.invoke(conversion, inputs);
            assert outputs.isEmpty() == inputs.isEmpty();
        }
        System.out.println("364 actual Moonlight conversion paths preserved presence");
    }

    static void verifyShortcut(ClassNode source) throws Exception {
        var type = replay(source, Ingredient.class, "exile$populated");
        var run = type.getDeclaredMethod("run",CallbackInfoReturnable.class);
        for (int i = 0; i < 11; i++) for (int mode = 0; mode < 4; mode++) {
            var input = new Ingredient();
            var tag = new TagValue(new TagKey(new Named(65536, Items.WOOD)));
            input.values = switch (i) {
                case 0 -> new Value[]{tag};
                case 1 -> new Value[]{new ItemValue(new ItemStack(Items.WOOD, new DataComponentPatch(true)))};
                case 2 -> new Value[]{new TagValue(new TagKey(null))};
                case 3 -> new Value[]{new TagValue(new TagKey(new Named(0, Items.WOOD)))};
                case 4 -> new Value[]{new TagValue(new TagKey(new Named(1, Items.BARRIER)))};
                case 5 -> new Value[]{new ItemValue(new ItemStack(Items.BARRIER, new DataComponentPatch(false)))};
                case 6 -> new Value[]{new ItemValue(new ItemStack(Items.WOOD, new DataComponentPatch(false)))};
                case 7 -> new Value[]{tag, tag};
                case 8 -> new Value[]{new TagValue(new TagKey(new Named(1, Items.AIR)))};
                case 9 -> new Value[]{new Value() {}};
                default -> new Value[0];
            };
            var target = (Ingredient)type.getConstructor().newInstance();
            target.values = input.values;
            if (mode == 1) target.custom = new Swap(input);
            if (mode == 2) target.custom = new Swap(null);
            if (mode == 3) target.custom = new ICustomIngredient() {};
            var reply = new CallbackInfoReturnable<Boolean>("hasNoItems",true);
            run.invoke(target,reply);
            assert reply.isCancelled() == (i < 2 && mode < 2);
            if (reply.isCancelled()) assert !reply.getReturnValue();
        }
        System.out.println("44 ingredient shortcut and fallback cases passed");
    }
}
