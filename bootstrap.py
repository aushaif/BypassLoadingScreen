"""Prepare a clean CI client classpath. Only the mod is uploaded."""
from build import mc, versions, loader, Path, json, subprocess, zipfile
import hashlib, concurrent.futures

def fetch(url, path, sha=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists() or (sha and hashlib.sha1(path.read_bytes()).hexdigest()!=sha):
        subprocess.run(['curl','-fsSL','--retry','4','-o',str(path),url],check=True)
    if sha and hashlib.sha1(path.read_bytes()).hexdigest()!=sha:
        raise ValueError(url)
    return path

def profile(v):
    return mc/'versions'/v/(v+'.json')

manifest=json.loads(fetch('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json',mc/'manifest.json').read_bytes())
def game(v):
    info=next(i for i in manifest['versions'] if i['id']==v)
    data=json.loads(fetch(info['url'],profile(v),info['sha1']).read_bytes())
    client=data['downloads']['client']
    fetch(client['url'],profile(v).with_suffix('.jar'),client['sha1'])
    return data

def library(item):
    a=item.get('downloads',{}).get('artifact')
    if a:
        if 'natives-' not in a['path']:
            fetch(a['url'],mc/'libraries'/a['path'],a['sha1'])
    else:
        group,name,v=item['name'].split(':')
        key=group.replace('.','/')+'/'+name+'/'+v+'/'+name+'-'+v+'.jar'
        fetch('https://maven.fabricmc.net/'+key,mc/'libraries'/key)

fabric=json.loads(fetch('https://meta.fabricmc.net/v2/versions/loader/26.3/0.19.5/profile/json',profile(loader)).read_bytes())
with concurrent.futures.ThreadPoolExecutor(6) as pool:
    games=list(pool.map(game,versions))
    list(pool.map(library,games[-1]['libraries']+fabric['libraries']))
base='https://maven.fabricmc.net/net/fabricmc/'
tool=fetch(base+'tiny-remapper/0.11.2/tiny-remapper-0.11.2-fat.jar',mc/'remap.jar')
if hashlib.sha256(tool.read_bytes()).hexdigest()!='0376b17b92f858956e018da672affb5485c18085db681f9547664996e82b6688':
    raise ValueError('Unexpected remapper')
with zipfile.ZipFile(fetch(base+'intermediary/1.21.11/intermediary-1.21.11-v2.jar',mc/'maps.jar')) as z:
    (mc/'maps.tiny').write_bytes(z.read('mappings/mappings.tiny'))
out=mc/'.fabric/remappedJars/minecraft-1.21.11-ci/client-intermediary.jar'
out.parent.mkdir(parents=True,exist_ok=True)
out.unlink(missing_ok=True)
subprocess.run(['java','-jar',tool,profile('1.21.11').with_suffix('.jar'),out,mc/'maps.tiny','official','intermediary','--ignoreConflicts'],check=True)
