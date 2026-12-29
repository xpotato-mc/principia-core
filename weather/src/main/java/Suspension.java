package net.xpotato.ambience;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector4f;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Client thread only. One pendulum per top attachment. */
public final class Suspension {
    private static final Map<BlockPos,Bob> active=new HashMap<>();
    private static final List<Line> lines=new ArrayList<>();
    private static ClientLevel level;
    private static long scan=Long.MIN_VALUE;
    private record Line(BlockPos top,int length,boolean lamp) {}
    private static class Bob {
        long tick;
        double x,z,vx,vz,oldX,oldZ;
        Bob(long t){tick=t-1;}
        void step(long now,BlockPos top,double length,double gain,Wind wind){
            if(tick==now)return;
            double k=9.81/length;
            double drag=1.1/Math.sqrt(length);
            double phase=top.getX()*.31+top.getZ()*.17;
            double load=gain*(.78+.22*Math.sin(now*.11+phase)+.12*Math.cos(now*.23-phase));
            double mag=Math.min(1,wind.speed()/9)*load/Math.max(9,wind.speed());
            for(long t=Math.max(tick+1,now-4);t<=now;t++){
                oldX=x;oldZ=z;
                vx+=.05*(k*(wind.east()*mag-x)-drag*vx);
                vz+=.05*(k*(wind.south()*mag-z)-drag*vz);
                x+=vx*.05; z+=vz*.05;
            }
            tick=now;
        }
    }
    public static void clear(){level=null;active.clear();lines.clear();scan=Long.MIN_VALUE;}
    private static void enter(ClientLevel w){
        if(level!=w){clear();level=w;}
        long now=w.getGameTime();
        if(now%40==0 && clean!=now){active.values().removeIf(b->now-b.tick>80);clean=now;}
    }
    private static long clean=-1;
    private static Wind exposed(BlockPos p){
        if(!((Object)level instanceof Wind.Receiver r))return Wind.CALM;
        Wind wind=r.ambience$wind();
        double speed=wind.speed();
        if(speed<.1)return Wind.CALM;
        for(int i=1;i<=6;i++){
            var q=p.offset((int)Math.round(-i*wind.east()/speed),0,(int)Math.round(-i*wind.south()/speed));
            if(!level.hasChunkAt(q)||level.getBlockState(q).isSolidRender(level,q))return Wind.CALM;
        }
        return wind;
    }
    private static Bob motion(BlockPos p,int n,double gain){
        long now=level.getGameTime();
        Bob b=active.computeIfAbsent(p,key->new Bob(now));
        if(b.tick!=now)b.step(now,p,n,gain,exposed(p.below(n-1)));
        return b;
    }
    public static void sign(BlockPos p,PoseStack pose,float partial){
        var world=Minecraft.getInstance().level;
        if(world==null || !(world.getBlockState(p).getBlock() instanceof CeilingHangingSignBlock))return;
        enter(world);
        if(vertical(world.getBlockState(p.above())) || world.getBlockState(p.below()).getBlock() instanceof CeilingHangingSignBlock
            || world.getBlockState(p.above()).getBlock() instanceof CeilingHangingSignBlock)return;
        Bob b=motion(p,1,.16);
        pose.translate(.5,1,.5);
        pose.mulPose(Axis.ZP.rotation((float)(b.oldX+(b.x-b.oldX)*partial)));
        pose.mulPose(Axis.XP.rotation((float)(-b.oldZ-(b.z-b.oldZ)*partial)));
        pose.translate(-.5,-1,-.5);
    }
    private static boolean vertical(BlockState s){
        return s.is(Blocks.CHAIN)&&s.getValue(ChainBlock.AXIS)==Direction.Axis.Y && s.getFluidState().isEmpty();
    }
    private static boolean lamp(BlockState s){
        return (s.is(Blocks.LANTERN)||s.is(Blocks.SOUL_LANTERN))&&s.getValue(LanternBlock.HANGING)&&s.getFluidState().isEmpty();
    }
    private static void discover(BlockPos center){
        lines.clear();
        for(var p:BlockPos.betweenClosed(center.offset(-9,-7,-9),center.offset(9,9,9))){
            if(!level.hasChunkAt(p))continue;
            var s=level.getBlockState(p);
            if(!vertical(s)&&!lamp(s))continue;
            var above=level.getBlockState(p.above());
            if(above.is(Blocks.CHAIN)||!above.isFaceSturdy(level,p.above(),Direction.DOWN))continue;
            int n=0;
            while(n<12 && vertical(level.getBlockState(p.below(n))))n++;
            var end=level.getBlockState(p.below(n));
            if(lamp(end))lines.add(new Line(p.immutable(),n+1,true));
            else if(n>0 && end.isAir())lines.add(new Line(p.immutable(),n,false));
        }
        lines.sort(Comparator.comparingDouble(a->a.top.distSqr(center)));
    }
    public static void fill(Vector4f[] anchor,Vector4f[] tilt){
        for(var v:anchor)v.zero();
        var game=Minecraft.getInstance();
        if(game.level==null){clear();return;}
        enter(game.level);
        var eye=game.gameRenderer.getMainCamera().getPosition();
        long now=level.getGameTime();
        if(scan==Long.MIN_VALUE || now-scan>=10 || now<scan){discover(BlockPos.containing(eye));scan=now;}
        float f=game.getTimer().getGameTimeDeltaPartialTick(false);
        for(int i=0;i<Math.min(lines.size(),anchor.length);i++){
            var line=lines.get(i);
            var p=line.top;
            if(!level.hasChunkAt(p))continue;
            Bob b=motion(p,line.length,(line.lamp?.095:.13)/Math.sqrt(line.length));
            anchor[i].set((float)(p.getX()+.5-eye.x),(float)(p.getY()+1-eye.y),(float)(p.getZ()+.5-eye.z),line.length);
            tilt[i].set((float)(b.oldX+(b.x-b.oldX)*f),(float)(b.oldZ+(b.z-b.oldZ)*f),0,0);
        }
    }
}
