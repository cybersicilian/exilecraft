package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile_core.automata.ManaSource;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Winding a Resonance cell draws on Iron's Spells' mana bar, the pack's one mana bar (magic-roots: Hold, the body;
 * 1 R = 1 mana). Loaded only with Iron's Spells (compileOnly; ExileCompat checks the mod is there).
 */
public final class IronsMana implements ManaSource {
    public static final String MODID = "irons_spellbooks";

    public static void init() {
        ManaSource.install(new IronsMana());
    }

    @Override
    public int draw(ServerPlayer player, int wanted) {
        MagicData data = MagicData.getPlayerMagicData(player);
        int n = Automaton.wind(Automaton.CAPACITY - Math.max(0, wanted), data.getMana());
        if (n <= 0) return 0;
        data.setMana(data.getMana() - n);
        PacketDistributor.sendToPlayer(player, new SyncManaPacket(data));
        return n;
    }
}
