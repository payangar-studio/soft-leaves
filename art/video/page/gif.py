"""Makes out/<clip>.gif from out/page-<clip>.mp4: gif.py <clip> <fps> <width> <colours> <threshold> [start end, in seconds]

Pixels that hardly change from one image to the next are held: clouds, grass and compression noise weigh more than the
action otherwise. Above the threshold (0 to 255) a pixel changes. Needs numpy and pillow.
"""
import glob, os, shutil, subprocess, sys, tempfile

import numpy as np
from PIL import Image

V=os.path.dirname(os.path.abspath(__file__));F=[V+'/node_modules/.bin/remotion','ffmpeg','-y','-hide_banner','-loglevel','error']
c,fps,w,col,th,out=sys.argv[1],float(sys.argv[2]),int(sys.argv[3]),sys.argv[4],float(sys.argv[5]),sys.argv[1]
T=tempfile.mkdtemp()
r=lambda *a:subprocess.run(F+list(a),cwd=V,check=True,stderr=subprocess.DEVNULL)
cut=('-ss',sys.argv[6],'-t',str(float(sys.argv[7])-float(sys.argv[6]))) if len(sys.argv)>6 else ()
r(*cut,'-i',f'out/page-{c}.mp4','-vf',f'scale={w}:-2:flags=area',T+'/%04d.png')
fs=sorted(glob.glob(T+'/*.png'));step=60/fps;n=int(len(fs)/step);held=None;ch=[]
for k in range(n):
    a=np.asarray(Image.open(fs[int(k*step)]).convert('RGB')).astype(np.int16)
    if held is None: held=a.copy()
    else:
        e=np.abs(a-held).max(2)*(1+4*np.clip(1-held.max(2)/110,0,1))  # the dark moves by little: it counts more there
        # a change is kept where it is strong, or where its surroundings change too
        p=np.pad((e>th*.6).astype(np.float32),1);near=sum(p[1+i:p.shape[0]-1+i,1+j:p.shape[1]-1+j] for i in(-1,0,1) for j in(-1,0,1))
        m=(e>th*2)|((e>th)&(near>=4));held=np.where(m[...,None],a,held);ch.append(m.mean())
    Image.fromarray(held.astype(np.uint8)).save(f'{T}/h{k:04d}.png')
r('-framerate',str(fps),'-i',T+'/h%04d.png','-filter_complex',f'split[a][b];[a]palettegen=max_colors={col}:stats_mode=full[p];[b][p]paletteuse=dither=none:diff_mode=rectangle',f'{V}/out/{out}.gif')
print(out,w,fps,col,th,round(os.path.getsize(f'{V}/out/{out}.gif')/1e6,2),'MB, changed',round(100*np.mean(ch),1),'%')
shutil.rmtree(T)
