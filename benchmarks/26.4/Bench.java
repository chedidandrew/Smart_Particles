import java.util.*;

interface Engine {
    void tick();
    Map<ParticleRenderType,ParticleGroup<?>> groups();
    Counts counts();
}
class SPConfig {
    static final SPConfig config = new SPConfig();
    int particleLimit=5000;
    boolean smartCameraCulling=true;
    static SPConfig get(){return config;}
    static int clampParticleLimit(int n){return Math.max(0,Math.min(1000000,n));}
}
class ParticleLimit {}
class Counts extends IdentityHashMap<ParticleLimit,Integer> {
    int getInt(ParticleLimit l){return getOrDefault(l,0);}
    void removeInt(ParticleLimit l){remove(l);}
}
class SPAccessor {
    double x,y,z;
    double smartparticles$getX(){return x;}
    double smartparticles$getY(){return y;}
    double smartparticles$getZ(){return z;}
}
class Particle extends SPAccessor {
    static final ParticleLimit limit=new ParticleLimit();
    boolean removed,tracked;
    void remove(){if(removed)throw new AssertionError();removed=true;}
    Optional<ParticleLimit> getParticleLimit(){return tracked?Optional.of(limit):Optional.empty();}
}
class ParticleRenderType {}
class ParticleGroupAccessor {
    ArrayDeque<Particle> q=new ArrayDeque<>(16384);
    Queue<Particle> smartparticles$getParticles(){return q;}
}
class ParticleGroup<T> extends ParticleGroupAccessor {
    int size(){return q.size();}
    boolean isEmpty(){return q.isEmpty();}
}
class Vector3f {
    double x,y,z;
    Vector3f set(float a,float b,float c){x=a;y=b;z=c;return this;}
    Vector3f rotate(Object o){return this;}
    double x(){return x;} double y(){return y;} double z(){return z;}
}
class Vec3 {double x,y,z;}
class Camera {
    Vec3 pos=new Vec3();
    Vec3 position(){return pos;}
    Object rotation(){return null;}
}
class GameRendererAccessor {
    Camera camera=new Camera();
    Camera smartparticles$getMainCamera(){return camera;}
}
class LocalPlayer {
    double getX(){return 0;} double getY(){return 0;} double getZ(){return 0;}
}
class Minecraft {
    static final Minecraft instance=new Minecraft();
    static Minecraft getInstance(){return instance;}
    LocalPlayer player=new LocalPlayer();
    GameRendererAccessor gameRenderer=new GameRendererAccessor();
    Minecraft options=this,level=this;
    Minecraft fov(){return this;}
    int get(){return 70;}
    boolean rain;
    boolean isRaining(){return rain;}
    boolean isThundering(){return false;}
}

public class Bench {
    static Particle[] particles;
    static void populate(int n,int back,int seed){
        Random r=new Random(seed);
        particles=new Particle[n];
        for(int i=0;i<n;i++){
            Particle p=particles[i]=new Particle();
            p.x=r.nextDouble()*4-2;
            p.z=(r.nextDouble()*100+6)*(r.nextInt(100)<back?1:-1);
            p.tracked=i%10==0;
        }
    }
    static long measure(Engine e,int reps,boolean verify){
        long ns=0;
        for(int i=0;i<reps;i++){
            var groups=e.groups();
            if(groups.isEmpty())for(int g=0;g<3;g++)groups.put(new ParticleRenderType(),new ParticleGroup<>());
            int j=0;
            for(var g:groups.values()){
                g.q.clear();
                for(int k=j++;k<particles.length;k+=3){
                    particles[k].removed=false;
                    g.q.add(particles[k]);
                }
            }
            e.counts().put(Particle.limit,(particles.length+9)/10);
            long t=System.nanoTime();
            e.tick();
            ns+=System.nanoTime()-t;
            int total=0,tracked=0;
            for(var g:groups.values()){
                total+=g.size();
                if(verify)for(Particle p:g.q){if(p.removed)throw new AssertionError();if(p.tracked)tracked++;}
            }
            if(total>SPConfig.get().particleLimit || (verify && tracked!=e.counts().getInt(Particle.limit)))throw new AssertionError();
        }
        return ns;
    }
    static void verify(){
        Engine e=new After();
        Random r=new Random(458);
        for(int i=0;i<1200;i++){
            populate(1+r.nextInt(600),r.nextInt(101),i);
            int cap=SPConfig.get().particleLimit=r.nextInt(particles.length+1);
            boolean cull=SPConfig.get().smartCameraCulling=r.nextBoolean();
            boolean rain=Minecraft.instance.rain=r.nextBoolean();
            double protection=rain?512:25;
            particles[0].z=1;
            Arrays.sort(particles,Comparator.comparingDouble(p->{
                double sq=p.x*p.x+p.z*p.z;
                return sq+(p.z>0&&sq>protection?1e10:0);
            }));
            Set<Particle> expected=Collections.newSetFromMap(new IdentityHashMap<>());
            for(Particle p:particles)if(expected.size()<cap&&(!cull||p.z<0||p.x*p.x+p.z*p.z<=protection))expected.add(p);
            Collections.shuffle(Arrays.asList(particles),r);
            for(var g:e.groups().values())g.q.clear();
            e.tick();
            measure(e,1,true);
            for(Particle p:particles)if(p.removed==expected.contains(p))throw new AssertionError("priority "+i);
        }
        Minecraft.instance.rain=false;
        SPConfig.get().particleLimit=5000;
        Minecraft.instance.rain=false;
        SPConfig.get().smartCameraCulling=true;
        for(int[] pair:new int[][]{{250,10},{251,5},{1000,5},{1001,2},{2500,2},{2501,1}}){
            e=new After();
            populate(pair[0],100,43);
            measure(e,1,true);
            if(!particles[0].removed) throw new AssertionError();
            for(int i=1;i<=pair[1];i++){
                measure(e,1,true);
                if(particles[0].removed!=(i==pair[1])) throw new AssertionError();
            }
            SPConfig.get().particleLimit=5;
            measure(e,1,true);
            if(!particles[0].removed) throw new AssertionError();
            SPConfig.get().particleLimit=5000;
        }
        System.out.println("1200 randomized checks and cadence checks passed");
    }
    public static void main(String[] args){
        verify();
        for(int[] test:new int[][]{{200,0,1},{800,0,1},{2000,0,1},{5000,0,1},{5000,50,1},{5100,0,1},{10000,0,1},{16000,50,1},{5100,50,0}}){
            int n=test[0],back=test[1],reps=Math.max(16,160000/n);
            SPConfig.get().smartCameraCulling=test[2]==1;
            Engine a=new Before(),b=new After();
            long[] old=new long[11],opt=new long[11];
            for(int j=-10;j<11;j++){
                populate(n,back,154+j);
                boolean swap=(j&1)!=0;
                long x=measure(swap?b:a,reps,false),y=measure(swap?a:b,reps,false);
                if(j>=0){old[j]=swap?y:x;opt[j]=swap?x:y;}
            }
            Arrays.sort(old);Arrays.sort(opt);
            System.out.printf(Locale.ROOT,"%d %d %d %.3f %.3f %.1f%n",n,back,test[2],old[5]/1000.0/reps,opt[5]/1000.0/reps,100-100.0*opt[5]/old[5]);
        }
    }
}
