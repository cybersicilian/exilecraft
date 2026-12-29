package com.cybersicilian.exile_legends.emporium;

import java.util.List;

/** One numbered article per leaf. A narrow viewport can add continuations without changing the bookmark. */
final class BoulContract {
    private BoulContract() {}

    static boolean complete(java.util.BitSet pages) { return pages.nextClearBit(0) >= PAGES.size(); }
    static boolean record(java.util.BitSet pages,int leaf) {
        if (leaf < 0 || leaf >= PAGES.size() || pages.get(leaf)) return false;
        pages.set(leaf);
        return true;
    }

    static final List<String> PAGES = List.of("""
            General Release, Particular Apology and Deed of Absolute Buck-Passing

            1. Parties

            This instrument binds you, hereafter the Purchaser, and Rhev Boul, hereafter a perfectly disinterested witness.

            The other Boul named in the letterhead is the witness’s firm. The two have never met in a professional capacity, although they share a bath.
            """, """
            2. Capacity

            By signing you certify that you are of sound mind. By purchasing you introduce evidence to the contrary. The parties agree to overlook the discrepancy.

            Should two minds occupy the same head, the one wearing the hat has the casting vote. Silence from the other is an internal matter.
            """, """
            3. Consideration

            The Purchaser gives precisely the price on the selected card. Rhev has also given the matter considerable thought. The latter is non-refundable.

            An offer of “anything” shall be read narrowly. The last time we gave it its ordinary meaning we acquired a troublesome interest in the sea.
            """, """
            4. Delivery

            Delivery is complete upon receipt by the Purchaser, the Purchaser’s bag or any mouth the bag has recently developed.

            Persons taking delivery through a third party should ascertain, in advance, which party has the teeth.
            """, """
            5. Condition

            All goods are sold as is, as was, or as the moon shall shortly have them. A thing in two states is a single thing for warranty purposes and two for postage.

            A parcel marked “This Side Up” is to be turned until the printing ceases to move. Allow several hours for a stubborn side.
            """, """
            6. Inspection

            The Purchaser has had ample opportunity to inspect the goods. The goods have inspected the Purchaser. Their findings remain confidential.

            One may request a copy of the findings. The goods have instructed us to resist such a request to the fullest extent of the law.
            """, """
            7. Title

            Rhev warrants that he has a good title. It is Purveyor of Mystical Supplies and Sundries. He makes no such representation concerning the goods.

            Title shall pass at the counter. The little crown above the counter is a separate title and has already passed through six families.
            """, """
            8. Release

            The Purchaser releases Rhev, his heirs, assigns, reflections, understudies and the fish from all liability for injury, loss, embarrassment or sudden promotion to a hereditary office.

            This includes any loss of dignity in the course of seeking compensation for the original loss of dignity. Counsel regrets the need to be specific.
            """, """
            9. Fish

            For the avoidance of doubt, the fish is an independent contractor. Its hours, location and suspension from the ceiling are entirely of its choosing.

            A contrary finding would entitle it to a chair, sick pay and a share of the tips. Please consider what you are doing.
            """, """
            10. Advice

            Statements beginning with “between ourselves” are advertising. Statements beginning with “duck” are time-sensitive and should be acted upon before consultation with counsel.

            Advice given by the skull is privileged. The basis of the privilege is that it has, demonstrably, been through this before.
            """, """
            11. Color

            Where the price is color sight, the Purchaser may keep black, white and all intervening grays. The word orange remains available for use in relation to fruit.

            Any difficulty distinguishing the two bottles beside the bed should be addressed before completion. Both are labelled. Both labels say Red.
            """, """
            12. Perpetuity

            A boon surrendered is gone for good. A subsequent birthday, resurrection, change of hat or ingenious spelling of the Purchaser’s name does not revive it.

            An application to regain a surrendered gift will be returned with the word “permanent” circled in a hand the size of a dinner plate.
            """, """
            13. Defects

            Any defect disclosed in the final terms forms part of the goods. Removal of a defect constitutes partial consumption and voids all remaining promises, had there been any.

            For services in the Meat Lab the Purchaser is also the merchandise. A flaw once excised becomes the property of the Emporium. Should it write to you, please do not enclose a return address.
            """, """
            14. Fitness for purpose

            Rhev has made no inquiry into the Purchaser’s purpose. In two instances he expressly asked the Purchaser to stop explaining it.

            The interrupted explanation is held under seal in the western wing. On warm days it can be heard asking for a length of rope.
            """, """
            15. Timepieces

            A clock is accurate whenever the time it indicates occurs. Its duty to indicate that time simultaneously is expressly excluded.

            Complaints about a missing hour must be filed during that hour. The counter is staffed throughout, for your convenience.
            """, """
            16. Lost property

            Property left on the premises becomes found property. The finder is Rhev. This clause records a finding of fact.

            A person claiming to have lost themselves must furnish proof of a previous address and a reasonably recent description from the inside.
            """, """
            17. Heirlooms

            The exhibits are impressions. Any resemblance to an ancestor of the Purchaser is a matter to be raised with that ancestor, in writing, with a shovel.

            The gallery accepts corrections to family trees. Please shake all relatives out of the branches before bringing the tree indoors.
            """, """
            18. Agency

            No promise made by the door shall bind the proprietor. The door has exceeded its authority before and been severely unhinged.

            Any invitation to “come in” is valid for the direction in which it was made. The reverse journey is covered by a separate invitation to get out.
            """, """
            19. Force majeure

            Neither Rhev nor his premises shall be liable for acts of gods, minor gods, major clerks, weather indoors, unseasonable Tuesdays or an accumulation of reasonable doubts.

            A calamity within Rhev’s control shall be deemed outside it from the instant at which he loses control. That instant generally comes first.
            """, """
            20. Returns

            A return must be made at the same door. For the protection of customers, the Emporium never opens at the same door twice.

            The returns clerk continues to report an exemplary record. His salary is reviewed each year in the light of this achievement.
            """, """
            21. Notice

            Complaints must be lodged in the little brass box beneath the counter. The box is a furnace. A warm response is guaranteed.

            A written complaint should be folded small. A complaint concerning the size of the aperture should be folded smaller.
            """, """
            22. Disputes

            Every dispute shall be referred to a neutral arbitrator chosen by lot. Each lot bears the name of the fish. The fish has declined to comment.

            A party may challenge the arbitrator for bias. The challenge shall be put to the fish in a clear, steady voice with both hands visible.
            """, """
            23. Venue

            Proceedings shall be brought in the county in which the Emporium stood when served. Process servers are requested to knock gently and keep up.

            In the event that the county has since sunk, the court will sit at low tide. Wear something with a pocket for the verdict.
            """, """
            24. Legal costs

            Each party bears its own costs. The Purchaser additionally bears Rhev’s costs, leaving Rhev free to bear his own with dignity.

            Costs include the hire of one expert to explain the bill and, should that fail, a second expert to console the first.
            """, """
            25. Severability

            If a clause is struck out the others remain in force. If the Purchaser is struck out, kindly pass this document to the next of kin.

            If a severed provision continues to move, cover it with a glass and slip a postcard underneath. It will be collected in the morning.
            """, """
            26. Entire agreement

            This document supersedes every prior agreement except the little one stitched into the binding. Counsel has been unable to persuade it to come out.

            A rustling noise during negotiations indicates that the little agreement would like the floor. It has had the floor since Wednesday.
            """, """
            27. Definitions

            “You” means the person standing at the counter. Counsel has been asked to clarify whether it includes the person slightly behind and above that person, looking over the same shoulder.

            Counsel turned round. There was nobody there. We shall proceed on that basis.
            """, """
            28. Ordinary Wear

            Ordinary wear includes fraying, fading, spontaneous plumage and the thinning of a handle where it is habitually gripped by something invisible.

            An invisible occupant shall be asked to shift its grip occasionally so the wear is evenly distributed.
            """, """
            29. The Price on the String

            The written price is personal to the reader. Two readers comparing the same tag are examining two separate commercial propositions conducted on opposite sides of an extremely thin piece of paper.

            Kindly cease pulling. The paper is the only thing keeping the propositions apart.
            """, """
            30. Public Display

            The shopkeeper may arrange the goods in order of value, height, venom or willingness to be looked at. The latter order may change during inspection.

            A customer offended by their place in the arrangement should step away from the shelf.
            """, """
            31. Quiet Enjoyment

            The Purchaser is entitled to enjoy the goods quietly. A corresponding undertaking was put to the goods but returned unsigned in a very loud envelope.

            Nothing in this paragraph authorises the kazoo to represent itself as a member of the brass section.
            """, """
            32. The Kazoo

            The instrument is supplied in the key of the person blowing it. A disagreement between that person and a third party concerning the key is a domestic dispute.

            Our survey of the neighbourhood found unanimous support for a change of key. The locks have been changed accordingly.
            """, """
            33. Musical Rights

            All performances in the vicinity of livestock are given at the performer’s risk. An audience which remains behind a closed gate has not necessarily consented to an encore.

            The goat’s application for an injunction is attached by the teeth.
            """, """
            34. The Flamingo

            A lawn ornament which attracts a business to the premises does not thereby become a partner in that business. Standing on one leg is insufficient evidence of financial exposure.

            The ornament has produced bank statements. We are taking instructions.
            """, """
            35. Attractive Nuisance

            A mirrored ball may attract dancers, moths and certain very junior gods of the harvest. The Purchaser undertakes to provide water and an unobstructed route home.

            Anyone still dancing on the following morning is presumed to live there.
            """, """
            36. Inspection of Mirrors

            A reflection waving after the Purchaser has stopped is exercising its right to a separate farewell. Kindly allow proceedings to conclude.

            A reflection that leaves first has given notice. The vacancy will be advertised in the opposite window.
            """, """
            37. Concerning Left Hands

            Where a mirror supplies a second left hand, either hand may be returned for exchange if the Purchaser can establish which hand was originally the right one.

            The sworn statement must be signed with that hand.
            """, """
            38. Specimens

            Anything preserved in spirit is sold by the bottle. A specimen asking to be sold by the hour is negotiating an employment contract behind our backs.

            Please indicate the jar discreetly. The union has eyes in several of them.
            """, """
            39. Contents Under Pressure

            A cork which has reached the ceiling has discharged its duty to warn. No additional duty arises in respect of its return to earth.

            Our estimate of the time available to read this provision was, on reflection, optimistic.
            """, """
            40. Bottle Deposits

            The labelled deposit is repayable on receipt of the original empty bottle, together with whatever was occupying the empty part when it left the shop.

            Air taken from a different bottle is readily detected by the committee. They have an excellent nose between them.
            """, """
            41. Apothecary Measures

            A teaspoon means the spoon which comes to hand when the patient asks for tea. If two spoons come to hand, consult the patient’s will.

            The large spoon is for external use, principally on the lid of the small spoon drawer.
            """, """
            42. Side Effects

            Unwanted effects occurring on the front or back of the body remain side effects within the meaning of this instrument.

            A request to abolish the distinction was narrowly defeated by the people on the other side.
            """, """
            43. Borrowed Strength

            The return of borrowed muscle shall take place in the condition in which it was lent, reasonable trembling excepted. Do not attempt to post it loose.

            The postmaster has been quite firm about this since the incident with the sorting arm.
            """, """
            44. The Inner Bell

            Where a fitting causes the bearer to shine through walls, the bearer shall obtain the consent of all persons whose walls are to be shone through.

            A wall’s silence is insufficient. We have on file several very articulate walls.
            """, """
            45. Lead Lining

            A reduction in speed is measured against the Purchaser as they were immediately before picking the article up. Please send that person ahead to mark the finish.

            Our official timekeeper is bringing up the rear and expects to arrive shortly before last winter.
            """, """
            46. Appetite

            An article described as hungry may elect to exercise its appetite through the person carrying it. The article’s share of any meal shall be deducted before division.

            If the plate is empty the division has been performed correctly.
            """, """
            47. Fingers

            Items are tested against a standard hand containing five fingers in the usual order. We shall require a diagram if yours depart from this arrangement.

            An earlier edition said “any order.” The draftsman is still learning to button his coat.
            """, """
            48. Sale by Weight

            All weights are certified at the counter. A heavier conscience on leaving is evidence that the scales have been left behind and have no further jurisdiction.

            The scales wish it recorded that they warned you.
            """, """
            49. Loose Beads

            A loose bead which rolls beneath the till may be recovered on presentation of a second bead demonstrating its probable direction of travel.

            The till is now accepting applications for a third bead to lead the search.
            """, """
            50. Change

            Change may be counted in the presence of a witness. Counting the witness is permissible only where the witness has been tendered as part payment.

            The fish has a very high opinion of its own denomination.
            """, """
            51. Exchange Rates

            A quotation from another customer concerns their lungs, childhood, colouring and future prospects. These differ materially from yours, however much you may resemble one another from behind.

            Even identical twins have different views on which of them should pay.
            """, """
            52. Breath

            Any air retained in the lungs upon surrender of the gift of diving may be used in the ordinary course of surfacing. Further generous extensions of breath cease with the sale.

            Take the long way up at your own discretion. The short way has better reviews.
            """, """
            53. Deep Water

            For purposes of this agreement water becomes deep where the last toe leaves the bottom. This definition travels with the toe.

            Where the bottom leaves first, please have the decency to notify the people behind you.
            """, """
            54. Silver Tongues

            The precious metal in a silver tongue is valued by the weight of promises it can support. Statements about its value made by the tongue itself are disregarded.

            A remarkable offer was made just before removal. Unfortunately the proprietor cannot now be persuaded to honour it.
            """, """
            55. Reputation

            The Purchaser may acquire a reputation without taking physical delivery of it. Delivery to the nearest interesting neighbour completes our obligation.

            The neighbour has confirmed receipt and is already making copies.
            """, """
            56. Eyesight

            When collecting a distant view we leave the intervening countryside in place. The public has a right of way over most of it.

            A mountain which appears to have gone missing should be approached until the matter resolves itself.
            """, """
            57. Night Vision

            The surrender of a talent for seeing by moonlight conveys no interest in the moon. It has separate representation and an exceptionally long lease.

            The moon’s solicitors work in phases. Replies can take a month.
            """, """
            58. Lucky Objects

            Evidence that a lucky object failed to avert an accident must be accompanied by a description of the worse accident which would have occurred without it.

            We have never received the second description. Sales remain brisk.
            """, """
            59. A Spare Life

            Any reference to a second chance is to be construed as an opportunity to make the same mistake with the benefit of experience.

            Experience may be collected from the green lights hovering near the first mistake.
            """, """
            60. Stairs

            A staircase ending in midair is delivered complete. The steps between its end and the ground are a matter for the Purchaser and the ground to settle.

            The ground has never been known to leave a matter unsettled.
            """, """
            61. Parquet

            Each strip of flooring belongs to a different year of the same tree. An injury sustained across two strips must be reported to both years.

            The earlier year may require a brief account of what a shop is.
            """, """
            62. The Western Wing

            The western wing is botanical. Its use of the word “wing” is without prejudice to any future application for permission to fly.

            If the windows begin moving downwards, grasp a root and await further particulars.
            """, """
            63. The Eastern Wing

            The clocks in the eastern wing are set to local time. Each clock constitutes a locality. Travel between localities is at the visitor’s expense.

            The smallest clock currently observes a half holiday in honour of the invention of the minute.
            """, """
            64. The Brass Orrery

            The small green body at the centre may occasionally look directly at the Purchaser. Looking back creates no tenancy, marriage or navigational obligation.

            Please do not wink. Our last attempt to establish what that creates is now in its ninth year.
            """, """
            65. Treasure in Suspension

            A jewel floating above an open coffer is deemed to be inside the coffer for insurance purposes. The space between is included in the valuation.

            Removal of the space alone will be prosecuted as a particularly ingenious theft.
            """, """
            66. Keys

            Every key offered here fits at least one lock. The proprietor’s obligation to disclose the location of the lock expired when the locksmith swallowed the address.

            The locksmith reports that he can feel the street but has yet to make out the number.
            """, """
            67. Confidentiality

            A secret disclosed in the course of payment will be kept in strict confidence by all persons present, with the customary exception of the books.

            The books are bound individually. A collective undertaking proved impractical.
            """, """
            68. Library Fines

            A book returned with a different ending is overdue until the missing ending is supplied. We accept an ending of comparable length and emotional consequence.

            “And then he died” has been received on three occasions. Kindly vary the cause.
            """, """
            69. Moving Pictures

            Persons in portraits may leave their frames for meals, exercise and the giving of evidence. An empty landscape is to be enjoyed in their absence.

            Do not fill in the empty place. The gentleman in the blue coat is only in the lavatory.
            """, """
            70. Personal Effects

            A customer’s shadow shall be kept beside its owner or folded over the arm. Shadows left unattended near the lamps may be stretched for display.

            We can take them in at the waist. Alterations to the hour are extra.
            """, """
            71. Accounts in Arrears

            A debt incurred tomorrow may fall due yesterday if purchased from the clock room. Interest will accrue during the interval in which no debt existed.

            The bank describes this interval as its most productive quarter.
            """, """
            72. Notice of Length

            The remainder of this instrument was prepared on the understanding that nobody would reach it. Several pages contain statements which we should prefer to withdraw.

            If you are a customer, please go back. If you are the typesetter, your invoice is in dispute.
            """, """
            73. The Mouse

            A small white arrow has been observed crossing the instrument in defiance of gravity. Counsel attributes this to a mouse living underneath the counter.

            If the mouse is being directed by some larger intelligence, we invite that intelligence to keep it away from the signature until it has finished reading.
            """, """
            74. Page Turning

            The Purchaser may turn a page by means of the little arrow below. The question of who turns the Purchaser towards the little arrow has been referred to the theological department.

            There is no theological department. One of the clocks agreed to think about it.
            """, """
            75. The Observer

            In the event that a person outside the room is looking through the eyes of the Purchaser, each shall be liable for the other’s conduct.

            The person outside the room has had a drink quite recently. Would it kill them to let the person in the room have one?
            """, """
            76. Windows

            An allegation that the whole establishment exists inside a window was dismissed upon inspection of the window over the counter, which contains only a moon.

            The allegation has since been amended to refer to a larger window. The moon requests particulars.
            """, """
            77. Rounding

            The apparent absence of curved surfaces is an economy in the construction of the premises. Nothing may be inferred about the shape of the world from the shape of the cheese.

            The cheese was once round. Our mason apologises.
            """, """
            78. The Fourth Wall

            The western, eastern and northern walls are included in the lease. The fourth wall was removed at the request of a party who wished to see what was going on.

            A pair of enormous eyes has been looking through the opening ever since. Please refrain from pointing.
            """, """
            79. Adjournment

            A customer who stands perfectly still for several days may have been called away to dinner. Possession of the body shall remain with the customer during the adjournment.

            Rhev may arrange small objects on the head for safekeeping. No photograph shall be admitted in evidence.
            """, """
            80. Suspension of Time

            During any interval in which everything stops except the writing, the writing is to continue earning its usual rate of pay.

            The fish claims it can still think during these intervals. This is the first claim of its kind from the fish under any circumstances.
            """, """
            81. Errors of Scale

            If the letters become very large, the Purchaser has either brought the instrument closer to the face or altered a law of nature accessible only through a small grey button.

            In the second event we should like to know whether there is a similar arrangement for rent.
            """, """
            82. The Invisible Orchestra

            The musicians occasionally audible in an empty field have never submitted a bill. We accordingly deny the existence of the orchestra pending an inquiry into its rates.

            Anyone finding a cellist beneath a meadow should put the turf back exactly as it was.
            """, """
            83. On Repetition

            A shopkeeper repeating the same sentence word for word on consecutive visits is adhering to an approved form of address.

            A shopkeeper repeating the same sentence word for word on consecutive visits is adhering to an approved form of address.
            """, """
            84. Correction

            The second paragraph on the preceding page was inserted by an unknown hand. The first paragraph was inserted by the same hand a very small interval earlier.

            The hand is paid by the page. We are beginning to understand the arrangement.
            """, """
            85. Witness Protection

            Persons whose names appear in little floating letters above their heads may apply for anonymity by crouching behind a sufficiently high counter.

            The letters have declined to sign a confidentiality agreement. They say the work would be inconsistent with their purpose.
            """, """
            86. The Small Cross

            A small cross appears wherever the Purchaser intends to look. Its presence on the proprietor’s forehead during negotiation is discourteous, particularly while holding an axe.

            If it follows your gaze to this very sentence, kindly accept our apologies for having drawn attention to it.
            """, """
            87. Head Office

            Correspondence directed to “the people who made all this” has invariably arrived on the proprietor’s desk. He is flattered, bewildered and unwilling to assume responsibility for mountains.

            The mountains have filed a separate denial.
            """, """
            88. Terms of Existence

            The Purchaser acknowledges the possibility that a sufficiently distant village ceases doing business until somebody walks near it again.

            Our branch there has reported the same excellent afternoon for eleven years.
            """, """
            89. Storage

            Nine articles may be kept close to hand at all times. All further articles are apparently kept somewhere behind the Purchaser, including doors, anvils and a substantial quantity of stone.

            Before sitting down please give the chair a fair account of the situation.
            """, """
            90. Emergency Exit

            The word Escape, where found above the left hand of a person outside the room, is a proposal rather than a guarantee.

            The person inside the room is reminded that the door is behind them.
            """, """
            91. Evidence

            A perfectly accurate picture of these premises may be obtained without the aid of a painter. The proprietor asks that his ears be given reasonable advance notice.

            Our last application for the destruction of such a picture resulted in the production of three identical pictures of the application.
            """, """
            92. Amendments

            A correction made to the fabric of the world during the night shall be deemed always to have been the case. Persons retaining earlier memories must return them in the morning.

            The old floor was never checkered. Counsel would nevertheless like to know who has taken the squares.
            """, """
            93. Support

            A report that a customer has fallen through the world must include the precise steps taken to reproduce the difficulty.

            For the avoidance of further expense the steps may be described in writing. The previous clerk was excessively conscientious.
            """, """
            94. Duplicates

            If the Purchaser encounters a second version of these premises in which all the events of the afternoon are proceeding differently, complaints must be addressed to the appropriate Rhev.

            I have seen the other fellow’s prices. I would complain too.
            """, """
            95. The Great Ledger

            At irregular intervals somebody makes an exact copy of the entire world and puts it somewhere safe. The shop requests that its outstanding invoices be included.

            We have received assurances about the invoices and no assurances whatsoever about the somewhere.
            """, """
            96. Restoration

            The proprietor has a recurring dream in which a sale is concluded, the Purchaser disappears and the afternoon begins again with the Purchaser asking rather better questions.

            No inference of prior knowledge shall be drawn from the proprietor having the answer ready this time.
            """, """
            97. Use of Names

            If a word such as “Kazoo” suddenly appears as a long string of smaller words separated by dots, the small words are the instrument’s full legal name.

            It was christened in a hurry. Its godparents were two drawers and a filing system.
            """, """
            98. Audience

            A person reading over your shoulder is deemed to have inspected the goods and to share in the embarrassment of reaching this page voluntarily.

            If you just looked behind you, please tell them the next paragraph is private.
            """, """
            99. Private Paragraph

            We have lost the little key to the cupboard containing the last page. Continue turning at roughly your present speed while somebody gets a screwdriver.

            Thank you for your patience. You may tell the person behind you that it concerned tax.
            """, """
            100. Due Diligence

            The customary period of consideration is the time between identifying the largest button and pressing it. The Purchaser has materially exceeded that period.

            We would offer a seat, except that most people who get this far appear to be sitting already.
            """, """
            101. Interest on Reading

            The time spent reading this agreement accrues to the benefit of the reader. The shop asserts no right to reclaim it, having been advised that this would entail returning it.

            We draw particular attention to the extraordinary value of the last ten minutes, which are no longer available anywhere.
            """, """
            102. Suspicious Conduct

            A reader proceeding in numerical order shall be watched discreetly. A reader going backwards to check a reference shall be offered employment.

            A reader making corrections in red ink is to be given my chair. I have had quite enough of this.
            """, """
            103. The Prize

            An obscure provision in the articles of the firm requires the proprietor to reward a customer who examines this instrument in its entirety.

            Our lawyers consider the provision unenforceable. Unfortunately one of them read the instrument in its entirety to establish this and successfully claimed the reward.
            """, """
            104. The Fine Print

            The object payable under the preceding article is a little gilt lens mounted on a length of red silk. It is worn as an accessory. Looking through the lens is optional.

            Its previous owner read three languages, counted change at a glance and died of knowing precisely what was in his sausages.
            """, """
            105. No Purchase Necessary

            The reader need purchase nothing. This sentence survived six attempts at deletion, one small fire and an appeal to the person who appears to be moving the mouse.

            We would be grateful if that person confined their attention to the remaining pages.
            """, """
            106. Award Procedure

            The accessory is payable once to each reader. A reader with full pockets may make space and return to the final page. The clerk will keep their place.

            The proprietor is expressly forbidden to make a second contract a condition of receiving the award. A draft of that contract is available on request.
            """, """
            107. Statement of the Fish

            I have read the foregoing instrument. I object to my characterisation throughout. In particular I have a chair and have always had a chair.

            Signed with a damp round mark and witnessed, to the considerable surprise of the parties, by the chair.
            """, """
            108. Final Opinion

            In the opinion of counsel the foregoing provisions afford the proprietor all the protection which it is possible to obtain by writing things down.

            The protection afforded by running away remains considerably greater. The proprietor has been advised to keep the door within reach.
            """, """
            109. Fine print

            The fine print has been enlarged for your convenience. A smaller copy is available to anyone wishing to know what we were trying to hide.

            The smaller copy has been mounted in the lens awarded for reading this agreement. The first thing one can make out is an apology for the size of the copy.
            """, """
            110. Further assurances

            The Purchaser acknowledges that Rhev has repeatedly said “it’ll be fine.” The statutory minimum is twice.

            For the benefit of readers who have come directly to this page, it’ll be fine. It’ll be fine. The formalities are now complete.
            """, """
            111. Counterparts

            The original shall be retained by the Emporium. The Purchaser may consult this copy at any subsequent visit. No additional eyes will be charged for reading it.

            The third copy is for whoever is looking through your eyes. If there is nobody there we should be much obliged if nobody would stop turning the pages.
            """, """
            112. Execution

            The signature below accepts this release and the single purchase shown. Future bargains require fresh consent. Rhev’s signature appears on the reverse of the moon.

            In the event of a sale the receipt will say exactly what has happened. The reader is invited to compare that account with their expectations in private.

            Witnessed by the fish, under protest.
            """);
}
