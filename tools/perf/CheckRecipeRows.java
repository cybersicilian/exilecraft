import com.cybersicilian.exile_core.client.perf.RecipeRows;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import com.sun.management.ThreadMXBean;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import mezz.jei.api.ingredients.*;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.library.recipes.collect.RecipeMap;

/** Real JEI registration and lookups with file-derived IDs standing in for runtime ingredient helpers. */
public class CheckRecipeRows {
    static final IIngredientType<String> ITEM = () -> String.class;
    record Key(String getIngredient) implements ITypedIngredient<String> {
        public IIngredientType<String> getType() { return ITEM; }
        public Key normalize(IIngredientHelper<String> helper) { return this; }
    }
    record Recipe(RecipeType<Integer> type, Integer index, List<ITypedIngredient<?>> input,
                  List<ITypedIngredient<?>> output) implements IIngredientSupplier {
        public List<ITypedIngredient<?>> getIngredients(RecipeIngredientRole role) {
            return role == RecipeIngredientRole.INPUT ? input : output;
        }
    }

    static void gates() {
        var plugin = new CompatMixinPlugin();
        LoadingModList.expected = "jei";
        String property = "exilecraft.optimize.recipeRows";
        for (String hook : List.of("IngredientRowsMixin","RecipeGroupsMixin","RecipeListsMixin")) {
            String path = "com.cybersicilian.exile_core.mixin.compat.jei." + hook;
            LoadingModList.file = null;
            assert !plugin.shouldApplyMixin("", path);
            for (String version : List.of("19.76.1.484", "19.76.1.485")) {
                var pin = new DefaultArtifactVersion(version);
                var mod = (IModInfo) Proxy.newProxyInstance(CheckRecipeRows.class.getClassLoader(),
                        new Class<?>[]{IModInfo.class}, (p,m,a) -> switch (m.getName()) {
                            case "getModId" -> "jei";
                            case "getVersion" -> pin;
                            default -> throw new AssertionError(m);
                        });
                LoadingModList.file = new ModFileInfo(List.of(mod));
                for (String setting : List.of("auto", "true", "false")) {
                    if (setting.equals("auto")) System.clearProperty(property);
                    else System.setProperty(property, setting);
                    assert plugin.shouldApplyMixin("", path) == (version.equals("19.76.1.484") && !setting.equals("false"));
                }
                System.clearProperty(property);
            }
        }
    }

    static void weave() throws Exception {
        var transformer = OfflineMixin.start("rows.json");
        for (String which : List.of("IngredientUidIndex", "RecipeMap", "IngredientToRecipesMap")) {
            String name = "mezz.jei.library.recipes.collect." + which;
            String path = name.replace('.', '/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(path)) {
                var bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
                Path target = Path.of("woven", path);
                Files.createDirectories(target.getParent());
                Files.write(target, bytes);
            }
            System.out.println("Transformed " + name);
        }
    }

    static IIngredientManager manager() {
        var loader = CheckRecipeRows.class.getClassLoader();
        Object helper = Proxy.newProxyInstance(loader, new Class<?>[]{IIngredientHelper.class}, (p,m,a) -> {
            if (m.getName().equals("getUid")) return ((Key)a[0]).getIngredient();
            throw new AssertionError(m);
        });
        return (IIngredientManager)Proxy.newProxyInstance(loader, new Class<?>[]{IIngredientManager.class}, (p,m,a) -> {
            if (m.getName().equals("getIngredientHelper")) return helper;
            throw new AssertionError(m);
        });
    }

    static List<ITypedIngredient<?>> parse(Map<String,Key> keys, String text) {
        List<ITypedIngredient<?>> out = new ArrayList<>();
        if (!text.isEmpty())
            for (String token : text.split(",")) out.add(keys.computeIfAbsent(token, Key::new));
        return List.copyOf(out);
    }

    static List<Recipe> load(Map<String,Key> keys) throws Exception {
        var types = new HashMap<String,RecipeType<Integer>>();
        List<Recipe> recipes = new ArrayList<>();
        try (var input = Files.newBufferedReader(Path.of("rows.tsv"))) {
            for (String line; (line = input.readLine()) != null;) {
                var row = line.split("\t", -1);
                var type = types.computeIfAbsent(row[0], k -> {
                    var pair = k.split(":");
                    return RecipeType.create(pair[0], pair[1], Integer.class);
                });
                recipes.add(new Recipe(type, recipes.size(), parse(keys,row[1]), parse(keys,row[2])));
            }
        }
        assert recipes.size() > 40000;
        return recipes;
    }

