"""Ordinary trades at the workshop. Job assignments, materials, repairs and first tools."""
from fields import Conversation

SHOPS = {
    "woodcutter": Conversation(
        "That log’s worth a bench if you cut the top. Put your weight on the knife, standing straight.",
        "Bark again? Empty your hand against a log and peel it. You can save the sharp edge for grass.",
        "Take a cutting from my routine. Keep a second blade by the stump so the next pair of hands can start.",
        (
            ("My stick became a post.", "You were standing up. Sneak when you lay a stick to whittle a handle.",
             "How do I make posts?", "Stand up again. Use a stick on top of solid ground at each corner. Leave a space between posts."),
            ("Why keep spare timber?", "A collier can burn it. A builder can make furniture. The scribe even wants it for paper.",
             "How do I decide?", "Read the shortages first. Empty fuel bins can stop the smith and the salter together."),
            ("I want a woodlot.", "Mark trees for the woodcutters and leave an axe in stores. We need workshop space too.",
             "What if I need a bench?", "Place a log and use the bare knife blade on its top. Leave that stump in town as a work site."),
        )),
    "collier": Conversation(
        "If you can see daylight through the sides of that pile, I can tell you where your trouble starts.",
        "Left the top open this time? Bring the drill. It’s the only face you need to reach.",
        "You can tell the smith for me. The first charcoal and the first coke are two different fires.",
        (
            ("How do I seal the pile?", "Stack logs together. Pack dirt or stone around the sides, then light from above with the bow drill.",
             "Nothing in my Ledger.", "Check the camp marks in your Ledger. A missing home, field or stockpile can hold the whole job up."),
            ("Can I melt copper?", "Try a crucible on a lit campfire. Charcoal puts hotter work within reach.",
             "And iron?", "Take coal to a pit kiln with clay in it. The dark pieces you want back are coke."),
            ("Can this be your job?", "Give me timber and room in a workshop. Look for a kiln hatch to mark my place.",
             "Who should I meet?", "The woodcutter. If the axes run out, a full woodlot can leave us both without work."),
        )),
    "builder": Conversation(
        "I count doors on my way home. If a newcomer can’t shut one on a room of their own, build that first.",
        "Daylight under the eaves again? Close the room, fit a bed, then ask how many bedrooms stand free.",
        "You’ve got an eye for space. Leave a route from stores to the next foundation before you raise a wall.",
        (
            ("How do I found a place?", "Five paper round a book, with three planks beneath. Name your charter before you set it down.",
             "Where can I put it?", "Go more than 192 blocks from the nearest town centre. Your first ground reaches 96 from your own hall."),
            ("What’s a town hall need?", "A Town Hall Ledger. One book above three planks, then a plank under each end for legs.",
             "What does it do?", "Read the open page for the town and your account. Use the drawer if you mean to withdraw."),
            ("Where can I help?", "Ask about the builders’ orders. Choose a line to see how much you can carry in for pay.",
             "How can I get furniture?", "I work timber in a workshop. A station without materials is a fine place to sit and wait."),
        )),
    "mason": Conversation(
        "When the road runs out I take my pick to the pit. Give the miners room at the face first.",
        "A path can go round a hill. A loaded worker still needs a clear way through the gate.",
        "Come count corners with me. Four good posts on one level make a better start than a crooked wall.",
        (
            ("Where should the stones go?", "See if the builders have a paid order. They’ll name the exact stone they want.",
             "Will cut stone count?", "Only if the note names it. Don’t cut the whole load before you check."),
            ("I need a stockpile.", "Mark a level rectangle with four stick posts. Leave at least one block between neighbouring posts.",
             "The rope ends loose.", "Go round the posts with cordage, then touch the first post again. Put a crate or basket inside."),
            ("Can you supply stone?", "I can quarry a pit when the road leaves me time. Leave a pickaxe in town stores.",
             "Why let miners go first?", "They take the face before I do. Look at what’s coming out of the pit before you send another mason."),
        )),
    "miner": Conversation(
        "See green through a loose stone? Pick it up. Then mark the spot before you move another step.",
        "Follow the samples, not the shape of the hill. Bring a pick for the vein beneath them.",
        "I’d lend you my eyes if I could. Take a landmark before you dig so somebody can find the mouth.",
        (
            ("How do I start a pick?", "Knap the head and take it to a Tinker Station. Have a handle and a binding ready.",
             "No station yet.", "Two patterns over two planks. You can do that on the little square of a fresh stump."),
            ("What do I bring back?", "Try two raw copper, a crucible and a fired mould. The smith will tell you how to pour.",
             "Where’s the clay?", "Walk the riverbank. Shape the pieces while the clay is soft and fire them in a pit kiln."),
            ("Why is the pit quiet?", "Look for picks in the stores and room in a workshop. I can’t dig with an empty hand.",
             "Who supplies the picks?", "A toolsmith wants ingots. Have ore and fuel ready for the smith or that circle breaks."),
        )),
    "smith": Conversation(
        "Show me the mould before you show me the metal. Raw clay won’t do. Fire it first.",
        "Copper again? Put it close to the fire. Set the mould down within reach before you lift the pot.",
        "Keep the first casting. A clay mould and a copper ingot together tell you how far you’ve come.",
        (
            ("How do I lift it?", "Let raw copper melt in a crucible on the fire. Sneak with an empty hand to lift it.",
             "Where does it go?", "Pour into a fired clay mould. Start with an ingot before you try a shaped part."),
            ("How do I get more heat?", "Plank, leather, plank, with a stick below. Work the bellows against a fire or hearth.",
             "My stump is too narrow.", "Sneak at an empty outer cell with three garnet beads. Five inlays fill out the whole square."),
            ("Does a forge make a town?", "It takes a mill as well, and fifteen people. Check how the town counts your smithy.",
             "What does it recognise?", "A Smeltery Controller or a Tinker’s Anvil on our ground counts. A bedroom beside it won’t do that job."),
        )),
    "armorer": Conversation(
        "A hide you can bend will serve you farther than a lump of ore. Start by finding bark.",
        "First make sure the leather is dry. Then decide what needs it most, your road gear or the glider.",
        "Leave enough for bellows as well. It’s easy to wear the very leather you needed to heat the shop.",
        (
            ("How do I prepare leather?", "Peel two strips from logs and work them into a raw hide. Hang it on a rack.",
             "Can I speed it up?", "Let the sun and wind reach it. A fire underneath helps too."),
            ("What do you take in?", "Ingots for armor parts. A smith and I can fill a workshop between us.",
             "What if we have no ingots?", "Check the ore and fuel together. An empty fuel bin can leave a roomful of metal idle."),
            ("What should I wear?", "Try a piece of Traveler’s gear. Save three wool, leather and string for a glider either way.",
             "Why both?", "Wear one on the road and use the other to get down a steep bank. The glider can do the trip alone."),
        )),
    "weaponsmith": Conversation(
        "Steel can wait. Pick a flint and bring a second stone to strike it with.",
        "Keep the blade bare until you’ve cut your stump. A handle can wait a moment.",
        "If you leave a blade in the Hall, leave it bare. Somebody still needs to make their first cut.",
        (
            ("I only get chips.", "Sneak to lay the flint, then sneak-use again until a knife blade shows. Strike outside its outline.",
             "What about the handle?", "Keep the knife in your other hand. Sneak-use a stick on a solid block to start whittling."),
            ("Which weapon first?", "Make a dagger. One small blade and one handle. You can save the binding for the axe.",
             "Will a spear do?", "Yes. A spear, a hafted knife or a bound axe earns the mark. Save some cordage for the bow drill."),
            ("Who arms the town?", "I buy fuel and ingots and make blade parts. Ask the fletcher about the archers.",
             "How many hands do we need?", "Count workshop places first. Two hands can work one room, and every smith wants a share of it."),
        )),
    "toolsmith": Conversation(
        "An edge is easy. It’s keeping the head on the handle that takes a little thought.",
        "Bring two bark strips back with the axe. I want you to know how to bind another when it breaks.",
        "You’ve got the knack. If somebody’s still twisting grass at dark, show them how to peel a log.",
        (
            ("I need a binding.", "Use two lengths of cordage, or two bark strips. The dagger can go without one.",
             "I spent all my fibre.", "Take an empty hand to a log. Peel off bark before you turn the log into planks."),
            ("How do I make an axe?", "Knap an axe head. Fit the head, handle and binding together at the Tinker Station.",
             "What about digging?", "Make a mattock for soil. Keep a pick for the hard face of a copper vein."),
            ("Who uses your tools?", "Woodcutters and miners both want them. I buy ingots with which to make more.",
             "They’re both waiting.", "Look at the works and the stores. The tool you leave in town is the one a worker can actually take."),
        )),
    "fletcher": Conversation(
        "An arrow starts in a tree. If you want parts for a hunt, bring me timber.",
        "Watch the gap between tree and target. A hunter needs a clear shot more than another pair of boots.",
        "If you’re going to open a second hunting ground, count your bows before you mark the trees.",
        (
            ("Where do you work?", "Find room in a workshop. Stand an arrow rack there to give the trade a place.",
             "Who buys the parts?", "The hunter. If hides are short, look all the way back to the woodlot."),
            ("How do we get more hides?", "Mark a hunting ground and leave a bow or crossbow in storage. Start with one hunter.",
             "Why just one?", "Even two hunters leave a breeding pair. A third hunter won’t make a small herd any bigger."),
            ("I can’t find sticks.", "Turn a log into planks at your stump. Two planks give you four sticks.",
             "Can I plant one?", "Stand up and use the top of sturdy ground. Sneaking starts different work."),
        )),
    "mechanic": Conversation(
        "The wheel has one job. Stand where you can see its shaft meet the millstone and watch both ends.",
        "A casing is a stripped log wearing andesite alloy. Keep some alloy loose for the next machine.",
        "I’d put the first mill where a farmer can walk to it. You’ll carry more wheat than shafts.",
        (
            ("How do I get alloy?", "Mix andesite with copper nuggets. Use the alloy on a stripped log to make a casing.",
             "Where do I find copper?", "Look for green flecks in loose stones. Dig where you found them."),
            ("My wheel stands still.", "Make sure water flows past it. Follow the turning shaft from the wheel to the millstone.",
             "How do I prove it works?", "Put wheat in. Take flour out. The Ledger can notice a wheel before it has ground a single handful."),
            ("The wheel won’t count.", "Check the clay, copper and road gear marks first. Then set both wheel and millstone in place.",
             "Anything after flour?", "Look at the remaining marks in Landfall. A mill doesn’t excuse a missed night, meal or casting."),
        )),
}
