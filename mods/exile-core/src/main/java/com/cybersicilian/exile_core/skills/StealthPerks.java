package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceGateBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks for passing unnoticed (#2421): Rustling's Quiet Gate (a pen gate you open or shut makes no sound), Disguise's
 * In Character (crouch in a mob’s head to call and locate its kind) and Running Away's Play Dead (lie still on the ground
 * and the animals and undead after you lose interest).
 */
public final class StealthPerks {
    public static final String QUIET_GATE = "rustling.quiet_gate", IN_CHARACTER = "disguise.in_character",
            PLAY_DEAD = "running_away.play_dead";
    /** Play Dead: how often it is read, and how far the hunters who give up may be. */
    static final int PLAY_DEAD_EVERY = 20;
    static final double PLAY_DEAD_REACH = 24, STILL = 1.0E-3;
    /** In Character: the sound each worn head makes. */
    static final Map<Item, SoundEvent> HEAD_SOUNDS = Map.of(
            Items.ZOMBIE_HEAD, SoundEvents.ZOMBIE_AMBIENT, Items.SKELETON_SKULL, SoundEvents.SKELETON_AMBIENT,
            Items.WITHER_SKELETON_SKULL, SoundEvents.WITHER_SKELETON_AMBIENT, Items.CREEPER_HEAD, SoundEvents.CREEPER_PRIMED,
            Items.PIGLIN_HEAD, SoundEvents.PIGLIN_AMBIENT, Items.DRAGON_HEAD, SoundEvents.ENDER_DRAGON_GROWL);

    /** The gate a quiet player just worked, and the tick: its sound in that tick is not played. */
    private record Hush(Level level, BlockPos pos, long tick) {}
    private static Hush hush;
    /** Players wearing a mob head, and whether they crouched last tick (to sound once per crouch). */
    private static final Map<Player, Boolean> CROUCHED = new WeakHashMap<>();

    private StealthPerks() {}

    public static void init() {
        com.cybersicilian.exile_core.character.CharacterVerbs.sight(Disguises::answers);
        NeoForge.EVENT_BUS.addListener(StealthPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(StealthPerks::onSound);
        ServerPerkTicks.add(StealthPerks::onTick);
    }

    /** Quiet Gate: marks the gate before vanilla opens it and plays its creak. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof FenceGateBlock)
                || !ExileSkills.has(p, QUIET_GATE)) return;
        hush = new Hush(e.getLevel(), e.getPos().immutable(), e.getLevel().getGameTime());
    }

    private static void onSound(PlayLevelSoundEvent.AtPosition e) {
        Hush h = hush;
        if (h == null || e.getLevel() != h.level() || e.getLevel().getGameTime() != h.tick()) return;
        if (BlockPos.containing(e.getPosition()).equals(h.pos())) e.setCanceled(true);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SoundEvent voice = HEAD_SOUNDS.get(p.getItemBySlot(EquipmentSlot.HEAD).getItem());
        if (voice == null) {
            CROUCHED.remove(p);
        } else {
            boolean crouching = p.isCrouching();
            Boolean before = CROUCHED.put(p, crouching);
            if (crouching && !Boolean.TRUE.equals(before) && NicheActs.real(p) && ExileSkills.has(p, IN_CHARACTER)
                    && PerkAction.ready(p,"disguiseCall",120)) {
                PerkAction.state(p).putString("echoHead",PerkAction.name(p.getItemBySlot(EquipmentSlot.HEAD)));
                PerkAction.start(p,"disguiseEcho",60);
                p.level().playSound(null, p.blockPosition(), voice, SoundSource.HOSTILE, 1.0F, 0.9F + 0.2F * p.getRandom().nextFloat());
            }
        }
        if (p.tickCount % PLAY_DEAD_EVERY == 0 && p.getPose() == Pose.SWIMMING && !p.isInWater() && p.onGround()
                && p.getDeltaMovement().horizontalDistanceSqr() < STILL && ExileSkills.has(p, PLAY_DEAD)) {
            playDead(p);
        }
    }

    /** Play Dead: every animal or undead hunting the player forgets them. */
    private static void playDead(ServerPlayer p) {
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PLAY_DEAD_REACH),
                m -> m.getTarget() == p && (m instanceof Animal || m.getType().is(EntityTypeTags.UNDEAD)))) {
            mob.setTarget(null);
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }
}
