from build import *
for v in sys.argv[1:] or versions:
    classpath,jar=build(v)
    base=ROOT/'build'/v/'standalone'
    base.mkdir()
    subprocess.run(['javac','--release','21','-d',base,'test/Standalone.java'],check=True)
    cp=[base,client(v).resolve(),*libs('26.3'),*[p for p in classpath if 'authlib' in str(p)]]
    legacy = v == '1.21.11'
    if legacy:
        profile = 'fabric-loader-0.19.2-1.21.11'
        cp=[base,mc/'versions'/profile/(profile+'.jar'),*[p for p in libs(profile) if 'fabric' not in str(p)],*cp[2:]]
    else:
        subprocess.run(['javac','-proc:none','-cp',os.pathsep.join(map(str,[*cp,jar])),'-d',base,'test/BatchTest.java'],check=True)
    for opt in [False,True] if v=='26.3' or legacy else [False]:

        if opt:
            cp.extend([next((mc/'libraries/optifine/OptiFine'/('1.21.11_HD_U_J9_pre1' if legacy else '26.3_HD_U_K3')).glob('*.jar')),next((mc/'libraries/optifine/launchwrapper-of/2.3').glob('*.jar'))])
        log=base/('optifine.log' if opt else 'release.log')
        with log.open('w') as out:
            result=subprocess.run([os.getenv('JAVA21','java') if legacy else 'java','-Dlegacy='+str(legacy).lower(),'-Xverify:all','-Djava.awt.headless=true','-javaagent:'+str(jar),'-cp',os.pathsep.join(map(str,cp)),'checks.Standalone',*(['optifine'] if opt else [])],cwd=base,stdout=out,stderr=subprocess.STDOUT,timeout=40)
        print(v,opt,result.returncode,flush=True)
        if result.returncode: print(log.read_text()[:1400]);sys.exit(1)
