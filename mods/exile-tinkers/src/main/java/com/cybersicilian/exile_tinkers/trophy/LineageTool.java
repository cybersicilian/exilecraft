package com.cybersicilian.exile_tinkers.trophy;

import com.cybersicilian.exile.rules.combat.Lineage;
import com.cybersicilian.exile.rules.combat.TrophyLadder.Trophy;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Lineage, the Starforge's second verb (#1175; rules {@link Lineage}). A tool built with trophy parts from three or
 * more rungs ({@link TrophyParts}) is woken at the Starforge: clamp it, lay an Echo Glass on it and strike. From then
 * on each hand-to-hand blow it lands is followed by an echo of the blow on the same foe. The echo is the tool's own
 * strike, so every trophy part's verb fires again in it; the keepers answer in turn, oldest rung first, each echo
 * fainter than the last until the round starts again. No new item: the mark is a key in the tool's Tinkers data.
 */
public final class LineageTool {
    /** Tinkers persistent-data key on a woken tool: the count of blows it has echoed, which sets whose turn is next. */
    public static final ResourceLocation LINEAGE = ExileTinkers.id("lineage");
    /** Set while an echo lands, so that the echo doesn't echo. */
    private static boolean echoing;

    private LineageTool() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LineageTool::onDamage);
    }

    /** Why a tool can't be woken. */
    public enum Refusal { NOT_A_TOOL, TOO_FEW_RUNGS, ALREADY_WOKEN }

    /** The bosses whose trophy parts {@code tool} is built with, one a rung, oldest rung first. */
    public static List<String> keepers(ItemStack tool) {
        if (tool.isEmpty() || !(tool.getItem() instanceof IModifiable) || !ToolStack.isInitialized(tool)) {
            return List.of();
        }
        TreeMap<Integer, String> byRung = new TreeMap<>();
        for (MaterialVariant m : ToolStack.from(tool).getMaterials().getList()) {
            String id = m.getId().toString();
            String variant = m.getVariant().toString();
            for (Trophy<TrophyParts.Part> t : TrophyParts.INSTANCE.ladder()) {
                if (t.part().material().equals(id) || t.part().material().equals(variant)) {
                    byRung.putIfAbsent(t.rung(), t.boss());
                }
            }
        }
        return new ArrayList<>(byRung.values());
    }

    /** Whether {@code tool} has been woken. */
    public static boolean woken(ItemStack tool) {
        return !tool.isEmpty() && tool.getItem() instanceof IModifiable && ToolStack.isInitialized(tool)
                && ToolStack.from(tool).getPersistentData().contains(LINEAGE);
    }

    /** Why {@code tool} can't be woken, or empty when it can. */
    public static Optional<Refusal> check(ItemStack tool) {
        if (tool.isEmpty() || !(tool.getItem() instanceof IModifiable) || !ToolStack.isInitialized(tool)) {
            return Optional.of(Refusal.NOT_A_TOOL);
        }
        if (woken(tool)) return Optional.of(Refusal.ALREADY_WOKEN);
        return keepers(tool).size() >= Lineage.MIN_RUNGS ? Optional.empty() : Optional.of(Refusal.TOO_FEW_RUNGS);
    }

    /** Whether an Echo Glass may be laid on {@code clamped} at the Starforge to wake it. */
    public static boolean canLay(ItemStack clamped, ItemStack stack) {
        return stack.is(com.cybersicilian.exile_tinkers.registry.TinkersItems.ECHO_GLASS.get()) && check(clamped).isEmpty();
    }

    /** A copy of {@code tool}, woken. */
    public static ItemStack wake(ItemStack tool) {
        ItemStack copy = tool.copy();
        ToolStack.from(copy).getPersistentData().putInt(LINEAGE, 0);
        return copy;
    }

    /** The echo after a blow: the next keeper's turn, at its share of a full blow. Returns whether it landed. */
    public static boolean echo(LivingEntity wielder, ItemStack stack, LivingEntity foe) {
        List<String> keepers = keepers(stack);
        if (keepers.size() < Lineage.MIN_RUNGS || !woken(stack)) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        if (tool.isBroken()) {
            return false;
        }
        int hit = tool.getPersistentData().getInt(LINEAGE);
        tool.getPersistentData().putInt(LINEAGE, hit + 1);
        float strength = (float) Lineage.strength(Lineage.share(hit, keepers.size()));
        foe.invulnerableTime = 0;   // the echo follows the blow at once, inside the blow's own guard
        echoing = true;
        try {
            boolean landed = ToolAttackUtil.attackEntity(tool, wielder, InteractionHand.MAIN_HAND, foe, () -> strength, true);
            wielder.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.7F, 0.6F + 0.25F * Lineage.keeper(hit, keepers.size()));
            return landed;
        } finally {
            echoing = false;
        }
    }

    static void onDamage(LivingDamageEvent.Post event) {
        if (echoing || event.getEntity().level().isClientSide || !event.getEntity().isAlive()
                || !(event.getSource().getEntity() instanceof LivingEntity by)
                || event.getSource().getDirectEntity() != by) {
            return;
        }
        ItemStack held = by.getMainHandItem();
        if (woken(held)) {
            echo(by, held, event.getEntity());
        }
    }
}
