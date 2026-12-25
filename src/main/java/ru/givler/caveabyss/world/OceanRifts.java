package ru.givler.caveabyss.world;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import ru.givler.caveabyss.block.CaveBlocks;

/** Cuts a winding slot only above an existing, flooded chamber. No neighbouring chunk reads. */
final class OceanRifts {
    private OceanRifts() {}

    // Each path and its flared mouth fit inside its own 128-block region.
    static final class Path {
        final double cx, cz, cos, sin, halfLength, width, phase;
        Path(long seed, int chunkX, int chunkZ) {
            int rx = chunkX >> 3, rz = chunkZ >> 3;
            Random r = new Random(seed ^ 0x52AF81DCL ^ rx * 341873128712L ^ rz * 132897987541L);
            cx = rx * 128 + 38 + r.nextInt(52);
            cz = rz * 128 + 38 + r.nextInt(52);
            double angle = r.nextDouble() * Math.PI;
            cos = Math.cos(angle);
            sin = Math.sin(angle);
            halfLength = 22 + r.nextInt(11);
            width = 2.8 + r.nextDouble() * 2;
            phase = r.nextDouble() * Math.PI * 2;
        }

        // Positive depth inside the canyon, negative outside. Ends narrow smoothly.
        double depth(int x, int z) {
            double dx = x - cx, dz = z - cz;
            double along = dx * cos + dz * sin;
            double t = along / halfLength;
            if (Math.abs(t) >= 1) return -1;
            double bend = 2.4 * Math.sin(phase + along * .16) + 1.1 * Math.sin(along * .32);
            double across = dz * cos - dx * sin - bend;
            double radius = width * Math.sqrt(1 - t * t);
            return radius - Math.abs(across);
        }
    }

    static void carve(World world, long seed, int chunkX, int chunkZ, int[] lower, int[] full, double[] share, boolean[] reserved) {
        Path path = new Path(seed, chunkX, chunkZ);
        int water = Block.getIdFromBlock(Blocks.water);
        int stone = Block.getIdFromBlock(Blocks.stone);
        int deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int column = z * 16 + x;
            if (reserved[column] || share[column] < .95) continue;
            int wx = chunkX * 16 + x, wz = chunkZ * 16 + z;
            double depth = path.depth(wx, wz);
            if (depth <= 0 || !OceanCaves.isOceanBiome(world.getBiomeGenForCoords(wx, wz))) continue;
            column(lower, full, column, depth, stone, deep, water);
        }
    }

    /** Both arrays use (y + 64) * 256 + column. Positive edits go through BiomeCaves.upperEdits. */
    static boolean column(int[] lower, int[] full, int col, double depth, int stone, int deep, int water) {
        // Require an uninterrupted upper ocean, allowing ice at sea level.
        int y = 62;
        if (block(full, col, y) == Block.getIdFromBlock(Blocks.ice)) y--;
        int top = y;
        while (y >= 0 && block(full, col, y) == water) y--;
        if (top - y < 7 || y < 1) return false;
        int floor = y;

        // Locate four consecutive source blocks, not an isolated puddle or a dry passage.
        int run = 0, target = 0;
        for (y = -1; y >= -42; y--) {
            int b = block(lower, col, y);
            if (b == water) {
                if (++run >= 4 && y <= -12) { target = y; break; }
            } else {
                if (b != stone && b != deep && b != 0) return false;
                run = 0;
            }
        }
        if (target == 0) return false;
        // Validate the entire cut before writing. Leave lava, structures and special blocks intact.
        for (y = floor; y >= 0; y--) {
            int b = block(full, col, y);
            if (b == stone || b == water || b == 0) continue;
            Block material = Block.getBlockById(b);
            if (material != Blocks.sand && material != Blocks.gravel && material != Blocks.sandstone
                    && material != Blocks.dirt && material != Blocks.clay) return false;
        }
        // Taper the rim into the shaft. Only the outermost band forms shallow ledges.
        int bottom = depth >= 1.4 ? target : floor - 1 - (int)(depth * depth * 5);
        for (y = floor; y >= bottom; y--) {
            int i = ((y + 64) << 8) | col;
            if (y >= 0) full[i] = water;
            else lower[i] = water;
        }
        return true;
    }

    private static int block(int[] terrain, int column, int y) {
        return terrain[((y + 64) << 8) | column] & 65535;
    }
}
