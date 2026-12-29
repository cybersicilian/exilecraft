package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.character.TraitPrice;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Stable rotation for one character and visit. Each concession can only pay for one item at a time. */
final class BoulBargains {
    private BoulBargains() {}
    static List<TraitPrice> prices(long seed, List<TraitPrice> eligible, int lots) {
        var flaws = new ArrayList<TraitPrice>();
        var boons = new ArrayList<TraitPrice>();
        for (var term : eligible) (term.forfeit() ? boons : flaws).add(term);
        var rng = new Random(seed);
        Collections.shuffle(flaws, rng);
        Collections.shuffle(boons, rng);
        // Occasionally bring the entire spectrum to the front of the queue.
        if (rng.nextInt(3) == 0) flaws.sort(java.util.Comparator.comparing(t -> !t.id().equals("achromatopsia")));
        var result = new ArrayList<TraitPrice>();
        int f = 0, b = 0, coins = rng.nextInt(3);
        for (int i = 0; i < lots; i++) {
            if (i % 3 == coins) result.add(null);
            else if (b < boons.size() && (f >= flaws.size() || i % 3 == (coins + 1) % 3)) result.add(boons.get(b++));
            else result.add(f < flaws.size() ? flaws.get(f++) : null);
        }
        return result;
    }

    /** The same visitor always receives the same valuation of a given lot on this visit. */
    static long fee(String flaw, long seed, boolean lens) {
        int tier = Math.floorMod(flaw.hashCode(), 6);
        return beads(5000L + 4000L * tier, seed, flaw.hashCode(), lens);
    }

    static long beads(long base,long seed,int slot,boolean lens) {
        long quoted = beads(base,seed,slot);
        return lens && quoted > 0 ? Math.max(1,quoted * 3 / 4) : quoted;
    }

    static long beads(long base, long seed, int slot) {
        if (base <= 0) return 0;
        int percent = 80 + new Random(seed + slot * 0x9E3779B97F4A7C15L).nextInt(41);
        return Math.max(1, (base * percent + 50) / 100);
    }

    static String label(TraitPrice t) {
        return EmporiumSettings.price(t.id(), (t.forfeit() ? "Sign away " : "Live with ") + t.name());
    }

    static String consequence(TraitPrice t) {
        if (t.id().equals("achromatopsia")) return "Permanent loss of color sight unless treated in the Meat Lab. " + t.effect();
        return t.forfeit() ? "Permanently surrender " + t.name() + ". You can never regain it. Lost benefit – " + t.effect()
                : "Permanent flaw – " + t.name() + ". " + t.effect() + " Removable at the Meat Lab.";
    }

