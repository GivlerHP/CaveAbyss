package ru.givler.caveabyss.world;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

/**
 * Ore blocks that face open cave air are partly returned to host rock, as modern
 * generators do with their air-exposure discard. Only the huge mountain halls need it:
 * there whole veins end up on the walls. Ordinary caves keep their ore unchanged.
 */
public final class OreExposure {
    public static double normalDiscard = 0;
    public static double mountainDiscard = 0.85;

    private OreExposure() { }

    static void cull(int[] before, int[] terrain, boolean[] mountains, long seed, int chunkX, int chunkZ) {
        Random random = new Random(seed ^ ((long) chunkX * 341873128712L)
                ^ ((long) chunkZ * 132897987541L) ^ 0x0E5E05EL);
        int water = Block.getIdFromBlock(Blocks.water), lava = Block.getIdFromBlock(Blocks.lava);
        int[] original = terrain.clone();
        for (int y = -63; y < 0; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int i = ((y + 64) << 8) | (z << 4) | x;
            if (original[i] == before[i] || before[i] == 0) continue;
            if (!exposed(original, x, y, z, water, lava)) continue;
            double discard = mountains[z * 16 + x] ? mountainDiscard : normalDiscard;
            if (discard <= 0) continue;
            if (random.nextDouble() < discard) terrain[i] = before[i];
        }
    }

    private static boolean exposed(int[] terrain, int x, int y, int z, int water, int lava) {
        return open(terrain, x - 1, y, z, water, lava) || open(terrain, x + 1, y, z, water, lava)
                || open(terrain, x, y - 1, z, water, lava) || open(terrain, x, y + 1, z, water, lava)
                || open(terrain, x, y, z - 1, water, lava) || open(terrain, x, y, z + 1, water, lava);
    }

    private static boolean open(int[] terrain, int x, int y, int z, int water, int lava) {
        if (x < 0 || x > 15 || z < 0 || z > 15 || y < -64 || y > -1) return false;
        int id = terrain[((y + 64) << 8) | (z << 4) | x];
        return id == 0 || id == water || id == lava;
    }
}
