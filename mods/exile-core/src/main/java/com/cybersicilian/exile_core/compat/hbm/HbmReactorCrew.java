package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.rbmk.RbmkRegistry;
import com.hbm.ntm.rbmk.sim.RodSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The port's {@link ReactorCrew}, answered by the pack (#2525): working the RBMK's controls and refuelling it trains
 * Engineering, and a refused use wears the cue kit's why-mark. Forming it needs Engineering {@value #FORM_LEVEL} (Act
 * 8): a forming strike on any RBMK block by a player below it is refused before {@link FormService} sees it.
 */
public final class HbmReactorCrew implements ReactorCrew {
    /** Engineering needed to form an RBMK (plan § 2.1, "Skill"). */
    public static final int FORM_LEVEL = 55;

    private HbmReactorCrew() {}

    static void install() {
        ReactorCrew.install(new HbmReactorCrew());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, HbmReactorCrew::gateForming);
    }

    @Override
    public void trained(ServerPlayer player, double xp) { ExileXp.award(player, Skill.ENGINEERING, xp); }

    @Override
    public void refused(ServerPlayer player, BlockPos pos, Refusal why) {
        switch (why) {
            case HOT -> Cue.no(player, pos, Why.HEAT);
            case EMPTY -> Cue.no(player, pos, Why.EMPTY);
            case FULL -> Cue.no(player, pos, Why.FULL);
            case WRONG_ITEM -> Cue.no(player, pos, Why.WRONG_TOOL);
            case NO_REACTOR -> Cue.no(player, pos, Why.MISSING, new ItemStack(RbmkRegistry.CONSOLE.get()));
        }
    }

    /** A forming strike on an RBMK block by a player under Engineering {@value #FORM_LEVEL}: refused, with the mark. */
    private static void gateForming(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer player)) return;
        if (!FormService.isTool(e.getItemStack())) return;
        var state = level.getBlockState(e.getPos());
        if (FormedParts.isFormed(state) || !state.is(RbmkRegistry.PARTS)) return;
        if (ExileSkills.level(player, Skill.ENGINEERING) >= FORM_LEVEL) return;
        Cue.no(player, e.getPos(), Why.UNSKILLED, new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get()));
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
    }
}
