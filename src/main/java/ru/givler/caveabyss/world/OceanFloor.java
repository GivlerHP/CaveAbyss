package ru.givler.caveabyss.world;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

/** Shape the submerged surface before carving rifts, without sampling adjacent chunks. */
final class OceanFloor {
    private OceanFloor() {}

    static boolean deepOcean(BiomeGenBase b) {
        return b == BiomeGenBase.deepOcean || b != null && "Deep Ocean".equalsIgnoreCase(b.biomeName);
    }

    // A 48-block kernel on a world-aligned grid keeps the transition continuous
    // across chunk boundaries. Do not consult already decorated blocks for depth.
    static double[] deepShare(World world, int cx, int cz, double[] share) {
        double[] result = new double[256];
        boolean ocean = false;
        for (double value : share) if (value > .55) { ocean = true; break; }
        if (!ocean) return result;
        boolean[] grid = new boolean[64];
        int count = 0;
        for (int i = 0; i < grid.length; i++) {
            int x = (cx + (i & 7) - 3) * 16, z = (cz + (i >> 3) - 3) * 16;
            BiomeGenBase b = world.getBiomeGenForCoords(x, z);
            grid[i] = deepOcean(b);
            if (grid[i]) count++;
        }
        if (count == 0) return result;
        if (count == grid.length) {
            java.util.Arrays.fill(result, 1);
            return result;
        }
        for (int col = 0; col < 256; col++) {
            double weight = 0, deep = 0;
            for (int i = 0; i < grid.length; i++) {
                int dx = ((i & 7) - 3) * 16 - (col & 15);
                int dz = ((i >> 3) - 3) * 16 - (col >> 4);
                double k = 1 - (dx * dx + dz * dz) / 2304.0;
                if (k <= 0) continue;
                weight += k * k;
                if (grid[i]) deep += k * k;
            }
            result[col] = deep / weight;
        }
        return result;
    }

    static void shape(World world, long seed, int cx, int cz, int[] full, double[] share, double[] basin) {
        int water = Block.getIdFromBlock(Blocks.water);
        int stone = Block.getIdFromBlock(Blocks.stone);
        for (int col = 0; col < 256; col++) {
            if (share[col] <= .55) continue;
            int x = cx * 16 + (col & 15), z = cz * 16 + (col >> 4);
            if (!OceanCaves.isOceanBiome(world.getBiomeGenForCoords(x, z))) continue;
            int top = (126 << 8) + col;
            if (full[top] == Block.getIdFromBlock(Blocks.ice)) top -= 256;
            int floor = top;
            while (floor >= (71 << 8) && full[floor] == water) floor -= 256;
            int depth = (top - floor) >> 8;
            if (depth <= 5 || floor < (71 << 8) || !natural(full[floor])) continue;

            double coast = Math.min(1, (share[col] - .55) / .45) * Math.min(1, (depth - 5) / 9.0);
            int y = (floor >> 8) - 64;
            if (y < 14 && basin[col] == 0) continue;
            double variation = relief(seed, x, z);
            double shelf = y < 14 ? y : Math.max(14, Math.min(y + depth - 5, y + Math.round(variation * coast)));
            // Preserve RTG depressions and blend shorter hills into the broad basin.
            double abyss = basin[col] == 0 ? y : Math.min(y, basinHeight(seed, x, z, variation));
            int delta = (int)Math.round(shelf + (abyss - shelf) * basin[col] * coast) - y;
            if (delta == 0) continue;
            int target = floor + delta * 256;
            // Protect deposits and foreign blocks. Preserve the local surface material.
            int cap = full[floor];
            if (delta < 0) {
                // Bridge underground voids instead of leaving tall columns above cave roofs.
                boolean clear = true;
                for (int i = floor - 256; i >= target; i -= 256) {
                    if (!natural(full[i]) && !voidOrFluid(full[i])) { clear = false; break; }
                }
                if (!clear) continue;
                while (floor > target) {
                    full[floor] = water;
                    floor -= 256;
                }
                for (int i = target - 256; i >= target - 3 * 256; i -= 256)
                    if (voidOrFluid(full[i])) full[i] = stone;
            } else {
                while (floor < target) {
                    full[floor] = stone;
                    floor += 256;
                }
            }
            full[floor] = cap;
        }
    }

    private static double basinHeight(long seed, int x, int z, double variation) {
        double hills = OceanCaves.noise(seed ^ 0x7E338L, (.6*x+.8*z)/32, 0, (.8*x-.6*z)/32);
        double height = 17 + variation + 14 * (hills - .5);
        // Ease into the lower limit instead of clipping troughs into flat plains.
        if (height < 12) height = 7 + 5 * Math.exp((height - 12) / 5);
        // Broad mesas with steep flanks and gently uneven tops, independent of lava and chunk edges.
        double field = OceanCaves.noise(seed ^ 0x51C89L, (.8*x-.6*z)/96, 0, (.6*x+.8*z)/96);
        double t = Math.max(0, Math.min(1, (field - .715) / .04));
        return height + (36 + .3 * variation - height) * t * t * (3 - 2 * t);
    }

    private static boolean voidOrFluid(int state) {
        if (state == 0) return true;
        Block b = Block.getBlockById(state & 65535);
        return b == Blocks.water || b == Blocks.flowing_water || b == Blocks.lava || b == Blocks.flowing_lava;
    }

    static double relief(long seed, int x, int z) {
        // Broad, rotated fields avoid the thin contour ridges produced by abs(noise - .5).
        double broad = OceanCaves.noise(seed ^ 0x547A1L, x / 84.0, 0, z / 84.0);
        double rolling = OceanCaves.noise(seed ^ 0x39A71L, (.8*x-.6*z)/48, 0, (.6*x+.8*z)/48);
        double detail = OceanCaves.noise(seed ^ 0xAB721L, x / 24.0, 0, z / 24.0);
        return 20 * (broad - .5) + 8 * (rolling - .5) + 2 * (detail - .5);
    }

    private static boolean natural(int state) {
        Block b = Block.getBlockById(state & 65535);
        return b == Blocks.stone || b == Blocks.gravel || b == Blocks.sand
                || b == Blocks.sandstone || b == Blocks.clay || b == Blocks.dirt;
    }
}
