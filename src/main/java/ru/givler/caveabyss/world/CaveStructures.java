package ru.givler.caveabyss.world;

import ru.givler.caveabyss.integration.thaumcraft.ExpeditionSites;
import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.ChestGenHooks;

/**
 * Small structures and features below Y=0 that need real block updates or tile entities, so
 * they are placed while chunks populate rather than in the generation array: lava and water
 * springs, miner camps, tuff laboratories, turtle nests and the loot chests of rare caves.
 *
 * Each feature stays inside the populate window (x/z + 8..23), whose four chunks are loaded,
 * and draws only from its own position-seeded Random.
 */
public final class CaveStructures implements IWorldGenerator {
    private static final int MIN_Y = -56, MAX_Y = -6;

    private static Block chiseledCopper, copperGrate, tuff, chiseledTuff, chiseledTuffBricks, seaLantern, turtleEgg;
    private static boolean mboLookedUp;

    @Override
    public void generate(Random unused, int chunkX, int chunkZ, World world, IChunkProvider generator, IChunkProvider provider) {
        if (world.provider.dimensionId != 0) return;
        lookupMbo();
        long seed = world.getSeed();
        int baseX = chunkX * 16 + 8, baseZ = chunkZ * 16 + 8;
        Random random = new Random(seed ^ 0x57C0C7E5L ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L));
        BiomeGenBase biome = world.getBiomeGenForCoords(baseX + 8, baseZ + 8);
        if (biome == null || OceanCaves.isOceanBiome(biome)) return;
        BiomeCaves.Theme theme = BiomeCaves.classify(biome);

