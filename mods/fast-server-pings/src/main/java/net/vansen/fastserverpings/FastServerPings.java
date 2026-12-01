package net.vansen.fastserverpings;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Client-only entry point. All the work is the {@code ServerStatusPinger} mixin (client mixins only). */
@Mod(value = FastServerPings.MOD_ID, dist = Dist.CLIENT)
public final class FastServerPings {
    public static final String MOD_ID = "fastserverpings";
}
