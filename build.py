"""Build from installed Minecraft libraries. No game classes are distributed."""
import os, json, re, subprocess, sys, zipfile, shutil
from pathlib import Path

MOD_VERSION = '1.0.0'
BUILD_NUMBER = 3
ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
home = Path.home()
default = home/'Library/Application Support/minecraft' if sys.platform == 'darwin' else Path(os.getenv('APPDATA', home))/'.minecraft'
mc = Path(os.environ.get('MINECRAFT_DIR', default))
loader = os.environ.get('LOADER_PROFILE','fabric-loader-0.19.5-26.3')
versions = ['1.21.11','26.1','26.1.1','26.1.2','26.2','26.3']
classes = dict(ServerData=642,ConnectScreen=412,DownloadedPackSource=1066,ServerPackManager=9044,PackReloadConfig=9041,
               Connection=2535,Minecraft=310,Overlay=4071,LoadingOverlay=425,ReloadInstance=4011,
               GuiGraphicsExtractor=332,Util=156,KeyboardHandler=309,MouseHandler=312,
               ClientCommonPacketListenerImpl=8673,ClientboundCustomPayloadPacket=2658,ServerboundCustomPayloadPacket=2817,
               DiscardedPayload=8711,Identifier=2960)
methods = dict(triggerReloadIfNeeded=55570,resetPromptStatus=55565,pushLocalPack=55559,extractRenderStateWithTooltipAndSubtitles=47413,extractDeferredSubtitles=72738,updateToast=55544,cleanupAfterDisconnect=55541,popAll=55537,popPack=55520,configureForServerControl=55528,
               configureForLocalWorld=55538,rejectServerPacks=55540,startReload=55517,packsToLoad=55551,
               onSuccess=55549,onRecovery=55530,onRecoveryFailure=55535,onReloadSuccess=55536,
               pushPack=55523,getRemoteAddress=10755,getInstance=1551,getDownloadedPackSource=1516,
               doWorldLoad=29610,tick=1574,getOverlay=18506,setOverlay=18502,getActualProgress=18229,
               extractRenderState=25394,fill=25294,guiWidth=51421,getMillis=658,
               handleCustomPayload=52780,send=52787,fromNamespaceAndPath=60655)
fields = dict(updateRequest=47632,manager=47598,fadeIn=18219,gui=1705,failCount=47692,ip=3761,pendingReload=47597,DECLINED=47649,level=1687,screen=1755,overlay=18175,
              fadeOutStart=17771,fadeInStart=18220,reload=17767)
mapping = {k:prefix+str(v) for d,prefix in [(classes,'class_'),(methods,'method_'),(fields,'field_')] for k,v in d.items()}
mapping.update(PackPromptStatus='class_9047',Callbacks='class_9042',IdAndPath='class_9043',id='comp_2154',path='comp_2155')

def source(f,v):
    s = f.read_text().replace("@MOD_VERSION@", f"{MOD_VERSION}-build.{BUILD_NUMBER}")
    if v=='1.21.11' and f.stem=='Hello':
        s=s.replace('packet.payload()', 'packet.comp_1646()').replace('query.id()', 'query.comp_1678()')
    if v.startswith(('26.1','1.21')):
        s = s.replace('mc.gui.hud.', 'mc.gui.').replace('mc.gui.screen()', 'mc.screen').replace('mc.gui.overlay()', 'mc.getOverlay()').replace('mc.gui.setOverlay','mc.setOverlay')
        target = 'Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;'
        if f.stem=='Client':
            # The first two reads run overlay.tick(), the third gates input.
            s=s.replace('"INVOKE", target = "'+target+'"','"FIELD", ordinal = 2, target = "Lnet/minecraft/client/Minecraft;overlay:Lnet/minecraft/client/gui/screens/Overlay;"')
        else:
            s=s.replace(target,'Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;')
    if v=='1.21.11':
        if f.stem=='Batch':
            s=s.replace('"pushPack"', '"method_55558"').replace('"popAll"', '"method_55552"').replace('"rejectServerPacks"', '"method_55563"')
        s=s.replace('val$server','field_40415')
        s=s.replace('ServerPackManager;popAll()', 'ServerPackManager;method_55552()')
        s=re.sub(r'net[.]minecraft[.][\w.]+[.]','net.minecraft.',s)
        s=re.sub(r'Lnet/minecraft/(?:\w+/)+','Lnet/minecraft/',s)
        s=re.sub(r'\b\w+\b',lambda m:mapping.get(m[0],m[0]),s)
        s=s.replace("FabricLoader.method_1551","FabricLoader.getInstance").replace("field_47598.method_55537","field_47598.method_55552")
    return s

