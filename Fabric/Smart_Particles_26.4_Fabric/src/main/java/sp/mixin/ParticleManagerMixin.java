package sp.mixin;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleLimit;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sp.SPConfig;
import sp.ParticleSelection;

import java.util.Map;
import java.util.Queue;

@Mixin(ParticleEngine.class)
public abstract class ParticleManagerMixin {
    @Unique
    private static final double SMARTPARTICLES_CLEAR_PROTECTION_DISTANCE_SQ = 25.0;
    @Unique
    private static final double SMARTPARTICLES_WEATHER_PROTECTION_DISTANCE_SQ = 512.0;
    @Unique
    private static final double SMARTPARTICLES_OFFSCREEN_PENALTY = 1.0e10;

    @Shadow
    @Final
    private Map<ParticleRenderType, ParticleGroup<?>> particles;

    @Shadow
    @Final
    private Reference2IntOpenHashMap<ParticleLimit> trackedParticleCounts;

    @Unique
    private final ParticleSelection smartparticles$selection = new ParticleSelection();
    @Unique
    private int smartparticles$elapsed = Integer.MAX_VALUE;
    @Unique
    private final Vector3f smartparticles$forward = new Vector3f();
    @Unique
    private double smartparticles$cachedFov = Double.NaN;
    @Unique
    private double smartparticles$cachedFrustumThresholdSq;

    @Inject(method = "tick", at = @At("TAIL"))
    private void smartparticles$enforceParticleLimit(CallbackInfo callbackInfo) {
        Minecraft client = Minecraft.getInstance();
        SPConfig config = SPConfig.get();
        int limit = SPConfig.clampParticleLimit(config.particleLimit);
        boolean smartCulling = config.smartCameraCulling;

        LocalPlayer player = client.player;
        if (player == null) {
            smartparticles$elapsed = Integer.MAX_VALUE;
            smartparticles$selection.trim(limit);
            return;
        }

        int total = smartparticles$countParticles();
        if (total == 0) {
            smartparticles$elapsed = Integer.MAX_VALUE;
            smartparticles$selection.trim(limit);
            return;
        }

        if (limit == 0) {
            smartparticles$clearAllParticles();
            smartparticles$elapsed = Integer.MAX_VALUE;
            smartparticles$selection.trim(0);
            return;
        }

        if (total <= limit) {
            smartparticles$selection.trim(limit);
            if (!smartCulling) {
                smartparticles$elapsed = Integer.MAX_VALUE;
                return;
            }
            int interval = total <= 250 ? 10 : total <= 1000 ? 5 : total <= 2500 ? 2 : 1;
            if (smartparticles$elapsed < interval - 1) {
                smartparticles$elapsed++;
                return;
            }
        }
        smartparticles$elapsed = 0;

        Camera camera = ((GameRendererAccessor) (Object) client.gameRenderer).smartparticles$getMainCamera();
        Vec3 cameraPosition = camera.position();
        Vector3f forward = this.smartparticles$forward.set(0.0F, 0.0F, -1.0F).rotate(camera.rotation());
        double directionX = forward.x();
        double directionY = forward.y();
        double directionZ = forward.z();

        double fov = client.options.fov().get();
        if (Double.compare(fov, this.smartparticles$cachedFov) != 0) {
            double threshold = Math.cos(Math.toRadians((fov / 2.0) + 30.0));
            this.smartparticles$cachedFov = fov;
            this.smartparticles$cachedFrustumThresholdSq = threshold * threshold;
        }

        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();
        double protectionDistanceSq = client.level != null
                && (client.level.isRaining() || client.level.isThundering())
                ? SMARTPARTICLES_WEATHER_PROTECTION_DISTANCE_SQ
                : SMARTPARTICLES_CLEAR_PROTECTION_DISTANCE_SQ;

        if (total <= limit) {
            smartparticles$cullOutsideCamera(playerX, playerY, playerZ,
                    cameraPosition.x, cameraPosition.y, cameraPosition.z,
                    directionX, directionY, directionZ, protectionDistanceSq, smartparticles$cachedFrustumThresholdSq);
            return;
        }

        ParticleSelection selection = smartparticles$selection;
        selection.begin(total, limit);
        for (ParticleGroup<?> group : this.particles.values()) {
            if (group == null || group.isEmpty()) continue;
            Queue<Particle> queue = smartparticles$getParticles(group);
            // ArrayDeque.removeIf compacts survivors once, even for scattered removals.
            queue.removeIf(particle -> {
                if (particle == null) return true;
                SPAccessor accessor = (SPAccessor) particle;
                double x = accessor.smartparticles$getX();
                double y = accessor.smartparticles$getY();
                double z = accessor.smartparticles$getZ();
                double dx = x - playerX;
                double dy = y - playerY;
                double dz = z - playerZ;
                double distanceSq = dx * dx + dy * dy + dz * dz;
                boolean inside = distanceSq <= protectionDistanceSq || smartparticles$isInsideCameraCone(
                        x, y, z, cameraPosition.x, cameraPosition.y, cameraPosition.z,
                        directionX, directionY, directionZ, this.smartparticles$cachedFrustumThresholdSq);
                if (smartCulling && !inside) return smartparticles$discard(particle);
                selection.offer(inside ? distanceSq : distanceSq + SMARTPARTICLES_OFFSCREEN_PENALTY);
                return false;
            });
        }
        if (selection.finish()) {
            // Both passes traverse the same groups and surviving queue entries in order.
            for (ParticleGroup<?> group : this.particles.values()) {
                if (group != null && !group.isEmpty()) {
                    smartparticles$getParticles(group).removeIf(p -> selection.dropNext() && smartparticles$discard(p));
                }
            }
        }
    }

