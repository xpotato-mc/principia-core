package dev.xpotato.mc;

import dev.xpotato.mc.domain.TimedJob;
import static dev.xpotato.mc.ContractTest.expect;
import static dev.xpotato.mc.domain.TimedJob.Phase.*;

final class TimedJobTest {
    static void run() {
        var recipe = new TimedJob.Recipe("test:job", 1, "test:raw", 3, "test:product", 2, 2, 3);
        var job = new TimedJob(recipe);
        expect(job.advance(true) && job.phase() == FIRST);
        for (int i = 0; i < 1000; i++) expect(!job.advance(false));
        expect(job.elapsed() == 1 && job.advance(true) && job.phase() == SECOND);
        job.togglePause();
        var saved = new TimedJob(recipe, job.id(), job.elapsed(), job.paused());
        expect(saved.id().equals(job.id()) && !saved.advance(true) && saved.elapsed() == 2);
        saved.togglePause();
        for (int i = 0; i < 3; i++) expect(saved.advance(true));
        expect(saved.phase() == READY && !saved.advance(true) && saved.elapsed() == 5);
        try {
            new TimedJob(recipe, job.id(), 6, false);
            throw new AssertionError("excess progress accepted");
        } catch (IllegalArgumentException expected) { }
    }
}
