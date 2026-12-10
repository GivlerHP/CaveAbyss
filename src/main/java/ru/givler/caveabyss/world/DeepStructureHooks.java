package ru.givler.caveabyss.world;

import java.util.Random;
import net.minecraft.init.Blocks;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureMineshaftStart;
import net.minecraft.block.Block;
import ru.givler.caveabyss.block.CaveBlocks;

/** Extends vanilla structure placement into the generated negative layer. */
public final class DeepStructureHooks {
    private static final Map<IChunkProvider, DeepMineshaftGenerator> MINESHAFTS =
            new WeakHashMap<IChunkProvider, DeepMineshaftGenerator>();
    private DeepStructureHooks() { }

    public static int dungeonY(Random random, World world) {
        return world.provider.dimensionId == 0 ? random.nextInt(320) - 64 : random.nextInt(256);
    }

    /**
     * Kept for the ChunkProviderGenerate patch, but no longer draws from the populate Random:
     * extra draws shifted every later decoration of the chunk (trees, flowers, ores).
     * Lakes are moved below Y=0 by {@link #lakeY}, which uses its own position-based generator.
     */
    public static int lavaLakeY(int vanillaY, Random random, World world) {
        return vanillaY;
    }

    /** Lowest base height WorldGenLakes may use (vanilla: 4). */
    public static int lakeFloor(World world) {
        return world != null && world.provider.dimensionId == 0 ? -60 : 4;
    }

    /**
     * Entry height of every WorldGenLakes call. Generators pick heights for a 0..255 world,
     * so underground lakes (below sea level) are split: non-water lakes (lava, BoP poison...)
     * move below Y=0 three times in five, underground water lakes once in two.
     * Surface lakes (Y >= 56) are left where their generator put them.
     */
    public static int lakeY(Block liquid, World world, Random populateRandom, int x, int y, int z) {
        if (world == null || world.provider.dimensionId != 0 || y >= 56 || y < 0) return y;
        // Own generator from position and seed: the populate Random must not advance,
        // otherwise every later decoration of the chunk (trees, flowers, ores) would move.
        long n = world.getSeed() ^ (x * 341873128712L) ^ (z * 132897987541L) ^ (y * 0x5DEECE66DL) ^ 0x1A4E5L;
        n ^= n >>> 31; n *= 0xBF58476D1CE4E5B9L; n ^= n >>> 29; n *= 0x94D049BB133111EBL; n ^= n >>> 32;
        int roll = (int) Math.floorMod(n, 10);
        boolean water = liquid == net.minecraft.init.Blocks.water || liquid == net.minecraft.init.Blocks.flowing_water;
        if (roll < (water ? 5 : 6)) return -56 + (int) Math.floorMod(n >>> 8, 48);
        return y;
    }

    private static long wallKey = Long.MIN_VALUE;
    private static Random wallRandom;

    /**
     * Dungeon wall/floor block. In snowy biomes dungeons are built from a random mix of
     * packed ice bricks, packed ice, chiseled packed ice and snow bricks. The mix uses its own
     * generator keyed by the dungeon position, never the populate Random.
     */
    public static Block dungeonWall(World world, int x, int y, int z, Block vanilla) {
        if (world.provider.dimensionId != 0) return vanilla;
        if (icy(world, x, z) && CaveBlocks.packedIceBricks != null) {
            long key = world.getSeed() ^ (x * 341873128712L) ^ (z * 132897987541L) ^ (y * 0x5DEECE66DL);
            if (key != wallKey || wallRandom == null) {
                wallKey = key;
                wallRandom = new Random(key);
            }
            int roll = wallRandom.nextInt(20);
            return roll < 11 ? CaveBlocks.packedIceBricks : roll < 15 ? Blocks.packed_ice
                    : roll < 18 ? CaveBlocks.snowBricks : CaveBlocks.chiseledPackedIce;
        }
        return y < 0 ? CaveBlocks.cobbledDeepslate : vanilla;
    }

    private static final java.util.Map<String, String> MBO_MOBS = new java.util.HashMap<String, String>();

