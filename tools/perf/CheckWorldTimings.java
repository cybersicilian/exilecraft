package com.cybersicilian.exile_wilderness.client.gpu;

import static org.lwjgl.opengl.GL33C.*;

/** Called with the isolated flock check's live context. No level or game instance needed. */
public final class CheckWorldTimings {
    public static void run() {
        var test = new WorldTimings();
        int query = glGenQueries();
        boolean elapsed = glGetQueryi(GL_TIME_ELAPSED, GL_QUERY_COUNTER_BITS) > 0;
        if (elapsed) glBeginQuery(GL_TIME_ELAPSED,query);
        for (int frame=0;frame<48;frame++) {
            for (int i=0;i<=6;i++) test.mark(i);
            test.mark(-1);
        }
        test.mark(0);
        test.mark(2);
        test.mark(3);
        test.mark(-1);
        for (int i=0;i<6;i++) assert test.completed(i)==(i==2 ? 49 : 48);
        test.close();
        for (int i=0;i<6;i++) assert test.completed(i)==0;
        if (elapsed) {
            assert glGetQueryi(GL_TIME_ELAPSED,GL_CURRENT_QUERY)==query;
            glEndQuery(GL_TIME_ELAPSED);
        }
        glDeleteQueries(query);
        assert glGetError()==GL_NO_ERROR;
        System.out.println("World intervals, gaps, teardown and external query ownership OK");
    }
}
