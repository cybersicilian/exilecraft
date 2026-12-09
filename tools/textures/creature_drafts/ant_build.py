#!/usr/bin/env python3
"""Ant draft: run python3 ant_build.py. Writes only the five ant JSON files.

Done: mirrored whole-pixel boxes, sampled concept colours, two closed grounded
clips. Body is approximately 2 x 2 x 7; legs, eyes and antennae extend it.
The sheet's large design is reduced to stepped boxes at tiny vanilla scale.
No texture painting, UV packing, game installation or Gradle in this stage.
"""
from __future__ import annotations
import copy
import itertools
import json
import math
from collections import Counter
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
ZERO = [0., 0., 0.]
IDENTITY = [[1.,0.,0.],[0.,1.,0.],[0.,0.,1.]]
DURATIONS = {'walk': .3, 'idle': 3.}
REQUIRED = {'root':None, 'thorax':'root', 'head':'thorax',
            'mandibles':'head', 'gaster':'thorax',
            **{f'antenna_{s}':'head' for s in ('l','r')},
            **{f'leg_{k}_{s}':'thorax' for k in ('front','mid','hind') for s in ('l','r')}}
SHARED = {'ink','bone','horn','fur_tint'}


def box(o, s):
    return {'origin':o, 'size':s, 'uv':[0,0]}


def geometry():
    bones, materials = [], {}
    def bone(n, p, pivot, cubes=(), material='ant_shell'):
        b = {'name':n, 'pivot':pivot}
        if p is not None:
            b['parent'] = p
        if cubes:
            b['cubes'] = cubes
            materials[n] = {'material':material}
        bones.append(b)
    def pair(stem, parent, pivot, cubes, material='ant_limb'):
        for side in ('l','r'):
            cs, ps = copy.deepcopy(cubes), pivot[:]
            if side == 'r':
                ps[0] *= -1
                for c in cs:
                    c['origin'][0] = -c['origin'][0]-c['size'][0]
            bone(f'{stem}_{side}', parent.format(s=side), ps, cs, material)
    bone('root', None, [0,0,0])
    bone('thorax','root',[0,1.5,0], [box([-.5,1,-1],[1,1,3])])
    bone('head','thorax',[0,2,-1], [box([-1,1.5,-3],[2,1,2])])
    pair('eye','head',[.5,2,-3], [box([0,1.5,-3.5],[1,1,1])], 'ink')
    bone('mandibles','head',[0,1.5,-3], [box([-1.25,1,-4],[1,1,1]),box([.25,1,-4],[1,1,1])], 'ant_limb')
    pair('antenna','head',[.5,2.5,-2.5], [box([0,2.5,-3],[1,1,1])])
    pair('antenna_tip','antenna_{s}',[.5,3,-3], [box([0,3,-4],[1,1,1])])
    bone('waist','thorax',[0,1.5,2],[box([-.5,1.5,2],[1,1,1])])
    bone('gaster','thorax',[0,2,3], [box([-1,1,3],[2,1,2]), box([-.5,2,3],[1,1,2]),
         box([-.5,.5,3],[1,1,2]), box([-.5,1,5],[1,1,1])], 'ant_gaster')
    for kind,z,dz in [('front',-.75,-.5),('mid',.25,0),('hind',1.25,.5)]:
        pair(f'leg_{kind}','thorax',[.5,1.5,z],
             [box([.5,1,z-.5],[1,1,1])])
        pair(f'tibia_{kind}',f'leg_{kind}_{{s}}',[1.5,1,z+dz],
             [box([1,0,z+dz-.5],[1,1,1])])
    desc={'identifier':'geometry.exile_core.ant','texture_width':64,'texture_height':64,
          'visible_bounds_width':2,'visible_bounds_height':1.5,'visible_bounds_offset':[0,.5,0]}
    return {'format_version':'1.12.0','minecraft:geometry':[{'description':desc,'bones':bones}]},materials


def add(a,b):
    return [x+y for x,y in zip(a,b)]


def mv(m,v):
    return [sum(a*b for a,b in zip(row,v)) for row in m]


def mm(a,b):
    return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rotation(angles):
    # GeckoLib model-space signs, applying Z then Y then X, as rat_build.py.
    x,y,z=map(math.radians,[-angles[0],angles[1],-angles[2]])
    cx,sx,cy,sy,cz,sz=math.cos(x),math.sin(x),math.cos(y),math.sin(y),math.cos(z),math.sin(z)
    return mm([[1,0,0],[0,cx,-sx],[0,sx,cx]],mm([[cy,0,sy],[0,1,0],[-sy,0,cy]],[[cz,-sz,0],[sz,cz,0],[0,0,1]]))


