"""Design experiment, not a Minecraft runtime. Supply xpotato-mc/design/environment."""
import importlib.util
from math import atan2, cos, hypot, pi, sin
from pathlib import Path
from random import Random
from statistics import median
import sys


def compare(samples):
    # Fixed: turn into the initial wind only. Tail: limited yaw at each sample.
    # Instant is a numerical ceiling. Neither moving rotor requires player input.
    fixed = yaw = None
    totals = [0., 0., 0.]
    longest = idle = 0
    for x,z in samples:
        speed = hypot(x,z)
        if not 2 <= speed < 16:
            idle += 1
            longest = max(longest, idle)
            continue
        idle = 0
        angle = atan2(z,x)
        if fixed is None:
            fixed = yaw = angle
        delta = (angle-yaw+pi)%(2*pi)-pi
        yaw += max(-pi/12,min(pi/12,delta))
        for i,axis in enumerate((fixed,yaw,angle)):
            component = x*cos(axis)+z*sin(axis)
            if component >= 2:
                totals[i] += min(1.,(component/5.)**3)
    return [100*t/len(samples) for t in totals],longest


def run(environment):
    spec = importlib.util.spec_from_file_location("resolution",environment/"resolution.py")
    model = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(model)
    assert compare([(0.,0.),(16.,0.)]) == ([0.,0.,0.],2)
    assert compare([(5.,0.),(-5.,0.)])[0] == [50.,50.,100.]
    assert compare([(3.,4.)]*5)[0] == [100.,100.,100.]
    rng=Random(42)
    rows=[]
    for i in range(64):
        x,z,t0=rng.randrange(-10000,10000),rng.randrange(-10000,10000),rng.randrange(48000)
        cache={}
        samples=[model.sample(x,z,t,32,200,cache)[1:] for t in range(t0,t0+24000,20)]
        rate,idle=compare(samples)
        rows.append(rate+[idle])
    print("Percent of continuous wheel strokes, then longest weather stop (20-tick intervals)")
    for name,col in zip(("fixed","tail","instant","stop"),zip(*rows)):
        col=sorted(col)
        print(f"{name:8} min={col[0]:.2f} median={median(col):.2f} max={col[-1]:.2f}")


if __name__=="__main__":
    run(Path(sys.argv[1]))