    static void checkCollections() {
        var row = new RecipeRows.Row<String,Integer>(Object2ObjectOpenHashMap::new);
        var types = new RecipeRows.Row<String,Integer>(HashMap::new);
        var stock = new HashMap<String,Integer>();
        var reference = new Object2ObjectOpenHashMap<String,Integer>();
        var categories = new RecipeRows.Categories<String>();
        var expected = new ObjectOpenHashSet<String>(2);
        var sequence = new ArrayList<>(Arrays.asList(null, null, "Aa", "BB", new String("Aa")));
        for (int i=0; i<128; i++) sequence.add("test" + i);
        for (String key : List.of("Aa","BB","Aa","AaAa","BBBB","AaBB","BBAa")) {
            assert types.computeIfAbsent(key, k -> types.size()).equals(stock.computeIfAbsent(key, k -> stock.size()));
            List<String> seen = new ArrayList<>(), want = new ArrayList<>();
            types.forEach((k,v) -> seen.add(k));
            stock.forEach((k,v) -> want.add(k));
            assert seen.equals(want);
        }
        for (String key : sequence) {
            Integer value = key == null ? null : row.size();
            assert Objects.equals(row.put(key,value),reference.put(key,value));
            assert Objects.equals(row.getOrDefault(key, -1),reference.getOrDefault(key, -1));
            assert categories.add(key) == expected.add(key);
            assert categories.stream().toList().equals(expected.stream().toList());
            List<String> seen = new ArrayList<>(), want = new ArrayList<>();
            row.forEach((k,v) -> seen.add(k));
            reference.forEach((k,v) -> want.add(k));
            assert seen.equals(want);
        }
        assert row.equals(reference) && categories.equals(expected);
    }

    static long used() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    static void register(RecipeMap map, Recipe row) {
        map.addRecipe(row.type(), row.index(), row);
    }

    static void verify(RecipeMap map, RecipeIngredientRole role, List<Recipe> recipes) {
        var expected = new LinkedHashMap<ITypedIngredient<?>, ObjectOpenHashSet<RecipeType<?>>>();
        var ids = new HashMap<ITypedIngredient<?>, Map<RecipeType<Integer>,List<Integer>>>();
        for (var row : recipes) for (var key : new HashSet<>(row.getIngredients(role))) {
            expected.computeIfAbsent(key, k -> new ObjectOpenHashSet<>(2)).add(row.type());
            ids.computeIfAbsent(key, k -> new HashMap<>()).computeIfAbsent(row.type(), t -> new ArrayList<>()).add(row.index());
        }
        for (var entry : expected.entrySet()) {
            var key = entry.getKey();
            assert map.getRecipeTypes(key).toList().equals(entry.getValue().stream().toList()) : key;
            ids.get(key).forEach((type, list) -> {
                assert map.getRecipes(type, key).equals(list) : key;
            });
        }
        assert map.getRecipeTypes(new Key("missing")).findAny().isEmpty();
        var key = expected.keySet().iterator().next();
        var late = RecipeType.create("fixture","late",Integer.class);
        map.addRecipe(late, -1, r -> List.of(key,key));
        map.addRecipe(late, -2, r -> List.of(key));
        assert map.getRecipes(late,key).equals(List.of(-1,-2));
        expected.get(key).add(late);
        assert map.getRecipeTypes(key).toList().equals(expected.get(key).stream().toList());
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("weave")) { weave(); return; }
        gates();
        checkCollections();
        var keys = new LinkedHashMap<String,Key>();
        var data = load(keys);
        var manager = manager();
        var warm = new RecipeMap(manager, RecipeIngredientRole.INPUT);
        for (var row : data.subList(0,2000)) register(warm,row);
        warm.compact();
        warm = null;
        var bean = (ThreadMXBean)ManagementFactory.getThreadMXBean();
        long heap = used(), allocation = bean.getCurrentThreadAllocatedBytes();
        var inputs = new RecipeMap(manager,RecipeIngredientRole.INPUT);
        var outputs = new RecipeMap(manager,RecipeIngredientRole.OUTPUT);
        for (var row : data) {
            register(inputs,row);
            register(outputs,row);
        }
        inputs.compact();
        outputs.compact();
        allocation = bean.getCurrentThreadAllocatedBytes() - allocation;
        heap = used() - heap;
        System.out.printf("compact=%s path=%s files=%d ids=%d allocated=%d retained=%d%n",
                Boolean.getBoolean("exilecraft.compact"),args[0],data.size(),keys.size(),allocation,heap);
        verify(inputs,RecipeIngredientRole.INPUT,data);
        verify(outputs,RecipeIngredientRole.OUTPUT,data);
        System.out.println("PASS ordered categories, exact recipe lists, collisions, duplicates, missing and late registrations");
    }
}
