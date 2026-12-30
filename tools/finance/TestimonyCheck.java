package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Restless;
import java.util.UUID;

public final class TestimonyCheck {
    public static void main(String[] args) {
        var q=new DelveQuestData.Quest(11,0,1,2,3,"Ford","Edda","The flood","A stolen oar","Ivar",
                Restless.Wrath.UNEASY,22,"Ferrymen",1);
        UUID a=new UUID(0,1), b=new UUID(0,2);
        q.readings.enter(a,q,0,false);
        q.readings.enter(b,q,1,false);
        assert q.readings.sharedLines()==(DelveReadings.SCAR|DelveReadings.STORY);
        assert !q.readings.canTestify(a) && !q.readings.canTestify(b);
        q.readings.enter(a,q,1,false);
        assert q.readings.canTestify(a) && !q.readings.canTestify(b);
        System.out.println("PASS shared room lore cannot substitute for the returning officer’s two personal readings");
    }
}
