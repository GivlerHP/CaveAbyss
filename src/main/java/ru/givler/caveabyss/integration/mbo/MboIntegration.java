package ru.givler.caveabyss.integration.mbo;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import java.util.List;
import ru.givler.caveabyss.world.DeepWorldGenerator;
import ru.givler.caveabyss.block.CaveBlocks;

/** Optional registry-only bridge: CaveAbyss also runs without MBO. */
public final class MboIntegration {
    private static Block tuff;
    private static final int[] DX = {0, 0, 0, 0, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0, 0, 0};
    private static final int[] DZ = {0, 0, -1, 1, 0, 0};

    private MboIntegration() { }

    /** MBO registers these during init, after CaveAbyss has registered the source blocks. */
    public static void addCreativeShapes(List<ItemStack> items, String name) {
        if (!Loader.isModLoaded("mbo")) return;
        String suffix = "_caveabyss_" + name + "_0";
        for (String prefix : new String[] {"VerticalSlab", "QuarterColumn", "QuarterCube"}) {
            Block shape = GameRegistry.findBlock("mbo", prefix + suffix);
            if (shape != null) items.add(new ItemStack(shape));
        }
    }

    public static void postInit() {
        DripstoneCauldrons.init();
        tuff = Loader.isModLoaded("mbo") ? GameRegistry.findBlock("mbo", "BlockTuff") : null;
        registerColoredLightHeight();
        if (Loader.isModLoaded("mbo")) OceanContent.postInit();
    }

    /** No hard MBO dependency: older MBO versions and standalone CaveAbyss remain usable. */
    private static void registerColoredLightHeight() {
        if (!Loader.isModLoaded("mbo")) return;
        try {
            mboClass("ru.givler.mbo.api.lighting.ColoredLight", "ru.givler.mbo.lighting.ColoredLightApi")
                    .getMethod("registerMinimumY", int.class, int.class)
                    .invoke(null, 0, ru.givler.caveabyss.data.MinusOneLayer.MIN_Y);
        } catch (ClassNotFoundException | NoSuchMethodException exception) {
            cpw.mods.fml.common.FMLLog.warning("[CaveAbyss] Update MBO for RGB lighting below Y=0");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot register CaveAbyss lower layers with MBO lighting", exception);
        }
    }

    /** MBO public API class, or the pre-API class for older MBO builds. */
    static Class<?> mboClass(String api, String legacy) throws ClassNotFoundException {
        try {
            return Class.forName(api);
        } catch (ClassNotFoundException old) {
            return Class.forName(legacy);
        }
    }

    private static boolean supportsCrystal(int[] terrain, int x, int y, int z) {
        Block cluster = CaveBlocks.aquamarineBuds[3];
        if (cluster == null) return false;
        int crystal = Block.getIdFromBlock(cluster);
        for (int side = 0; side < 6; side++) {
            int nx = x + DX[side], ny = y + DY[side], nz = z + DZ[side];
            if (nx < 0 || nx >= 16 || nz < 0 || nz >= 16 || ny < -64 || ny >= 0) continue;
            if ((terrain[((ny + 64) << 8) | (nz << 4) | nx] & 65535) == crystal) return true;
        }
        return false;
    }

    public static void generate(long seed, int chunkX, int chunkZ, int[] terrain,
                                int stone, int deepslate) {
        if (tuff == null) return;
        int id = Block.getIdFromBlock(tuff);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int wx = (chunkX << 4) + x, wz = (chunkZ << 4) + z;
            double coverage = DeepWorldGenerator.noise(seed ^ 0x7AFF1L, wx / 48D, 0, wz / 48D);
            if (coverage < .57D) continue;
            double center = -47 + 18 * DeepWorldGenerator.noise(seed ^ 0x7AFF2L, wx / 32D, 0, wz / 32D);
            double thickness = 3 + 5 * DeepWorldGenerator.noise(seed ^ 0x7AFF3L, wx / 16D, 0, wz / 16D);
            for (int y = -55; y <= -22; y++) {
                if (Math.abs(y - center) > thickness / 2) continue;
                int index = ((y + 64) << 8) | (z << 4) | x;
                if ((terrain[index] == stone || terrain[index] == deepslate)
                        && !supportsCrystal(terrain, x, y, z)) terrain[index] = id;
            }
        }
    }
}
