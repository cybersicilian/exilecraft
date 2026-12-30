package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Small perks on everyday things (#2421):
 * <ul>
 *   <li><b>Salvage's Jury Rig</b>: a tool that would break holds together on its last point, once; mend it past nine
 *       tenths worn and it can be rigged again ({@code PassiveWork.wear}).</li>
 *   <li><b>Gardening's Cutting</b>: use shears on a flower to take a cutting (the flower itself) and leave the plant
 *       standing.</li>
 *   <li><b>Shivering's Brain Freeze</b>: a cold drink (iced, chilled, frozen) clears nausea and drunkenness.</li>
 *   <li><b>Insomnia's Coffee Run</b>: a coffee wipes out a night's tiredness at once (the sleepless count phantoms and
 *       the night's perks read).</li>
 * </ul>
 */
public final class OddmentPerks {
    public static final String JURY_RIG = "salvage.jury_rig", CUTTING = "gardening.cutting", BRAIN_FREEZE = "shivering.brain_freeze",
            COFFEE_RUN = "insomnia.coffee_run";
    static final int CUTTING_EVERY = 10;
    static final double MENDED = 0.9;
    private static final String RIGGED = "exile_jury_rigged";

    private OddmentPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddmentPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(OddmentPerks::onDrink);
    }

    /** Jury Rig: the wear a use costs {@code stack}, held back from its last point the first time. */
    public static int juryRig(ServerPlayer p, ItemStack stack, int amount) {
        if (amount <= 0 || !stack.isDamageableItem()) return amount;
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        boolean rigged = data.contains(RIGGED);
        if (stack.getDamageValue() + amount < stack.getMaxDamage()) {
            if (rigged && stack.getDamageValue() < stack.getMaxDamage() * MENDED) CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.remove(RIGGED));
            return amount;
        }
        if (rigged || !ExileSkills.has(p, JURY_RIG)) return amount;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean(RIGGED, true));
        p.level().playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.3F);
        return Math.max(0, stack.getMaxDamage() - 1 - stack.getDamageValue());
    }

    /** Cutting. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getItemStack().is(Tags.Items.TOOLS_SHEAR)) return;
        BlockState s = e.getLevel().getBlockState(e.getPos());
        if (!s.is(BlockTags.SMALL_FLOWERS) || !ExileSkills.has(p, CUTTING) || !NicheActs.real(p) || !NicheActs.rationed(p, "cutting", CUTTING_EVERY)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        Block.popResource(e.getLevel(), e.getPos(), new ItemStack(s.getBlock().asItem()));
        e.getItemStack().hurtAndBreak(1, p, e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        e.getLevel().playSound(null, e.getPos(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    private static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }

    /** Brain Freeze and Coffee Run. */
    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getItem().getUseAnimation() != UseAnim.DRINK || !NicheActs.real(p)) return;
        String path = path(e.getItem());
        if (path.contains("coffee") || path.contains("espresso") || path.contains("latte")) {
            if (ExileSkills.has(p, COFFEE_RUN)) {
                com.cybersicilian.exile_core.house.Sleep.slept(p);
                p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            }
        }
        if ((path.contains("iced") || path.contains("chilled") || path.contains("frozen") || path.contains("cold")) && ExileSkills.has(p, BRAIN_FREEZE)) {
            List<Holder<MobEffect>> clear = new ArrayList<>();
            for (MobEffectInstance fx : p.getActiveEffects()) {
                String id = fx.getEffect().unwrapKey().map(k -> k.location().getPath()).orElse("");
                if (fx.getEffect().is(MobEffects.CONFUSION) || id.contains("drunk") || id.contains("tipsy")) clear.add(fx.getEffect());
            }
            for (Holder<MobEffect> fx : clear) p.removeEffect(fx);
        }
    }
}