def transforms(bones,pose):
    out={}
    for b in bones:
        p=b['pivot']; v=pose.get(b['name'],{}); r=rotation(v.get('rotation',ZERO))
        t=add([a-c for a,c in zip(p,mv(r,p))],v.get('position',ZERO))
        pr,pt=out.get(b.get('parent'),(IDENTITY,ZERO))
        out[b['name']]=mm(pr,r),add(mv(pr,t),pt)
    return out


def corners(c):
    return itertools.product(*[(o,o+s) for o,s in zip(c['origin'],c['size'])])


def minimum(bones,pose):
    at=transforms(bones,pose)
    return min(mv(at[b['name']][0],p)[1]+at[b['name']][1][1]
               for b in bones for c in b.get('cubes',[]) for p in corners(c))


def burst(u,start,width):
    q=(u-start)/width
    return math.sin(math.pi*q)**2 if 0<=q<=1 else 0.


def pose_at(clip,u,bones):
    p={}; phase=2*math.pi*u
    def turn(n,x=0,y=0,z=0):
        p.setdefault(n,{})['rotation']=[x,y,z]
    if clip=='walk':
        for side,sign in [('l',1),('r',-1)]:
            for kind,group in [('front',1),('mid',-1),('hind',1)]:
                wave=math.sin(phase)*sign*group
                turn(f'leg_{kind}_{side}',y=20*wave,z=-sign*12*max(0,wave))
                turn(f'tibia_{kind}_{side}',x=12*wave)
            turn(f'antenna_{side}',y=sign*12*math.sin(phase))
        turn('gaster',x=4*math.sin(phase*2))
        turn('head',x=2*math.sin(phase*2))
    else:
        tap=burst(u,.12,.22)
        groom=burst(u,.55,.3)
        for side,sign in [('l',1),('r',-1)]:
            turn(f'antenna_{side}',x=135*tap,y=sign*8*math.sin(phase))
            turn(f'antenna_tip_{side}',x=15*tap)
        turn('antenna_l',x=135*tap,y=-30*groom)
        turn('leg_front_l',x=-65*groom,y=25*groom,z=-25*groom)
        turn('tibia_front_l',x=55*groom)
        turn('mandibles',x=10*math.sin(phase*6)*burst(u,.05,.4))
        turn('gaster',x=1.5*math.sin(phase))
    # Bake stance correction into root; independent serialized FK checks below.
    p['root']={'position':[0,-minimum(bones,p),0]}
    return p


def animations(bones):
    out={}
    for name,duration in DURATIONS.items():
        steps=round(duration*100)
        frames=[pose_at(name,i/steps,bones) for i in range(steps)]
        frames.append(copy.deepcopy(frames[0]))
        tracks={}
        for n in sorted({n for f in frames for n in f}):
            for ch in ('rotation','position'):
                values=[f.get(n,{}).get(ch,ZERO) for f in frames]
                if any(abs(x)>1e-9 for v in values for x in v):
                    tracks.setdefault(n,{})[ch]={f'{i/100:.2f}':[round(x,7) for x in v] for i,v in enumerate(values)}
        out[f'animation.ant.{name}']={'loop':True,'animation_length':duration,'bones':tracks}
    return {'format_version':'1.8.0','animations':out}


def ramps():
    # Frequent actual red/brown pixels only; background excluded. Select a
    # representative sampled pixel near each requested luminance, no mixing.
    with Image.open(HERE/'ant_raw.png') as im:
        assert im.size==(1536,1024)
        counts=Counter(im.convert('RGB').get_flattened_data())
    candidates=[rgb for rgb,n in counts.items() if n>=8 and rgb[0]>rgb[1]*1.4
                and rgb[1]>rgb[2]*1.25 and 15<rgb[0]<245]
    def sample(target):
        return min(candidates,key=lambda c:sum((a-b)**2 for a,b in zip(c,target)))
    targets={'ant_shell':[(60,17,8),(100,25,10),(150,40,15),(190,62,25),(225,100,50)],
             'ant_limb':[(40,15,8),(75,24,10),(110,35,15),(165,55,25)],
             'ant_gaster':[(45,14,7),(85,20,8),(130,32,12),(185,55,25),(235,125,75)]}
    result={n:[''.join(f'{v:02x}' for v in c) for c in sorted(set(map(sample,ts)),key=lambda c:sum(c))] for n,ts in targets.items()}
    for n,colors in result.items():
        assert 3<=len(colors)<=7
        assert all(tuple(bytes.fromhex(c)) in counts for c in colors)
        print(f'PASS sampled ramp {n}: {colors}')
    return result


