package net.xpotato.ambience;

/** Horizontal flow, m/s. +east is +X and +south is +Z. */
public record Wind(double east,double south) {
    public static final Wind CALM=new Wind(0,0);
    public double speed(){return Math.hypot(east,south);}
    public double strength(){return Math.min(1,Math.max(0,(speed()-.1)/8));}
    public int sourceX(){return speed()<.1 ? 0 : (int)Math.round(-4*east/speed());}
    public int sourceZ(){return speed()<.1 ? 0 : (int)Math.round(-4*south/speed());}
    public double dx(){return east*.05/Math.max(1,speed()/10);}
    public double dz(){return south*.05/Math.max(1,speed()/10);}

    public interface Receiver {
        void ambience$receive(float east,float south);
        Wind ambience$wind();
        boolean ambience$connected();
        void ambience$climate(float celsius,float humidity);
        void ambience$date(int day);
    }
    public static final class Filter {
        private Wind target=CALM, actual=CALM;
        private int age=61;
        public boolean connected(){return age<=60;}
        public void receive(float east,float south) {
            if (!Float.isFinite(east)||!Float.isFinite(south)||Math.hypot(east,south)>120) return;
            age=0;
            target=Math.hypot(east,south)<.1 ? CALM : new Wind(east,south);
        }
        public Wind advance(){
            if (age<61) age++;
            if (age>60) target=CALM;
            actual=new Wind(actual.east+.14*(target.east-actual.east),actual.south+.14*(target.south-actual.south));
            if (actual.speed()<.01 && target==CALM) actual=CALM;
            return actual;
        }
    }
}
