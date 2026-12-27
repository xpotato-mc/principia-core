package dev.xpotato.mc.paper;

/** Select the destination before spending the paper, ink or brush durability. */
enum WritingPlan {
    RESTRICTED, PAPER, BLEED, INK, FULL, OFFHAND, INK_SLOT, FREE_SLOT;

    static WritingPlan decide(boolean restricted, int score, int sheets, int ink, boolean creative, boolean space) {
        if (restricted) return RESTRICTED;
        if (score < 0 || sheets < 1) return PAPER;
        if (score < 3) return BLEED;
        if (ink < 1) return INK;
        if (!creative && sheets == 1) return OFFHAND;
        if (!creative && ink == 1) return INK_SLOT;
        return space ? FREE_SLOT : FULL;
    }
}
