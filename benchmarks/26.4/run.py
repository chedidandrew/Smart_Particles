"""Run from Smart_Particles using Python 3 and Java 25. Output goes to the supplied scratch directory."""
from pathlib import Path
import subprocess, sys, re, shutil
out=Path(sys.argv[1]).resolve()
out.mkdir(exist_ok=True,parents=True)
loader=sys.argv[2]
src=Path(loader)/f'Smart_Particles_26.4_{loader}/src/main/java/sp'
file=src/'mixin/ParticleManagerMixin.java'
shutil.copyfile(src/'ParticleSelection.java',out/'ParticleSelection.java')
for label,source in [('Before',subprocess.check_output(['git','show','838812e:'+file.as_posix()],text=True)),('After',file.read_text())]:
    # Keep the tick bodies intact. Use small stand-ins for Minecraft objects and mixin wiring.
    body=source[source.index('    @Unique'):]
    body=re.sub(r'^ +@.*$','',body,flags=re.M)
    body=body.replace('private Map<ParticleRenderType, ParticleGroup<?>> particles;', 'Map<ParticleRenderType, ParticleGroup<?>> particles = new LinkedHashMap<>();')
    body=body.replace('private Reference2IntOpenHashMap<ParticleLimit> trackedParticleCounts;', 'Counts trackedParticleCounts = new Counts();')
    body=body.replace('private void smartparticles$enforceParticleLimit(CallbackInfo callbackInfo)', 'public void tick()')
    (out/(label+'.java')).write_text('import java.util.*; import sp.ParticleSelection; class '+label+' implements Engine { public Map<ParticleRenderType,ParticleGroup<?>> groups(){return particles;} public Counts counts(){return trackedParticleCounts;}\n'+body)
shutil.copyfile(Path(__file__).with_name('Bench.java'),out/'Bench.java')
subprocess.run(['javac','-d','.', 'Bench.java','Before.java','After.java','ParticleSelection.java'],cwd=out,check=True)
subprocess.run(['java','-Xms512m','-Xmx512m','Bench'],cwd=out,check=True)
