package sp;

import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.util.Vec3;

import java.util.*;

@Mod(modid = SPMod.MODID, name = SPMod.NAME, version = SPMod.VERSION, guiFactory = "sp.SPGuiFactory")
public class SPMod {
    public static final String MODID = "smartparticles";
    public static final String NAME = "Smart Particles";
    public static final String VERSION = "7.10.10-Forge";

    private static final String[] FX_LAYERS_NAMES = new String[]{"field_78876_b", "fxLayers", "b"};

    private static boolean hasLoggedError = false;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        SPConfig.init(event.getSuggestedConfigurationFile());
        FMLCommonHandler.instance().bus().register(this);
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (event.modID.equals(MODID)) {
            SPConfig.syncConfig();
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft client = Minecraft.getMinecraft();
        if (client.isGamePaused() || client.thePlayer == null || client.effectRenderer == null) return;

        performCulling(client);
    }

    private void performCulling(Minecraft client) {
        boolean enforceLimit = SPConfig.enableParticleLimit;
        int limit = enforceLimit ? Math.max(0, SPConfig.particleLimit) : Integer.MAX_VALUE;
        boolean smartCulling = SPConfig.smartCameraCulling;

        if (!enforceLimit && !smartCulling) return;

        List<EntityFX>[] fxLayers;
        try {
            fxLayers = ReflectionHelper.getPrivateValue(EffectRenderer.class, client.effectRenderer, FX_LAYERS_NAMES);
        } catch (Exception e) {
            if (!hasLoggedError) {
                System.out.println("[SmartParticles] CRITICAL ERROR: Could not access particle list.");
                e.printStackTrace();
                hasLoggedError = true;
            }
            return;
        }

        synchronized (client.effectRenderer) {
            int total = 0;
            for (List<EntityFX> layer : fxLayers) total += layer.size();
            if (total == 0 || (!smartCulling && total <= limit)) return;
            if (limit == 0) {
                for (List<EntityFX> layer : fxLayers) layer.clear();
                return;
            }

            EntityClientPlayerMP player = client.thePlayer;
            Vec3 look = player.getLook(1.0F);
            int mode = client.gameSettings.thirdPersonView;
            double sign = mode == 2 ? -1 : 1;
            double offset = mode == 0 ? 0 : 4;
            double x = look.xCoord * sign, y = look.yCoord * sign, z = look.zCoord * sign;
            double threshold = Math.cos(Math.toRadians(client.gameSettings.fovSetting / 2.0 + 30.0));
            filter(fxLayers, total, limit, smartCulling, player.posX, player.posY, player.posZ,
                    player.posX - x * offset, player.posY + player.getEyeHeight() - y * offset,
                    player.posZ - z * offset, x, y, z, threshold * threshold);
        }
    }

    private EntityFX[] heapParticles = new EntityFX[0];
    private double[] heapScores = new double[0];
    private final Set<EntityFX> keep = Collections.newSetFromMap(new IdentityHashMap<EntityFX, Boolean>());

    // Botania r1.8-249 sends beacon wisps from world height towards the beacon.
    // Their current position can be outside the view long before they become visible.
    private static boolean isBotaniaWisp(EntityFX particle) {
        return "vazkii.botania.client.fx.FXWisp".equals(particle.getClass().getName());
    }

    private void filter(List<EntityFX>[] layers, int total, int limit, boolean smartCulling,
                        double px, double py, double pz, double cx, double cy, double cz,
                        double vx, double vy, double vz, double thresholdSq) {
        // Only allocate for a limit that was actually exceeded, never for a disabled cap.
        boolean select = total > limit;
        if (select && heapParticles.length < limit) {
            heapParticles = new EntityFX[limit];
            heapScores = new double[limit];
        }
        int heapSize = 0;
        try {
            for (List<EntityFX> layer : layers) {
                int write = 0;
                int count = layer.size();
                for (int i = 0; i < count; i++) {
                    EntityFX p = layer.get(i);
                    if (p == null) continue;
                    double dx = p.posX - px, dy = p.posY - py, dz = p.posZ - pz;
                    double distSq = dx * dx + dy * dy + dz * dz;
                    boolean visible = distSq <= 16.0;
                    if (!visible) {
                        double ex = p.posX - cx, ey = p.posY - cy, ez = p.posZ - cz;
                        double dot = ex * vx + ey * vy + ez * vz;
                        visible = dot > 0 && dot * dot > thresholdSq * (ex * ex + ey * ey + ez * ez);
                    }
                    if (smartCulling && !visible && !isBotaniaWisp(p)) {
                        p.setDead();
                        continue;
                    }
                    if (write != i) layer.set(write, p);
                    write++;
                    if (!select) continue;
                    double score = distSq + (!smartCulling && !visible ? 1.0e10 : 0);
                    if (heapSize < limit) {
                        heapParticles[heapSize] = p;
                        heapScores[heapSize] = score;
                        heapSiftUp(heapParticles, heapScores, heapSize++);
                    } else if (score < heapScores[0]) {
                        heapParticles[0] = p;
                        heapScores[0] = score;
                        heapSiftDown(heapParticles, heapScores, heapSize, 0);
                    }
                }
                if (write < count) layer.subList(write, count).clear();
            }
            if (!select || heapSize < limit) return;
            for (int i = 0; i < heapSize; i++) keep.add(heapParticles[i]);
            for (List<EntityFX> layer : layers) {
                int write = 0;
                int count = layer.size();
                for (int i = 0; i < count; i++) {
                    EntityFX p = layer.get(i);
                    if (keep.contains(p)) {
                        if (write != i) layer.set(write, p);
                        write++;
                    } else {
                        p.setDead();
                    }
                }
                if (write < count) layer.subList(write, count).clear();
            }
        } finally {
            if (heapSize > 0) {
                Arrays.fill(heapParticles, 0, heapSize, null);
                keep.clear();
            }
        }
    }

    private static void heapSiftUp(EntityFX[] ps, double[] ds, int idx) {
        while (idx > 0) {
            int parent = (idx - 1) >>> 1;
            if (ds[parent] >= ds[idx]) return;
            swap(ps, ds, parent, idx);
            idx = parent;
        }
    }

    private static void heapSiftDown(EntityFX[] ps, double[] ds, int size, int idx) {
        while (true) {
            int left = (idx << 1) + 1;
            if (left >= size) return;
            int right = left + 1;
            int largest = left;
            if (right < size && ds[right] > ds[left]) largest = right;
            if (ds[idx] >= ds[largest]) return;
            swap(ps, ds, idx, largest);
            idx = largest;
        }
    }

    private static void swap(EntityFX[] ps, double[] ds, int a, int b) {
        EntityFX tp = ps[a];
        ps[a] = ps[b];
        ps[b] = tp;
        double td = ds[a];
        ds[a] = ds[b];
        ds[b] = td;
    }
}
