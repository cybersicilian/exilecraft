package org.thecelestialworkshop.celestisynth.client.events;

import org.thecelestialworkshop.celestisynth.api.item.CSWeapons;
import org.thecelestialworkshop.celestisynth.api.item.CSWeapon;
import org.thecelestialworkshop.celestisynth.api.mixin.PlayerMixinSupport;
import org.thecelestialworkshop.celestisynth.client.renderers.entity.layer.FrostboundGeoLayer;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.CSGuiRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.tooltips.CSTooltipRenderer;
import org.thecelestialworkshop.celestisynth.common.attack.aquaflora.AquafloraSlashFrenzyAttack;
import org.thecelestialworkshop.celestisynth.common.capabilities.CSEntityCapabilityProvider;
import org.thecelestialworkshop.celestisynth.common.item.weapons.AquafloraItem;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.bus.api.SubscribeEvent;
import org.thecelestialworkshop.celestisynth.util.StackTags;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.event.GeoRenderEvent;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class CSClientMiscEvents {

    @SubscribeEvent
    public static void onGeoEntityRender(GeoRenderEvent.Entity.CompileRenderLayers event) {
        GeoEntityRenderer<?> renderer = event.getRenderer();
        addFrostboundLayer(event, renderer);
    }

    private static <E extends Entity & GeoAnimatable> void addFrostboundLayer(GeoRenderEvent.Entity.CompileRenderLayers event, GeoEntityRenderer<E> renderer) {
        event.addLayer(new FrostboundGeoLayer<>(renderer));
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Opening event) {
        if (Minecraft.getInstance().player != null) {
            ItemStack itemR = Minecraft.getInstance().player.getMainHandItem();
            ItemStack itemL = Minecraft.getInstance().player.getOffhandItem();

            if (CSWeapons.of(itemR) instanceof CSWeapon) {
                if (StackTags.readElement(itemR, CSWeapon.CS_CONTROLLER_TAG_ELEMENT).getBoolean(CSWeapon.ANIMATION_BEGUN_KEY)) {
                    event.setCanceled(true);
                }
            }
            if (CSWeapons.of(itemL) instanceof CSWeapon) {
                if (StackTags.readElement(itemL, CSWeapon.CS_CONTROLLER_TAG_ELEMENT).getBoolean(CSWeapon.ANIMATION_BEGUN_KEY)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingRender(RenderLivingEvent.Pre<?, ?> event) {
        CSEntityCapabilityProvider.get(event.getEntity()).ifPresent(data -> {
            if (data.getTrueInvisibility() > 0) {
                event.setCanceled(true);
            }
        });
    }

    @SubscribeEvent
    public static void onTooltipColor(RenderTooltipEvent.Color event) {
        CSTooltipRenderer.manageTooltipColors(event);
    }

    @SubscribeEvent
    public static void onRenderGuiPre(RenderGuiEvent.Pre event) {
        new CSGuiRenderer(event).renderGuiAdditionsPre();
    }

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        new CSGuiRenderer(event).renderGuiAdditionsPost();
    }

    // Credits to BobMowzie for camera math
    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;

        if (player == null) return;

        PlayerMixinSupport supportedPlayer = (PlayerMixinSupport) player;

        if (!mc.options.getCameraType().isFirstPerson()) {
            checkAndSetAngle(event, player.getOffhandItem());
            checkAndSetAngle(event, player.getMainHandItem());
        }

        float delta = (float) event.getPartialTick();
        float ticksExistedDelta = player.tickCount + delta;
        float intensity = supportedPlayer.getScreenShakeIntensity();
        float duration = supportedPlayer.getScreenShakeDuration();

        if (duration > 0 && !Minecraft.getInstance().isPaused() && mc.level.isClientSide()) {
            event.setPitch((float) (event.getPitch() + intensity * Math.cos(ticksExistedDelta * 3 + 2) * 25));
            event.setYaw((float) (event.getYaw() + intensity * Math.cos(ticksExistedDelta * 5 + 1) * 25));
            event.setRoll((float) (event.getRoll() + intensity * Math.cos(ticksExistedDelta * 4) * 25));
        }
    }

    @SubscribeEvent
    public static void onCameraZoom(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson()) {
            checkAndSetFOV(event, mc.player.getOffhandItem());
            checkAndSetFOV(event, mc.player.getMainHandItem());
        }
    }

    @SubscribeEvent
    public static void onToolTipComponent(RenderTooltipEvent.GatherComponents event) {
        CSTooltipRenderer.manageCelestialTooltips(event);
    }

    private static void checkAndSetAngle(ViewportEvent.ComputeCameraAngles event, ItemStack itemStack) {
        if (CSWeapons.of(itemStack) instanceof AquafloraItem) {
            CompoundTag tagElement = StackTags.readElement(itemStack, CSWeapon.CS_CONTROLLER_TAG_ELEMENT);
            if (tagElement.getBoolean(CSWeapon.ANIMATION_BEGUN_KEY) && tagElement.getBoolean(AquafloraSlashFrenzyAttack.ATTACK_ONGOING)) event.setPitch(90);
        }
    }

    private static void checkAndSetFOV(ViewportEvent.ComputeFov event, ItemStack itemStack) {
        CompoundTag tagElement = StackTags.readElement(itemStack, CSWeapon.CS_CONTROLLER_TAG_ELEMENT);
        if (!tagElement.isEmpty() && CSWeapons.of(itemStack) instanceof AquafloraItem aq) {
            //if (tagElement.getBoolean(CSWeapon.ANIMATION_BEGUN_KEY) && tagElement.getBoolean(AquafloraSlashFrenzyAttack.ATTACK_ONGOING)) event.setFOV(140);
        }
    }
}
