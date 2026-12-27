import os
import numpy as np
from PIL import Image
ROOT=os.environ.get('SKIM') or os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'../..'))
ART=ROOT+'/app/src/main/assets/art'
os.makedirs(ART,exist_ok=True)
import sys;sys.argv=['x',ART]
from pack import *
S={}
SETS=eval(open('sets.txt').read())
for name,items in SETS['atlas'].items(): S[name]=atlas(name,items)
for name,f in SETS['tile'].items(): print(name,save(rgba(f),name,86)//1024,'KB')
o=['package io.github.capsopasme.decay.game;','','/** 图集里每个零件的位置，由 tools/sculpt/build.py 写出来，别手改。{@link #AT} 每行：图集、x、y、宽、高、落脚点 x、y */','final class Cut {']
n=0;rows=[]
names=list(S)
for ai,a in enumerate(names):
    for r in S[a]:
        nm=r[0].split('_',1)[1] if '_' in r[0] else r[0]
        pre={'a':'MOOR_','b':'SEA_','c':'GLOW_','d':'FROST_','h':'BANE_'}.get(r[0][0].lower(),'') if '_' in r[0] else ''
        o.append(f'    static final int {pre+nm} = {n};');n+=1;rows.append('{%d, %s}'%(ai,', '.join(str(v)+'f' for v in r[1:])))
o+=['    static final String[] SHEETS = {%s};'%', '.join('"%s"'%a for a in names),'    static final float[][] AT = {','            '+',\n            '.join(rows)+'};','}','']
open(ROOT+'/app/src/main/java/io/github/capsopasme/decay/game/Cut.java','w').write('\n'.join(o))
