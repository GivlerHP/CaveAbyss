package ru.givler.caveabyss.world;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

/** Offshore space for wrecks and reefs. Only the local footprint reads populated biome IDs. */
final class OpenSea {
    private OpenSea() {}

    interface Samples {
        BiomeGenBase at(int x, int z);
    }

    // Sixteen bearings at 22.5 degree intervals, rounded to the biome cache grid.
    private static final int[][] OFFSETS = new int[16][5];
    static {
        for (int dir = 0; dir < 16; dir++)
            for (int step = 0; step < 5; step++)
                OFFSETS[dir][step] = 16 * (int)Math.round(2 * (step + 1) * Math.cos(dir * Math.PI / 8));
    }

    static boolean reachesSea(World world, int x, int z) {
        // Asking World for distant columns during population risks loading neighbour chunks.
        return reachesSea((px, pz) -> world.getWorldChunkManager().getBiomeGenAt(px, pz), x, z);
    }

    static boolean reachesSea(Samples samples, int x, int z) {
        // A beach can face the sea on just one side. Require a continuous 90-degree
        // sector of ocean samples, not simply a long channel or a high water count.
        int run = 0, prefix = 0;
        for (int dir = 0; dir < 16; dir++) {
            int[] dx = OFFSETS[dir], dz = OFFSETS[(dir + 12) & 15];
            int step = 0;
            while (step < 5 && OceanCaves.isOceanBiome(samples.at(x + dx[step], z + dz[step]))) step++;
            if (step != 5) {
                run = 0;
                continue;
            }
            if (prefix == dir) prefix++;
            if (++run == 5) return true;
        }
        return run + prefix >= 5; // sector spanning directions 15 and 0
    }

    static boolean fits(Samples local, int x, int z, int width, int depth, int rotation, boolean beach) {
        for (int u = -width/2; u < width-width/2; u++) {
            for (int v = -depth/2; v < depth-depth/2; v++) {
                int dx = rotation == 0 ? u : rotation == 1 ? -v : rotation == 2 ? -u : v;
                int dz = rotation == 0 ? v : rotation == 1 ? u : rotation == 2 ? -v : -u;
                BiomeGenBase b = local.at(x + dx, z + dz);
                if (!OceanCaves.isOceanBiome(b) && !(beach && b != null
                        && BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.BEACH))) return false;
            }
        }
        return true;
    }
}
