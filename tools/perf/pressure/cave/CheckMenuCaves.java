package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

public final class CheckMenuCaves {
    public static void main(String[] args) throws Exception {
        var screen = new RenderTarget();
        screen.resize(1920, 1080, false);
        var stock = new Resource(InstalledAssets.pack("mod/alexscaves"), () -> null);
        var pack = new Resource(InstalledAssets.pack("file/custom.zip"), () -> null);
        for (var name : new String[]{"irradiated", "hologram", "purple_witch"}) {
            var id = ResourceLocation.parse("alexscaves:shaders/post/" + name + ".json");
            var custom = CavePostChain.create(null, k -> Optional.of(pack), screen, id);
            assert !(custom instanceof CavePostChain);
            var chain = (CavePostChain) CavePostChain.create(null, k -> Optional.of(stock), screen, id);
            var swap = chain.getTempTarget("swap");
            var output = chain.getTempTarget("final");
            assert swap.width == 1 && output.height == 1;
            chain.prepareForDraw();
            assert swap.width == 1920 && output.height == 1080;
            chain.resize(1600, 900);
            for (var binding : new RenderTarget[]{swap, output}) {
                TargetBindings.active = binding;
                CavePostChain.releaseAtMenu();
                assert swap.width == 1600 && output.height == 900;
            }
            TargetBindings.active = null;
            CavePostChain.releaseAtMenu();
            assert swap.width == 1 && output.height == 1;
            int changes = output.changes;
            chain.resize(1280, 720);
            CavePostChain.releaseAtMenu();
            assert output.changes == changes;
            chain.process(0);
            assert swap.width == 1280 && output.height == 720;
            assert chain.getTempTarget("swap") == swap && chain.getTempTarget("final") == output;
            chain.close();
            CavePostChain.releaseAtMenu();
        }
        System.out.println("Cave release, re-entry, resize, binding and override checks passed");
    }
}
