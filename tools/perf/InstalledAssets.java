package com.cybersicilian.exile_core.client.perf;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.zip.ZipFile;
import net.minecraft.server.packs.PackResources;

/** Minimal NeoForge pack identity for offline replays. Only the first declared mod ID is sampled. */
public final class InstalledAssets {
    private InstalledAssets() {}

    public static String namespace(ZipFile zip) throws IOException {
        var toml = zip.getEntry("META-INF/neoforge.mods.toml");
        if (toml == null) return "";
        try (var in = zip.getInputStream(toml)) {
            return com.electronwill.nightconfig.toml.TomlFormat.instance().createParser()
                    .parse(in).<List<com.electronwill.nightconfig.core.Config>>get("mods").getFirst().get("modId");
        }
    }

    public static PackResources pack(String name) {
        return (PackResources) Proxy.newProxyInstance(InstalledAssets.class.getClassLoader(),
                new Class<?>[]{PackResources.class}, (proxy, method, args) -> {
                    if (method.getName().equals("packId")) return name;
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
