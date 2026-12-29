package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The shared action keys and sneak-use commands for assembled artillery. */
public final class FightWaveTwoPerks {
    // Siegecraft (6 -> 100%)
    public static final String RANGING_SHOT = "siegecraft.ranging_shot",
            CREW_CALL = "siegecraft.crew_call",
            CLEAR_SQUIB = "siegecraft.clear_squib",
            BROADSIDE = "siegecraft.broadside",
            PATCH = "siegecraft.patch",
            KILLZONE = "siegecraft.killzone";

    // Performance (7 -> 100%)
    public static final String SHATTER_NOTE = "performance.shatter_note",
            MEDLEY = "performance.medley",
            HARMONY = "performance.harmony",
            DUET = "performance.duet",
            CALL_AND_RESPONSE = "performance.call_and_response",
            TOWNSONG = "performance.townsong",
            GRAND_CHORUS = "performance.grand_chorus";

    // Summoning (8 -> 100%)
    public static final String ORCHESTRA = "summoning.orchestra",
            CUSTOM_CHASSIS = "summoning.custom_chassis",
            FAMILIAR = "summoning.familiar",
            PACK_UP = "summoning.pack_up",
            TRIPLINE = "summoning.tripline",
            RELAY = "summoning.relay",
            CARRIED_POST = "summoning.carried_post",
            STANDING_GUARD = "summoning.standing_guard";

    static final String CHASSIS_KEY = "exile_chassis", FAMILIAR_KEY = "exile_familiar_owner",
            CARRIED_POST_KEY = "exile_carried_post", STANDING_GUARD_KEY = "exile_standing_guard",
            PACKED_SENTRY_KEY = "exile_packed_sentry";

    private FightWaveTwoPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FightWaveTwoPerks::onBlockUse);
        Ensemble.init();
    }

    public static boolean isInstrument(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.GOAT_HORN) || stack.is(Items.NOTE_BLOCK)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("lute") || path.contains("flute") || path.contains("drum")
                || path.contains("horn") || path.contains("harp") || path.contains("lyre")
                || path.contains("fiddle") || path.contains("instrument");
    }

    public static boolean isCannonOrSentry(BlockState s) {
        if (s.is(Blocks.DISPENSER)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("createbigcannons") || path.contains("cannon") || path.contains("turret") || path.contains("sentry") || path.contains("ballista");
    }

    /** Custom Chassis: maps a fitted head part item to its construct role ("scout", "brawler", or "carrier"). */
    public static String chassisRoleFor(ItemStack part) {
        if (part.is(Items.SPYGLASS)) return "scout";
        if (part.is(ItemTags.AXES) || part.is(ItemTags.SWORDS)) return "brawler";
        if (part.is(Items.CHEST) || part.is(Items.BARREL)) return "carrier";
        return "";
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Siegecraft Killzone: sneak-use spyglass or banner on ground to mark turret killzone
        if ((held.is(Items.SPYGLASS) || held.is(ItemTags.BANNERS)) && ExileSkills.has(p, KILLZONE) && SentryOrders.zone(p,pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Cue.mark(p, pos);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 1.3F);
            ExileXp.awardFirst(p, Skill.named("siegecraft"), 4.0, "killzone");
            return;
        }

        if (isCannonOrSentry(state) && Artillery.operate(p,pos,held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
