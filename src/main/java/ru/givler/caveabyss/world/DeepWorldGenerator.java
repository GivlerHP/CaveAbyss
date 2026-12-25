package ru.givler.caveabyss.world;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.MapGenCaves;
import net.minecraft.world.gen.MapGenRavine;
import net.minecraft.world.biome.BiomeGenBase;
import ru.givler.caveabyss.block.CaveBlocks;
import ru.givler.caveabyss.data.MinusOneLayer;
import ru.givler.caveabyss.integration.thaumcraft.ThaumcraftIntegration;
import ru.givler.caveabyss.integration.bop.BopIntegration;
import ru.givler.caveabyss.integration.mf2.Mf2Integration;
import ru.givler.caveabyss.config.DeepOreConfig;
import ru.givler.caveabyss.config.MigrationConfig;
import net.minecraft.world.ChunkPosition;
import net.minecraft.tileentity.TileEntity;
import ru.givler.caveabyss.integration.mbo.MboIntegration;

/** Terrain extension called by ChunkProviderGenerate before returning a new chunk. */
public final class DeepWorldGenerator {
    // MapGenBase seeds from chunk coordinates. A fixed offset gives the lower
    // layer its own continuous cave network instead of copying the upper one.
    private static final int DEEP_CAVE_X_OFFSET = 8192;
    private static final int DEEP_CAVE_Z_OFFSET = -8192;
    private DeepWorldGenerator() { }

    public static int[] prepareTerrain(World world, Block[] blocks, int chunkX, int chunkZ) {
        return prepareTerrain(world, blocks, chunkX, chunkZ, true, 48);
    }

    private static int[] prepareTerrain(World world, Block[] blocks, int chunkX, int chunkZ,
                                        boolean connectCaves, int connectionCeiling) {
        if (world.provider.dimensionId != 0 || world.isRemote) return null;
        for (int i = 0; i < blocks.length; i++)
            if ((i & 255) <= 4 && blocks[i] == Blocks.bedrock) blocks[i] = Blocks.stone;
        Random random = new Random(world.getSeed() ^ ((long) chunkX * 341873128712L)
                ^ ((long) chunkZ * 132897987541L) ^ 0xCA7EAB55L);
        int[] terrain = new int[16384];
        int stone = Block.getIdFromBlock(Blocks.stone);
        int deepslate = Block.getIdFromBlock(CaveBlocks.deepslate);
        int bedrock = Block.getIdFromBlock(Blocks.bedrock);
        int baseX = chunkX << 4, baseZ = chunkZ << 4;
        long seed = world.getSeed();

        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            // Keep the uneven vanilla bedrock style, but move its floor to -64.
            int bedrockThickness = 1 + random.nextInt(5);
            for (int y = -64; y < 0; y++) {
                int index = ((y + 64) << 8) | (z << 4) | x;
                if (y < -64 + bedrockThickness) {
                    terrain[index] = bedrock;
                    continue;
                }
                int wx = baseX + x, wz = baseZ + z;
                double transition = Math.max(0.0, Math.min(1.0, (-y - 3.0) / 19.0));
                double variation = noise(seed ^ 0x2A59L, wx / 6.0, y / 5.0, wz / 6.0);
                terrain[index] = variation < transition ? deepslate : stone;
            }
        }

