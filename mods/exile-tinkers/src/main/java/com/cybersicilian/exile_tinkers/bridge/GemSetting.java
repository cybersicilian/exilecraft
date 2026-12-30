package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_tinkers.lapidary.GemCut;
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
import com.cybersicilian.exile_core.skills.GemSockets;
import com.cybersicilian.exile_core.skills.GemcuttingPerks;
import com.cybersicilian.exile_tinkers.lapidary.Lapidary;
import net.minecraft.network.chat.Component;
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
 *   <li>a cut gem goes into the first open socket; with every socket full, a Swap Setting holder ("One-step swap",
 *       #2421) sets it in place of the last gem, which comes out whole into their inventory;</li>
 *   <li>a Sigil of Socketing adds a socket, up to {@link #SIGIL_SOCKETS}; a Socketwright (#2421) strikes in one
 *       more past that cap, once per item;</li>
 *   <li>a Sigil of Withdrawal lifts every gem out whole, at any skill level, into the smith's inventory.</li>
 * </ul>
 * Prying (sneak-use with an empty hand) lifts the last gem: whole from Gemcutting {@link #WHOLE_PRY_LEVEL}, otherwise
 * it cracks into gem dust. Setting and prying train Gemcutting.
 */
public final class GemSetting implements ItemFitter, GemSockets {
    public static final GemSetting INSTANCE = new GemSetting();
    /** The skill setting and prying train and read (Socketwright moved to Gemcutting, #548). */
    public static final Skill GEMCUTTING = Skill.GEMCUTTING;
    /** The Gemcutting level from which a pried gem comes out whole: the skill's fixed unlock. */
    public static final int WHOLE_PRY_LEVEL = 20;
    /** Sockets a Sigil of Socketing can bring an item to: Apotheosis's own cap (its {@code sigil_add_sockets}). */
    public static final int SIGIL_SOCKETS = 2;
    /** Gemcutting's Socketwright: one socket past {@link #SIGIL_SOCKETS}. */
    public static final String SOCKETWRIGHT = "gemcutting.socketwright";
    /** Gemcutting's Swap Setting: a gem struck onto a full item takes the last gem's place, the old one out whole. */
    public static final String SWAP_SETTING = "gemcutting.swap_setting";
    /** Gemcutting XP for a gem pried, whole or cracked. */
    static final double XP_PER_PRY = 3.0;

    private GemSetting() {
        GemcuttingPerks.sockets(this);
    }

    @Override
    public boolean cutStone(ItemStack gem) { return cut(gem); }

    @Override
    public ItemStack smaller(ItemStack gem) {
        if (!Lapidary.isRough(gem)) return ItemStack.EMPTY;
        var purity = Lapidary.purity(gem).orElse(null);
        if (purity == null || purity.lower() == purity) return ItemStack.EMPTY;
        var half = Lapidary.atPurity(gem.copyWithCount(1), purity.lower());
        var view = GemInstance.unsocketed(half);
        return view.isValidUnsocketed() && Lapidary.purity(half).orElse(null) == purity.lower() ? half : ItemStack.EMPTY;
    }

    @Override
    public Component preview(ServerPlayer wearer, ItemStack gear, ItemStack gem) {
        if (!handles(gear) || !cut(gem) || !fits(gear, gem)) return Component.literal("No compatible socket");
        boolean swap = !SocketHelper.canSocketGemInItem(gear, gem);
        if (swap && !ExileSkills.has(wearer, SWAP_SETTING)) return Component.literal("All sockets full");
        var copy = SocketHelper.socketGemInItem(swap ? withoutLast(gear) : gear.copy(), gem.copyWithCount(1));
        if (copy.isEmpty()) return Component.literal("No compatible socket");
        var context = net.neoforged.neoforge.common.util.AttributeTooltipContext.of(wearer,
                net.minecraft.world.item.Item.TooltipContext.of(wearer.level()), net.minecraft.world.item.TooltipFlag.NORMAL);
        for (var entry : SocketHelper.getGems(copy).gems()) {
            if (entry.isValid() && ItemStack.isSameItemSameComponents(entry.gemStack(), gem))
                return Component.literal(swap ? "Replace last · " : "Set · ").append(entry.getSocketBonusTooltip(context))
                        .append(GemcuttingPerks.facetDescription(gem));
        }
        return Component.literal("No compatible socket");
    }

    @Override
    public String recut(ItemStack gear) {
        if (gear.isEmpty() || SocketHelper.getSockets(gear) == 0 || Hollowing.isSealed(gear)) return "";
        int last = lastGem(gear);
        if (last < 0) return "";
        var gems = new ArrayList<>(SocketHelper.getGems(gear).gems());
        var stone = gems.get(last).gemStack().copy();
        String facet = GemcuttingPerks.cycleFacet(stone);
        var recut = GemInstance.socketed(gear, stone, last);
        if (!recut.isValid()) return "";
        gems.set(last, recut);
        SocketHelper.setGems(gear, new SocketedGems(gems));
        com.cybersicilian.exile_tinkers.jewel.GemStaves.refresh(gear);
        return facet;
    }

    @Override
    public List<ItemStack> worn(ServerPlayer wearer) {
        List<ItemStack> result = new ArrayList<>();
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) collect(wearer.getItemBySlot(slot), result);
        for (var item : com.cybersicilian.exile_core.accessory.AccessoryPool.worn(wearer)) collect(item, result);
        return result;
    }

    private static void collect(ItemStack item, List<ItemStack> out) {
        if (item.isEmpty() || SocketHelper.getSockets(item) == 0
                || com.cybersicilian.exile_core.combat.Wielding.effectsOff(item)) return;
        SocketHelper.getGems(item).streamValidGems().forEach(gem -> out.add(gem.gemStack()));
    }

    @Override
    public List<ItemStack> withdraw(ItemStack gear) {
        if (gear.isEmpty() || SocketHelper.getSockets(gear) == 0) return List.of();
        var gems = new ArrayList<>(SocketHelper.getGems(gear).gems());
        List<ItemStack> out = new ArrayList<>();
        for (int i=0; i<gems.size(); i++) {
            if (!gems.get(i).isValid()) continue;
            out.add(gems.get(i).gemStack().copy());
            gems.set(i, GemInstance.EMPTY);
        }
        if (!out.isEmpty()) {
            SocketHelper.setGems(gear, new SocketedGems(gems));
            com.cybersicilian.exile_tinkers.jewel.GemStaves.refresh(gear);
        }
        return out;
    }

    @Override
    public boolean handles(ItemStack held) {
        return !held.isEmpty() && !LootCategory.forItem(held).isNone();
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        if (Hollowing.isSealed(held)) {
            return false;
        }
        if (fitting.is(Apoth.Items.SIGIL_OF_SOCKETING)) {
            return !Hollowing.isHollowed(held) && SocketHelper.getSockets(held) < SIGIL_SOCKETS + 1;   // the last one only for a Socketwright (seat)
        }
        if (fitting.is(Apoth.Items.SIGIL_OF_WITHDRAWAL)) {
            return !Hollowing.isHollowed(held) && SocketHelper.getGems(held).streamValidGems().findAny().isPresent();
        }
        return cut(fitting) && (SocketHelper.canSocketGemInItem(held, fitting) || swappable(held, fitting));   // swap: seat
    }

    /** Whether, every socket being full, the gem could take the last gem's place (Swap Setting). */
    static boolean swappable(ItemStack held, ItemStack gem) {
        return !SocketHelper.hasEmptySockets(held) && lastGem(held) >= 0
                && SocketHelper.canSocketGemInItem(withoutLast(held), gem);
    }

    /** The index of the last gem set in the item, or -1 when it has none. */
    private static int lastGem(ItemStack held) {
        List<GemInstance> gems = SocketHelper.getGems(held).gems();
        int last = gems.size() - 1;
        while (last >= 0 && !gems.get(last).isValid()) {
            last--;
        }
        return last;
    }

    /** A copy of the item with its last gem's socket emptied. */
    private static ItemStack withoutLast(ItemStack held) {
        ItemStack copy = held.copy();
        List<GemInstance> gems = new ArrayList<>(SocketHelper.getGems(copy).gems());
        gems.set(lastGem(held), GemInstance.EMPTY);
        SocketHelper.setGems(copy, new SocketedGems(gems));
        return copy;
    }

    /**
     * Whether a gem has been cut on the lapidary wheel, so it can be set (#683): it carries
     * {@code exile_tinkers:cut} ({@link GemCut}). A gem without it is a rough stone, and no socket takes one.
     */
    public static boolean cut(ItemStack gem) {
        return gem.is(Apoth.Items.GEM) && GemCut.is(gem);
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
            boolean swap = !SocketHelper.canSocketGemInItem(held, fitting);
            if (swap && !ExileSkills.has(smith, SWAP_SETTING)) {
                return false;
            }
            ItemStack old = swap ? SocketHelper.getGems(held).gems().get(lastGem(held)).gemStack().copy() : ItemStack.EMPTY;
            ItemStack set = SocketHelper.socketGemInItem(swap ? withoutLast(held) : held, fitting);
            if (set.isEmpty()) {
                return false;
            }
            held.applyComponents(set.getComponentsPatch());
            if (swap) {
                give(smith, old);
            }
            ExileHints.fire(smith, "exile_tinkers:socket", fitting);
        }
        com.cybersicilian.exile_tinkers.jewel.GemStaves.refresh(held);   // a staff's bolt follows its gem (#1515)
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        List<GemInstance> gems = new ArrayList<>(SocketHelper.getGems(held).gems());
        int last = lastGem(held);
        if (last < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack gem = gems.get(last).gemStack().copy();
        gems.set(last, GemInstance.EMPTY);
        SocketHelper.setGems(held, new SocketedGems(gems));
        com.cybersicilian.exile_tinkers.jewel.GemStaves.refresh(held);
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

    /** Whether prying {@code held} now would crack a gem to dust: it has one, and the smith is below {@link #WHOLE_PRY_LEVEL}. */
    public static boolean wouldCrack(ItemStack held, ServerPlayer smith) {
        return INSTANCE.handles(held) && lastGem(held) >= 0 && !whole(smith);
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
