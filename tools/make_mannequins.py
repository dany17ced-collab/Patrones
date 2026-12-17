"""Genera maniquíes infantiles vestidos a partir de MakeHuman (assets CC0)."""
import urllib.request, gzip, math, os
ROOT="makehumancommunity/makehuman/1f508f6083b2f823dab15de924b3bde72e08d77c/makehuman/data/"
def get(path):
    err=None
    for url in ("https://media.githubusercontent.com/media/"+ROOT+path, "https://raw.githubusercontent.com/"+ROOT+path):
        try:
            d=urllib.request.urlopen(url,timeout=60).read()
            if not d.startswith(b"version https://git-lfs"): return d.decode()
        except Exception as e: err=e
    raise SystemExit("No se pudo descargar %s: %s"%(path,err))
base,faces,group=[],[],""
for l in get("3dobjs/base.obj").splitlines():
    p=l.split()
    if not p: continue
    if p[0]=="v": base.append([float(x) for x in p[1:4]])
    elif p[0]=="g": group=p[1]
    elif p[0]=="f" and group in ("body","helper-l-eye","helper-r-eye"):
        faces.append([int(t.split("/")[0])-1 for t in p[1:]])
used=sorted({i for f in faces for i in f}); idx={v:n for n,v in enumerate(used)}
faces=[[idx[i] for i in f] for f in faces]
assert len(used)<32000
cache={}
def target(name):
    if name not in cache:
        cache[name]=[(int(p[0]),[float(x) for x in p[1:4]]) for p in (l.split() for l in get("targets/macrodetails/"+name+".target").splitlines()) if len(p)==4 and p[0].isdigit()]
    return cache[name]
def normals(v):
    n=[[0,0,0] for _ in v]
    for f in faces:
        for k in range(1,len(f)-1):
            a,b,c=v[f[0]],v[f[k]],v[f[k+1]]
            u=[b[i]-a[i] for i in range(3)]; w=[c[i]-a[i] for i in range(3)]
            x=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]]
            for j in (f[0],f[k],f[k+1]):
                for i in range(3): n[j][i]+=x[i]
    return [[c/(math.sqrt(sum(d*d for d in m)) or 1) for c in m] for m in n]
near=[set() for _ in used]
for f in faces:
    for a,b in zip(f,f[1:]+f[:1]): near[a].add(b); near[b].add(a)
for gen,g in (("nino","male"),("nina","female")):
    for size in (2,4,6,8,10,12,14,16):
        if size<=11: ages=[("baby",(11-size)/10),("child",(size-1)/10)]
        else: ages=[("young",(size-11)/14),("child",1-(size-11)/14)]
        v=[list(p) for p in base]
        for age,w in ages:
            for name in ("caucasian-%s-%s"%(g,age),"universal-%s-%s-averagemuscle-averageweight"%(g,age)):
                for i,d in target(name):
                    for k in range(3): v[i][k]+=d[k]*w
        v=[v[i] for i in used]
        y0=min(p[1] for p in v); H=max(p[1] for p in v)-y0
        v=[[p[0],p[1]-y0,p[2]] for p in v]
        def cloth(p):
            y=p[1]/H; return abs(p[0])<0.17*H and 0.34<y<0.80
        dressed=[cloth(p) for p in v]
        for _ in range(10):  # alisa la ropa
            v=[[sum(v[j][k] for j in near[i])/len(near[i]) for k in range(3)] if dressed[i] and near[i] else v[i] for i in range(len(v))]
        v=[[c*1.22/H for c in p] for p in v]; H=1.22
        n=normals(v)
        v=[[v[i][k]+(n[i][k]*0.009*H if dressed[i] else 0) for k in range(3)] for i in range(len(v))]
        with open("app/src/main/assets/mannequin3d/%s_talla_%d.obj"%(gen,size),"w") as o:
            for p in v: o.write("v %.5f %.5f %.5f\n"%tuple(p))
            for i,m in enumerate(n):
                s=1.0
                if dressed[i]: s=0.5 if v[i][1]/H<0.55 else 0.7   # short / polo
                o.write("vn %.4f %.4f %.4f\n"%tuple(c*s for c in m))
            for f in faces: o.write("f "+" ".join("%d//%d"%(i+1,i+1) for i in f)+"\n")
        print("ok",gen,size)