def libs(profile):
    for item in json.loads((mc/'versions'/profile/(profile+'.json')).read_text())['libraries']:
        group,name,version,*extra=item['name'].split(':')
        p=mc/'libraries'/group.replace('.','/')/name/version/('-'.join([name,version,*extra])+'.jar')
        if p.exists() and 'natives-' not in p.name and name!='intermediary': yield p

def client(v):
    if v=='1.21.11':
        return next((mc/'.fabric/remappedJars').glob('minecraft-1.21.11-*/client-intermediary.jar'))
    p=mc/'versions'/v/(v+'.jar')
    return p if p.exists() else Path(os.environ.get('CLIENT_DIR','clients'))/(v+'.jar')

def build(v):
    java=21 if v=='1.21.11' else 25
    game=client(v)
    assert game.exists(),game
    out=ROOT/'build'/v
    if out.exists(): shutil.rmtree(out)
    dest=out/'classes'
    dest.mkdir(parents=True)
    cp=[game.resolve(),*libs(loader),*libs('26.3')]
    cp.extend(sorted((mc/"libraries/com/mojang/authlib").glob("*/*.jar"),reverse=True))
    with zipfile.ZipFile(next(p for p in cp if p.name.startswith('fabric-loader-'))) as z:
        extras=out/'extras.jar'
        extras.write_bytes(z.read(next(k for k in z.namelist() if 'mixinextras-fabric' in k)))
    files=[]
    for f in sorted(Path('src').glob('*.java')):
        path=out/f.name
        path.write_text(source(f,v))
        files.append(path)
    subprocess.run(['javac','-proc:none','--release',str(java),'-classpath',os.pathsep.join(map(str,[*cp,extras])),'-d',dest,*files],check=True)
    icon = 'assets/bypassloadingscreen/icon.png'
    (dest/icon).parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ROOT/'src/icon.png', dest/icon)
    meta=dict(schemaVersion=1,icon=icon,id='bypassloadingscreen',version=MOD_VERSION,name='BypassLoadingScreen (BLS)',
              description='Reuse an approved server pack and show in-game reload progress.',environment='client',
              mixins=['bls.mixins.json'],depends=dict(minecraft='='+v,java='>='+str(java),fabricloader='>=0.19.5'))
    mix=dict(required=True,package='dev.aushaif.bls.mixin',compatibilityLevel='JAVA_'+str(java),
             client=['Packs','Client','Bar','Input','Join','DownloadToast','Batch','Hello'],injectors=dict(defaultRequire=1))
    for name,data in [('fabric.mod.json',meta),('bls.mixins.json',mix)]:
        (dest/name).write_text(json.dumps(data,indent=2))
    from standalone import add_agent
    add_agent(dest, cp, v)
    jar=ROOT/'dist'/v/f'BLS-{v}.jar'
    jar.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(jar,'w') as z:
        for path in sorted(dest.rglob('*')):
            if path.is_file(): z.writestr(zipfile.ZipInfo(path.relative_to(dest).as_posix()),path.read_bytes(),zipfile.ZIP_DEFLATED)
    print(jar,flush=True)
    return cp,jar

if __name__=='__main__':
    for version in sys.argv[1:] or versions: build(version)
