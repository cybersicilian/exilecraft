package com.cybersicilian.exile_legends.emporium;

import java.util.ArrayList;
import java.util.List;

/** The same positions drive the room, hit tests, cast and Diary. North is negative Z. */
final class Motions {
    private Motions() {}
    enum Prop { DESK, SEAL, LAMP, BELL, STONE, BOOK, SCALE, CHAIR, DOOR, LEVER }
    record Stop(int x, int z, Prop prop, String cue, String line) {}
    record Case(String title, String patron, String brief, List<Stop> stops) {
        Case(String title, String patron, String brief, Stop... stops) {
            this(title, patron, brief, List.of(stops));
        }
    }
    static Stop at(int x, int z, Prop prop, String cue, String line) { return new Stop(x,z,prop,cue,line); }
    static final List<String> CLAIMANTS = List.of("Prince Hal", "Oda the Unbroken", "Pip, aged seven",
            "Dame Agnes of the Washhouse", "Turnip, the horse");
    static final List<String> EVIDENCE = List.of("The moon is an egg.", "Horses are government officials.",
            "All mushrooms share a single consciousness.", "The ocean is being held in place by a very large plug.",
            "The king is three gremlins in a robe.");
    static final List<String> REPORTS = List.of("“Good. Nobody’s going to sit on it.”",
            "“Which department did you put them in?”", "“Right. Who told you about the mushrooms?”",
            "“You didn’t draw him a map, did you?”", "“He’s got the First Boul’s address. Give me that. I’ll take it down myself.”");
    static final int[] VOTES = {3, 2, 4, 1, 2, 0, 487391};
    static String returns() {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 6; i++) out.append(HouseRules.ROLL.get(i)).append("    ").append(VOTES[i]).append('\n');
        return out + "The Chairman    487,391\n\nThe chair is reelected.\nKev: “I demand a recount.”";
    }
    static final List<Case> CASES = List.of(
        new Case("The Chosen One","Nev",
            "“Whosoever draws this sword shall rule Veyr.”\nNev lifts the corner of the inscription. A flight of steps runs under the stone.",
            at(0,5,Prop.LEVER,"Go below the stone. Take the lever from the gremlin on duty.",
                "Nev: “Right. He's going on lunch. You're covering.”"),
            at(0,5,Prop.LEVER,"Pull when your choice takes the hilt. They’ll come round again.",""),
            at(0,-7,Prop.BELL,"Ring the abbey bell to crown your choice.","")),
        new Case("A Death in the Family","Kev",
            "“Someone’s had me murdered. I want a word with him.”",
            at(-7,7,Prop.BOOK,"Read Kev’s obituary with him.",
                "“Survived by his better half.”\nKev: “I’m a bachelor. They mean my legs.”"),
            at(7,2,Prop.DESK,"Question the undertaker.",
                "Kev: “Did you see the fellow who paid you?”\n“Of course. Would you like your change now?”"),
            at(-7,-3,Prop.SEAL,"Break the seal on the assassin’s bill.",
                "One discreet assassination. Paid in full by K. Boul.\nKev: “The wedding was in a field. In June.”"),
            at(0,-9,Prop.CHAIR,"Sit beside Kev at his funeral.", "Kev: “Poor turnout.”"),
            at(6,-10,Prop.BOOK,"Take the envelope from the usher.",
                "Dear Kev,\nWe put the wedding off so everyone could come to your funeral. We can do Saturday now.\nPlus one?")),
        new Case("A Matter of National Security","Sev",
            "The armies of Lorn and Calver have reached the ford. Slip into the royal treasury. Bring back the packet under the great seal.",
            at(-7,8,Prop.LEVER,"Lift the grille. Avoid the moving watchlights.","The watchman turns the lamps towards the aisle."),
            at(0,-10,Prop.SEAL,"Cross the treasury without touching a watchlight. Take the packet.",
                "Potato salad. Serves six.\nThe Queen of Lorn brought it to supper. The Queen of Calver said it was hers.\nThe file covers forty-three years.\nSev: “We lost three excellent men over the mustard.”"),
            at(7,-7,Prop.BOOK,"Compare the two royal copies with the cook’s book.",
                "Both recipes say “borrow Edie’s blue bowl.” Inside the cover, in the same hand: “For my two granddaughters. Gran.”"),
            at(0,10,Prop.BELL,"Send Gran’s original across the ford under a flag of truce.",
                "Both queens withdraw their claims. Gran wants the bowl back.")),
        new Case("The Man Behind the Man Behind the Man","Jev",
            "“Find out who tells the king what to do. If it’s the king, come straight back.”",
            at(0,11,Prop.CHAIR,"Search behind the throne.","The king’s adviser holds a speaking tube to the wall."),
            at(-4,8,Prop.BOOK,"Follow the speaking tube.","Twelve councillors are listening at the same keyhole."),
            at(4,5,Prop.SEAL,"Open the council’s private door.","The masks of the Order predate the kingdom."),
            at(-4,2,Prop.LAMP,"Look behind the oldest mask.","A demon holds the Order’s oaths. Someone has him on a very short lead."),
            at(4,-1,Prop.LEVER,"Follow the lead.","Dev Boul is holding the other end."),
            at(-4,-4,Prop.DESK,"Search Dev’s office.","Lev Boul sits behind Dev. He points behind him."),
            at(4,-7,Prop.SEAL,"Open the last panel.","There’s a little brass plaque on the upholstery."),
            at(0,-11,Prop.CHAIR,"Read the plaque.","THE CHAIRMAN\n\nThe clerk calls for a vote. A slip appears beneath the cushion. Against.\n\nThe clerk won’t open the drawer marked First Boul.")),
        new Case("An Unexpected Item in the Bagging Area","Rhev",
            "“I checked the receipt twice. Full price. Paid in cash. I’ve sold him the moon.”",
            at(0,4,Prop.BOOK,"Read the bill of sale.",
                "One moon, as seen. Buyer: Ned Pike, poultry farmer.\nDelivery over his pond. Height: twelve feet.\n“Thought it’d look nice there.”"),
            at(-5,-4,Prop.DOOR,"Take the farm door and follow the receipt to Ned’s pond.",""),
            at(0,0,Prop.DESK,"Find Ned beside the low moon.","Farmer: “I'll be honest with you. It's been upsetting the chickens.”"),
            at(0,0,Prop.SCALE,"At the bank use a clock to trade, crouch empty-handed to suggest a smaller moon, or use an empty hand to pay 100 garnets.","")),
        new Case("The Tall Delegation","Bev",
            "“Top talks. Middle does the hands. Bottom walks. If you need all three, give us a bit of notice.”",
            at(0,10,Prop.BELL,"Collect the ambassador. Walk slowly enough for the robe to follow.","“Feet? We’ve started.”"),
            at(-6,6,Prop.LEVER,"Lead the ambassador up the steps. Signal the bottom Boul.","“I said left. My left.”"),
            at(-6,1,Prop.SEAL,"Crouch to get the party under the lintel.","“Has anyone seen my hat?”"),
            at(5,-2,Prop.DESK,"Offer an empty hand to the minister.","“That was his beard.”"),
            at(6,-7,Prop.CHAIR,"Back the ambassador into the chair.","“On three. One, two—”"),
            at(-6,-9,Prop.DOOR,"Get them to the lavatory. Quickly.","“All three?”\n“Just the middle.”"),
            at(0,-12,Prop.BELL,"Call the roll. Watch the other delegations.","Bev: “Excellent. That's everyone accounted for.”")),
        new Case("The Greater Good","Nev",
            "“I’ve worked out where everyone will be at noon. You’ll have to move the geranium.”",
            at(-7,8,Prop.DESK,"Move the pot one block left.","A pale ring marks the old spot."),
            at(7,7,Prop.LEVER,"Set the chicken coop to open at precisely noon.","The catch is set for the twelfth stroke."),
            at(-7,3,Prop.BOOK,"Persuade the smith to wear the blue hat.","“My ears are going to look enormous.”"),
            at(7,1,Prop.LEVER,"Steal one wheel from the cheese cart.","The axle settles on a wedge of cheese."),
            at(0,-2,Prop.BELL,"Ring the market bell twice.","One."),
            at(0,-2,Prop.BELL,"Ring it once more.","Two."),
            at(-6,-6,Prop.SEAL,"Leave the damp sock on the sill.","“Now stand well back.”"),
            at(0,9,Prop.SCALE,"Take your place at the market clock and watch noon strike.",
                "Mabel: “Would you stay for supper?”\nOswin: “I’ve been hoping you’d ask.”\nNev: “They've been single for fourteen bloody years. Somebody had to do something.”")),
        conspiracy(), election(),
        new Case("Provenance","Rhev",
            "“A sword, a crown and a ring. Lovely things. Nobody’s heard of them.”",
            at(-7,8,Prop.DOOR,"Take the first door to the eve of the duel.","Dunwall · Year 12"),
            at(-6,3,Prop.DESK,"Slide the sword under Oda’s pillow.","She turns over. The blade catches on the bolster."),
            at(0,1,Prop.DOOR,"Take the second door to the old palace.","The Winter Palace · Year 61"),
            at(5,-3,Prop.CHAIR,"Crown the sleeping monarch.","The king’s valet sketches the scene for the royal mint."),
            at(-5,-6,Prop.DOOR,"Take the third door to the hour before the battle.","The Ford · Year 104"),
            at(6,-10,Prop.SEAL,"Slip the ring into Lord Pell’s pocket before the charge.","A horn sounds. Pell buttons his coat."),
            at(0,11,Prop.BOOK,"Return through the doors. Have Rhev appraise all three.","Rhev: “Authenticity takes work.”")),
        new Case("The Last Person You'd Suspect","The House",
            "The First Boul. Founder of the House. Architect of civilisation. Every empire owes him rent.\nEvery emperor’s seal fits this lock. None of the clerks will come down with you.",
            at(0,10,Prop.BOOK,"Read the succession cipher.","Count from the prince, starting at one. Six seals run west to east. Enter the sovereign’s place, then the six vote counts in register order. Six stands for nought."),
            at(0,6,Prop.SEAL,"Enter the succession and election sequence.","The bell drops out of the ceiling."),
            at(0,2,Prop.BELL,"Ring once. Watch the six seals. Repeat the eight flashes backwards, then run north through the beams to the key.",""),
            at(0,6,Prop.SEAL,"Repeat the eight flashes backwards.","You hear a bolt slide back."),
            at(0,-3,Prop.LEVER,"Cross the moving beams. Turn the key before the gate shuts.",""),
            at(0,-8,Prop.DOOR,"Descend alone.","")));
    private static Case conspiracy() {
        var stops = new ArrayList<Stop>();
        for (int i=0; i<5; i++) {
            stops.add(at(-8,9-i*4,Prop.BOOK,"Pin a new scrap to the evidence board.",EVIDENCE.get(i)));
            stops.add(at(7,0,Prop.DESK,"Report to Sev.","Sev: " + REPORTS.get(i)));
        }
        return new Case("The Truth Is Out There","Sev",
            "The man has our names, every king we’ve appointed and the addresses of three vaults. Put something on his board nobody will believe.",stops);
    }
    private static Case election() {
        var stops = new ArrayList<Stop>();
        for (int i=0; i<17; i++) stops.add(at(i<8?-7:i<16?7:0,i==16?-11:10-3*(i%8),Prop.DESK,
                "Check a seal and issue one ballot to each candidate.",""));
        stops.add(at(0,5,Prop.SCALE,"Count the votes.","Twelve marks in seventeen envelopes. The scale is still going round."));
        stops.add(at(0,-3,Prop.CHAIR,"Check the chair for a false bottom.","A second ballot box. Underneath, a forwarding address for the First Boul. Bev burns it without looking."));
        stops.add(at(0,0,Prop.BELL,"Announce the result.",returns()));
        return new Case("The Annual General Meeting","Bev",
            "“You’re independent. Check the names against the seals before you hand the ballots out. Especially Kev’s.”",stops);
    }
}
