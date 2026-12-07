package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ArcanaPerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.item.SpellBook;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Arcana's Living Tome (#2421): struck while holding an Iron's spellbook in either hand, the book casts its next page at
 * whoever struck you, paid from your mana as any cast is, then rests {@link #REST} ticks. Pages go round in order (the
 * book keeps its place). A page beyond your Channeling circle, or one you lack the mana for, stays shut; a Runehand's
 * book never answers. Loaded only with Iron's Spells ({@link ArcanaPerks#init}).
 */
public final class LivingTome {
    static final int REST = 100;
    static final String PAGE = "exile_living_tome_page";
    private static final Map<UUID, Long> RESTING = new ConcurrentHashMap<>();
    /** Set while the book casts, so a cast that hurts its own reader does not answer itself. */
    private static boolean answering;

    private LivingTome() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LivingTome::onHurt);
    }

    private static ItemStack tome(ServerPlayer p) {
        for (ItemStack s : List.of(p.getMainHandItem(), p.getOffhandItem())) {
            if (s.getItem() instanceof SpellBook && ISpellContainer.isSpellContainer(s)) return s;
        }
        return ItemStack.EMPTY;
    }

    private static void onHurt(LivingDamageEvent.Post e) {
        if (answering || !(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)
                || !(e.getSource().getEntity() instanceof LivingEntity foe) || foe == p || !foe.isAlive()) return;
        ItemStack book = tome(p);
        long now = p.serverLevel().getGameTime();
        if (book.isEmpty() || RESTING.getOrDefault(p.getUUID(), 0L) > now || !ExileSkills.has(p, ArcanaPerks.LIVING_TOME)
                || Characters.has(p, CharacterVerbs.TOMELESS)) return;
        List<SpellSlot> pages = ISpellContainer.get(book).getActiveSpells();
        if (pages.isEmpty()) return;
        int at = Math.floorMod(book.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(PAGE), pages.size());
        AbstractSpell spell = pages.get(at).getSpell();
        int level = pages.get(at).getLevel();
        CustomData.update(DataComponents.CUSTOM_DATA, book, t -> t.putInt(PAGE, at + 1));
        RESTING.put(p.getUUID(), now + REST);   // a page that stays shut rests the book too, so a refusal is told once
        if (spell == null || spell == SpellRegistry.none() || !CircleGate.mayCast(p, IronsCards.circle(spell, level))
                || (Spellcraft.body().mana(p) < spell.getManaCost(level) && !p.isCreative())) return;
        cast(p, foe, spell, level);
    }

    /** Casts {@code spell} with {@code p} turned to face {@code foe} for the cast only, then turned back. */
    private static void cast(ServerPlayer p, LivingEntity foe, AbstractSpell spell, int level) {
        float xRot = p.getXRot(), yRot = p.getYRot(), head = p.getYHeadRot();
        Vec3 d = foe.getEyePosition().subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance()));
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
        answering = true;
        try {
            spell.castSpell(p.serverLevel(), level, p, CastSource.SPELLBOOK, false);
        } finally {
            answering = false;
            p.setXRot(xRot);
            p.setYRot(yRot);
            p.setYHeadRot(head);
        }
    }
}
