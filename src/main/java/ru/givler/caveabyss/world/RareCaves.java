package ru.givler.caveabyss.world;

import static ru.givler.caveabyss.world.BiomeCaves.id;
import static ru.givler.caveabyss.world.BiomeCaves.index;
import static ru.givler.caveabyss.world.BiomeCaves.mix;
import static ru.givler.caveabyss.world.BiomeCaves.solid;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import ru.givler.caveabyss.block.CaveBlocks;

/**
 * Rare, hand-shaped caves below Y=0, one kind per biome theme: mushroom grotto, crystal rift,
 * taint hive, flooded jungle temple, ice cathedral and underground oasis.
 *
 * Every cave is defined by a coarse grid cell and the world seed only, and each chunk
 * builds just its own columns of it, so the caves cross chunk borders without seams and
 * never draw from the shared populate Random.
 */
public final class RareCaves {
    private static final long SALT = 0x8A4EC4DE5L;
    /** Grid cell size in blocks; at most one rare cave per cell. */
    private static final int CELL = 96;
    /** Largest horizontal reach of any cave from its centre. */
    private static final int REACH = 40;
    private static final int MIN_Y = -60, MAX_Y = -4;

    private enum Kind { GROTTO, RIFT, HIVE, TEMPLE, CATHEDRAL, OASIS }

    private static final class Cave {
        Kind kind;
        long seed;
        int x, y, z;
        double rx, ry, rz;
        /** Flat floor: interior cells must lie above this height. */
        int floorY;
        /** Crystal rift direction. */
        double cos, sin;
    }

    private RareCaves() { }

    /** Builds the parts of nearby rare caves that fall into this chunk (full -64..63 array). */
    public static void generate(World world, int chunkX, int chunkZ, int[] terrain) {
        if (world.provider.dimensionId != 0) return;
        long seed = world.getSeed();
        int minGX = Math.floorDiv(chunkX * 16 - REACH, CELL), maxGX = Math.floorDiv(chunkX * 16 + 15 + REACH, CELL);
        int minGZ = Math.floorDiv(chunkZ * 16 - REACH, CELL), maxGZ = Math.floorDiv(chunkZ * 16 + 15 + REACH, CELL);
        for (int gx = minGX; gx <= maxGX; gx++) for (int gz = minGZ; gz <= maxGZ; gz++) {
            Cave cave = cave(world, seed, gx, gz);
            if (cave == null) continue;
            if (cave.x + REACH < chunkX * 16 || cave.x - REACH > chunkX * 16 + 15
                    || cave.z + REACH < chunkZ * 16 || cave.z - REACH > chunkZ * 16 + 15) continue;
            build(world, cave, chunkX, chunkZ, terrain);
        }
    }