        boolean ocean = isOcean(world.getBiomeGenForCoords(baseX + 8, baseZ + 8));
        carveVanillaCaves(world, blocks, terrain, chunkX, chunkZ, connectCaves && connectionCeiling > 14);
        // Continue the upper network through Y=0 with the same carver and seeds.
        boolean continued = !ocean && CaveContinuation.carve(world, blocks, terrain, chunkX, chunkZ, connectCaves);
        MountainCaves.carve(world, chunkX, chunkZ, terrain);
        // Biome pockets span the whole underground height. Only new chunks may change the
        // upper world (migration keeps saved Y>=0 terrain), so their edits are collected on
        // a combined Y=-64..63 array and applied to the Chunk in onProvideChunk.
        boolean newChunk = connectCaves && connectionCeiling > 14;
        BiomeCaves.Context pockets = BiomeCaves.context(world, chunkX, chunkZ);
        int[] full = BiomeCaves.full(terrain, blocks, newChunk);
        int[] upperBefore = newChunk ? full.clone() : null;
        if (newChunk) {
            boolean[] mountainColumns = new boolean[256];
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                mountainColumns[z * 16 + x] = MountainCaves.isMountain(world.getBiomeGenForCoords(baseX + x, baseZ + z));
            pockets.enableUpper(BiomeCaves.surface(blocks), mountainColumns);
        }
        BiomeCaves.carve(world, chunkX, chunkZ, full, pockets);
        System.arraycopy(full, 0, terrain, 0, terrain.length);
        if (connectCaves && !ocean && !continued)
            connectToVanillaCave(blocks, terrain, stone, deepslate, seed, chunkX, chunkZ, connectionCeiling);
        if (!ocean) fillDeepLiquids(terrain, random);
        boolean[] trench = OceanCaves.generateWithTrenches(world, seed, chunkX, chunkZ, terrain,
                connectCaves ? blocks : null, newChunk ? full : null);
        MountainCaves.line(world, chunkX, chunkZ, terrain);

