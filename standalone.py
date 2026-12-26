from pathlib import Path
import os, subprocess, shutil

def add_agent(dest, cp, version):
    if version == '1.21.11':
        shutil.copyfile('agent/legacy.properties',dest/'bls-legacy.properties')
    root = Path(__file__).resolve().parent
    asm = [p for p in cp if p.name.startswith(('asm-9.', 'asm-tree-', 'asm-commons-'))]
    helper = dest.parent/'tool'
    helper.mkdir()
    paths = os.pathsep.join(map(str, asm))
    subprocess.run(['javac','-proc:none','-cp',paths,'-d',helper,'agent/Relocate.java'],check=True)
    subprocess.run(['java','-cp',str(helper)+os.pathsep+paths,'Relocate',*asm],cwd=dest,check=True)
    subprocess.run(['javac','-proc:none','--release','21','-cp',dest,'-d',dest,'agent/Agent.java'],check=True)
    (dest/'bls-protocol.txt').write_text({'1.21.11':'774', '26.2':'776', '26.3':'777'}.get(version,'775'))
    meta = dest/'META-INF'
    meta.mkdir(exist_ok=True)
    (meta/'ASM-LICENSE.txt').write_bytes((root/'agent/ASM-LICENSE.txt').read_bytes())
    (meta/'MANIFEST.MF').write_bytes(b'Manifest-Version: 1.0\r\nPremain-Class: dev.aushaif.bls.agent.Agent\r\n\r\n')
