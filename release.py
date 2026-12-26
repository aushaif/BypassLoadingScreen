from build import ROOT, versions, json, zipfile, shutil
import hashlib
out=ROOT/'build/release'
out.mkdir(exist_ok=True,parents=True)
for v in versions:
    jar=ROOT/'dist'/v/f'BLS-{v}.jar'
    shutil.copy(jar,out)
def classes(v):
    with zipfile.ZipFile(out/f'BLS-{v}.jar') as z:
        return {k:z.read(k) for k in z.namelist() if k.endswith('.class')}
if not classes('26.1')==classes('26.1.1')==classes('26.1.2'):
    raise ValueError('Shared protocol 775 requires compatible classes')
with zipfile.ZipFile(out/'BLS-26.1.jar') as src, zipfile.ZipFile(out/'BLS-26.1.x.jar','w') as dst:
    for item in src.infolist():
        data=src.read(item)
        if item.filename=='fabric.mod.json':
            meta=json.loads(data)
            meta['depends']['minecraft']=['=26.1','=26.1.1','=26.1.2']
            data=json.dumps(meta).encode()
        dst.writestr(item,data)
(out/'SHA256SUMS').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n' for p in sorted(out.glob('*.jar'))))
