from build import *
out=ROOT/'build/tests'
out.mkdir(parents=True,exist_ok=True)
cp=os.pathsep.join(map(str,[out,client('26.3'),*libs('26.3')]))
subprocess.run(['javac','-proc:none','-cp',cp,'-d',out,'src/UpdateVersion.java','src/PackState.java','src/Session.java','test/StateTest.java','test/ManagerTest.java'],check=True)
for name in ['StateTest','ManagerTest']:
    subprocess.run(['java','-ea','-cp',cp,name],cwd=out,check=True)
