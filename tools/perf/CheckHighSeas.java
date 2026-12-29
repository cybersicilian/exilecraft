package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.Hardware;
import com.maxenonyme.highseas.config.HighSeasConfig;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.Util;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModInfo;

/** Exercise the shipped High Seas spec, file write and cached runtime value without launching Minecraft. */
public final class CheckHighSeas {
    private static Hardware gpu(String vendor, String renderer) {
        return new Hardware(renderer, vendor, 4, 4096, 8192, 1920 * 1080);
    }

    public static void main(String[] args) throws Exception {
        var amd = gpu("ATI Technologies Inc.", "AMD Radeon RX 580");
        assert HighSeasDefaults.amd(amd);
        assert HighSeasDefaults.amd(gpu("AMD", ""));
        assert HighSeasDefaults.amd(gpu("Advanced Micro Devices, Inc.", ""));
        assert HighSeasDefaults.amd(gpu("", "Radeon RX 580 Series"));
        for (var vendor : List.of("Intel", "NVIDIA Corporation", "Apple", "Microsoft Corporation", "Mesa")) {
            assert !HighSeasDefaults.amd(gpu(vendor, "AMD Radeon"));
        }
        assert !HighSeasDefaults.amd(gpu("", ""));

        FMLPaths.loadAbsolutePaths(Path.of(args[0]).toAbsolutePath());
        var dir = FMLPaths.CONFIGDIR.get();
        var file = dir.resolve("create_high_seas-client.toml");
        boolean existing = !args[0].equals("fresh");
        if (existing) {
            Files.createDirectories(dir.resolve("exile_core"));
            Files.createFile(dir.resolve("exile_core/defaults-applied"));
            Files.writeString(file, "[visual]\nsailSubdivisions = 6\nshaderpackSails = " + !args[0].equals("off") + "\n");
        }
        var info = (IModInfo) Proxy.newProxyInstance(IModInfo.class.getClassLoader(), new Class<?>[]{IModInfo.class},
                (proxy, method, params) -> "create_high_seas");
        var bus = BusBuilder.builder().build();
        bus.addListener(HighSeasConfig::onConfig);
        var container = new ModContainer(info) {
            @Override public IEventBus getEventBus() { return bus; }
        };
        container.registerConfig(ModConfig.Type.CLIENT, HighSeasConfig.CLIENT_SPEC);
        var clients = ModConfigs.getConfigSet(ModConfig.Type.CLIENT);
        HighSeasDefaults.apply(Util.OS.WINDOWS, amd, dir, clients); // unloaded spec must not consume the migration
        ConfigTracker.INSTANCE.loadConfigs(ModConfig.Type.CLIENT, dir);
        assert HighSeasConfig.shaderpackSails == !args[0].equals("off");
        String before = Files.readString(file);
        HighSeasDefaults.apply(Util.OS.LINUX, amd, dir, clients);
        HighSeasDefaults.apply(Util.OS.OSX, amd, dir, clients);
        HighSeasDefaults.apply(Util.OS.WINDOWS, gpu("NVIDIA Corporation", "GeForce RTX 4070"), dir, clients);
        assert Files.readString(file).equals(before);
        assert Files.notExists(dir.resolve("exile_core/windows-amd-sails-v1"));
        HighSeasDefaults.apply(Util.OS.WINDOWS, amd, dir, clients);
        assert !HighSeasConfig.shaderpackSails;
        assert Files.readString(file).equals(before.replace("shaderpackSails = true", "shaderpackSails = false"));
        if (existing) assert HighSeasConfig.sailSubdivisions == 6;
        HighSeasConfig.SHADERPACK_SAILS.set(true);
        HighSeasConfig.CLIENT_SPEC.save();
        HighSeasDefaults.apply(Util.OS.WINDOWS, amd, dir, clients);
        assert HighSeasConfig.shaderpackSails && Files.readString(file).contains("shaderpackSails = true");
        System.out.println("High Seas Windows AMD default OK, " + args[0]);
    }
}