    private static Cave cave(World world, long seed, int gx, int gz) {
        Random random = new Random(seed ^ SALT ^ (gx * 341873128712L) ^ (gz * 132897987541L));
        int x = gx * CELL + REACH / 2 + random.nextInt(CELL - REACH);
        int z = gz * CELL + REACH / 2 + random.nextInt(CELL - REACH);
        int roll = random.nextInt(12);
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (biome == null || OceanCaves.isOceanBiome(biome) || MountainCaves.isMountain(biome)) return null;
        Kind kind;
        switch (BiomeCaves.classify(biome)) {
            case MUSHROOM: kind = roll < 5 ? Kind.GROTTO : null; break;
            case MAGICAL: kind = roll < 4 ? Kind.RIFT : null; break;
            case TAINT: kind = roll < 5 ? Kind.HIVE : null; break;
            case JUNGLE: kind = roll < 4 ? Kind.TEMPLE : null; break;
            case SNOWY: kind = roll < 3 ? Kind.CATHEDRAL : null; break;
            case DESERT: kind = roll < 2 ? Kind.OASIS : null; break;
            // Plain land now and then hides a mushroom grotto or a crystal rift.
            case NONE: kind = roll == 0 ? (random.nextBoolean() ? Kind.GROTTO : Kind.RIFT) : null; break;
            default: kind = null;
        }
        if (kind == null) return null;
        if (kind == Kind.HIVE) {
            BiomeCaves.lookupThaumcraft();
            if (BiomeCaves.taint == null) return null;
        }
        Cave cave = new Cave();
        cave.kind = kind;
        cave.seed = random.nextLong();
        cave.x = x;
        cave.z = z;
        switch (kind) {
            case GROTTO:
                cave.rx = 14 + random.nextInt(5); cave.rz = 14 + random.nextInt(5); cave.ry = 9 + random.nextInt(3);
                cave.y = -42 + random.nextInt(20); cave.floorY = cave.y - (int) (cave.ry * .55);
                break;
            case RIFT: {
                double angle = random.nextDouble() * Math.PI;
                cave.cos = Math.cos(angle); cave.sin = Math.sin(angle);
                cave.rx = 30 + random.nextInt(8); // half length
                cave.rz = 3 + random.nextInt(2);  // half width
                cave.ry = 9 + random.nextInt(4);  // half height
                cave.y = -40 + random.nextInt(22); cave.floorY = cave.y - (int) (cave.ry * .7);
                break;
            }
            case HIVE:
                cave.rx = cave.rz = 8 + random.nextInt(3); cave.ry = 7 + random.nextInt(2);
                cave.y = -36 + random.nextInt(20); cave.floorY = cave.y - (int) (cave.ry * .5);
                break;
            case TEMPLE:
                cave.rx = 13 + random.nextInt(3); cave.rz = 13 + random.nextInt(3); cave.ry = 8 + random.nextInt(2);
                cave.y = -36 + random.nextInt(18); cave.floorY = cave.y - (int) (cave.ry * .6);
                break;
            case CATHEDRAL:
                cave.rx = 16 + random.nextInt(5); cave.rz = 16 + random.nextInt(5); cave.ry = 15 + random.nextInt(4);
                cave.y = -34 + random.nextInt(8); cave.floorY = cave.y - (int) (cave.ry * .6);
                break;
            default: // OASIS
                cave.rx = 14 + random.nextInt(4); cave.rz = 14 + random.nextInt(4); cave.ry = 9 + random.nextInt(2);
                cave.y = -38 + random.nextInt(18); cave.floorY = cave.y - (int) (cave.ry * .6);
        }
        return cave;
    }

    // ------------------------------------------------------------------ shape

    /** Normalised distance from the cave shell: < 1 inside, with a noisy rim. */
    private static double distance(Cave cave, int wx, int y, int wz) {
        double dx = wx + .5 - cave.x, dz = wz + .5 - cave.z, dy = y + .5 - cave.y;
        double d;
        if (cave.kind == Kind.RIFT) {
            double u = dx * cave.cos + dz * cave.sin, v = -dx * cave.sin + dz * cave.cos;
            double t = u / cave.rx;
            if (Math.abs(t) >= 1) return 9;
            double taper = Math.sqrt(1 - t * t);
            double w = Math.max(.8, cave.rz * taper), h = Math.max(2, cave.ry * Math.pow(taper, .4));
            d = Math.sqrt(v * v / (w * w) + dy * dy / (h * h));
        } else {
            d = Math.sqrt(dx * dx / (cave.rx * cave.rx) + dy * dy / (cave.ry * cave.ry) + dz * dz / (cave.rz * cave.rz));
        }
        return d + (DeepWorldGenerator.noise(cave.seed, wx / 9D, y / 7D, wz / 9D) - .5) * .3;
    }

    private static boolean interior(Cave cave, double d, int y) {
        return d < 1 && y > cave.floorY && y >= MIN_Y && y <= MAX_Y;
    }

    // ------------------------------------------------------------------ build

