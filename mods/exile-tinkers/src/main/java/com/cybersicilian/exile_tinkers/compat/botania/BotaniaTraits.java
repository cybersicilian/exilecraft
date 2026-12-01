package com.cybersicilian.exile_tinkers.compat.botania;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.hook.behavior.AttributesModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ToolDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import vazkii.botania.api.mana.ManaItemHandler;
import vazkii.botania.common.handler.BotaniaSounds;
import vazkii.botania.common.item.BotaniaItems;
import vazkii.botania.common.item.equipment.tool.terrasteel.TerraBladeItem;

/**
 * Botania's three metals as Exile Tinkers materials (#766), each with the one verb its own cut gear had (gear rule):
 * manasteel's wear is paid from the mana you carry, a full terrasteel swing sends the Terra Blade's beam on, and
 * elementium lets Botania's pixies spring out when you're hurt. Only this package names Botania; it is registered
 * only when Botania is loaded, as are the materials ({@code neoforge:mod_loaded}).
 */
public final class BotaniaTraits {
    public static final ModifierId MANABORNE = new ModifierId(ExileTinkers.id("manaborne"));
    public static final ModifierId TERRA_BEAM = new ModifierId(ExileTinkers.id("terra_beam"));
    public static final ModifierId PIXIE_KIN = new ModifierId(ExileTinkers.id("pixie_kin"));
    /** Botania's own rates: a manasteel tool's prevented point of wear, and one Terra Blade beam. */
    static final int MANA_PER_DAMAGE = 60;
    static final int MANA_PER_BEAM = 100;
    /** Held in the main hand: about one of Botania's elementium armour pieces. */
    static final double PIXIE_CHANCE = 0.15;
    private static final ResourceLocation PIXIE_ATTRIBUTE = ResourceLocation.fromNamespaceAndPath("botania", "pixie_spawn_chance");

    private BotaniaTraits() {
    }

    public static void register(ModifierManager.ModifierRegistrationEvent event) {
        event.registerStatic(MANABORNE, new Manaborne());
        event.registerStatic(TERRA_BEAM, new TerraBeam());
        event.registerStatic(PIXIE_KIN, new PixieKin());
    }

    /** Manasteel: each point of wear is paid from the body's Resonance bar (Botania's mana items read it, #383), while it lasts. */
    static final class Manaborne extends NoLevelsModifier implements ToolDamageModifierHook {
        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.TOOL_DAMAGE);
        }

        @Override
        public int onDamageTool(IToolStackView tool, ModifierEntry modifier, int amount, @Nullable LivingEntity holder) {
            return amount;
        }

        @Override
        public int onDamageTool(IToolStackView tool, ModifierEntry modifier, int amount, @Nullable LivingEntity holder,
                @Nullable ItemStack stack) {
            if (!(holder instanceof Player player) || stack == null) {
                return amount;
            }
            while (amount > 0 && ManaItemHandler.instance().requestManaExactForTool(stack, player, MANA_PER_DAMAGE, true)) {
                amount--;
            }
            return amount;
        }
    }

    /** Terrasteel: a fully charged hit sends the Terra Blade's mana beam on along your line of sight. */
    static final class TerraBeam extends NoLevelsModifier implements MeleeHitModifierHook {
        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
        }

        @Override
        public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
            Player player = context.getPlayerAttacker();
            if (player == null || player.level().isClientSide || !context.isFullyCharged()
                    || !ManaItemHandler.instance().requestManaExactForTool(player.getItemInHand(context.getHand()), player, MANA_PER_BEAM, true)) {
                return;
            }
            player.level().addFreshEntity(TerraBladeItem.getBurst(player, new ItemStack(BotaniaItems.TERRA_BLADE)));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), BotaniaSounds.TERRABLADE, SoundSource.PLAYERS, 1F, 1F);
        }
    }

    /** Elementium: held, it raises Botania's pixie chance, so a pixie may spring out and strike whoever hurts you. */
    static final class PixieKin extends NoLevelsModifier implements AttributesModifierHook {
        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.ATTRIBUTES);
        }

        @Override
        public void addAttributes(IToolStackView tool, ModifierEntry modifier, EquipmentSlot slot,
                BiConsumer<Attribute, AttributeModifier> consumer) {
            Attribute chance = BuiltInRegistries.ATTRIBUTE.get(PIXIE_ATTRIBUTE);
            if (slot == EquipmentSlot.MAINHAND && chance != null) {
                consumer.accept(chance, new AttributeModifier(PIXIE_KIN, PIXIE_CHANCE, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }
}