    static String pitch(TraitPrice t) {
        return switch (t.id()) {
            case "achromatopsia" -> "All the colors you’ll ever see. Keep the black and white. I’ve got barrels of those.";
            case "protanopia" -> "Just the reds, love. I’ve a sunset to finish by Friday.";
            case "deuteranopia" -> "I’ll have the difference between a strawberry and its leaves.";
            case "tritanopia" -> "A little blue, a little yellow. The sea will hardly notice.";
            case "night_eyes" -> "The moon wants its deposit back. I happen to be its solicitor.";
            case "iron_stomach" -> "You’ve eaten your last consequence-free oyster. I’ll have the lining.";
            case "diver" -> "That last lovely lungful before you surface. Bottle it for me.";
            case "silver_tongue" -> "I’ll melt down the silver. You can keep the tongue.";
            case "notorious" -> "Every town will know your name. I’ve already paid the printer.";
            case "nearsighted" -> "Everything beyond the end of your nose. I’ll measure from yours. Mine would be robbery.";
            case "powder_deaf" -> "You keep the flash. I’ve sold the bang to a very small theatre.";
            case "afraid_of_the_dark" -> "Take this fear. Your shadow misses being taken seriously.";
            case "jumpy" -> "A mortgage on the moment between a noise and finding out what it was.";
            case "burn_scarred" -> "I have a lovely little scar here. Came away from the previous owner quite cleanly.";
            case "weak_lungs" -> "The bottom inch of each breath, if you please. I’m inflating a cathedral.";
            case "glass_bones" -> "I’ll do the skeleton in crystal at no extra charge. Mind the stairs.";
            case "old_wound" -> "A genuine antique injury. Comes with a limp and a certificate of battle.";
            case "thin_blooded" -> "A thimble of warmth from every winter you have left.";
            case "vertigo" -> "I’ll arrange for the ground to look up at you. Very suddenly.";
            case "poor_swimmer" -> "The river’s paid me good money for a sporting chance.";
            case "tender_soles" -> "Feel every pebble personally. I’ll introduce you to the first six.";
            case "claustrophobic" -> "A little less room inside every room. I sublet the difference.";
            case "queasy" -> "You may keep your breakfast. I can make no promises on its behalf.";
            case "butterfingers" -> "I’ll have the grip. Just drop it anywhere.";
            case "pin_cushion" -> "I’ll put in a good word for you with the arrows. They do like a reliable address.";
            case "blast_shy" -> "A small flinch, payable in advance of every explosion.";
            case "heavy_footed" -> "Every footfall shall have a little announcement. Trumpets cost extra.";
            case "squeaking_leather" -> "Your boots have prepared a duet. The left one wrote the words.";
            case "watched" -> "You’ll never be alone. Don’t turn around, he’s shy.";
            case "bell_toll" -> "A private subscription to the bells. The steeple will follow at a discreet distance.";
            case "sheepish" -> "The flock has seen your application. They’d like you to come in alone.";
            case "pig_fright" -> "A very reasonable fear, once you’ve read the pig’s correspondence.";
            case "henhouse" -> "One healthy respect for chickens, slightly past its best.";
            case "soft_hands" -> "I’ll file those calluses under previous employment.";
            case "picky_eater" -> "Your stomach gets a vote. It has already voted against supper.";
            case "rootless" -> "I’ll take that feeling you get when you recognise the road home.";
            case "thick_skin" -> "Just the outer layer. I’m binding a rather hurtful memoir.";
            case "dreamless" -> "I’ve a waiting list of nightmares. That vacancy in your head would do nicely.";
            case "hard_headed" -> "A little less skull. Think of the room you’ll gain for ideas.";
            case "stingproof" -> "The bees have organised. I’m authorised to negotiate on their behalf.";
            case "weatherwise" -> "Sell me the smell of rain before it rains. Afterward it’s worthless.";
            case "light_sleeper" -> "I’ll buy the part of you that hears the latch lift at midnight.";
            case "wayfinder" -> "North, please. Fold it along the dotted line.";
            case "sure_footed" -> "That little correction just before a fall. Much in demand among roofers.";
            case "sixth_toe" -> "I have a perfectly good left boot looking for a tenant.";
            case "last_stand" -> "The minute you thought you had left. I sell those by the second.";
            case "quick_draw" -> "I’ll take the interval between the draw and the gasp. Hold still, it’s tiny.";
            case "light_step" -> "The silence under both heels. I’ve promised it to a burglar with a baby.";
            case "deep_pockets" -> "I’ll take the downstairs out of your trousers.";
            case "honest_face" -> "Oh, I can use an honest face. You have no idea what I pay to rent this one.";
            case "forgettable" -> "Remind me what we agreed to take from you?";
            case "beast_friend" -> "A letter of introduction, signed by every animal that ever trusted you.";
            case "purr" -> "That little motor in your chest. I’ve a clock that won’t settle.";
            case "loyal_beasts" -> "The last look back when you send them away. That’s the expensive bit.";
            case "magpie" -> "All that glitters catches my eye now. Kindly stop looking at my buttons.";
            case "packrat" -> "The bit of your bag where one more thing always fits.";
            case "polyglot" -> "I’ll have the words you know in more than one tongue. You can wave.";
            case "death_grip" -> "I shall take possession as soon as you let go. We’ve time.";
            default -> {
                int hash = t.id().hashCode();
                String local = switch (t.group()) {
                    case "body" -> "the anatomist upstairs";
                    case "senses" -> "a blind astronomer";
                    case "moving" -> "a bootmaker with no feet";
                    case "combat" -> "a retired executioner";
                    case "stealth" -> "the fellow hiding in your coat";
                    case "beasts" -> "my accountant, the fish";
                    default -> "a widow who collects other people’s Tuesdays";
                };
                String buyer = switch (Math.floorMod(hash / 8, 7)) {
                    case 0 -> "the undertaker who buried me";
                    case 1 -> "a small claims court for very small people";
                    case 2 -> "my reflection’s estranged wife";
                    case 3 -> "a pair of twins who share a body on weekdays";
                    default -> local;
                };
                String name = "“" + t.name() + "”";
                yield t.forfeit() ? switch (Math.floorMod(hash, 8)) {
                    case 0 -> "I promised " + name + " to " + buyer + ". Do try to look less attached.";
                    case 1 -> "I can get three times my money for " + name + " from " + buyer + ".";
                    case 2 -> "You’ll miss " + name + ". Still, " + buyer + " has lovely plans for it.";
                    case 3 -> "Put " + name + " in the jar. I’ve left air holes, as requested by " + buyer + ".";
                    case 4 -> "There’s a reward out for " + name + ". I’ll divide it fairly with " + buyer + ".";
                    case 5 -> "I’ve hired " + buyer + " to remove " + name + ". Nasty little roots on that one.";
                    case 6 -> "A lifetime’s supply of " + name + ". I’ll have " + buyer + " collect it in one go.";
                    default -> "Sign over " + name + ". I’ll tell " + buyer + " it was barely used.";
                } : switch (Math.floorMod(hash, 8)) {
                    case 0 -> "You’ll be wearing " + name + " for life. A perfect fit, says " + buyer + ".";
                    case 1 -> "A little " + name + ", courtesy of " + buyer + ". It follows you home.";
                    case 2 -> "I bought " + name + " off " + buyer + ". You’re the first person it’s liked.";
                    case 3 -> "I tried returning " + name + " to " + buyer + ". It came back in my shoe.";
                    case 4 -> "The deed to " + name + ", with all its little dependants. Witnessed by " + buyer + ".";
                    case 5 -> "One dose of " + name + ". I’ve asked " + buyer + " to dispose of the antidote.";
                    case 6 -> "The very last " + name + " in captivity. You’ll receive feeding instructions from " + buyer + ".";
                    default -> "Take " + name + " off my hands. It’s been frightening " + buyer + ".";
                };
            }
        };
    }
}
