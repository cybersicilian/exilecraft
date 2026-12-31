package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Concentration;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Sustained;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Concentration in the world (docs/progression/spellcraft.md, Casting feel; the rule is {@link Concentration}): each
 * player holds one sustained spell. Starting a second ends the first, and a heavy hit can break it. Self-buffs are any
 * mob effect in {@code #exile_core:concentration} and are handled here; the mod adapters report their own kinds
 * (Neo Vitae's sigils, Ars' Linger and Wall) with {@link #begin} and say how to end them with {@link #ender}.
 */
public final class Concentrating {
    private Concentrating() {}

    /** Mob effects that are sustained self-buffs (Iron's Oakskin, Charged, Evasion and the like). */
    public static final TagKey<MobEffect> SELF_BUFFS =
            TagKey.create(Registries.MOB_EFFECT, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "concentration"));

    /** Charms that hold concentration through any hit (the Spellguard charm, Act 5); the Curios adapter reads them. */
    public static final TagKey<Item> SPELLGUARD =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "spellguard"));

    private static final Map<UUID, Sustained> HELD = new ConcurrentHashMap<>();
    private static final Map<UUID,Sustained> EXTRA_ZONE=new ConcurrentHashMap<>();
    private static final Map<Kind, BiConsumer<ServerPlayer, Sustained>> ENDERS = new EnumMap<>(Kind.class);

    /** Whether a player's concentration always holds through a heavy hit (wears a {@link #SPELLGUARD} charm). */
    private static Predicate<ServerPlayer> spellguard = p -> false;

    /** How to end a sustained spell of this kind: switch the sigil off, take the zone away. */
    public static void ender(Kind kind, BiConsumer<ServerPlayer, Sustained> end) { ENDERS.put(kind, end); }

    /** Who always holds: the Spellguard charm's adapter and the focus flask each add theirs. */
    public static void spellguard(Predicate<ServerPlayer> holds) { spellguard = spellguard.or(holds); }

    public static Optional<Sustained> held(ServerPlayer p) { return Optional.ofNullable(HELD.get(p.getUUID())); }

    /** {@code p} starts {@code next}; whatever they held before ends. */
    public static void begin(ServerPlayer p, Sustained next) {
        begin(p,next,false);
    }

    /** A Familiar inscription can keep the previous zone. Buffs, sigils and ordinary casts remain exclusive. */
    public static void begin(ServerPlayer p,Sustained next,boolean familiar) {
        var c=Concentration.begin(held(p),next);
        if (c.ended().isEmpty() && held(p).isPresent()) return;
        var id=p.getUUID();
        var reserve=EXTRA_ZONE.remove(id);
        HELD.put(id,c.held());
        if (reserve!=null && !reserve.equals(next)) end(p,reserve);
        c.ended().ifPresent(previous -> {
            if (familiar && previous.kind()==Kind.ZONE && next.kind()==Kind.ZONE) EXTRA_ZONE.put(id,previous);
            else end(p,previous);
        });
    }

    /** {@code s} ended by itself (switched off, ran out): {@code p} holds nothing, if it was what they held. */
    public static void drop(ServerPlayer p, Sustained s) {
        var id=p.getUUID();
        EXTRA_ZONE.remove(id,s);
        if (HELD.remove(id,s)) {
            var other=EXTRA_ZONE.remove(id);
            if (other!=null) HELD.put(id,other);
        }
    }

    /** Ends whatever {@code p} holds. */
    public static void breakOff(ServerPlayer p) {
        Sustained reserve=EXTRA_ZONE.remove(p.getUUID());
        if (reserve!=null) end(p,reserve);
        Sustained s = HELD.remove(p.getUUID());
        if (s != null) end(p, s);
    }

    private static void end(ServerPlayer p, Sustained s) {
        BiConsumer<ServerPlayer, Sustained> e = ENDERS.get(s.kind());
        if (e != null) e.accept(p, s);
    }

    static void init() {
        ender(Kind.SELF_BUFF, (p, s) -> effect(s.id()).ifPresent(p::removeEffect));
        NeoForge.EVENT_BUS.addListener(Concentrating::added);
        NeoForge.EVENT_BUS.addListener((MobEffectEvent.Remove e) -> ended(e.getEntity(), e.getEffectInstance()));
        NeoForge.EVENT_BUS.addListener((MobEffectEvent.Expired e) -> ended(e.getEntity(), e.getEffectInstance()));
        NeoForge.EVENT_BUS.addListener(Concentrating::hurt);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            var id=e.getEntity().getUUID();
            var extra=EXTRA_ZONE.remove(id);
            if (extra!=null && e.getEntity() instanceof ServerPlayer p) end(p,extra);
            HELD.remove(id);
        });
    }

    private static void added(MobEffectEvent.Added e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Holder<MobEffect> h = e.getEffectInstance().getEffect();
        if (h.is(SELF_BUFFS)) begin(p, selfBuff(h));
    }

    private static void ended(Object entity, MobEffectInstance inst) {
        if (entity instanceof ServerPlayer p && inst != null && inst.getEffect().is(SELF_BUFFS)) {
            drop(p, selfBuff(inst.getEffect()));
        }
    }

    private static void hurt(LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && HELD.containsKey(p.getUUID())
                && !com.cybersicilian.exile_core.skills.SpellContact.holds(p,e.getSource())) struck(p,e.getNewDamage());
    }

    /** {@code p} took a hit of {@code damage}: a heavy one breaks what they hold, unless Channeling or a charm holds. */
    public static void struck(ServerPlayer p, float damage) {
        if (!HELD.containsKey(p.getUUID())) return;
        int channeling = ExileSkills.level(p, Skill.CHANNELING);
        if (Concentration.breaks(damage, p.getMaxHealth(), channeling, spellguard.test(p), p.getRandom().nextDouble())) {
            breakOff(p);
        }
    }

    static Sustained selfBuff(Holder<MobEffect> h) {
        return new Sustained(Kind.SELF_BUFF, h.unwrapKey().map(k -> k.location().toString()).orElse("?"));
    }

    private static Optional<Holder.Reference<MobEffect>> effect(String id) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(id));
    }
}
