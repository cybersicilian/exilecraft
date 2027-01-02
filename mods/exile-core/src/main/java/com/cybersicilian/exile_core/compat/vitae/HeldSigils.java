package com.cybersicilian.exile_core.compat.vitae;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.breakinblocks.neovitae.api.registry.NeoVitaeRegistries;
import com.breakinblocks.neovitae.api.sigil.ISigilEffect;
import com.breakinblocks.neovitae.common.item.sigil.SigilItem;
import com.breakinblocks.neovitae.registry.SigilTypeRegistry;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Exile Core's own held sigils, borrowed from Animus (#874; docs/inspiration/2026-11-29-late-game-holes.md, Borrow):
 * Neo Vitae sigil items on Neo Vitae's sigil types, so switching on (use), the glint while on, the upkeep (from Iron's
 * bar, {@link SigilBodyBar}), Channeling XP and one-sigil concentration ({@link SigilConcentration}) all come with them.
 * Each type is data, {@code data/exile_core/neovitae/sigil_type/<name>.json}: its effect and its upkeep per 5 s.
 * <ul>
 *   <li>{@code exile_core:sigil_cleansing}: lifts harmful, milk-curable effects ({@link CleansingSigilEffect}).</li>
 *   <li>{@code exile_core:sigil_mending}: mends worn gear in hand and on the body ({@link MendingSigilEffect}).</li>
 * </ul>
 * Loaded only with Neo Vitae; made at Ars' enchanting apparatus (datapacks/exile-progression).
 */
public final class HeldSigils {
    private HeldSigils() {}

    private static final DeferredRegister<MapCodec<? extends ISigilEffect>> EFFECTS =
            DeferredRegister.create(NeoVitaeRegistries.SIGIL_EFFECT_TYPE_KEY, ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    static {
        EFFECTS.register("cleansing", () -> CleansingSigilEffect.CODEC);
        EFFECTS.register("mending", () -> MendingSigilEffect.CODEC);
    }

    public static final DeferredItem<SigilItem> CLEANSING = sigil("cleansing");
    public static final DeferredItem<SigilItem> MENDING = sigil("mending");

    private static DeferredItem<SigilItem> sigil(String type) {
        return ITEMS.register("sigil_" + type, () -> new SigilItem(SigilTypeRegistry.key(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, type))));
    }

    public static void init(IEventBus modBus) {
        EFFECTS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.APPAREL) {
                e.accept(CLEANSING.get());
                e.accept(MENDING.get());
            }
        });
    }
}
