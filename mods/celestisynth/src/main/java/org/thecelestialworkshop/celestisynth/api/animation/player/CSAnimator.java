package org.thecelestialworkshop.celestisynth.api.animation.player;

import org.thecelestialworkshop.celestisynth.api.item.CSWeapons;
import org.thecelestialworkshop.celestisynth.common.item.weapons.RainfallSerenityItem;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.thecelestialworkshop.celestisynth.Celestisynth;

/**
 * Each player's three animation layers live on the player, in playerAnimator's per-player data, and go when the player
 * does. Before (Exilecraft FPS pass, 2 Dec) they sat in three static maps that were never emptied, so every player the
 * client ever saw, the worlds those players stood in and the layers' lambdas stayed in memory for the whole session.
 */
public class CSAnimator {
    private static final ResourceLocation[] LAYERS = {
            Celestisynth.prefix("layer_main"), Celestisynth.prefix("layer_low"), Celestisynth.prefix("layer_mirrored")};

    /** The player's layer at {@code index} ({@link LayerManager}), or null if it has none. */
    @SuppressWarnings("unchecked")
    public static @Nullable ModifierLayer<IAnimation> layer(AbstractClientPlayer player, int index) {
        if (index < 0 || index >= LAYERS.length) {
            throw new IllegalStateException("Invalid layer index!");
        }
        return PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYERS[index]) instanceof ModifierLayer<?> layer
                ? (ModifierLayer<IAnimation>) layer : null;
    }

    public static void registerAnimationLayer(FMLClientSetupEvent event) {
        PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register(CSAnimator::registerPlayerAnimation);
    }

    public static void registerPlayerAnimation(AbstractClientPlayer player, AnimationStack stack) {
        var layer = new ModifierLayer<>();
        layer.addModifier(new AdjustmentModifier((partName) -> {
            float xRotMod = 0, yRotMod = 0, zRotMod = 0;
            float xMod = 0, yMod = 0, zMod = 0;

            if (CSWeapons.of(player.getUseItem()) instanceof RainfallSerenityItem) {
                boolean checkHand = player.getUsedItemHand() == InteractionHand.MAIN_HAND;
                float f0 = (float) Math.toRadians(player.getXRot()) * 1.75F;
                float f1 = (float) Math.toRadians(player.getXRot()) * 9F;
                float rSplit0 = rotationSplit(player.getXRot(), f0, f1);
                if (checkHand) {
                    switch (partName) {
                        case "leftArm" -> {
                            xRotMod = (float) Math.toRadians(player.getXRot()) / 6;
                            if (FirstPersonMode.isFirstPersonPass()) {
                                xMod = rSplit0;
                            }
                        }
                        case "rightArm" -> {
                            zRotMod = (float) -Math.toRadians(player.getXRot());
                            if (FirstPersonMode.isFirstPersonPass()) {
                                xMod = rSplit0;
                            }
                        }
                        case "head" -> {
                            xRotMod = (float) Math.toRadians(player.getXRot());
                        }
                        default -> {
                            return Optional.empty();
                        }
                    }
                } else {
                    switch (partName) {
                        case "rightArm" -> {
                            xRotMod = (float) -Math.toRadians(player.getXRot()) / 6;
                            if (FirstPersonMode.isFirstPersonPass()) {
                                xMod = -rSplit0;
                            }
                        }
                        case "leftArm" -> {
                            zRotMod = (float) Math.toRadians(player.getXRot());
                            if (FirstPersonMode.isFirstPersonPass()) {
                                xMod = -rSplit0;
                            }
                        }
                        case "head" -> {
                            xRotMod = (float) Math.toRadians(player.getXRot());
                        }
                        default -> {
                            return Optional.empty();
                        }
                    }
                }
            }
            if (player.isCrouching()) {
                if (partName.equals("rightArm") || partName.equals("leftArm")) {
                    yMod += 3;
                }
                if (partName.equals("head")) {
                    yMod += 3;
                }
            }
            return Optional.of(new AdjustmentModifier.PartModifier(
                    new Vec3f(xRotMod, yRotMod, zRotMod),
                    new Vec3f(xMod, yMod, zMod)
            ));
        }), 0);
        stack.addAnimLayer(6900, layer);
        var data = PlayerAnimationAccess.getPlayerAssociatedData(player);
        data.set(LAYERS[LayerManager.MAIN_LAYER], layer);

        var layerOther = new ModifierLayer<>();
        stack.addAnimLayer(1, layerOther);
        data.set(LAYERS[LayerManager.LOW_PRIORITY_LAYER], layerOther);

        var layerMirrored = new ModifierLayer<>();
        layerMirrored.addModifier(new MirrorModifier(), 0);
        layer.addModifier(new AdjustmentModifier((partName) -> {
            float xRotMod = 0, yRotMod = 0, zRotMod = 0;
            float xMod = 0, yMod = 0, zMod = 0;
            if (player.isCrouching()) {
                if (partName.equals("rightArm") || partName.equals("leftArm")) {
                    yMod -= 3;
                }
                if (partName.equals("head")) {
                    yMod -= 3;
                }
            }
            return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(xRotMod, yRotMod, zRotMod), new Vec3f(xMod, yMod, zMod)));
        }), 1);
        stack.addAnimLayer(6899, layerMirrored);
        data.set(LAYERS[LayerManager.MIRRORED_LAYER], layerMirrored);
    }

    public static float rotationSplit(float faceRotation, float faceUpValue, float faceDownValue) {
        if (faceRotation < 0) {
            return faceUpValue;
        } else if (faceRotation > 0) {
            return faceDownValue;
        } else {
            return 0;
        }
    }
}