    private static void build(World world, Cave cave, int chunkX, int chunkZ, int[] terrain) {
        int bedrock = id(Blocks.bedrock);
        boolean[] taintColumn = new boolean[256];
        if (cave.kind == Kind.HIVE) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BiomeGenBase biome = world.getBiomeGenForCoords(chunkX * 16 + x, chunkZ * 16 + z);
            taintColumn[z * 16 + x] = biome != null && biome.getClass().getSimpleName().equals("BiomeGenTaint");
        }
        // Carve the interior and dress the shell.
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int wx = chunkX * 16 + x, wz = chunkZ * 16 + z;
            for (int y = MIN_Y - 3; y <= MAX_Y + 2; y++) {
                int i = index(x, y, z);
                if (terrain[i] == bedrock) continue;
                double d = distance(cave, wx, y, wz);
                if (d >= 1.2) continue;
                if (interior(cave, d, y)) { terrain[i] = 0; continue; }
                // Shell: only over existing rock, so cave openings stay open.
                if (terrain[i] == 0) continue;
                boolean floorTop = y == cave.floorY && d < 1;
                boolean subFloor = y < cave.floorY && d < 1.05;
                long hash = mix(cave.seed, wx, y, wz);
                int state = shell(cave, wx, y, wz, d, floorTop, subFloor, hash, taintColumn[z * 16 + x]);
                if (state >= 0) terrain[i] = state;
            }
        }
        features(cave, chunkX, chunkZ, terrain);
        // Floor and ceiling dressing inside this chunk.
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int wx = chunkX * 16 + x, wz = chunkZ * 16 + z;
            for (int y = MIN_Y; y <= MAX_Y; y++) {
                int i = index(x, y, z);
                if (terrain[i] != 0 || !interior(cave, distance(cave, wx, y, wz), y)) continue;
                long hash = mix(cave.seed ^ 0xDEC0L, wx, y, wz);
                if (solid(terrain, x, y - 1, z)) floor(cave, terrain, x, y, z, wx, wz, hash, taintColumn[z * 16 + x]);
                else if (solid(terrain, x, y + 1, z)) ceiling(cave, terrain, x, y, z, hash, taintColumn[z * 16 + x]);
            }
        }
    }

    /** Shell block for a cell just outside the interior, or -1 to keep the rock. */
    private static int shell(Cave cave, int wx, int y, int wz, double d, boolean floorTop, boolean subFloor,
                             long hash, boolean taintColumn) {
        int roll = (int) (hash & 1023);
        double hx = wx + .5 - cave.x, hz = wz + .5 - cave.z;
        double horizontal = Math.sqrt(hx * hx + hz * hz);
        switch (cave.kind) {
            case GROTTO:
                if (floorTop) return horizontal < cave.rx * .22 ? id(Blocks.water) : id(Blocks.mycelium);
                if (subFloor) return id(Blocks.dirt);
                if (d < 1.1 && roll < 420) return id(roll < 140 ? Blocks.red_mushroom_block : Blocks.brown_mushroom_block, 14);
                return d < 1.1 && roll < 600 ? id(Blocks.dirt) : -1;
            case RIFT:
                if (d < 1.06) return roll < 80 && CaveBlocks.buddingAmethyst != null ? id(CaveBlocks.buddingAmethyst) : id(CaveBlocks.amethystBlock);
                if (d < 1.13) return id(CaveBlocks.calcite);
                return id(CaveBlocks.smoothBasalt);
            case HIVE:
                if (!taintColumn) return d < 1.1 ? id(CaveBlocks.cobbledDeepslate) : -1;
                // Flesh with plain rock left between, so fibres keep a non-taint neighbour.
                if (floorTop) return roll < 300 ? id(BiomeCaves.taint, 1) : -1;
                if (d < 1.1) return roll < 520 ? id(BiomeCaves.taint, 2) : roll < 640 ? id(BiomeCaves.taint, 1) : -1;
                return -1;
            case TEMPLE:
                if (floorTop) return roll < 600 ? id(CaveBlocks.mossBlock) : id(Blocks.dirt, 2);
                if (subFloor) return id(Blocks.dirt);
                return d < 1.1 && roll < 500 ? id(Blocks.mossy_cobblestone) : d < 1.1 ? id(CaveBlocks.mossBlock) : -1;
            case CATHEDRAL:
                if (floorTop) return BiomeCaves.powderSnow != null && roll < 18 ? id(BiomeCaves.powderSnow) : id(Blocks.snow);
                if (subFloor) return id(Blocks.packed_ice);
                // Packed ice vault with thin calcite seams.
                return Math.floorMod(y + (int) (d * 10), 9) == 0 ? id(CaveBlocks.calcite) : id(Blocks.packed_ice);
            default: { // OASIS
                double pool = cave.rx * .3;
                if (floorTop) {
                    if (horizontal < pool) return id(Blocks.water);
                    return horizontal < pool + 3.5 ? id(Blocks.grass) : id(Blocks.sand);
                }
                if (subFloor) return horizontal < pool - 2 && y == cave.floorY - 1 ? id(Blocks.water) : id(Blocks.sandstone);
                // A glowing "window" in the vault right above the pool.
                if (y > cave.y && horizontal < 3) return id(Blocks.glowstone);
                return id(Blocks.sandstone, roll < 200 ? 2 : 0);
            }
        }
    }

    /** Built pieces that the floor dressing should see: temple hall, ice bridge, pillars. */
    private static void features(Cave cave, int chunkX, int chunkZ, int[] terrain) {
        if (cave.kind == Kind.TEMPLE) temple(cave, chunkX, chunkZ, terrain);
        else if (cave.kind == Kind.CATHEDRAL) {
            // Bridge of packed ice bricks across the cathedral at mid height.
            int bridge = id(CaveBlocks.packedIceBricks != null ? CaveBlocks.packedIceBricks : Blocks.packed_ice);
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                int wx = chunkX * 16 + x, wz = chunkZ * 16 + z;
                if (Math.abs(wz + .5 - cave.z) > 1.5) continue;
                int i = index(x, cave.y, z);
                if (terrain[i] == 0 && interior(cave, distance(cave, wx, cave.y, wz), cave.y)) terrain[i] = bridge;
            }
        }
    }

    /** Flooded hall of mossy stone bricks: 11x11, 7 high, a door in each wall above the water. */
    private static void temple(Cave cave, int chunkX, int chunkZ, int[] terrain) {
        int fy = cave.floorY;
        if (fy + 6 > MAX_Y) return;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            int wx = cave.x + dx, wz = cave.z + dz;
            int x = wx - chunkX * 16, z = wz - chunkZ * 16;
            if (x < 0 || x > 15 || z < 0 || z > 15) continue;
            boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 5;
            boolean pillar = Math.abs(dx) == 3 && Math.abs(dz) == 3;
            boolean door = wall && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && !(Math.abs(dx) == 5 && Math.abs(dz) == 5);
            for (int h = 0; h <= 6; h++) {
                int y = fy + h;
                long hash = mix(cave.seed ^ 0x7E3B1EL, wx, y, wz);
                int brick = id(Blocks.stonebrick, (int) (hash % 10) < 4 ? 1 : (int) (hash % 10) < 6 ? 2 : 0);
                int state;
                if (h == 0 || h == 6) state = brick;
                else if (pillar) state = id(Blocks.stonebrick, h == 3 ? 3 : 0);
                else if (wall) state = door && (h == 2 || h == 3) ? 0 : brick;
                else state = h == 1 ? id(Blocks.water) : 0; // flooded one block deep
                terrain[index(x, y, z)] = state;
            }
        }
    }

    // ------------------------------------------------------------------ dressing

    private static void floor(Cave cave, int[] terrain, int x, int y, int z, int wx, int wz, long hash, boolean taintColumn) {
        int i = index(x, y, z);
        int roll = (int) (hash & 1023);
        Block ground = Block.getBlockById(terrain[i - 256] & 0xFFFF);
        switch (cave.kind) {
            case GROTTO:
                if (ground != Blocks.mycelium) return;
                if (roll < 22) BiomeCaves.giantMushroom(terrain, x, y, z, hash);
                else if (roll < 160) terrain[i] = id((hash >>> 12 & 1) == 0 ? Blocks.brown_mushroom : Blocks.red_mushroom);
                else if (roll < 230 && BiomeTraits.bopMushrooms != null)
                    terrain[i] = id(BiomeTraits.bopMushrooms, roll < 200 ? 3 : (int) (hash >>> 12 & 3)); // mostly glowshrooms
                return;
            case RIFT:
                if (roll < 110 && BiomeCaves.tcCrystal != null) terrain[i] = id(BiomeCaves.tcCrystal, (int) ((hash >>> 12) % 7));
                else if (roll < 150 && CaveBlocks.amethystBuds[3] != null) {
                    // Cluster facing up on a budding block, so it is supported like in a geode.
                    terrain[i - 256] = id(CaveBlocks.buddingAmethyst);
                    terrain[i] = id(CaveBlocks.amethystBuds[3], 1);
                }
                return;
            case HIVE:
                if (!taintColumn || ground == BiomeCaves.taint) return;
                if (roll < 260) terrain[i] = id(BiomeCaves.taintFibres, 1);
                else if (roll < 340) terrain[i] = id(BiomeCaves.taintFibres, 2);
                else if (roll < 380) terrain[i] = id(BiomeCaves.taintFibres, 3); // spore stalks in the hive
                return;
            case TEMPLE:
                if (ground == CaveBlocks.mossBlock || ground == Blocks.dirt) {
                    if (roll < 200) terrain[i] = id(Blocks.tallgrass, 2);
                    else if (roll < 260) terrain[i] = id(Blocks.tallgrass, 1);
                }
                return;
            case CATHEDRAL:
                if (ground == Blocks.snow && roll < 14) stalagmite(terrain, x, y, z, 2 + (int) (hash >>> 12 & 3));
                return;
            default: // OASIS
                if (ground == Blocks.grass) {
                    if (roll < 30) palm(terrain, x, y, z, hash);
                    else if (roll < 220 && nextToWater(terrain, x, y - 1, z)) reeds(terrain, x, y, z, 1 + (int) (hash >>> 12 & 1) + (roll < 120 ? 1 : 0));
                    else if (roll < 420) terrain[i] = id(Blocks.tallgrass, 1);
                    else if (roll < 450) terrain[i] = id(Blocks.yellow_flower);
                } else if (ground == Blocks.sand && roll < 12) terrain[i] = id(Blocks.deadbush);
        }
    }

    private static void ceiling(Cave cave, int[] terrain, int x, int y, int z, long hash, boolean taintColumn) {
        int i = index(x, y, z);
        int roll = (int) (hash & 1023);
        switch (cave.kind) {
            case GROTTO:
                if (roll < 70) terrain[i] = id(CaveBlocks.glowLichen);
                else if (roll < 160) terrain[i] = id(CaveBlocks.hangingRoots);
                return;
            case RIFT:
                if (roll < 50) terrain[i] = id(CaveBlocks.glowLichen);
                return;
            case HIVE:
                if (taintColumn && (terrain[i + 256] & 0xFFFF) != id(BiomeCaves.taint) && roll < 300)
                    terrain[i] = id(BiomeCaves.taintFibres, 0);
                return;
            case TEMPLE:
                if (roll < 380 && BiomeCaves.vineSide(terrain, x, y, z, hash) != 0) BiomeCaves.vineCurtain(terrain, x, y, z, hash);
                else if (roll < 440) terrain[i] = id(CaveBlocks.caveVines, roll < 400 ? 1 : 0);
                return;
            case CATHEDRAL:
                if (roll < 40) stalactite(terrain, x, y, z, 4 + (int) (hash >>> 12 & 7));
                else if (roll < 160 && CaveBlocks.icicle != null) terrain[i] = id(CaveBlocks.icicle);
                return;
            default:
        }
    }

    /** Hanging packed ice spike ending in an icicle. */
    private static void stalactite(int[] terrain, int x, int y, int z, int length) {
        int n = 0;
        for (; n < length && y - n > MIN_Y && terrain[index(x, y - n, z)] == 0 && terrain[index(x, y - n - 1, z)] == 0; n++)
            terrain[index(x, y - n, z)] = id(Blocks.packed_ice);
        if (n > 0 && CaveBlocks.icicle != null && terrain[index(x, y - n, z)] == 0) terrain[index(x, y - n, z)] = id(CaveBlocks.icicle);
    }

    private static void stalagmite(int[] terrain, int x, int y, int z, int height) {
        for (int n = 0; n < height && y + n < MAX_Y && terrain[index(x, y + n, z)] == 0 && terrain[index(x, y + n + 1, z)] == 0; n++)
            terrain[index(x, y + n, z)] = id(Blocks.packed_ice);
    }

    private static boolean nextToWater(int[] terrain, int x, int y, int z) {
        int water = id(Blocks.water);
        return x > 0 && terrain[index(x - 1, y, z)] == water || x < 15 && terrain[index(x + 1, y, z)] == water
                || z > 0 && terrain[index(x, y, z - 1)] == water || z < 15 && terrain[index(x, y, z + 1)] == water;
    }

    private static void reeds(int[] terrain, int x, int y, int z, int height) {
        for (int n = 0; n < height && y + n < MAX_Y && terrain[index(x, y + n, z)] == 0; n++)
            terrain[index(x, y + n, z)] = id(Blocks.reeds);
    }

    /** Small palm: jungle trunk 4..6 with a cross of non-decaying jungle leaves. */
    private static void palm(int[] terrain, int x, int y, int z, long hash) {
        if (x < 2 || x > 13 || z < 2 || z > 13) return;
        int height = 4 + (int) (hash >>> 14 & 3) % 3;
        if (y + height + 1 > MAX_Y) return;
        for (int n = 0; n <= height + 1; n++) if (terrain[index(x, y + n, z)] != 0) return;
        for (int n = 0; n < height; n++) terrain[index(x, y + n, z)] = id(Blocks.log, 3);
        int leaves = id(Blocks.leaves, 3 | 4); // jungle, never decays
        int top = y + height;
        terrain[index(x, top, z)] = leaves;
        for (int r = 1; r <= 2; r++) {
            int ly = r == 2 ? top - 1 : top;
            int[][] arms = {{r, 0}, {-r, 0}, {0, r}, {0, -r}};
            for (int[] a : arms) if (terrain[index(x + a[0], ly, z + a[1])] == 0) terrain[index(x + a[0], ly, z + a[1])] = leaves;
        }
    }
}