        int[] beforeOres = terrain.clone();
        // Keep common utility ores worth mining in the lower layer, while
        // coal and diamonds remain scarce compared with their upper budget.
        configuredVein(random, terrain, stone, deepslate, Blocks.coal_ore, CaveBlocks.coalOre, DeepOreConfig.VANILLA[0]);
        configuredVein(random, terrain, stone, deepslate, Blocks.iron_ore, CaveBlocks.ironOre, DeepOreConfig.VANILLA[1]);
        configuredVein(random, terrain, stone, deepslate, Blocks.gold_ore, CaveBlocks.goldOre, DeepOreConfig.VANILLA[2]);
        configuredVein(random, terrain, stone, deepslate, Blocks.redstone_ore, CaveBlocks.redstoneOre, DeepOreConfig.VANILLA[3]);
        configuredVein(random, terrain, stone, deepslate, Blocks.lapis_ore, CaveBlocks.lapisOre, DeepOreConfig.VANILLA[4]);
        configuredVein(random, terrain, stone, deepslate, Blocks.diamond_ore, CaveBlocks.diamondOre, DeepOreConfig.VANILLA[5]);
        net.minecraft.world.biome.BiomeGenBase biome = world.getBiomeGenForCoords(baseX + 8, baseZ + 8);
        if (MountainCaves.isMountain(biome))
            configuredVein(random, terrain, stone, deepslate, Blocks.emerald_ore, CaveBlocks.emeraldOre, DeepOreConfig.VANILLA[6]);
        ThaumcraftIntegration.generate(world, random, terrain, deepslate, chunkX, chunkZ);
        Mf2Integration.generate(world, random, terrain, deepslate);
        boolean[] mountains = new boolean[256];
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
            mountains[z * 16 + x] = MountainCaves.isMountain(world.getBiomeGenForCoords(baseX + x, baseZ + z));
        OreExposure.cull(beforeOres, terrain, mountains, seed, chunkX, chunkZ);
        // BoP places cave-surface features (moss, mushrooms) that must stay exposed.
        BopIntegration.generate(world, random, terrain, deepslate, chunkX, chunkZ);
        // Linings after ores: they only replace plain stone/deepslate, so ore stays in styled walls.
        System.arraycopy(terrain, 0, full, 0, terrain.length);
        BiomeCaves.line(world, chunkX, chunkZ, full, pockets);
        System.arraycopy(full, 0, terrain, 0, terrain.length);
        AmethystGeodes.generate(seed, chunkX, chunkZ, terrain);
        OceanCaves.fillCavities(world, chunkX, chunkZ, terrain);
        MboIntegration.generate(seed, chunkX, chunkZ, terrain, stone, deepslate);
        MountainCaves.decorate(world, chunkX, chunkZ, terrain);
        System.arraycopy(terrain, 0, full, 0, terrain.length);
        BiomeCaves.decorate(world, chunkX, chunkZ, full, pockets);
        // Rare hand-shaped caves (grotto, lake, hive, temple, cathedral, oasis) override the styling.
        RareCaves.generate(world, chunkX, chunkZ, full);
        if (trench != null) MagmaTrenches.protectWalls(trench, beforeOres, full);
        System.arraycopy(full, 0, terrain, 0, terrain.length);
        if (newChunk) {
            int[] edits = BiomeCaves.upperEdits(full, upperBefore);
            if (edits.length > 0) synchronized (UPPER_EDITS) { UPPER_EDITS.put(terrain, edits); }
        }
        return terrain;
    }

    /** Upper-world pocket edits keyed by the terrain array returned from prepareTerrain. */
    private static final java.util.Map<int[], int[]> UPPER_EDITS = new java.util.WeakHashMap<int[], int[]>();

    public static void onProvideChunk(Chunk chunk, int[] terrain) {
        if (terrain != null) {
            int[] edits;
            synchronized (UPPER_EDITS) { edits = UPPER_EDITS.remove(terrain); }
            if (edits != null) {
                // Write storage directly, like the generator's own block array: Chunk.func_150807_a
                // runs onBlockAdded, and liquids then query (and generate) neighbouring chunks.
                ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
                boolean sky = !chunk.worldObj.provider.hasNoSky;
                for (int n = 0; n < edits.length; n += 2) {
                    int i = edits[n], state = edits[n + 1];
                    int x = i & 15, z = i >> 4 & 15, y = (i >> 8) - 64;
                    if (y < 0 || y > 255) continue;
                    if (storage[y >> 4] == null) storage[y >> 4] = new ExtendedBlockStorage(y >> 4 << 4, sky);
                    storage[y >> 4].func_150818_a(x, y & 15, z, Block.getBlockById(state & 0xFFFF));
                    storage[y >> 4].setExtBlockMetadata(x, y & 15, z, state >>> 16 & 15);
                }
                chunk.generateSkylightMap();
            }
            MinusOneLayer.fillGeneratedChunk(chunk, terrain);
            MinusOneLayer.activateGeneratedLiquids(chunk);
        }
    }

    /** Generates the missing lower layer and blends its caves into saved terrain. */
    public static void migrateChunk(Chunk chunk) {
        World world = chunk.worldObj;
        if (world.isRemote || world.provider.dimensionId != 0) return;
        Block[] upper = new Block[65536];
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
            for (int y = 0; y < 256; y++)
                upper[((x * 16 + z) << 8) | y] = chunk.getBlock(x, y, z);
        int strength = MigrationConfig.strength;
        if (strength == MigrationConfig.FULL) {
            // Let the existing carvers cut through ores and structures as well.
            // Uncarved blocks are restored by migrationReplacement below.
            for (int column = 0; column < 256; column++) for (int y = 0; y <= 14; y++) {
                int index = (column << 8) | y;
                if (upper[index] != Blocks.air && upper[index] != Blocks.water)
                    upper[index] = Blocks.stone;
            }
        }
        int[] terrain = prepareTerrain(world, upper, chunk.xPosition, chunk.zPosition,
                strength >= MigrationConfig.SAFE, 14);
        if (terrain == null) return;
        MinusOneLayer.fillGeneratedChunk(chunk, terrain);
        ExtendedBlockStorage bottom = chunk.getBlockStorageArray()[0];
        if (bottom != null) {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
                for (int y = 0; y <= 14; y++) {
                    Block old = bottom.getBlockByExtId(x, y, z);
                    Block replacement = migrationReplacement(old, bottom.getExtBlockMetadata(x, y, z),
                            upper[((x * 16 + z) << 8) | y], y, strength);
                    if (replacement != old) {
                        TileEntity tile = (TileEntity) chunk.chunkTileEntityMap.remove(new ChunkPosition(x, y, z));
                        if (tile != null) tile.invalidate();
                        bottom.func_150818_a(x, y, z, replacement);
                        bottom.setExtBlockMetadata(x, y, z, 0);
                    }
                }
        }
        // ChunkDataEvent.Load runs before ChunkProviderServer registers this chunk.
        // Modded opacity queries may call World.getBlockMetadata and load it recursively.
        MinusOneLayer.deferMigrationRelight(chunk);
        chunk.setChunkModified();
    }

    static Block migrationReplacement(Block old, int metadata, Block generated, int y) {
        return migrationReplacement(old, metadata, generated, y, MigrationConfig.SAFE);
    }

    static Block migrationReplacement(Block old, int metadata, Block generated, int y, int strength) {
        if (y < 0 || y > 14 || strength == MigrationConfig.PRESERVE) return old;
        boolean floor = old == Blocks.bedrock && y <= 4;
        if (strength == MigrationConfig.BEDROCK_ONLY) return floor ? Blocks.stone : old;
        // Carver lava under Y=10 is re-dug by the cave continuation replay.
        if (y < 10 && generated == Blocks.air && CaveContinuation.isLava(old)) return Blocks.air;
        if (strength != MigrationConfig.FULL && (metadata != 0 || (old != Blocks.stone && !floor)))
            return old;
        if (generated == Blocks.air || generated == Blocks.water) return generated;
        return floor ? Blocks.stone : old;
    }

    private static void vein(Random random, int[] terrain, int stone, int deepslate,
                             Block vanillaOre, Block deepOre, int count, int size, int minY, int maxY) {
        int vanilla = Block.getIdFromBlock(vanillaOre), deep = Block.getIdFromBlock(deepOre);
        for (int n = 0; n < count; n++) {
            int x = random.nextInt(16), z = random.nextInt(16);
            int y = minY + random.nextInt(maxY - minY + 1);
            for (int i = 0; i < size; i++) {
                if (x >= 0 && x < 16 && z >= 0 && z < 16 && y >= -63 && y < 0) {
                    int index = ((y + 64) << 8) | (z << 4) | x;
                    if (terrain[index] == deepslate) terrain[index] = deep;
                    else if (terrain[index] == stone) terrain[index] = vanilla;
                }
                x += random.nextInt(3) - 1;
                y += random.nextInt(3) - 1;
                z += random.nextInt(3) - 1;
            }
        }
    }

    private static void configuredVein(Random random, int[] terrain, int stone, int deepslate,
                                       Block normal, Block deep, DeepOreConfig.Rule rule) {
        if (DeepOreConfig.enabled(rule) && random.nextDouble() < rule.chance)
            vein(random, terrain, stone, deepslate, normal, deep,
                    DeepOreConfig.attempts(rule, random), rule.size, rule.minY, rule.maxY);
    }

    /**
     * Independent deep network. Vanilla start heights span the whole 256-high array, i.e.
     * real Y=-64..63 here, so most tunnels would start above Y=0 and only their lower half
     * would be copied, leaving flat stone ceilings exactly at Y=0. Start heights are
     * therefore compressed into real Y=-52..-10 (paths and random sequence are unchanged).
     * The rare tunnel that still climbs past Y=0 continues into the upper stone in new chunks.
     */
    private static void carveVanillaCaves(World world, Block[] upper, int[] lower, int chunkX, int chunkZ,
                                          boolean carveUpper) {
        Block[] shifted = new Block[65536];
        int bedrock = Block.getIdFromBlock(Blocks.bedrock);
        for (int column = 0; column < 256; column++) {
            int vanillaColumn = column << 8;
            for (int y = 0; y < 64; y++) {
                int id = lower[lowerIndex(column, y)];
                shifted[vanillaColumn | y] = y < 10 || id == bedrock ? Blocks.bedrock : Blocks.stone;
            }
            for (int y = 64; y < 256; y++)
                shifted[vanillaColumn | y] = upper[vanillaColumn | (y - 64)];
        }
        int deepChunkX = chunkX + DEEP_CAVE_X_OFFSET;
        int deepChunkZ = chunkZ + DEEP_CAVE_Z_OFFSET;
        new DeepCaves().func_151539_a(null, world, deepChunkX, deepChunkZ, shifted);
        new DeepRavine().func_151539_a(null, world, deepChunkX, deepChunkZ, shifted);
        copyCarvedCaves(shifted, upper, lower);
        if (carveUpper) for (int column = 0; column < 256; column++) {
            int vanillaColumn = column << 8;
            for (int y = 64; y < 64 + 24; y++) {
                Block result = shifted[vanillaColumn | y];
                if ((result == null || result == Blocks.air) && upper[vanillaColumn | (y - 64)] == Blocks.stone
                        && !nearUpperLiquid(upper, column >> 4, y - 64, column & 15, 2))
                    upper[vanillaColumn | (y - 64)] = Blocks.air;
            }
        }
    }

    /**
     * Share of source chunks whose cave systems the deep network keeps. Vanilla spreads its
     * systems over ~128 blocks of height; compressed into 42 blocks they would be three times
     * denser than the upper world, on top of continued tunnels and pocket rooms.
     */
    static int deepCavePercent = 35, deepRavinePercent = 50;

    private static boolean keep(long seed, int chunkX, int chunkZ, long salt, int percent) {
        long n = seed ^ (chunkX * 0x9E3779B97F4A7C15L) ^ (chunkZ * 0xC2B2AE3D27D4EB4FL) ^ salt;
        n ^= n >>> 31; n *= 0xBF58476D1CE4E5B9L; n ^= n >>> 29;
        return Math.floorMod(n, 100) < percent;
    }

    private static final class DeepCaves extends MapGenCaves {
        private boolean nested;

        @Override
        protected void func_151538_a(World world, int sourceX, int sourceZ, int chunkX, int chunkZ, Block[] blocks) {
            // MapGenBase reseeds per source chunk, so skipping one leaves the others unchanged.
            if (keep(world.getSeed(), sourceX, sourceZ, 0xDEE9CA7EL, deepCavePercent))
                super.func_151538_a(world, sourceX, sourceZ, chunkX, chunkZ, blocks);
        }

        @Override
        protected void func_151541_a(long seed, int chunkX, int chunkZ, Block[] blocks, double x, double y,
                                     double z, float width, float yaw, float pitch, int step, int steps,
                                     double vertical) {
            if (nested) {
                super.func_151541_a(seed, chunkX, chunkZ, blocks, x, y, z, width, yaw, pitch, step, steps, vertical);
                return;
            }
            nested = true;
            try {
                super.func_151541_a(seed, chunkX, chunkZ, blocks, x, 12 + y * 42 / 128, z,
                        width, yaw, pitch, step, steps, vertical);
            } finally {
                nested = false;
            }
        }
    }

    private static final class DeepRavine extends MapGenRavine {
        @Override
        protected void func_151538_a(World world, int sourceX, int sourceZ, int chunkX, int chunkZ, Block[] blocks) {
            if (keep(world.getSeed(), sourceX, sourceZ, 0xDEE9AA71L, deepRavinePercent))
                super.func_151538_a(world, sourceX, sourceZ, chunkX, chunkZ, blocks);
        }

        @Override
        protected void func_151540_a(long seed, int chunkX, int chunkZ, Block[] blocks, double x, double y,
                                     double z, float width, float yaw, float pitch, int step, int steps,
                                     double vertical) {
            // Vanilla ravines start at array Y 20..67; keep their full depth below real Y=-20.
            super.func_151540_a(seed, chunkX, chunkZ, blocks, x, Math.min(y, 44), z,
                    width, yaw, pitch, step, steps, vertical);
        }
    }

    static void copyCarvedCaves(Block[] shifted, Block[] upper, int[] lower) {
        for (int column = 0; column < 256; column++) {
            int vanillaColumn = column << 8;
            for (int y = 10; y < 64; y++) {
                Block result = shifted[vanillaColumn | y];
                if (result == null || result == Blocks.air)
                    lower[lowerIndex(column, y)] = 0;
            }
        }
    }

    /** Vanilla columns are X-major; negative sections are Z-major. */
    static int lowerIndex(int vanillaColumn, int shiftedY) {
        return (shiftedY << 8) | ((vanillaColumn & 15) << 4) | (vanillaColumn >> 4);
    }

    static void connectToVanillaCave(Block[] upper, int[] lower, int stone, int deepslate,
                                     long seed, int chunkX, int chunkZ) {
        connectToVanillaCave(upper, lower, stone, deepslate, seed, chunkX, chunkZ, 48);
    }

    private static void connectToVanillaCave(Block[] upper, int[] lower, int stone, int deepslate,
                                             long seed, int chunkX, int chunkZ, int ceiling) {
        // Inspect each upper opening once: liquid-neighbour checks are deliberately
        // outside the lower/upper pairing loop as the search now spans the whole chunk.
        java.util.List<int[]> openings = new java.util.ArrayList<int[]>();
        for (int x = 2; x < 14; x++) for (int z = 2; z < 14; z++) {
            int column = (x * 16 + z) << 8;
            for (int y = 1; y <= ceiling - 2; y++) {
                Block cave = upper[column | y];
                if ((cave == null || cave == Blocks.air) && upper[column | (y + 1)] == Blocks.stone
                        && !nearUpperLiquid(upper, x, y, z, 3))
                    openings.add(new int[]{x, y, z});
            }
        }
        if (openings.isEmpty()) return;
        int best = Integer.MAX_VALUE;
        int lowerX = 0, lowerY = 0, lowerZ = 0, upperX = 0, upperY = 0, upperZ = 0;
        for (int x = 2; x < 14; x++) for (int z = 2; z < 14; z++) {
            int y = 0;
            for (int candidate = -1; candidate >= -40; candidate--)
                if (lower[((candidate + 64) << 8) | (z << 4) | x] == 0) {
                    y = candidate;
                    break;
                }
            if (y == 0) continue;
            for (int[] opening : openings) {
                int tx = opening[0], ty = opening[1], tz = opening[2];
                int score = (tx - x) * (tx - x) + (tz - z) * (tz - z) + (ty - y) * (ty - y);
                if (score < best) {
                    best = score;
                    lowerX = x; lowerY = y; lowerZ = z;
                    upperX = tx; upperY = ty; upperZ = tz;
                }
            }
        }
        if (best == Integer.MAX_VALUE) return;
        Random shape = new Random(seed ^ ((long) chunkX * 341873128712L)
                ^ ((long) chunkZ * 132897987541L) ^ 0x71A9C43EL);
        double bendX = (shape.nextDouble() - 0.5) * 5.0;
        double bendZ = (shape.nextDouble() - 0.5) * 5.0;
        double phase = shape.nextDouble() * Math.PI * 2.0;
        int steps = Math.max(Math.abs(upperY - lowerY),
                Math.max(Math.abs(upperX - lowerX), Math.abs(upperZ - lowerZ))) * 3;
        for (int step = 0; step <= steps; step++) {
            double t = (double) step / steps;
            double curve = Math.sin(Math.PI * t);
            double cx = lowerX + (upperX - lowerX) * t + 0.5 + bendX * curve;
            double cy = lowerY + (upperY - lowerY) * t + 0.5;
            double cz = lowerZ + (upperZ - lowerZ) * t + 0.5 + bendZ * curve;
            double radius = 1.45 + 0.35 * Math.sin(t * Math.PI * 3.0 + phase);
            for (int x = Math.max(1, (int) Math.floor(cx - radius)); x <= Math.min(14, (int) Math.ceil(cx + radius)); x++)
                for (int z = Math.max(1, (int) Math.floor(cz - radius)); z <= Math.min(14, (int) Math.ceil(cz + radius)); z++)
                    for (int y = Math.max(-54, (int) Math.floor(cy - radius)); y <= Math.min(ceiling, (int) Math.ceil(cy + radius)); y++) {
                        double dx = x + 0.5 - cx, dy = y + 0.5 - cy, dz = z + 0.5 - cz;
                        if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                        if (y < 0) {
                            int index = ((y + 64) << 8) | (z << 4) | x;
                            if (lower[index] == stone || lower[index] == deepslate) lower[index] = 0;
                        } else {
                            int index = ((x * 16 + z) << 8) | y;
                            if (upper[index] == Blocks.stone && !nearUpperLiquid(upper, x, y, z, 2))
                                upper[index] = Blocks.air;
                        }
                    }
        }
    }

    private static boolean nearUpperLiquid(Block[] upper, int x, int y, int z, int radius) {
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++)
            for (int dy = -radius; dy <= radius; dy++) {
                int bx = x + dx, by = y + dy, bz = z + dz;
                if (bx < 0 || bx >= 16 || bz < 0 || bz >= 16 || by < 0 || by >= 256) continue;
                Block block = upper[((bx * 16 + bz) << 8) | by];
                if (block != null && (block == Blocks.lava || block == Blocks.flowing_lava
                        || block == Blocks.water || block == Blocks.flowing_water)) return true;
            }
        return false;
    }

    private static void fillDeepLiquids(int[] terrain, Random random) {
        int lava = Block.getIdFromBlock(Blocks.lava);
        int water = Block.getIdFromBlock(Blocks.water);
        // Cave air below the lava level becomes a connected, naturally shaped pool.
        for (int y = -54; y <= -52; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = ((y + 64) << 8) | (z << 4) | x;
            if (terrain[index] == 0) terrain[index] = lava;
        }
        // A source pool needs a solid basin and a level surface. Isolated floor
        // sources become waterfalls when the negative sections start ticking.
        if (random.nextInt(3) != 0) return;
        for (int attempt = 0; attempt < 48; attempt++) {
            int x = 3 + random.nextInt(10), z = 3 + random.nextInt(10);
            int y = -43 + random.nextInt(29);
            int index = ((y + 64) << 8) | (z << 4) | x;
            if (terrain[index] != 0 || terrain[index - 256] == 0) continue;
            boolean basin = true;
            for (int dx = -3; dx <= 3 && basin; dx++) for (int dz = -3; dz <= 3; dz++) {
                int site = ((y + 64) << 8) | ((z + dz) << 4) | (x + dx);
                if (terrain[site - 256] == 0 || (dx * dx + dz * dz > 5 && terrain[site] == 0)) {
                    basin = false;
                    break;
                }
            }
            if (!basin) continue;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 5) continue;
                int site = ((y + 64) << 8) | ((z + dz) << 4) | (x + dx);
                if (terrain[site] == 0) terrain[site] = water;
            }
            return;
        }
    }

    static boolean isOcean(BiomeGenBase biome) {
        return OceanCaves.isOceanBiome(biome);
    }

    public static double noise(long seed, double x, double y, double z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = smooth(x - ix), fy = smooth(y - iy), fz = smooth(z - iz);
        double result = 0;
        for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = 0; dz <= 1; dz++) {
            double weight = (dx == 0 ? 1 - fx : fx) * (dy == 0 ? 1 - fy : fy) * (dz == 0 ? 1 - fz : fz);
            result += weight * hash(seed, ix + dx, iy + dy, iz + dz);
        }
        return result;
    }

    private static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static double hash(long seed, int x, int y, int z) {
        long n = seed ^ (x * 0x632BE59BD9B4E019L) ^ (y * 0x9E3779B97F4A7C15L)
                ^ (z * 0xC2B2AE3D27D4EB4FL);
        n ^= n >>> 30; n *= 0xBF58476D1CE4E5B9L;
        n ^= n >>> 27; n *= 0x94D049BB133111EBL;
        n ^= n >>> 31;
        return (n >>> 11) * 0x1.0p-53;
    }
}
