package dev.xpotato.mc.paper;

import static dev.xpotato.mc.paper.WritingPlan.*;

public final class WritingTest {
    static void check() {
        for (boolean creative : new boolean[]{false,true}) {
            for (boolean free : new boolean[]{false,true}) {
                for (int score = -1; score <= 5; score++) {
                    for (int sheets : new int[]{0,1,2,64}) {
                        for (int ink : new int[]{0,1,2,64}) {
                            if (decide(true, score, sheets, ink, creative, free) != RESTRICTED)
                                throw new AssertionError("restricted");
                            var plan = decide(false, score, sheets, ink, creative, free);
                            boolean eligible = score >= 3 && sheets > 0 && ink > 0;
                            boolean room = free || (!creative && (sheets == 1 || ink == 1));
                            boolean ok = switch (plan) {
                                case PAPER -> score < 0 || sheets == 0;
                                case BLEED -> sheets > 0 && score >= 0 && score < 3;
                                case INK -> sheets > 0 && score >= 3 && ink == 0;
                                case FULL -> eligible && !room;
                                case OFFHAND -> eligible && !creative && sheets == 1;
                                case INK_SLOT -> eligible && !creative && ink == 1;
                                case FREE_SLOT -> eligible && free;
                                case RESTRICTED -> false;
                            };
                            if (!ok) throw new AssertionError(plan);
                        }
                    }
                }
            }
        }
        System.out.println("Artisans writing contracts passed");
    }
}
