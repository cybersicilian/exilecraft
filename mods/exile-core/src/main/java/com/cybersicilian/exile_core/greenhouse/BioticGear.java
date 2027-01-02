package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.genome.BioticLine.Form;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/** Optional gear provider. The greenhouse can keep and return a piece without loading Tinkers classes. */
public interface BioticGear {
    ItemStack grow(Form form);
    boolean worn(ItemStack piece);
    void repair(ItemStack piece);

    static Optional<BioticGear> get() { return Optional.ofNullable(Installed.provider); }
    static void install(BioticGear provider) { Installed.provider = provider; }

    final class Installed {
        private static volatile BioticGear provider;
        private Installed() {}
    }
}