        springs(world, random, baseX, baseZ, theme);
        if (campChunk(seed, chunkX, chunkZ)) minerCamp(world, random, baseX, baseZ);
        if (copperGrate != null && labChunk(seed, chunkX, chunkZ, theme)) laboratory(world, random, baseX, baseZ);
        if (turtleEgg != null && (theme == BiomeCaves.Theme.LUSH || theme == BiomeCaves.Theme.JUNGLE
                || theme == BiomeCaves.Theme.DESERT) && random.nextInt(6) == 0)
            turtleNest(world, random, baseX, baseZ);
        RareCaves.placeChests(world, chunkX, chunkZ);
    }

    /*
     * Camps and labs use regions like vanilla villages: each square of REGION chunks has one
     * candidate chunk, offset at most REGION - GAP into it, so two candidates are always at
     * least GAP chunks apart and the same structure never spawns next door to itself.
     */
    private static final int CAMP_REGION = 8, CAMP_GAP = 3;
    private static final int LAB_REGION = 10, LAB_GAP = 4;

    /** The single candidate chunk of the region holding (chunkX, chunkZ). */
    private static boolean candidate(long seed, long salt, int chunkX, int chunkZ, int region, int gap) {
        int rx = Math.floorDiv(chunkX, region), rz = Math.floorDiv(chunkZ, region);
        Random random = new Random(seed ^ salt ^ (rx * 341873128712L) ^ (rz * 132897987541L));
        int span = region - gap + 1;
        return chunkX == rx * region + random.nextInt(span) && chunkZ == rz * region + random.nextInt(span);
    }

    /** Chunk rolls a miner camp (built if a cave floor fits). Own Random, so /caveabyss locate can predict it. */
    static boolean campChunk(long seed, int chunkX, int chunkZ) {
        // ~1 per 70 chunks, as before the regions
        return candidate(seed, 0xCA3B7L, chunkX, chunkZ, CAMP_REGION, CAMP_GAP)
                && new Random(seed ^ 0xCA3B8L ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L)).nextInt(64) < 59;
    }

    /** Chunk rolls a laboratory (built if MBO is loaded and a cave floor fits). Volcanic caves always take theirs. */
    static boolean labChunk(long seed, int chunkX, int chunkZ, BiomeCaves.Theme theme) {
        return candidate(seed, 0x1AB0CL, chunkX, chunkZ, LAB_REGION, LAB_GAP)
                && (theme == BiomeCaves.Theme.VOLCANIC
                    || new Random(seed ^ 0x1AB0DL ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L)).nextInt(7) < 5);
    }

    /**
     * Nearest chunk (spiral search) that rolls a camp or lab; returns {x, -30, z} at the chunk's
     * populate window centre. Labs also need MBO; the theme comes from the biome as when generating.
     */
    public static int[] locateChunk(World world, String kind, int fromX, int fromZ, int maxRadius) {
        lookupMbo();
        if (kind.equals("lab") && copperGrate == null) return null;
        long seed = world.getSeed();
        int ccx = fromX >> 4, ccz = fromZ >> 4;
        for (int r = 0; r <= maxRadius; r++)
            for (int cx = ccx - r; cx <= ccx + r; cx++) for (int cz = ccz - r; cz <= ccz + r; cz++) {
                if (Math.max(Math.abs(cx - ccx), Math.abs(cz - ccz)) != r) continue;
                int x = cx * 16 + 16, z = cz * 16 + 16;
                BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
                if (biome == null || OceanCaves.isOceanBiome(biome)) continue;
                boolean hit = kind.equals("camp") ? campChunk(seed, cx, cz)
                        : labChunk(seed, cx, cz, BiomeCaves.classify(biome));
                if (hit) return new int[]{x, -30, z};
            }
        return null;
    }

    private static void lookupMbo() {
        if (mboLookedUp) return;
        mboLookedUp = true;
        if (!Loader.isModLoaded("mbo")) return;
        chiseledCopper = GameRegistry.findBlock("mbo", "ChiseledCopper");
        copperGrate = GameRegistry.findBlock("mbo", "CopperGrate");
        tuff = GameRegistry.findBlock("mbo", "BlockTuff"); // 0 tuff, 1 polished, 2 bricks
        chiseledTuff = GameRegistry.findBlock("mbo", "BlockChiseledTuff");
        chiseledTuffBricks = GameRegistry.findBlock("mbo", "BlockChiseledTuffBricks");
        seaLantern = GameRegistry.findBlock("mbo", "BlockSeaLantern");
        turtleEgg = GameRegistry.findBlock("mbo", "turtle_egg");
        if (chiseledCopper == null || copperGrate == null || tuff == null || seaLantern == null) copperGrate = null;
    }

    // ------------------------------------------------------------------ springs

    /**
     * Lava falls and waterfalls on real cave walls. Each spring scans a few columns for wall faces
     * (rock with exactly one open side) and takes the one with the longest drop below it, so the
     * liquid pours down the wall instead of seeping out at floor level.
     * Volcanic caves get several lava falls per chunk; elsewhere about one chunk in four has a deep
     * lava fall. Lush caves get waterfalls, other caves one now and then.
     */
    private static void springs(World world, Random random, int baseX, int baseZ, BiomeCaves.Theme theme) {
        boolean volcanic = theme == BiomeCaves.Theme.VOLCANIC;
        boolean lush = theme == BiomeCaves.Theme.LUSH || theme == BiomeCaves.Theme.JUNGLE
                || theme == BiomeCaves.Theme.SWAMP || theme == BiomeCaves.Theme.MAGICAL;
        int lava = volcanic ? 2 + random.nextInt(3) : random.nextInt(4) == 0 ? 1 : 0;
        int water = lush ? 2 + random.nextInt(2) : random.nextInt(3) == 0 ? 1 : 0;
        for (int n = 0; n < lava; n++) fall(world, random, baseX, baseZ, volcanic ? MIN_Y : -50, volcanic ? MAX_Y : -18, Blocks.flowing_lava);
        for (int n = 0; n < water; n++) fall(world, random, baseX, baseZ, MIN_Y, MAX_Y, Blocks.flowing_water);
    }

    private static void fall(World world, Random random, int baseX, int baseZ, int minY, int maxY, Block liquid) {
        int bestX = 0, bestY = 0, bestZ = 0, bestDrop = 0;
        for (int column = 0; column < 12; column++) {
            int x = baseX + 1 + random.nextInt(14), z = baseZ + 1 + random.nextInt(14);
            for (int y = maxY; y >= minY; y--) {
                int[] open = openFace(world, x, y, z);
                if (open == null) continue;
                int drop = 0;
                while (drop < 24 && world.isAirBlock(x + open[0], y - drop - 1, z + open[1])) drop++;
                if (drop > bestDrop) { bestDrop = drop; bestX = x; bestY = y; bestZ = z; }
            }
        }
        // At least a short fall; a spring at floor level is just a puddle.
        if (bestDrop < 3) return;
        world.setBlock(bestX, bestY, bestZ, liquid, 0, 2);
        world.scheduledUpdatesAreImmediate = true;
        liquid.updateTick(world, bestX, bestY, bestZ, random);
        world.scheduledUpdatesAreImmediate = false;
    }

    /** Like vanilla WorldGenLiquids, but for any rock: rock above and below, one open side, three rock sides. */
    private static int[] openFace(World world, int x, int y, int z) {
        if (!rock(world, x, y, z) || !rock(world, x, y + 1, z) || !rock(world, x, y - 1, z)) return null;
        int[] open = null;
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] s : sides) {
            if (world.isAirBlock(x + s[0], y, z + s[1])) {
                if (open != null) return null;
                open = s;
            } else if (!rock(world, x + s[0], y, z + s[1])) return null;
        }
        return open;
    }

    private static boolean rock(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return block.getMaterial() == Material.rock && block.isOpaqueCube() && !block.hasTileEntity(world.getBlockMetadata(x, y, z));
    }

    // ------------------------------------------------------------------ helpers

    /** A cave floor in the window: air above solid ground with the given clear footprint and headroom. */
    private static int[] findFloor(World world, Random random, int baseX, int baseZ, int sizeX, int sizeZ, int headroom) {
        for (int attempt = 0; attempt < 16; attempt++) {
            int x = baseX + random.nextInt(16 - sizeX + 1), z = baseZ + random.nextInt(16 - sizeZ + 1);
            for (int y = MAX_Y; y >= MIN_Y; y--) {
                if (fits(world, x, y, z, sizeX, sizeZ, headroom)) return new int[]{x, y, z};
            }
        }
        return null;
    }

    private static boolean fits(World world, int x, int y, int z, int sizeX, int sizeZ, int headroom) {
        for (int dx = 0; dx < sizeX; dx++) for (int dz = 0; dz < sizeZ; dz++) {
            Block ground = world.getBlock(x + dx, y - 1, z + dz);
            if (!ground.isOpaqueCube() || ground.getMaterial().isLiquid()) return false;
            for (int h = 0; h < headroom; h++) if (!world.isAirBlock(x + dx, y + h, z + dz)) return false;
        }
        return true;
    }

    private static void chest(World world, Random random, int x, int y, int z, String loot, String kind) {
        world.setBlock(x, y, z, Blocks.chest, 0, 2);
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileEntityChest) {
            WeightedRandomChestContent.generateChestContents(random, ChestGenHooks.getItems(loot, random),
                    (TileEntityChest) tile, ChestGenHooks.getCount(loot, random));
            ExpeditionSites.record((TileEntityChest)tile,kind);
        }
    }

    /** Loot chest for a rare cave, placed only where the spot is open floor. */
    static void lootChest(World world, int x, int y, int z, String loot, long seed, String kind) {
        if (!world.isAirBlock(x, y, z) || !world.getBlock(x, y - 1, z).isOpaqueCube()) return;
        chest(world, new Random(seed ^ (x * 341873128712L) ^ (z * 132897987541L) ^ y), x, y, z, loot,kind);
    }

    // ------------------------------------------------------------------ miner camp

    /** Wool tent over a bedroll, supply chest, crafting table and a torch post. */
    private static void minerCamp(World world, Random random, int baseX, int baseZ) {
        int[] at = findFloor(world, random, baseX, baseZ, 5, 3, 4);
        if (at == null) return;
        int x = at[0], y = at[1], z = at[2];
        int wool = random.nextBoolean() ? 12 : 0; // brown or white canvas
        for (int dx = 0; dx < 4; dx++) {
            world.setBlock(x + dx, y, z, Blocks.wool, wool, 2);
            world.setBlock(x + dx, y, z + 2, Blocks.wool, wool, 2);
            world.setBlock(x + dx, y + 1, z, Blocks.wool, wool, 2);
            world.setBlock(x + dx, y + 1, z + 2, Blocks.wool, wool, 2);
            world.setBlock(x + dx, y + 2, z + 1, Blocks.wool, wool, 2);
        }
        world.setBlock(x, y, z + 1, Blocks.carpet, 14, 2);
        world.setBlock(x + 1, y, z + 1, Blocks.carpet, 14, 2);
        chest(world, random, x + 3, y, z + 1, ChestGenHooks.MINESHAFT_CORRIDOR,"camp");
        world.setBlock(x + 4, y, z, Blocks.crafting_table, 0, 2);
        world.setBlock(x + 4, y, z + 2, Blocks.fence, 0, 2);
        world.setBlock(x + 4, y + 1, z + 2, Blocks.torch, 5, 2);
        if (random.nextBoolean()) world.setBlock(x + 4, y, z + 1, Blocks.rail, 1, 2);
    }

    // ------------------------------------------------------------------ laboratory

    /**
     * 9x9 tuff-brick laboratory sunk into the rock: copper grate windows, sea lanterns behind
     * ceiling grates, chiseled copper and tuff trim, benches, bookshelves, a furnace, a cauldron
     * and a library chest. Often
     * one upper corner has caved in, leaving the rock or the cave showing through and rubble below.
     */
    private static void laboratory(World world, Random random, int baseX, int baseZ) {
        int[] at = findFloor(world, random, baseX + 3, baseZ + 3, 3, 3, 3);
        if (at == null) return;
        final int size = 9, roof = 6;
        int x0 = at[0] - 3, y0 = at[1] - 1, z0 = at[2] - 3;
        // Never cut into liquids, or the lab would flood a cave.
        for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++) for (int h = 0; h <= roof + 1; h++)
            if (world.getBlock(x0 + dx, y0 + h, z0 + dz).getMaterial().isLiquid()) return;
        int door = openSide(world, x0, y0, z0, size);
        boolean collapsed = random.nextInt(3) != 0;
        int corner = random.nextInt(4), cx = (corner & 1) == 0 ? 0 : size - 1, cz = (corner & 2) == 0 ? 0 : size - 1;
        boolean[] ruined = new boolean[size * size * (roof + 1)];

        for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++) for (int h = 0; h <= roof; h++) {
            int x = x0 + dx, y = y0 + h, z = z0 + dz;
            if (collapsed && h > 0) {
                double d = Math.sqrt((dx - cx) * (dx - cx) + (dz - cz) * (dz - cz) + (roof - h) * (roof - h) * .7);
                if (d + random.nextDouble() * 1.6 < 3.4) { ruined[(dx * size + dz) * (roof + 1) + h] = true; continue; }
            }
            boolean edgeX = dx == 0 || dx == size - 1, edgeZ = dz == 0 || dz == size - 1;
            int ring = Math.min(Math.min(dx, size - 1 - dx), Math.min(dz, size - 1 - dz));
            if (h == 0) {
                if (dx == 4 && dz == 4) set(world, x, y, z, chiseledTuff, 0);
                else if (ring == 1 || ring == 0) set(world, x, y, z, tuff, 2);
                else set(world, x, y, z, tuff, 1);
            } else if (h == roof) {
                boolean lamp = (dx == 2 || dx == 6) && (dz == 2 || dz == 6);
                if (lamp) {
                    set(world, x, y, z, copperGrate, random.nextInt(2) + 1);
                    if (!world.isAirBlock(x, y + 1, z)) set(world, x, y + 1, z, seaLantern, 0); // hidden in the rock
                } else if (dx == 4 && dz == 4) set(world, x, y, z, chiseledCopper, weathering(random));
                else set(world, x, y, z, tuff, ring == 0 ? 2 : 1);
            } else if (edgeX && edgeZ) {
                set(world, x, y, z, chiseledTuffBricks, 0);
            } else if (edgeX || edgeZ) {
                int along = edgeX ? dz : dx;
                if (along == 4 && h <= 2 && doorSide(door, dx, dz, size)) world.setBlock(x, y, z, Blocks.air, 0, 2);
                else if (along == 4 && h == 3) set(world, x, y, z, chiseledTuff, 0);
                else if ((along == 2 || along == 6) && (h == 2 || h == 3)) set(world, x, y, z, copperGrate, weathering(random));
                else if (h == roof - 1) set(world, x, y, z, along == 4 ? chiseledCopper : tuff, along == 4 ? weathering(random) : 1);
                else wallBrick(world, random, x, y, z);
            } else world.setBlock(x, y, z, Blocks.air, 0, 2);
        }

        // Furniture, in a frame where v = 1 is the row by the door and v = 7 the back wall.
        int[][] back = {{1, 7}, {2, 7}, {7, 7}, {7, 6}};
        for (int[] p : back) for (int h = 1; h <= 2; h++) furnish(world, door, x0, y0 + h, z0, p[0], p[1], Blocks.bookshelf, 0);
        furnish(world, door, x0, y0 + 1, z0, 3, 7, Blocks.crafting_table, 0);
        furnish(world, door, x0, y0 + 1, z0, 4, 7, Blocks.stone_slab, 13); // upper stone brick slab bench
        furnish(world, door, x0, y0 + 1, z0, 5, 7, Blocks.stone_slab, 13);
        furnish(world, door, x0, y0 + 1, z0, 6, 7, Blocks.cauldron, random.nextInt(4));
        furnish(world, door, x0, y0 + 1, z0, 1, 4, Blocks.furnace, 0);
        furnish(world, door, x0, y0 + 1, z0, 1, 5, Blocks.stone_slab, 13);
        furnish(world, door, x0, y0 + 1, z0, 1, 3, Blocks.stone_slab, 13);
        furnish(world, door, x0, y0 + 1, z0, 7, 3, chiseledCopper, weathering(random));
        int[] spot = local(door, 7, 4, size);
        if (world.isAirBlock(x0 + spot[0], y0 + 1, z0 + spot[1]))
            chest(world, random, x0 + spot[0], y0 + 1, z0 + spot[1], ChestGenHooks.STRONGHOLD_LIBRARY,"lab");

        // Rubble under the broken corner and cobwebs in the dark upper corners.
        for (int dx = 1; dx < size - 1; dx++) for (int dz = 1; dz < size - 1; dz++) {
            boolean under = false;
            for (int h = 1; h <= roof && !under; h++) under = ruined[(dx * size + dz) * (roof + 1) + h];
            int x = x0 + dx, z = z0 + dz, y = y0 + 1;
            if (under && world.isAirBlock(x, y, z) && random.nextInt(3) != 0) {
                int roll = random.nextInt(4);
                world.setBlock(x, y, z, roll == 0 ? Blocks.gravel : roll == 1 ? Blocks.mossy_cobblestone : Blocks.cobblestone, 0, 2);
            }
            boolean innerCorner = (dx == 1 || dx == size - 2) && (dz == 1 || dz == size - 2);
            if (innerCorner && world.isAirBlock(x, y0 + roof - 1, z) && random.nextInt(2) == 0)
                world.setBlock(x, y0 + roof - 1, z, Blocks.web, 0, 2);
        }
    }

    /** Tuff bricks, now and then a cracked or mossy stone brick or a bit of plain tuff. */
    private static void wallBrick(World world, Random random, int x, int y, int z) {
        int roll = random.nextInt(20);
        if (roll == 0) world.setBlock(x, y, z, Blocks.stonebrick, 2, 2);
        else if (roll == 1) world.setBlock(x, y, z, Blocks.stonebrick, 1, 2);
        else if (roll == 2) set(world, x, y, z, tuff, 0);
        else set(world, x, y, z, tuff, 2);
    }

    /** Places a block from MBO, falling back to stone bricks when the block is missing. */
    private static void set(World world, int x, int y, int z, Block block, int meta) {
        if (block == null) world.setBlock(x, y, z, Blocks.stonebrick, 0, 2);
        else world.setBlock(x, y, z, block, meta, 2);
    }

    private static void furnish(World world, int door, int x0, int y, int z0, int u, int v, Block block, int meta) {
        int[] p = local(door, u, v, 9);
        int x = x0 + p[0], z = z0 + p[1];
        if (world.isAirBlock(x, y, z) && world.getBlock(x, y - 1, z).isOpaqueCube())
            world.setBlock(x, y, z, block, meta, 2);
    }

    /** Room offsets for (u along the door wall, v away from it), turned so v = 0 is the door wall. */
    private static int[] local(int door, int u, int v, int size) {
        int m = size - 1;
        switch (door) {
            case 0: return new int[]{u, v};
            case 1: return new int[]{m - u, m - v};
            case 2: return new int[]{v, m - u};
            default: return new int[]{m - v, u};
        }
    }

    /** Wall side with the most open cave just outside its middle, so the door faces the cave. */
    private static int openSide(World world, int x0, int y0, int z0, int size) {
        int m = size - 1, best = 0, bestAir = -1;
        int[][] outside = {{4, -1}, {4, size}, {-1, 4}, {size, 4}};
        for (int side = 0; side < 4; side++) {
            int air = 0;
            for (int s = -2; s <= 2; s++) for (int h = 1; h <= 3; h++) {
                int ox = outside[side][0], oz = outside[side][1];
                if (side < 2) ox += s; else oz += s;
                if (world.isAirBlock(x0 + ox, y0 + h, z0 + oz)) air++;
            }
            if (air > bestAir) { bestAir = air; best = side; }
        }
        return best;
    }

    private static boolean doorSide(int side, int dx, int dz, int size) {
        switch (side) {
            case 0: return dz == 0;
            case 1: return dz == size - 1;
            case 2: return dx == 0;
            default: return dx == size - 1;
        }
    }

    /** Mostly weathered copper: 0 fresh, 1 exposed, 2 weathered, 3 oxidized. */
    private static int weathering(Random random) {
        int roll = random.nextInt(10);
        return roll < 1 ? 0 : roll < 4 ? 1 : roll < 8 ? 2 : 3;
    }

    // ------------------------------------------------------------------ turtle nest

    /** A clutch of MBO turtle eggs on cave sand next to water. */
    private static void turtleNest(World world, Random random, int baseX, int baseZ) {
        for (int attempt = 0; attempt < 24; attempt++) {
            int x = baseX + 1 + random.nextInt(14), z = baseZ + 1 + random.nextInt(14);
            for (int y = MAX_Y; y >= MIN_Y; y--) {
                if (!world.isAirBlock(x, y, z) || world.getBlock(x, y - 1, z) != Blocks.sand) continue;
                if (!nearWater(world, x, y - 1, z)) continue;
                int eggs = 1 + random.nextInt(3);
                for (int n = 0; n < eggs; n++) {
                    int ex = x + random.nextInt(3) - 1, ez = z + random.nextInt(3) - 1;
                    if (world.isAirBlock(ex, y, ez) && world.getBlock(ex, y - 1, ez) == Blocks.sand)
                        world.setBlock(ex, y, ez, turtleEgg, random.nextInt(4), 2); // 1..4 eggs, stage 0
                }
                return;
            }
        }
    }

    private static boolean nearWater(World world, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            if (world.getBlock(x + dx, y, z + dz).getMaterial() == Material.water) return true;
        return false;
    }
}
