package net.saksolm.monsterexpansion.sounds;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
   public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "monsterexpansion");
   public static final RegistryObject<SoundEvent> GENERIC_LARGE_STOMP = SOUND_EVENTS.register(
      "generic_large_stomp", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_large_stomp"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_PART_BREAK = SOUND_EVENTS.register(
      "generic_part_break", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_part_break"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_LARGE_WHOOSH = SOUND_EVENTS.register(
      "generic_large_whoosh", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_large_whoosh"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_SHORT_WHOOSH = SOUND_EVENTS.register(
      "generic_short_whoosh", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_short_whoosh"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_DRAG = SOUND_EVENTS.register(
      "generic_drag", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_drag"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_SHORT_DRAG = SOUND_EVENTS.register(
      "generic_short_drag", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_short_drag"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_TINY_DRAG = SOUND_EVENTS.register(
      "generic_tiny_drag", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_tiny_drag"))
   );
   public static final RegistryObject<SoundEvent> GENERIC_LARGE_EXPLOSION = SOUND_EVENTS.register(
      "generic_large_explosion", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "generic_large_explosion"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_BITE = SOUND_EVENTS.register(
      "skrythe_air_bite", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_bite"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_KICK = SOUND_EVENTS.register(
      "skrythe_air_kick", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_kick"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_TAILSWIPE = SOUND_EVENTS.register(
      "skrythe_air_tailswipe", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_tailswipe"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_FRONT_BITE = SOUND_EVENTS.register(
      "skrythe_front_bite", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_front_bite"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_ENRAGED_FRONT_BITE = SOUND_EVENTS.register(
      "skrythe_enraged_front_bite", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_enraged_front_bite"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_LEFT_KICK = SOUND_EVENTS.register(
      "skrythe_left_kick", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_left_kick"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_RIGHT_BITE = SOUND_EVENTS.register(
      "skrythe_right_bite", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_right_bite"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_LEG_STOMP = SOUND_EVENTS.register(
      "skrythe_leg_stomp", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_leg_stomp"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_TAILSWIPE = SOUND_EVENTS.register(
      "skrythe_tailswipe", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_tailswipe"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_RUSH = SOUND_EVENTS.register(
      "skrythe_rush", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_rush"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_ENRAGED_RUSH_RERUSH = SOUND_EVENTS.register(
      "skrythe_enraged_rush_rerush", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_enraged_rush_rerush"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_ENRAGED_RUSH_SLIDE = SOUND_EVENTS.register(
      "skrythe_enraged_rush_slide", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_enraged_rush_slide"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_ORB = SOUND_EVENTS.register(
      "skrythe_air_orb", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_orb"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_ENRAGED_AIR_ORB = SOUND_EVENTS.register(
      "skrythe_enraged_air_orb", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_enraged_air_orb"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_ROAR = SOUND_EVENTS.register(
      "skrythe_roar", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_roar"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_ROAR_ENRAGE = SOUND_EVENTS.register(
      "skrythe_roar_enrage", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_roar_enrage"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AERIAL_ASSAULT_RISE = SOUND_EVENTS.register(
      "skrythe_aerial_assault_rise", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_aerial_assault_rise"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AERIAL_ASSAULT_CRASH = SOUND_EVENTS.register(
      "skrythe_aerial_assault_crash", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_aerial_assault_crash"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_SEISMIC_ROAR = SOUND_EVENTS.register(
      "skrythe_seismic_roar", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_seismic_roar"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_GROUND_STAGGER = SOUND_EVENTS.register(
      "skrythe_ground_stagger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_ground_stagger"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_STAGGER = SOUND_EVENTS.register(
      "skrythe_air_stagger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_stagger"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_GROUND_TOPPLE = SOUND_EVENTS.register(
      "skrythe_ground_topple", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_ground_topple"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_TOPPLE = SOUND_EVENTS.register(
      "skrythe_air_topple", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_topple"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_STRUGGLE = SOUND_EVENTS.register(
      "skrythe_struggle", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_struggle"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_TAIL_CUT = SOUND_EVENTS.register(
      "skrythe_tail_cut", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_tail_cut"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_TAIL_CUT_RECOVER = SOUND_EVENTS.register(
      "skrythe_tail_cut_recover", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_tail_cut_recover"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_AIR_CLAW = SOUND_EVENTS.register(
      "skrythe_air_claw", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_air_claw"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_WING_BREAK = SOUND_EVENTS.register(
      "skrythe_wing_break", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_wing_break"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_TAIL_SLAM = SOUND_EVENTS.register(
      "skrythe_tail_slam", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_tail_slam"))
   );
   public static final RegistryObject<SoundEvent> SKRYTHE_THEME = SOUND_EVENTS.register(
      "skrythe_theme", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "skrythe_theme"))
   );
   public static final RegistryObject<SoundEvent> HORN_OF_THE_SHATTERCRY_ROAR = SOUND_EVENTS.register(
      "horn_of_the_shattercry_roar", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "horn_of_the_shattercry_roar"))
   );
   public static final RegistryObject<SoundEvent> HORN_OF_THE_SHATTERCRY_CHARGE = SOUND_EVENTS.register(
      "horn_of_the_shattercry_charge", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "horn_of_the_shattercry_charge"))
   );
   public static final RegistryObject<SoundEvent> HORN_OF_THE_SHATTERCRY_FIRE = SOUND_EVENTS.register(
      "horn_of_the_shattercry_fire", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "horn_of_the_shattercry_fire"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_ROAR_ENRAGE = SOUND_EVENTS.register(
      "rhyza_roar_enrage", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_roar_enrage"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_BACKSLASH = SOUND_EVENTS.register(
      "rhyza_backslash", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_backslash"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_CLAW_UNSTUCK = SOUND_EVENTS.register(
      "rhyza_claw_unstuck", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_claw_unstuck"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_DRAG = SOUND_EVENTS.register(
      "rhyza_drag", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_drag"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_LEAP = SOUND_EVENTS.register(
      "rhyza_leap", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_leap"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_RUSH = SOUND_EVENTS.register(
      "rhyza_rush", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_rush"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_SLASH = SOUND_EVENTS.register(
      "rhyza_slash", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_slash"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_SLAM = SOUND_EVENTS.register(
      "rhyza_slam", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_slam"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_CLAW = SOUND_EVENTS.register(
      "rhyza_claw", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_claw"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_DASH = SOUND_EVENTS.register(
      "rhyza_dash", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_dash"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_FLASHBANG = SOUND_EVENTS.register(
      "rhyza_flashbang", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_flashbang"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_FLASHBANG_HUM = SOUND_EVENTS.register(
      "rhyza_flashbang_hum", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_flashbang_hum"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_FLASHBANG_RING = SOUND_EVENTS.register(
      "rhyza_flashbang_ring", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_flashbang_ring"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_STAGGER = SOUND_EVENTS.register(
      "rhyza_stagger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_stagger"))
   );
   public static final RegistryObject<SoundEvent> RHYZA_THEME = SOUND_EVENTS.register(
      "rhyza_theme", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rhyza_theme"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_STAGGER = SOUND_EVENTS.register(
      "leivekilth_stagger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_stagger"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_CHARGE = SOUND_EVENTS.register(
      "leivekilth_charge", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_charge"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_ICE_CHARGE = SOUND_EVENTS.register(
      "leivekilth_ice_charge", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_ice_charge"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_GROWL = SOUND_EVENTS.register(
      "leivekilth_growl", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_growl"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_BELLY_FLOP = SOUND_EVENTS.register(
      "leivekilth_belly_flop", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_belly_flop"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_BELLY_FLOP_FAST = SOUND_EVENTS.register(
      "leivekilth_belly_flop_fast", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_belly_flop_fast"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_TAIL_CUT = SOUND_EVENTS.register(
      "leivekilth_tail_cut", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_tail_cut"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_ICE_BREATH_LOOP = SOUND_EVENTS.register(
      "leivekilth_ice_breath_loop", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_ice_breath_loop"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_ICE_BREATH_LOOP2 = SOUND_EVENTS.register(
      "leivekilth_ice_breath_loop2", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_ice_breath_loop2"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_ROAR = SOUND_EVENTS.register(
      "leivekilth_roar", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_roar"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_BITE = SOUND_EVENTS.register(
      "leivekilth_bite", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_bite"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_PRESSURE_BREATH = SOUND_EVENTS.register(
      "leivekilth_pressure_breath", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_pressure_breath"))
   );
   public static final RegistryObject<SoundEvent> LEIVEKILTH_THEME = SOUND_EVENTS.register(
      "leivekilth_theme", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "leivekilth_theme"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_ENRAGE = SOUND_EVENTS.register(
      "rakoth_enrage", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_enrage"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_ROAR = SOUND_EVENTS.register(
      "rakoth_roar", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_roar"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_GROWL = SOUND_EVENTS.register(
      "rakoth_growl", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_growl"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_GALLOP = SOUND_EVENTS.register(
      "rakoth_gallop", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_gallop"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_GROWL_SHORT = SOUND_EVENTS.register(
      "rakoth_growl_short", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_growl_short"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_GROWL_LONG = SOUND_EVENTS.register(
      "rakoth_growl_long", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_growl_long"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_ROLL = SOUND_EVENTS.register(
      "rakoth_roll", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_roll"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_STAGGER = SOUND_EVENTS.register(
      "rakoth_stagger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_stagger"))
   );
   public static final RegistryObject<SoundEvent> RAKOTH_THEME = SOUND_EVENTS.register(
      "rakoth_theme", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "rakoth_theme"))
   );
   public static final RegistryObject<SoundEvent> GREATSWORD_CHARGE_1 = SOUND_EVENTS.register(
      "greatsword_charge_1", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "greatsword_charge_1"))
   );
   public static final RegistryObject<SoundEvent> GREATSWORD_CHARGE_2 = SOUND_EVENTS.register(
      "greatsword_charge_2", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "greatsword_charge_2"))
   );
   public static final RegistryObject<SoundEvent> GREATSWORD_CHARGE_3 = SOUND_EVENTS.register(
      "greatsword_charge_3", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "greatsword_charge_3"))
   );
   public static final RegistryObject<SoundEvent> GREATSWORD_HIT = SOUND_EVENTS.register(
      "greatsword_hit", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "greatsword_hit"))
   );
   public static final RegistryObject<SoundEvent> GREATSWORD_SWING = SOUND_EVENTS.register(
      "greatsword_swing", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "greatsword_swing"))
   );
   public static final RegistryObject<SoundEvent> TRUE_CHARGED_SLASH = SOUND_EVENTS.register(
      "true_charged_slash", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "true_charged_slash"))
   );
   public static final RegistryObject<SoundEvent> ARBORIX_CALL = SOUND_EVENTS.register(
      "arborix_call", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "arborix_call"))
   );
   public static final RegistryObject<SoundEvent> ARBORIX_CALL_ANSWER = SOUND_EVENTS.register(
      "arborix_call_answer", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "arborix_call_answer"))
   );
   public static final RegistryObject<SoundEvent> ARBORIX_VOCAL = SOUND_EVENTS.register(
      "arborix_vocal", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "arborix_vocal"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_ROAR = SOUND_EVENTS.register(
      "ignathos_roar", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_roar"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_IGNITE = SOUND_EVENTS.register(
      "ignathos_ignite", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_ignite"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_STAGGER = SOUND_EVENTS.register(
      "ignathos_stagger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_stagger"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_GROWL1 = SOUND_EVENTS.register(
      "ignathos_growl1", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_growl1"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_GROWL2 = SOUND_EVENTS.register(
      "ignathos_growl2", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_growl2"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_FIREBALL_SPIT = SOUND_EVENTS.register(
      "ignathos_fireball_spit", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_fireball_spit"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_FIREBALL_IMPACT = SOUND_EVENTS.register(
      "ignathos_fireball_impact", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_fireball_impact"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_SOUND1 = SOUND_EVENTS.register(
      "ignathos_sound1", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_sound1"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_SOUND2 = SOUND_EVENTS.register(
      "ignathos_sound2", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_sound2"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_SOUND3 = SOUND_EVENTS.register(
      "ignathos_sound3", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_sound3"))
   );
   public static final RegistryObject<SoundEvent> IGNATHOS_THEME = SOUND_EVENTS.register(
      "ignathos_theme", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "ignathos_theme"))
   );
   public static final RegistryObject<SoundEvent> SOUND_RIPPLE = SOUND_EVENTS.register(
      "sound_ripple", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "sound_ripple"))
   );
   public static final RegistryObject<SoundEvent> QUEST_START = SOUND_EVENTS.register(
      "quest_start", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "quest_start"))
   );
   public static final RegistryObject<SoundEvent> QUEST_FAIL = SOUND_EVENTS.register(
      "quest_fail", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "quest_fail"))
   );
   public static final RegistryObject<SoundEvent> QUEST_ABANDON = SOUND_EVENTS.register(
      "quest_abandon", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "quest_abandon"))
   );
   public static final RegistryObject<SoundEvent> QUEST_COMPLETE = SOUND_EVENTS.register(
      "quest_complete", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("monsterexpansion", "quest_complete"))
   );

   public static void register(IEventBus eventBus) {
      SOUND_EVENTS.register(eventBus);
   }
}