def sampled_pose(clip,t):
    out={}
    for n,chs in clip['bones'].items():
        for ch,keys in chs.items():
            times=sorted(map(float,keys)); a=max(x for x in times if x<=t+1e-9)
            b=min((x for x in times if x>=t-1e-9),default=times[-1])
            av,bv=keys[f'{a:.2f}'],keys[f'{b:.2f}']; f=(t-a)/(b-a) if b>a else 0
            out.setdefault(n,{})[ch]=[x+(y-x)*f for x,y in zip(av,bv)]
    return out


def validate(geo,materials,colors,variants,anim):
    bones=geo['minecraft:geometry'][0]['bones']; by={b['name']:b for b in bones}
    assert len(by)==len(bones)
    for n,p in REQUIRED.items():
        assert by[n].get('parent')==p
        print(f'PASS required {n}: parent={p}, pivot={by[n]["pivot"]}')
    count=area=0; points=[]; seen=set()
    for b in bones:
        n=b['name']; assert set(b)<={'name','parent','pivot','cubes'}
        assert b.get('parent') is None or b['parent'] in seen
        seen.add(n)
        for c in b.get('cubes',[]):
            assert set(c)=={'origin','size','uv'} and c['uv']==[0,0]
            assert all(type(v) is int and v>0 for v in c['size'])
            assert all(math.isfinite(v) for v in c['origin'])
            w,h,d=c['size']; area+=2*w*d+2*h*(w+d); count+=1; points.extend(corners(c))
        if b.get('cubes'):
            assert materials[n]['material'] in set(colors)|SHARED
        if n.endswith('_r'):
            twin=by[n[:-1]+'l']; reflected=copy.deepcopy(twin)
            reflected['name']=n; reflected['pivot'][0]*=-1
            reflected['parent']=reflected['parent'].replace('_l','_r')
            for c in reflected.get('cubes',[]):
                c['origin'][0]=-c['origin'][0]-c['size'][0]
            assert b==reflected,n
    assert 8<=count<=45 and area<=4096
    extent=[(min(p[i] for p in points),max(p[i] for p in points)) for i in range(3)]
    assert extent[1][0]==0
    print(f'PASS symmetry, whole boxes: {count} cubes, sheet total {area}; rest extents {extent}')
    assert variants=={'ant':{'swap':{}}}
    for variant in variants.values():
        for a,b in variant['swap'].items():
            assert a in set(colors)|SHARED and b in set(colors)|SHARED
    assert set(anim['animations'])=={f'animation.ant.{n}' for n in DURATIONS}
    for name,clip in anim['animations'].items():
        assert clip['loop'] is True
        duration=clip['animation_length']; assert duration==DURATIONS[name.split('.')[-1]]
        for n,chs in clip['bones'].items():
            assert n in by
            for ch,keys in chs.items():
                assert ch in {'rotation','position'}
                times=sorted(map(float,keys)); assert times[0]==0 and times[-1]==duration
                assert all(0<b-a<=.050001 for a,b in zip(times,times[1:]))
                assert keys[f'{times[0]:.2f}']==keys[f'{times[-1]:.2f}']
                assert all(len(v)==3 and all(math.isfinite(x) for x in v) for v in keys.values())
        lows=[minimum(bones,sampled_pose(clip,i/200)) for i in range(round(duration*200)+1)]
        assert all(-.5<=y<=.5 for y in lows),(name,min(lows),max(lows))
        print(f'PASS {name}: {len(lows)} FK samples (0.005 s), lowest Y {min(lows):+.6f} .. {max(lows):+.6f}; loop closed')
    print('PASS variants, materials and JSON. Draft only; not installed or tested in game.')


def main():
    geo,mats=geometry(); colors=ramps()
    outputs={'ant.geo.json':geo,'ant.materials.json':mats,'ant.ramps.json':colors,
             'ant.variants.json':{'ant':{'swap':{}}},
             'ant.animation.json':animations(geo['minecraft:geometry'][0]['bones'])}
    for n,data in outputs.items():
        (HERE/n).write_text(json.dumps(data,indent=2)+'\n')
    validate(*(json.loads((HERE/n).read_text()) for n in outputs))


if __name__=='__main__':
    main()
