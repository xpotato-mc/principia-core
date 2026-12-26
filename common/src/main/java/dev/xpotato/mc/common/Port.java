package dev.xpotato.mc.common;

import dev.xpotato.mc.domain.Planner;

/** One server-owned operation. No plan is accepted from a client. */
public interface Port {
    Planner.Input observe();
    Planner.Result prepare();
    boolean tryCommit(Planner.Plan plan);

    default Planner.Result processOne() {
        var result = prepare();
        if (result instanceof Planner.Plan plan && !tryCommit(plan)) return Planner.Reason.STALE;
        return result;
    }
}
