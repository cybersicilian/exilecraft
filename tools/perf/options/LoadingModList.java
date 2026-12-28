package net.neoforged.fml.loading;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
public final class LoadingModList {
    public static java.util.Map<String, ModFileInfo> installed;
    public static String expected;
    public static int checked;
    public static ModFileInfo file;
    public static LoadingModList get() { return new LoadingModList(); }
    public ModFileInfo getModFileById(String id) {
        if (installed != null) return installed.get(id);
        if (!id.equals(expected)) throw new AssertionError(id);
        checked++;
        return file;
    }
}
