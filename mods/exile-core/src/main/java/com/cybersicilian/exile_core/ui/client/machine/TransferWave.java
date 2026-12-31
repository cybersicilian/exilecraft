package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;

/** A recent change in one reservoir excites its free surface. A new identity,
 * capacity or link has no transfer history. The local clock is in milliseconds. */
record TransferWave(long disturbed,double energy,double phase) {
    static final TransferWave STILL=new TransferWave(0,0,0);

    TransferWave observe(PanelResource before,PanelResource after,long now,double pace) {
        if(before==null || after==null || !before.sameChannel(after) || after.empty())return STILL;
        if(before.amount()==after.amount())return this;
        double amount=abs((double)after.amount()-before.amount())/max(1,after.capacity());
        return new TransferWave(now,min(1,.44+24*amount),turn(now,pace));
    }
    double impulse(double now) {
        if(energy==0 || now<disturbed)return 0;
        double f=energy*exp(-(now-disturbed)/520.);
        return f<.001?0:f;
    }
    double turn(double now,double pace) {
        if(energy==0 || now<disturbed)return 0;
        double cycle=phase+min((now-disturbed)*.001,.52*log(energy/.001))*pace;
        return cycle-floor(cycle);
    }
}
