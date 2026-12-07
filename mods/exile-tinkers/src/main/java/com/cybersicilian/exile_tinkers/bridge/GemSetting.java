package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Apotheosis socketing at the gunsmith's vise instead of the smithing table (docs/gemcutting-and-jewelry.md, "Setting
 * and prying at the vise"; the table's socketing, withdrawal and add-socket recipes are removed by
 * {@code data/exile_tinkers/exile/recipe_rules/gem_setting.json}). It works on any item Apotheosis can socket: Tinkers
 * gear, guns, accessories and jewels. Laid on the clamped item and struck with a hammer:
 * <ul>
 *   <li>a cut gem goes into the first open socket;</li>
 *   <li>a Sigil of Socketing adds a socket, up to {@link #SIGIL_SOCKETS}; a Socketwright (#2421) strikes in one
 *       more past that cap, once per item;</li>
 *   <li>a Sigil of Withdrawal lifts every gem out whole, at any skill level, into the smith's inventory.</li>
 * </ul>
 * Prying (sneak-use with an empty hand) lifts the last gem: whole from Gemcutting {@link #WHOLE_PRY_LEVEL}, otherwise
 * it cracks into gem dust. Setting and prying train Gemcutting.
 */
public final class GemSetting implements ItemFitter {
    public static final GemSetting INSTANCE = new GemSetting();
    /** The skill setting and prying train and read (Socketwright moved to Gemcutting, #548). */
    public static final Skill GEMCUTTING = Skill.GEMCUTTING;
    /** The Gemcutting level from which a pried gem comes out whole: the skill's fixed unlock. */
    public static final int WHOLE_PRY_LEVEL = 20;
    /** Sockets a Sigil of Socketing can bring an item to: Apotheosis's own cap (its {@code sigil_add_sockets}). */
    public static final int SIGIL_SOCKETS = 2;
    /** Gemcutting's Socketwright: one socket past {@link #SIGIL_SOCKETS}. */
    public static final String SOCKETWRIGHT = "gemcutting.socketwright";
    /** Gemcutting XP for a gem pried, whole or cracked. */
    static final double XP_PER_PRY = 3.0;

    private GemSetting() {
    }

    @Override
    public boolean handles(ItemStack held) {
        return !held.isEmpty() && !LootCategory.forItem(held).isNone();
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        if (fitting.is(Apoth.Items.SIGIL_OF_SOCKETING)) {
            return SocketHelper.getSockets(held) < SIGIL_SOCKETS + 1;   // the last one only for a Socketwright (seat)
        }
        if (fitting.is(Apoth.Items.SIGIL_OF_WITHDRAWAL)) {
            return SocketHelper.getGems(held).streamValidGems().findAny().isPresent();
        }
        return cut(fitting) && SocketHelper.canSocketGemInItem(held, fitting);
    }

    /**
     * Whether a gem has been cut on the lapidary wheel, so it can be set. TODO(#683): until the wheel adds the
     * {@code exile_tinkers:cut} component, every Apotheosis gem counts as cut and rough stones don't exist yet.
     */
    static boolean cut(ItemStack gem) {
        return gem.is(Apoth.Items.GEM);
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!fits(held, fitting)) {
            return false;
        }
        if (fitting.is(Apoth.Items.SIGIL_OF_SOCKETING)) {
            if (SocketHelper.getSockets(held) >= SIGIL_SOCKETS && !ExileSkills.has(smith, SOCKETWRIGHT)) {
                return false;
            }
            SocketHelper.setSockets(held, SocketHelper.getSockets(held) + 1);
        } else if (fitting.is(Apoth.Items.SIGIL_OF_WITHDRAWAL)) {
            SocketHelper.getGems(held).streamValidGems().map(g -> g.gemStack().copy()).toList()
                    .forEach(gem -> give(smith, gem));
            SocketHelper.setGems(held, SocketedGems.EMPTY);
        } else {
            ItemStack set = SocketHelper.socketGemInItem(held, fitting);
            if (set.isEmpty()) {
                return false;
            }
            held.applyComponents(set.getComponentsPatch());
            ExileHints.fire(smith, "exile_tinkers:socket", fitting);
        }
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        List<GemInstance> gems = new ArrayList<>(SocketHelper.getGems(held).gems());
        int last = gems.size() - 1;
        while (last >= 0 && !gems.get(last).isValid()) {
            last--;
        }
        if (last < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack gem = gems.get(last).gemStack().copy();
        gems.set(last, GemInstance.EMPTY);
        SocketHelper.setGems(held, new SocketedGems(gems));
        ExileXp.award(smith, GEMCUTTING, XP_PER_PRY);
        if (whole(smith)) {
            return gem;
        }
        smith.level().playSound(null, smith.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS,
                0.8F, 1.3F);
        return new ItemStack(Apoth.Items.GEM_DUST);
    }

    @Override
    public Skill skill() {
        return GEMCUTTING;
    }

    /** Whether this smith pries gems out whole. */
    public static boolean whole(ServerPlayer smith) {
        return ExileXp.of(smith).level(GEMCUTTING) >= WHOLE_PRY_LEVEL;
    }

    private static void give(ServerPlayer smith, ItemStack stack) {
        if (!smith.getInventory().add(stack)) {
            smith.drop(stack, false);
        }
    }
}
