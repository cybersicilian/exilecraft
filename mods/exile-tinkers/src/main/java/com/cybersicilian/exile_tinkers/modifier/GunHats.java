package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * Iron's cowboy hat and tricorne, cut under the gear rule, come back as verbs on Tinkers armour (#494). Both traits are
 * data with no modules ({@code tinkering/modifiers/bandolier.json}, {@code opening_shot.json}); their recipes are in
 * {@code recipe/modifiers/}. Each works on any gun with an adapter ({@code gunsmith/GunAdapter}), so Iron's and NTGL
 * alike:
 * <ul>
 *   <li><b>Bandolier</b> (the cowboy hat): a kill with a gunshot refills the gun in hand at once, free, as Iron's hat
 *       did, then rests {@value #BANDOLIER_REST} ticks. The rest shows as the cooldown sweep on the lined armour piece,
 *       and the refill clicks home with a crossbow's loading sound.</li>
 *   <li><b>Opening Shot</b> (the tricorne): the first shot after a pause ({@link GunForm.When#PATIENT}) hits
 *       {@value #OPENING_SHOT_DAMAGE}x as hard. It joins the gun's form effects per shot ({@code ShotMemory.effects}).</li>
 * </ul>
 */
public final class GunHats {
    public static final ModifierId BANDOLIER = new ModifierId(ExileTinkers.id("bandolier"));
    public static final ModifierId OPENING_SHOT = new ModifierId(ExileTinkers.id("opening_shot"));
    static final int BANDOLIER_REST = 100;
    static final double OPENING_SHOT_DAMAGE = 1.25;
    private static final List<GunForm.Effect> OPENING = List.of(
            new GunForm.Effect(GunForm.When.PATIENT, GunForm.Stat.DAMAGE, GunForm.Op.MULTIPLY, OPENING_SHOT_DAMAGE));

    private GunHats() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GunHats::onKill);
    }

    /** The shot effects the shooter's armour adds to every gun (empty for most). */
    public static List<GunForm.Effect> worn(LivingEntity shooter) {
        return piece(shooter, OPENING_SHOT).isEmpty() ? List.of() : OPENING;
    }

    static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof LivingEntity killer) || killer.level().isClientSide()
                || e.getSource().getDirectEntity() == killer) {
            return;   // only a round fired by the killer
        }
        ItemStack lined = piece(killer, BANDOLIER);
        if (lined.isEmpty() || killer instanceof Player p && p.getCooldowns().isOnCooldown(lined.getItem())) {
            return;
        }
        ItemStack gun = killer.getMainHandItem();
        boolean filled = Gunsmith.adapter(gun).map(a -> a.refill(killer, gun)).orElse(false);
        if (!filled) {
            return;
        }
        killer.level().playSound(null, killer.getX(), killer.getY(), killer.getZ(), SoundEvents.CROSSBOW_LOADING_END,
                SoundSource.PLAYERS, 1F, 1.2F);
        if (killer instanceof Player p) {
            p.getCooldowns().addCooldown(lined.getItem(), BANDOLIER_REST);
        }
    }

    /** The first worn armour piece with this trait, or empty. */
    private static ItemStack piece(LivingEntity who, ModifierId trait) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = who.getItemBySlot(slot);
            if (slot.isArmor() && s.getItem() instanceof IModifiable && ModifierUtil.getModifierLevel(s, trait) > 0) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }
}
