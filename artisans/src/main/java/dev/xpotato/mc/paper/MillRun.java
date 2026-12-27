package dev.xpotato.mc.paper;

/** The two integers stored on the mill are sufficient to reconstruct its entire contents. */
record MillRun(int loads, int strokes) {
    static final int CAPACITY=4, PER_LOAD=5, INTERVAL=20;
    static final MillRun EMPTY=new MillRun(0,0);
    MillRun {
        if (loads<0 || loads>CAPACITY || strokes<0 || strokes>loads*PER_LOAD)
            throw new IllegalArgumentException("Invalid mill contents");
    }
    static MillRun load(int available) {
        return new MillRun(Math.min(CAPACITY,available/3),0);
    }
    int completed() { return strokes/PER_LOAD; }
    int paddy() { return (loads-completed())*3; }
    int rice() { return completed()*2; }
    int bran() { return completed(); }
    boolean pending() { return completed()<loads; }
    MillRun advance(boolean powered) {
        return powered && pending() ? new MillRun(loads,strokes+1) : this;
    }
}
