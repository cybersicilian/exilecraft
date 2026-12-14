package com.cybersicilian.exile_wilderness.world.wayworks;

import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class PlanProbe {
    private static void check(boolean result) {
        if (!result) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        Path directory=Path.of(args[0]);
        var first=new PlanChoices(directory,e->{throw new AssertionError(e);});
        var worker=new CompletableFuture<Boolean>();
        check(!first.compiled("late",0,()->worker));
        worker.complete(true);
        check(!first.compiled("late",100,()->worker));
        var restart=new PlanChoices(directory,e->{throw new AssertionError(e);});
        check(!restart.compiled("late",100,()->{throw new AssertionError("late file replaced fallback");}));
        check(restart.compiled("already_saved",0,()->worker));
        check(!restart.compiled("failure",50,()->CompletableFuture.failedFuture(new IllegalStateException())));
        check(!restart.compiled("failure",50,()->worker));
        var offers=new AtomicInteger();
        var barrier=new CountDownLatch(8);
        try(var threads=Executors.newFixedThreadPool(8)) {
            var results=new java.util.ArrayList<Future<Boolean>>();
            for(int i=0;i<8;i++) results.add(threads.submit(()->{
                barrier.countDown();
                barrier.await();
                return restart.compiled("shared",100,()->{
                    offers.incrementAndGet();
                    return CompletableFuture.completedFuture(false);
                });
            }));
            for(var result:results) check(!result.get(5,TimeUnit.SECONDS));
        }
        check(offers.get()==1);
        System.out.println("late file, restart, existing design, failed helper and eight readers passed");
    }
}