    /**
     * Registered entity name of an MBO mob by its API species id ("stray", "husk"...), or null
     * when MBO or the mob is missing. Older MBO without api.entity: by class name.
     */
    private static String mboMob(String species, String legacyClass) {
        if (MBO_MOBS.containsKey(species)) return MBO_MOBS.get(species);
        String name = null;
        if (cpw.mods.fml.common.Loader.isModLoaded("mbo")) {
            try {
                Object mapped = Class.forName("ru.givler.mbo.api.entity.MboEntities")
                        .getMethod("getEntityName", String.class).invoke(null, species);
                if (mapped instanceof String) name = (String) mapped;
            } catch (ReflectiveOperationException api) {
                try {
                    Class<?> mob = Class.forName("ru.givler.mbo.entity.monster." + legacyClass);
                    Object mapped = net.minecraft.entity.EntityList.classToStringMapping.get(mob);
                    if (mapped instanceof String) name = (String) mapped;
                } catch (ClassNotFoundException ignored) { }
            }
        }
        MBO_MOBS.put(species, name);
        return name;
    }

    /**
     * Spawner mob by biome when MBO is loaded: strays in snowy dungeons, bogged instead of
     * skeletons in swamps, husks and parched instead of zombies and skeletons in hot deserts.
     */
    public static String dungeonMob(String vanilla, World world, int x, int y, int z) {
        if (world.provider.dimensionId != 0) return vanilla;
        String mob = null;
        if (icy(world, x, z)) mob = mboMob("stray", "EntityMBOStray");
        else {
            net.minecraft.world.biome.BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
            if (biome != null && is(biome, net.minecraftforge.common.BiomeDictionary.Type.SWAMP)) {
                if ("Skeleton".equals(vanilla)) mob = mboMob("bogged", "EntityMBOBogged");
            } else if (biome != null && is(biome, net.minecraftforge.common.BiomeDictionary.Type.SANDY)
                    && is(biome, net.minecraftforge.common.BiomeDictionary.Type.HOT)) {
                if ("Zombie".equals(vanilla)) mob = mboMob("husk", "EntityMBOHusk");
                else if ("Skeleton".equals(vanilla)) mob = mboMob("parched", "EntityMBOParched");
            }
        }
        return mob != null ? mob : vanilla;
    }

    private static boolean is(net.minecraft.world.biome.BiomeGenBase biome, net.minecraftforge.common.BiomeDictionary.Type type) {
        return net.minecraftforge.common.BiomeDictionary.isBiomeOfType(biome, type);
    }

    private static boolean icy(World world, int x, int z) {
        net.minecraft.world.biome.BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        return biome != null && (biome.getEnableSnow()
                || net.minecraftforge.common.BiomeDictionary.isBiomeOfType(biome,
                net.minecraftforge.common.BiomeDictionary.Type.SNOWY));
    }

    private static synchronized DeepMineshaftGenerator mineshafts(IChunkProvider provider) {
        DeepMineshaftGenerator generator = MINESHAFTS.get(provider);
        if (generator == null) {
            generator = new DeepMineshaftGenerator();
            MINESHAFTS.put(provider, generator);
        }
        return generator;
    }

    public static void prepareMineshafts(IChunkProvider provider, World world, int chunkX, int chunkZ) {
        if (world.provider.dimensionId != 0) return;
        DeepMineshaftGenerator generator = mineshafts(provider);
        try {
            generator.func_151539_a(provider, world, chunkX, chunkZ, null);
        } finally {
            generator.releaseWorld();
        }
    }

    public static void populateMineshafts(IChunkProvider provider, World world, int chunkX, int chunkZ) {
        if (world.provider.dimensionId != 0) return;
        DeepMineshaftGenerator generator = mineshafts(provider);
        Random random = new Random(world.getSeed() ^ ((long) chunkX * 341873128712L)
                ^ ((long) chunkZ * 132897987541L) ^ 0xD33F5A17L);
        try {
            generator.generateStructuresInChunk(world, random, chunkX, chunkZ);
        } finally {
            generator.releaseWorld();
        }
    }

    public static void placeDeepMineshaft(StructureMineshaftStart start, Random random) {
        StructureBoundingBox box = start.getBoundingBox();
        int height = box.getYSize();
        // Large vanilla networks cross Y=0; their lower corridors remain above bedrock.
        int minY = height <= 56 ? -58 + random.nextInt(57 - height) : -58;
        int offset = minY - box.minY;
        box.offset(0, offset, 0);
        for (Object part : start.getComponents())
            ((StructureComponent) part).getBoundingBox().offset(0, offset, 0);
    }
}
