package com.cybersicilian.exile_core.spellcraft;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import com.cybersicilian.exile.rules.spellcraft.School;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Resonance past the bar (the overflow flask, #1029). While a player {@link #keepsWhile keeps overflow}, whatever a
 * refill would pour past the bar (a fallen star, a mana flask) is held, up to half the bar again, and runs back into
 * the bar as casting makes room. When the keeping ends the held Resonance is gone. The body's own regeneration never
 * overfills: only what comes through {@link SpellBody#addMana} does (stars, flasks, the flow draught). {@link Spellcraft#body(SpellBody)} wraps every body in
 * this, so no adapter (Iron's, Ars) has to know.
 */
public final class ManaOverflow implements SpellBody {
    /** The most held past the bar, as a share of the bar. */
    public static final float SHARE = 0.5f;
    private static final Map<UUID, Float> HELD = new ConcurrentHashMap<>();
    private static Predicate<ServerPlayer> keeps = p -> false;
    private final SpellBody body;

    /** Wraps a body; {@link Spellcraft#body(SpellBody)} does it for the installed one. */
    public ManaOverflow(SpellBody body) { this.body = body; }

    /** Players who keep overflow while the test holds; each source adds its own. */
    public static void keepsWhile(Predicate<ServerPlayer> who) { keeps = keeps.or(who); }

    /** Resonance held past the bar now. */
    public static float held(ServerPlayer p) { return HELD.getOrDefault(p.getUUID(), 0f); }

    /** Whether a full bar can still take more: overflow kept, and less held than the cap. */
    public static boolean room(ServerPlayer p) {
        return keeps.test(p) && held(p) < Spellcraft.body().maxMana(p) * SHARE;
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) settle(p, Spellcraft.body());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> HELD.remove(e.getEntity().getUUID()));
    }

    /** Once a second: held Resonance runs into the room casting made in body {@code b}, or is lost. */
    public static void settle(ServerPlayer p, SpellBody b) {
        Float held = HELD.get(p.getUUID());
        if (held == null) return;
        if (!keeps.test(p)) { HELD.remove(p.getUUID()); return; }
        float pour = Math.min(held, b.maxMana(p) - b.mana(p));
        if (pour <= 0) return;
        b.addMana(p, pour);
        if (held - pour <= 0) HELD.remove(p.getUUID());
        else HELD.put(p.getUUID(), held - pour);
    }

    @Override public float mana(ServerPlayer p) { return body.mana(p); }
    @Override public float maxMana(ServerPlayer p) { return body.maxMana(p); }
    @Override public double power(LivingEntity caster, School school) { return body.power(caster, school); }
    @Override public Set<School> focusSchools(ItemStack stack) { return body.focusSchools(stack); }

    @Override
    public void addMana(ServerPlayer p, float delta) {
        float past = body.mana(p) + delta - body.maxMana(p);
        body.addMana(p, delta);
        if (delta <= 0 || past <= 0 || !keeps.test(p)) return;
        float cap = body.maxMana(p) * SHARE;
        if (cap > 0) HELD.merge(p.getUUID(), Math.min(past, cap), (a, b) -> Math.min(cap, a + b));
    }
}
