from build import *
for v in sys.argv[1:] or versions:
    cp,jar=build(v)
    base=ROOT/'build'/v/'smoke'
    (base/'mods').mkdir(parents=True)
    shutil.copy(jar,base/'mods')
    for name in os.getenv('MODS','').split(','):
        if name: shutil.copy(next((mc/'mods').glob(name+'*.jar')),base/'mods')
    paths=os.pathsep.join(map(str,[base,*cp]))
    subprocess.run(['javac','-proc:none','-cp',paths,'-d',base,'test/Smoke.java'],check=True)
    if v!='1.21.11':
        checks=base/'tests'
        subprocess.run(['javac','-proc:none','-cp',paths+os.pathsep+str(jar),'-d',checks,'test/BatchTest.java'],check=True)
        with zipfile.ZipFile(base/'mods'/jar.name,'a') as mod:
            for file in checks.rglob('*.class'): mod.write(file,file.relative_to(checks).as_posix())
    targets=['client.multiplayer.ClientCommonPacketListenerImpl','client.resources.server.ServerPackManager','client.Minecraft','client.gui.screens.LoadingOverlay','client.resources.server.DownloadedPackSource','client.MouseHandler','client.KeyboardHandler']
    if v=='1.21.11': targets=[mapping[t.split('.')[-1]] for t in targets]
    targets += ['class_412$1','class_1066$3'] if v=='1.21.11' else ['client.gui.screens.ConnectScreen$1','client.resources.server.DownloadedPackSource$3']
    with (base/'result.log').open('w') as log:
        result=subprocess.run(['java','-Djava.awt.headless=true','-cp',paths,'Smoke',*['net.minecraft.'+t for t in targets]],cwd=base,stdout=log,stderr=subprocess.STDOUT,timeout=60)
    print(v,result.returncode,flush=True)
    if result.returncode: sys.exit(1)
