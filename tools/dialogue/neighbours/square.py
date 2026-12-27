"""Trades round the square, the two civic duties and neighbours without an ordinary trade."""
from fields import Conversation

SQUARE = {
    "tailor": Conversation(
        "Let the sheep keep its skin. Take a kama to the pasture if it’s wool you want.",
        "Three for a bed, three for the glider. Count that much out before you sell me any wool.",
        "Take a look at your sleeves. If you plan to spend the night out, ask about a roof while it’s still light.",
        (
            ("Where can I get cloth?", "I buy wool and sell cloth. A shepherd can help if the flock’s out of reach.",
             "Why is the loom idle?", "Check for a place in a workshop, then check the wool in stores. Another worker may have the last place."),
            ("How do I make a glider?", "Wool right across the top. String between sticks in the middle. Leather at the foot.",
             "What if I have no string?", "Try spiders or cobwebs. Have the leather drying while you look."),
            ("Who colours the cloth?", "Talk to the dyer. Take produce along if you want to trade.",
             "Do we share a workroom?", "We can. Count two workers to a workshop. Add a third trade and somebody may need another roof."),
        )),
    "dyer": Conversation(
        "See my fingers? Produce goes into more than the cooking pot. I buy it for dyes.",
        "You’ve brought colour back with you. Save a pair of mystical flowers for the stump.",
        "If I were you I’d mark the way home in a colour that shows up against this soil.",
        (
            ("Why two flowers?", "A mystical flower gives two petals on the stump. Keep four petals together for your first tally.",
             "What do I do with them?", "Hold them together and look for Glowing Petals in the Ledger. Keep the colours you like."),
            ("Where does produce come from?", "Start with the gardener. Ripe berries count, and you can leave the bush growing.",
             "Will you take all of it?", "I share that stock with the brewer and the cleric. Check what’s low before you sell a whole load away."),
            ("Can a dyer settle here?", "Make a spare bedroom. Then check that your workshops have room for another trade.",
             "How do I win someone over?", "Find a gift they like. You can hand it over even when they won’t do business with you."),
        )),
    "glassblower": Conversation(
        "I need stone and fuel. Say that in the square and you’ll find out who else is waiting for a fire.",
        "A clear window gives a room a better finish than a crude one. Look at the room score after fitting it.",
        "I’d put today’s glass in the clinic before I glazed my own view. Ask the cleric what’s left.",
        (
            ("Can glass help a home?", "Windows count toward how a room looks. A stained one is worth more there than a clear one.",
             "The whole room looks bare.", "Try worked walls and a lamp. Put up a picture or a plant before you fill it with identical seats."),
            ("Whose fire is it?", "The smith, the salter and I all draw on fuel. Look for timber if the collier is idle.",
             "Where does your stone come from?", "Talk to a mason. A mason with a pick can quarry between road jobs."),
            ("Who buys the glass?", "A cleric needs it for flasks, along with produce. Ask which of those two ran short.",
             "What room do you want?", "A workshop with a place at the glassblower’s bench. Check its room before hiring another hand."),
        )),
    "scribe": Conversation(
        "A first charter costs five sheets, a book and three planks. Save another book for the hall.",
        "Bring timber if you want more paper. A charter takes some, and a notice board takes three more.",
        "I’ll tell you where a town really begins. A spare room, a work site and somebody willing to come.",
        (
            ("How do I name my town?", "Rename the charter before you place it. Leave more than 192 blocks between your centre and another.",
             "And my accounts?", "Fit a Town Hall Ledger. Put beads on the desk to pay in, read the book, use the drawer to withdraw."),
            ("How do I make a notice board?", "Three planks across, three paper beneath and a stick at either foot. Put it where people pass.",
             "Can I read the notices?", "The reeve writes in common. For a neighbour’s note, ask a bilingual speaker to interpret."),
            ("How do I attract a scribe?", "Try a lectern and a free bedroom. You’ll want a study for paper work.",
             "Who needs all that paper?", "Cartographers for deeds and binders for books. Ask them before you put the last sheets up on a board."),
        )),
    "bookbinder": Conversation(
        "The outside of a book comes from the herd. The inside comes from the trees. I buy hides and paper.",
        "Open an old book before you sell it. First readings teach the ear things the market never will.",
        "Keep a copy of what you find. A stranger with the right tongue can make sense of a page you can’t.",
        (
            ("What should I read first?", "A tuner's log at a tuning tower. You’ll hear the Order’s Cant in your head if you can read it.",
             "Why are some words plain?", "You know those already. On a new page, see which other words have begun to come through."),
            ("How do I start a study?", "Put a place to work with books under a sound roof. A scribe and I can share a study.",
             "Where do the books go?", "Keep one for the town ledger and one for a charter. After that I’d put shelves around a reading desk."),
            ("Who can find me hides?", "Ask a hunter about the wild herd. Leave two grown animals for the next season.",
             "What if paper is the trouble?", "Find the scribe and check the timber supply. Even a busy woodlot needs someone with an axe."),
        )),
    "cartographer": Conversation(
        "First mark the way back to the Hall. The big door faces south. Turn round outside and look at it.",
        "Before you follow a map, let somebody know which way you meant to go. The road back can look quite different.",
        "I’d take you by water if I could. A riverbank gives you clay as well as a line you can follow home.",
        (
            ("How far does a town reach?", "A hamlet holds 96 blocks out from the hall. Measure across the ground, even on a hill.",
             "Does it get bigger?", "Another 32 blocks at each step. A city reaches 192, all the way down to the mine."),
            ("How do I get a deed?", "I work with paper in a study. Ask about my stock, or find a scribe if the shelves are bare.",
             "What does it buy me?", "Once a place is a village it can keep ground around an outpost. Six neighbours make the first village."),
            ("I can’t follow the directions.", "Ask for an interpreter. Look for local books and listen to the people here while you learn.",
             "Are the numbers different too?", "Sometimes. On a neighbour’s note the figures become familiar early. The price is always plain."),
        )),
    "cleric": Conversation(
        "If you’ve come in sick and filthy, wash before you try the shops. Some people won’t risk serving you.",
        "Glass and produce keep the flasks coming. Check both before you make a journey for just one.",
        "I’d put the shrine near the houses. Give the sick a short walk and the rest of us room to gather.",
        (
            ("How do I brew a draught?", "Fire a clay cauldron, stand it on a campfire and fill it with water.",
             "How do I know I’ve learnt one?", "Bottle the brew after you add the herbs. Look for a new effect in your Ledger."),
            ("Someone won’t speak to me.", "Read the reason in your Diary. If they bear a grudge, try a gift they like.",
             "What helps the whole town?", "Bring relief in a shortage, meet the reeve’s request or stand with the watch when the town is attacked."),
            ("What keeps a shrine busy?", "A cleric works here. A glassblower and a gardener keep us supplied for flasks.",
             "How do I get another resident?", "Keep a bedroom free and ask the neighbours what they’re missing. Food and good spirits both matter."),
        )),
    "guard": Conversation(
        "If you hear them outside after dark, leave the door shut. Check the road in daylight before you lead anybody out.",
        "A watch takes hands off other work. Look who’s left at the smithy before you add a post.",
        "I’d be glad of you beside us at the next raid. Defend a caravan and the town remembers that too.",
        (
            ("I woke up with no weapon.", "Get flint from the Hall and knap a knife blade. A handle turns it into a dagger.",
             "Nobody left any flint.", "Ask the Caretaker about spares. A loose piece of andesite, granite or basalt can take an edge too."),
            ("What does a guardhouse do?", "Each one adds two to the watch we want. Count the people you can spare before you build another.",
             "What do guard posts do?", "We try to man them. A third of the town is as much as posts alone can draw away from other work."),
            ("How do I earn trust?", "Stay for the fighting. Help a town or its caravan through an attack and you’ll be remembered.",
             "What if they already hate me?", "Start with the notice board. You can answer a need even when a shop is shut to you."),
        )),
    "lamplighter": Conversation(
        "Down here you learn the hour by the lamps. Leave me a path from the bunks to the farthest light.",
        "Count twenty-four lamps to a lighter when you’re planning a new tunnel. Then count who’s left to work it.",
        "You know which way the lamps lead. Walk the route once before you send a newcomer down alone.",
        (
            ("Why can’t I see sunrise?", "In a cavern settlement we tend the lights at the town’s sunrise and sunset. Watch the lamps.",
             "Must a tiny camp hire you?", "The smallest steadings’ lamps look after themselves. A bigger place starts drafting help."),
            ("How far does the town go?", "Measure across from the hall. A room down a shaft still belongs if it’s inside that circle.",
             "How many lamps can we add?", "One lighter per twenty-four, but we can’t put the whole town on lamps. Check the jobs before digging farther."),
            ("Can I sleep below?", "Look for a bunk to rent or fit a bed inside your own finished room.",
             "What makes it a home?", "Use the bed with walls, roof and a door in place. Your Ledger will tell you how the room fares."),
        )),
    "local": Conversation(
        "New here? Start with a roof and a bed. If you want neighbours, leave a second room empty.",
        "The board is worth another look. What the town needed yesterday may already have come in.",
        "If you’re staying, meet the people who work here. A closed shop can tell you exactly what to bring.",
        (
            ("Where do I start?", "Ask about the town’s next step. If the rooms are full, give the next traveller a bedroom.",
             "How do I offer one?", "Stand in a free bedroom with the person you have in mind. Look for the offer when you speak."),
            ("I don’t know the language.", "Ask us to teach you one word at a time. Listen for that same word on your next errand.",
             "Can someone translate?", "A bilingual neighbour can interpret for the day. Bring four garnet beads or ask a friend."),
            ("How do I start work?", "Look for an errand when you speak to a neighbour, or try the reeve’s notices.",
             "How do I get paid for building?", "Ask what the builders need. Bring ordinary stock and check the quantity and price before you sell."),
        )),
}