    @Unique
    private void smartparticles$cullOutsideCamera(double playerX, double playerY, double playerZ,
            double cameraX, double cameraY, double cameraZ, double directionX, double directionY,
            double directionZ, double protectionDistanceSq, double threshold) {
        for (ParticleGroup<?> group : this.particles.values()) {
            if (group == null || group.isEmpty()) continue;
            Queue<Particle> queue = smartparticles$getParticles(group);
            // Most queues are entirely visible. Only compact after finding a rejection.
            for (Particle particle : queue) {
                if (particle == null || smartparticles$outside(particle, playerX, playerY, playerZ,
                        cameraX, cameraY, cameraZ, directionX, directionY, directionZ, protectionDistanceSq, threshold)) {
                    queue.removeIf(p -> p == null || (smartparticles$outside(p, playerX, playerY, playerZ,
                            cameraX, cameraY, cameraZ, directionX, directionY, directionZ, protectionDistanceSq, threshold)
                            && smartparticles$discard(p)));
                    break;
                }
            }
        }
    }

    @Unique
    private static boolean smartparticles$outside(Particle particle, double playerX, double playerY, double playerZ,
            double cameraX, double cameraY, double cameraZ, double directionX, double directionY,
            double directionZ, double protectionDistanceSq, double threshold) {
        SPAccessor accessor = (SPAccessor) particle;
        double x = accessor.smartparticles$getX();
        double y = accessor.smartparticles$getY();
        double z = accessor.smartparticles$getZ();
        double dx = x - playerX, dy = y - playerY, dz = z - playerZ;
        return dx * dx + dy * dy + dz * dz > protectionDistanceSq
                && !smartparticles$isInsideCameraCone(x, y, z, cameraX, cameraY, cameraZ,
                        directionX, directionY, directionZ, threshold);
    }

    @Unique
    private boolean smartparticles$discard(Particle particle) {
        particle.remove();
        smartparticles$decrementGroupCount(particle);
        return true;
    }

    @Unique
    private int smartparticles$countParticles() {
        int total = 0;
        for (ParticleGroup<?> group : this.particles.values()) {
            if (group != null) {
                total += group.size();
            }
        }
        return total;
    }

    @Unique
    private void smartparticles$clearAllParticles() {
        for (ParticleGroup<?> group : this.particles.values()) {
            if (group == null || group.isEmpty()) {
                continue;
            }

            Queue<Particle> queue = smartparticles$getParticles(group);
            for (Particle particle : queue) {
                if (particle != null) smartparticles$discard(particle);
            }
            queue.clear();
        }
    }

    @Unique
    private static Queue<Particle> smartparticles$getParticles(ParticleGroup<?> group) {
        return ((ParticleGroupAccessor) (Object) group).smartparticles$getParticles();
    }

    @Unique
    private static boolean smartparticles$isInsideCameraCone(
            double particleX, double particleY, double particleZ,
            double cameraX, double cameraY, double cameraZ,
            double directionX, double directionY, double directionZ,
            double frustumThresholdSq
    ) {
        double x = particleX - cameraX;
        double y = particleY - cameraY;
        double z = particleZ - cameraZ;
        double dot = x * directionX + y * directionY + z * directionZ;
        if (dot <= 0.0) {
            return false;
        }

        double distanceSq = x * x + y * y + z * z;
        return dot * dot > frustumThresholdSq * distanceSq;
    }

    @Unique
    private void smartparticles$decrementGroupCount(Particle particle) {
        particle.getParticleLimit().ifPresent(limit -> {
            int current = this.trackedParticleCounts.getInt(limit);
            if (current <= 1) {
                this.trackedParticleCounts.removeInt(limit);
            } else {
                this.trackedParticleCounts.put(limit, current - 1);
            }
        });
    }
}
