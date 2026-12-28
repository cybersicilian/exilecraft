package net.neoforged.fml.loading;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
public final class LoadingModList {
    public static String expected;
    public static int checked;
    public static ModFileInfo file;
    public static LoadingModList get() { return new LoadingModList(); }
    public ModFileInfo getModFileById(String id) {
        if (!id.equals(expected)) throw new AssertionError(id);
        checked++;
        return file;
    }
}
