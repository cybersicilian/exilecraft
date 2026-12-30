package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks of an empty stomach and a dusty mouth (#2421):
 * <ul>
 *   <li><b>Fasting's Grumbling</b>: when your calories run below a quarter, your stomach growls, and a townsperson
 *       within 8 blocks hands you a loaf of bread, once a day.</li>
 *   <li><b>Shivering's Pity</b>: standing where it snows, a townsperson within 8 blocks hands you a herb tea, once a
 *       day.</li>
 *   <li><b>Deep Breaths' Wet Rag</b>: a cloth in either hand (a bandage, wool, carpet, or anything named cloth, linen
 *       or rag) wards off lung sickness from dust and smoke while you hold it.</li>
 * </ul>
 */
public final class HungerPerks {
    public static final String GRUMBLING = "fasting.grumbling", WET_RAG = "deep_breaths.wet_rag", PITY = "shivering.pity";
    private static final ResourceLocation TEA = ResourceLocation.fromNamespaceAndPath("exile_core", "herb_tea");
    static final double HUNGRY = 0.25, TOWNSFOLK_REACH = 8;
    static final int CHECK_EVERY = 200, DAY = 24000;

    private HungerPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HungerPerks::onTick);
        SicknessSources.ward(Sickness.LUNG_SICKNESS, p -> ExileSkills.has(p, WET_RAG) && NicheActs.real(p)
                && (cloth(p.getMainHandItem()) || cloth(p.getOffhandItem())));
    }

    /** Whether a stack can be held to the mouth as a rag. */
    static boolean cloth(ItemStack s) {
        if (s.isEmpty()) return false;
        if (s.is(BodyInit.BANDAGE) || s.is(ItemTags.WOOL) || s.is(ItemTags.WOOL_CARPETS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return path.matches("(?:.*_)?(?:cloth|cloths|linen|rag|rags|bandage)(?:_cloth)?");
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.tickCount % CHECK_EVERY != 0) return;
        if (ExileSkills.has(p, GRUMBLING) && !RestPerks.steady(p) && !RestPerks.onWater(p) && ExileXp.of(p).calories().fraction() < HUNGRY) {
            handout(p, "grumbling", new ItemStack(Items.BREAD));
        }
        if (ExileSkills.has(p, PITY) && NightPerks.cold(p)) {
            handout(p, "pity", new ItemStack(BuiltInRegistries.ITEM.getOptional(TEA).orElse(Items.MUSHROOM_STEW)));
        }
    }

    /** A townsperson within reach gives {@code gift}, once a day per perk. */
    private static void handout(ServerPlayer p, String key, ItemStack gift) {
        if (!NicheActs.real(p)) return;
        boolean folk = !p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TOWNSFOLK_REACH),
                m -> m.isAlive() && !m.isSleeping() && m.distanceToSqr(p)<=TOWNSFOLK_REACH*TOWNSFOLK_REACH
                        && m.getType().is(Pickpocket.TOWNSFOLK) && m.hasLineOfSight(p)).isEmpty();
        if (!folk || !PerkAction.ready(p,"handout_"+key,DAY)) return;
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.6f, 0.5f);
        if (!p.getInventory().add(gift)) p.drop(gift, false);
    }
}
