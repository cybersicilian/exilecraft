package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.RubberBand;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongUnaryOperator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * The rubber band in play ({@link RubberBand}, docs/companies.md § The rubber band): every skill award passes through
 * {@link #pass} ({@code ExileXp.award}). A party member at the ceiling keeps what it earns in a cache, skill by skill
 * (the {@code xp_cache} attachment, so per character); with room again, each award in a skill draws extra from that
 * skill's cache until it is spent.
 */
public final class Band {
    private Band() {}

    /** The cache's attachment: skill id to held XP, saved only while it holds any; kept through death. */
    public static AttachmentType<Map<String, Long>> type() {
        Codec<Map<String, Long>> codec = Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(HashMap::new, m -> m);
        return AttachmentType.<Map<String, Long>>builder(() -> new HashMap<>()).serialize(codec, m -> !m.isEmpty())
                .copyOnDeath().build();
    }

    /** What an award of {@code xp} to {@code skill} comes to after the band: held, paid back, or as it was. */
    public static RubberBand.Split pass(ServerPlayer p, Skill skill, long xp, LongUnaryOperator release) {
        Map<String, Long> cache = p.getData(ExileAttachments.XP_CACHE);
        long have = cache.getOrDefault(skill.id(), 0L);
        RubberBand.Settings s = CompanyConfig.band();
        boolean held = held(p, s);
        if (!held && have <= 0) return new RubberBand.Split(xp, 0, 0);
        RubberBand.Split split = RubberBand.split(xp, have, held, s);
        if (split.paidBack() > 0) {
            long paid = release.applyAsLong(split.paidBack());
            split = new RubberBand.Split(xp + paid, 0, paid);
        }
        long left = have + split.cached() - split.paidBack();
        if (left > 0) cache.put(skill.id(), left);
        else cache.remove(skill.id());
        return split;
    }

    private static boolean held(ServerPlayer p, RubberBand.Settings s) {
        Optional<Company> party = Fellows.party(p);
        return party.isPresent() && RubberBand.held(Fellows.level(p), party.get().averageLevel(), party.get().size(), s);
    }

    /** The level {@code p} may reach by its own XP in its party now; 0 when nothing holds it. */
    public static int ceiling(ServerPlayer p) {
        RubberBand.Settings s = CompanyConfig.band();
        Optional<Company> party = Fellows.party(p);
        if (!s.on() || party.isEmpty() || party.get().size() < 2) return 0;
        return RubberBand.ceiling(party.get().averageLevel(), s);
    }

    /** All the XP held for {@code p}, every skill's together. */
    public static long cached(ServerPlayer p) {
        return p.getData(ExileAttachments.XP_CACHE).values().stream().mapToLong(Long::longValue).sum();
    }
}
