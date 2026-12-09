package ru.givler.caveabyss.world;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import ru.givler.caveabyss.block.CaveBlocks;

/**
 * Biome-styled cave pockets in the negative layer.
 *
 * The world is split into 48x48 cells; a cell holds at most one pocket at a random point.
 * A pocket takes its theme and {@link BiomeTraits} from the biome at its centre, so it can
 * spill across a biome border and fades out with distance (patchy edge) instead of
 * following the biome grid. Only about a third of pockets carve new rooms; the rest just
 * restyle the ordinary caves that pass through them, so most caves stay plain rock.
 *
 * Pockets use the whole underground height. New chunks work on a combined array
 * (Y=-64..63): styling stops about ten blocks under the surface and skips mountain columns
 * above Y=0, which keep their ordinary caves. Migrated chunks cannot change the saved upper
 * world, so there styling fades in below Y=-8 to avoid a seam at Y=0.
 */
public final class BiomeCaves {
    public enum Theme { NONE, DESERT, MESA, SNOWY, TAIGA, LUSH, SWAMP, MAGICAL, SPOOKY, VOLCANIC, JUNGLE, MUSHROOM, TAINT, EERIE }

    private static final int CELL = 48;
    private static final Map<String, Theme> BOP = new HashMap<String, Theme>();
    static Block powderSnow, frogspawn;
    /** Thaumcraft taint: blockTaint (0 crust, 1 soil; flesh is never used) and blockTaintFibres (0 fibres, 1 grass, 2 tall, 3 spore stalk). */
    static Block taint, taintFibres;
    /** Thaumcraft: blockCustomPlant (2 shimmerleaf, 5 vishroom), blockCrystal (0..6 floor clusters), blockLootUrn (0..2). */
    static Block tcPlant, tcCrystal, tcUrn;
    /** MBO: froglight (0..2 variants), tuff (meta 0). */
    static Block froglight, tuff;
    private static boolean thaumcraftLookedUp;
    private static boolean mboLookedUp;

    static {
        bop(Theme.MAGICAL, "MysticGrove", "SacredSprings", "Garden", "CherryBlossomGrove");
        bop(Theme.SPOOKY, "OminousWoods", "DeadForest", "DeadSwamp", "Silkglades", "Deadlands", "Moor");
        bop(Theme.VOLCANIC, "Volcano", "Crag");
        bop(Theme.MESA, "Canyon", "CanyonRavine", "Outback", "Brushland", "XericShrubland");
        bop(Theme.SWAMP, "Bayou", "Bog", "Fen", "Marsh", "LushSwamp", "Quagmire", "Wetland",
                "LandOfLakesMarsh", "Sludgepit", "Mangrove");
        bop(Theme.JUNGLE, "Rainforest", "TropicalRainforest", "BambooForest", "Tropics");
        bop(Theme.LUSH, "Oasis", "LushDesert", "EucalyptusForest");
        bop(Theme.MUSHROOM, "FungiForest");
        bop(Theme.TAIGA, "ConiferousForest", "BorealForest", "SpruceWoods", "MapleWoods", "Shield");
        bop(Theme.SNOWY, "Arctic", "ConiferousForestSnow", "FrostForest", "Glacier", "Tundra", "Alps");
    }

    private BiomeCaves() { }

    private static void bop(Theme theme, String... names) {
        for (String name : names) BOP.put("BiomeGen" + name, theme);
    }

    public static Theme classify(BiomeGenBase biome) {
        if (biome == null || OceanCaves.isOceanBiome(biome) || MountainCaves.isMountain(biome)) return Theme.NONE;
        String name = biome.getClass().getSimpleName();
        Theme bop = BOP.get(name);
        if (bop != null) return bop;
        // Thaumcraft biomes: taint gets its own caves, never the jungle-like MAGICAL look.
        if (name.equals("BiomeGenTaint")) { lookupThaumcraft(); return taint != null ? Theme.TAINT : Theme.SPOOKY; }
        if (name.equals("BiomeGenEerie")) return Theme.EERIE;
        if (name.equals("BiomeGenMagicalForest")) return Theme.MAGICAL;
        if (has(biome, Type.MUSHROOM)) return Theme.MUSHROOM;
        if (has(biome, Type.MESA)) return Theme.MESA;
        if (has(biome, Type.SNOWY)) return Theme.SNOWY;
        if (has(biome, Type.SWAMP)) return Theme.SWAMP;
        if (has(biome, Type.JUNGLE)) return Theme.JUNGLE;
        if (has(biome, Type.SPOOKY)) return Theme.SPOOKY;
        if (has(biome, Type.MAGICAL)) return Theme.MAGICAL;
        if (has(biome, Type.SANDY) && !has(biome, Type.BEACH) && (has(biome, Type.HOT) || has(biome, Type.DRY)))
            return Theme.DESERT;
        if (has(biome, Type.CONIFEROUS) && has(biome, Type.COLD)) return Theme.TAIGA;
        return Theme.NONE;
    }

    private static boolean has(BiomeGenBase biome, Type type) {
        return BiomeDictionary.isBiomeOfType(biome, type);
    }

    // ---------------------------------------------------------------- pockets

    static final class Pocket {
        Theme theme;
        BiomeTraits traits;
        double x, z, y, radius, half;
        boolean rooms;
        long seed;

        /** Horizontal influence 0..1, smooth to the rim. */
        double horizontal(double wx, double wz) {
            double dx = wx - x, dz = wz - z;
            double t = 1 - Math.sqrt(dx * dx + dz * dz) / radius;
            return t <= 0 ? 0 : t * t * (3 - 2 * t);
        }

        /** Styling reaches a few blocks beyond the rooms vertically. */
        double styling(double horizontal, int wy) {
            double t = 1 - Math.abs(wy - y) / (half + 14);
            if (t <= 0) return 0;
            t = Math.min(1, t * 1.6);
            return horizontal * t * t * (3 - 2 * t);
        }
    }

    /** Combined array: Y=-64..63, same layout as the negative layer. */
    public static final int FULL = 128 * 256, TOP = 63;

    /** All pockets that may reach the chunk, plus per-column nearest pocket lookups. */
    public static final class Context {
        final List<Pocket> pockets = new ArrayList<Pocket>();
        final Pocket[] column = new Pocket[256];
        final double[] horizontal = new double[256];
        boolean[] rooms;
        /** Biome ambience: every cave in a themed biome may get light styling, same shape. */
        final Pocket[] ambientPocket = new Pocket[256];
        final double[] ambient = new double[256];
        /** Column lies in Thaumcraft's taint biome (exact, not jittered): taint blocks spread the biome. */
        final boolean[] taintColumn = new boolean[256];
        boolean upper;
        int[] surface;
        boolean[] mountain;

        boolean empty() {
            if (!pockets.isEmpty()) return false;
            for (Pocket pocket : ambientPocket) if (pocket != null) return false;
            return true;
        }

        /** Strongest styling source for a cell: a pocket or the biome ambience. */
        Pocket source(int column, int y, double[] weight) {
            double cell = weight(column, y);
            Pocket pocket = this.column[column];
            double fromPocket = pocket == null ? 0 : pocket.styling(horizontal[column], y) * cell;
            double fromAmbient = ambient[column] * cell;
            if (fromPocket >= fromAmbient) {
                weight[0] = fromPocket;
                return pocket;
            }
            weight[0] = fromAmbient;
            return ambientPocket[column];
        }

        /** Allow styling above Y=0 (new chunks only); columns are indexed z * 16 + x. */
        public void enableUpper(int[] surface, boolean[] mountain) {
            this.upper = true;
            this.surface = surface;
            this.mountain = mountain;
        }

        /** How strongly a cell may be themed, 0..1, independent of the pocket. */
        double weight(int column, int y) {
            if (!upper) return depthWeight(y);
            double w = smooth((surface[column] - 10 - y) / 10D);
            // Mountains keep plain caves up high; fade over Y=-8..8 instead of cutting at 0.
            if (mountain[column]) w *= smooth((8 - y) / 16D);
            return w;
        }
    }

    public static Context context(World world, int cx, int cz) {
        Context context = new Context();
        long seed = world.getSeed();
        int minCellX = Math.floorDiv(cx * 16 - 32, CELL), maxCellX = Math.floorDiv(cx * 16 + 47, CELL);
        int minCellZ = Math.floorDiv(cz * 16 - 32, CELL), maxCellZ = Math.floorDiv(cz * 16 + 47, CELL);
        for (int gx = minCellX; gx <= maxCellX; gx++) for (int gz = minCellZ; gz <= maxCellZ; gz++) {
            Pocket pocket = pocket(world, seed, gx, gz);
            if (pocket != null) context.pockets.add(pocket);
        }
        Map<BiomeGenBase, Pocket> ambience = new HashMap<BiomeGenBase, Pocket>();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int wx0 = cx * 16 + x, wz0 = cz * 16 + z;
            // Jittered biome lookup blurs the ambience border instead of following the biome grid.
            int jx = (int) (12 * (DeepWorldGenerator.noise(seed ^ 0xB10E1L, wx0 / 20D, 0, wz0 / 20D) - .5));
            int jz = (int) (12 * (DeepWorldGenerator.noise(seed ^ 0xB10E2L, wx0 / 20D, 0, wz0 / 20D) - .5));
            BiomeGenBase biome = world.getBiomeGenForCoords(wx0 + jx, wz0 + jz);
            BiomeGenBase exact = world.getBiomeGenForCoords(wx0, wz0);
            context.taintColumn[z * 16 + x] = exact != null && exact.getClass().getSimpleName().equals("BiomeGenTaint");
            Pocket ambient = ambience.get(biome);
            if (ambient == null && !ambience.containsKey(biome)) {
                Theme theme = classify(biome);
                if (theme != Theme.NONE) {
                    ambient = new Pocket();
                    ambient.theme = theme;
                    ambient.traits = BiomeTraits.of(biome);
                    ambient.seed = seed ^ biome.biomeID * 0x9E3779B97F4A7C15L;
                }
                ambience.put(biome, ambient);
            }
            if (ambient != null) {
                context.ambientPocket[z * 16 + x] = ambient;
                // Some caves of the biome are styled, others stay plain: a slow noise decides.
                double n = DeepWorldGenerator.noise(seed ^ 0xA3B1E7L, wx0 / 36D, 0, wz0 / 36D);
                context.ambient[z * 16 + x] = 0.8 * Math.min(1, Math.max(0, (n - 0.44) / 0.14));
            }
            double wx = wx0 + .5, wz = wz0 + .5;
            for (Pocket pocket : context.pockets) {
                double h = pocket.horizontal(wx, wz);
                if (h > context.horizontal[z * 16 + x]) {
                    context.horizontal[z * 16 + x] = h;
                    context.column[z * 16 + x] = pocket;
                }
            }
        }
        return context;
    }

    /** Theme names for /caveabyss locate, lower case, without NONE. */
    public static String[] themeNames() {
        Theme[] themes = Theme.values();
        String[] names = new String[themes.length - 1];
        for (int i = 1; i < themes.length; i++) names[i - 1] = themes[i].name().toLowerCase(java.util.Locale.ROOT);
        return names;
    }

    /**
     * Nearest themed pocket (spiral over cells) of the named theme: {x, y, z, carvesRooms 0/1, radius}.
     * Pockets that carve rooms are preferred within the same ring, since styling-only ones just
     * dress whatever caves pass through.
     */
    public static int[] locate(World world, String themeName, int fromX, int fromZ, int maxRings) {
        Theme wanted = Theme.valueOf(themeName.toUpperCase(java.util.Locale.ROOT));
        long seed = world.getSeed();
        int cgx = Math.floorDiv(fromX, CELL), cgz = Math.floorDiv(fromZ, CELL);
        for (int r = 0; r <= maxRings; r++) {
            Pocket best = null;
            double bestScore = Double.MAX_VALUE;
            for (int gx = cgx - r; gx <= cgx + r; gx++) for (int gz = cgz - r; gz <= cgz + r; gz++) {
                if (Math.max(Math.abs(gx - cgx), Math.abs(gz - cgz)) != r) continue;
                Pocket pocket = pocket(world, seed, gx, gz);
                if (pocket == null || pocket.theme != wanted) continue;
                double score = Math.hypot(pocket.x - fromX, pocket.z - fromZ) + (pocket.rooms ? 0 : CELL);
                if (score < bestScore) { bestScore = score; best = pocket; }
            }
            if (best != null)
                return new int[]{(int) best.x, (int) best.y, (int) best.z, best.rooms ? 1 : 0, (int) best.radius};
        }
        return null;
    }

    private static Pocket pocket(World world, long seed, int gx, int gz) {
        Random random = new Random(seed ^ (gx * 0x2F0B3A49L) ^ (gz * 0x6C8E9CF5L) ^ 0xB10CAL);
        if (random.nextFloat() > 0.6F) return null;
        Pocket pocket = new Pocket();
        pocket.x = gx * CELL + 8 + random.nextInt(CELL - 16);
        pocket.z = gz * CELL + 8 + random.nextInt(CELL - 16);
        BiomeGenBase biome = world.getBiomeGenForCoords((int) pocket.x, (int) pocket.z);
        pocket.theme = classify(biome);
        pocket.traits = BiomeTraits.of(biome);
        if (pocket.theme == Theme.NONE && !pocket.traits.special()) return null;
        pocket.radius = 14 + random.nextInt(17);
        pocket.half = 3 + random.nextInt(3);
        pocket.y = pocket.theme == Theme.VOLCANIC ? -54 + random.nextInt(20) : -54 + random.nextInt(95);
        pocket.rooms = random.nextBoolean();
        pocket.seed = random.nextLong();
        return pocket;
    }

    /**
     * Whether a cell lies in a styled patch. The value noise sits mostly in 0.3..0.7, so the
     * threshold is mapped onto that band: weight 1 styles nearly everything, 0.5 about half,
     * 0.25 a few broad patches. Large scale keeps the patches whole instead of ragged.
     */
    static boolean patch(long seed, int x, int y, int z, double weight) {
        double n = DeepWorldGenerator.noise(seed, x / 11D, y / 7D, z / 11D);
        // Starts at (almost) nothing for weight 0, so influence edges dissolve instead of
        // ending in a plane where the styled share jumps to zero.
        return n < 0.12 + 0.73 * Math.min(1, weight);
    }

    private static double smooth(double t) {
        t = Math.min(1, Math.max(0, t));
        return t * t * (3 - 2 * t);
    }

    /** Theme rock fades in with depth: nothing above Y=-8, full strength from Y=-18. */
    static double depthWeight(int y) {
        return Math.min(1, Math.max(0, (-y - 8) / 10D));
    }

    // ---------------------------------------------------------------- carving

    /** Rooms for the minority of pockets that carve; porous noise splits them into several chambers. */
    public static void carve(World world, int cx, int cz, int[] terrain, Context context) {
        context.rooms = new boolean[terrain.length];
        if (context.empty()) return;
        int stone = Block.getIdFromBlock(Blocks.stone), deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            Pocket pocket = context.column[z * 16 + x];
            double h = context.horizontal[z * 16 + x];
            if (pocket == null || !pocket.rooms || h <= 0) continue;
            int wx = cx * 16 + x, wz = cz * 16 + z;
            int top = (int) Math.min(TOP - 2, Math.ceil(pocket.y + pocket.half));
            for (int y = (int) Math.floor(pocket.y - pocket.half); y <= top; y++) {
                if (y < -58) continue;
                double v = 1 - Math.pow((y - pocket.y) / pocket.half, 2);
                if (v <= 0) continue;
                double n = DeepWorldGenerator.noise(pocket.seed, wx / 8D, y / 4D, wz / 8D);
                // Rooms shrink towards the surface / mountain limits rather than being cut flat.
                if (h * v * context.weight(z * 16 + x, y) * (0.35 + 0.65 * n) < 0.33) continue;
                int i = index(x, y, z);
                if (y >= 0 && nearLiquid(terrain, x, y, z)) continue;
                if (terrain[i] == stone || terrain[i] == deep) terrain[i] = 0;
                if (terrain[i] == 0) context.rooms[i] = true;
            }
        }
    }

    // ---------------------------------------------------------------- linings (before ores)

    public static void line(World world, int cx, int cz, int[] terrain, Context context) {
        if (context.empty()) return;
        lookupMbo();
        lookupThaumcraft();
        long seed = world.getSeed();
        int stone = Block.getIdFromBlock(Blocks.stone), deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        int[] original = terrain.clone();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (context.column[z * 16 + x] == null && context.ambientPocket[z * 16 + x] == null) continue;
            int wx = cx * 16 + x, wz = cz * 16 + z;
            double[] out = new double[1];
            for (int y = -60; y <= TOP - 2; y++) {
                Pocket pocket = context.source(z * 16 + x, y, out);
                double weight = out[0];
                if (pocket == null || weight <= 0) continue;
                // Ambience only touches up existing caves: thinner, patchier rock than a pocket.
                if (pocket.radius == 0) weight *= 0.8;
                int i = index(x, y, z);
                if (original[i] != stone && original[i] != deep) continue;
                int depth = airDistance(original, x, y, z);
                if (depth == 0) continue;
                // Coherent patches, not speckle: a smooth field decides which wall areas are
                // styled; weaker influence leaves fewer, smaller patches.
                if (!patch(seed ^ 0xFADEL, wx, y, wz, weight)) continue;
                // Plain-rock windows inside styled areas, where ores (also the upper world's,
                // populated later and only into stone) still appear.
                if (DeepWorldGenerator.noise(seed ^ 0x570E5L, wx / 9D, y / 6D, wz / 9D) > 0.6) continue;
                boolean floor = original[i + 256] == 0;
                boolean ceiling = original[i - 256] == 0;
                double patch = DeepWorldGenerator.noise(seed ^ 0x11E5L ^ pocket.theme.ordinal(), wx / 7D, y / 5D, wz / 7D);
                int replacement = lining(pocket, y, depth, floor, ceiling, patch, context.taintColumn[z * 16 + x]);
                if (replacement >= 0) terrain[i] = replacement;
            }
        }
    }

    /** Distance (1..2) from the nearest cave air along the axes, 0 if farther. */
    private static int airDistance(int[] terrain, int x, int y, int z) {
        for (int d = 1; d <= 2; d++) {
            if (y - d >= -64 && terrain[index(x, y - d, z)] == 0) return d;
            if (y + d <= TOP && terrain[index(x, y + d, z)] == 0) return d;
            if (x - d >= 0 && terrain[index(x - d, y, z)] == 0) return d;
            if (x + d <= 15 && terrain[index(x + d, y, z)] == 0) return d;
            if (z - d >= 0 && terrain[index(x, y, z - d)] == 0) return d;
            if (z + d <= 15 && terrain[index(x, y, z + d)] == 0) return d;
        }
        return 0;
    }

    private static Block mf2BerryBush;
    private static boolean mf2BerryLookedUp;

    /** MF2 berry bush (meta 0 = with berries, 1 = picked); air when MF2 is absent. */
    private static int berryBush(long hash) {
        if (!mf2BerryLookedUp) {
            mf2BerryBush = cpw.mods.fml.common.registry.GameRegistry.findBlock("minefantasy2", "berries");
            mf2BerryLookedUp = true;
        }
        return mf2BerryBush == null ? 0 : id(mf2BerryBush, (int) (hash >>> 12 & 1));
    }

    static int id(Block block) { return Block.getIdFromBlock(block); }
    static int id(Block block, int meta) { return Block.getIdFromBlock(block) | meta << 16; }

    private static final int[] MESA_BANDS = {1, 1, 4, 0, 14, 1, 12, 8, 1, 4};

    private static int lining(Pocket pocket, int y, int depth, boolean floor, boolean ceiling, double patch,
                              boolean taintColumn) {
        BiomeTraits traits = pocket.traits;
        // Distinctive surface soil (BoP dried dirt, ash, etc.) echoes on cave floors.
        if (traits.soil != null && floor && depth == 1 && patch > .35) return id(traits.soil);
        if (traits.mud > 0 && BiomeTraits.bopMud != null && floor && depth == 1 && patch > .5)
            return id(BiomeTraits.bopMud);
        switch (pocket.theme) {
            case DESERT:
                if (floor && depth == 1) return id(Blocks.sand);
                return depth == 1 || patch > .55 ? id(Blocks.sandstone, patch > .72 ? 2 : 0) : -1;
            case MESA:
                if (floor && depth == 1) return id(Blocks.sand, 1);
                int band = MESA_BANDS[Math.floorMod(y + (int) (patch * 3), MESA_BANDS.length)];
                return band == 1 && patch > .55 ? id(Blocks.hardened_clay) : id(Blocks.stained_hardened_clay, band);
            case SNOWY: {
                // 26.4 ice_cave_bands: thick packed ice bands split by thin calcite seams,
                // wavy rather than flat layers.
                // Powder snow traps hide among the snow drifts.
                if (floor && depth == 1 && patch < .07 && powderSnow != null) return id(powderSnow);
                if (floor && depth == 1 && patch < .42) return id(Blocks.snow);
                int layer = Math.floorMod((int) Math.floor(y / 2.0 + patch * 6), 8);
                if (layer == 0) return id(CaveBlocks.calcite);
                if (layer == 7 && depth == 2) return -1;
                return id(Blocks.packed_ice);
            }
            case TAIGA:
                if (floor && depth == 1) return patch > .6 ? id(CaveBlocks.rootedDirt) : id(Blocks.dirt, patch > .4 ? 1 : 0);
                if (ceiling && depth == 1 && patch > .55) return id(CaveBlocks.rootedDirt);
                return -1;
            case MAGICAL:
                // Arcane grotto: grassy floor for shimmerleaf, calcite veins in mossy walls.
                if (floor && depth == 1) return patch > .6 ? id(CaveBlocks.mossBlock) : id(Blocks.grass);
                if (floor && depth == 2) return id(Blocks.dirt);
                if (depth == 1 && patch > .72) return id(CaveBlocks.calcite);
                if (depth == 1 && (ceiling || patch > .45)) return id(CaveBlocks.mossBlock);
                return -1;
            case EERIE:
                // Old deepslate masonry breaking through pale moss.
                if (floor && depth == 1) return patch > .5 ? id(CaveBlocks.paleMossBlock) : id(CaveBlocks.cobbledDeepslate);
                if (ceiling && depth == 1 && patch > .4) return id(CaveBlocks.paleMossBlock);
                if (depth == 1 && patch > .7) return id(CaveBlocks.crackedDeepslateBricks);
                if (depth == 1 && patch > .56) return id(CaveBlocks.deepslateBricks);
                return -1;
            case LUSH:
                if (depth == 1 && (floor || ceiling || patch > .45)) return id(CaveBlocks.mossBlock);
                if (floor && depth == 2) return patch > .5 ? id(Blocks.clay) : id(CaveBlocks.rootedDirt);
                return -1;
            case SWAMP:
                // Rare froglights glowing through the mud.
                if (floor && depth == 1 && patch > .9 && froglight != null) return id(froglight, (int) (patch * 1000) % 3);
                if (floor && depth <= 2) return id(CaveBlocks.mud);
                if (ceiling && depth == 1) return id(CaveBlocks.rootedDirt);
                if (depth == 1 && patch > .6) return id(Blocks.clay);
                return -1;
            case SPOOKY:
                if (floor && depth == 1) return patch > .45 ? id(CaveBlocks.paleMossBlock) : id(CaveBlocks.mud);
                if (ceiling && depth == 1 && patch > .4) return id(CaveBlocks.paleMossBlock);
                return -1;
            case VOLCANIC:
                if (depth == 1 && floor && patch > .6) return id(CaveBlocks.magma);
                // Ash-grey tuff seams between basalt layers.
                if (tuff != null && Math.floorMod(y + (int) (patch * 4), 7) == 0) return id(tuff);
                return id(CaveBlocks.smoothBasalt);
            case JUNGLE:
                if (floor && depth == 1) return patch > .62 ? id(Blocks.dirt, 2) : patch > .3 ? id(CaveBlocks.mossBlock) : id(Blocks.dirt);
                if (floor && depth == 2) return id(Blocks.dirt);
                if (depth == 1 && (ceiling || patch > .4)) return patch > .66 ? id(Blocks.mossy_cobblestone) : id(CaveBlocks.mossBlock);
                return -1;
            case MUSHROOM:
                if (floor && depth == 1) return id(Blocks.mycelium);
                if (floor && depth == 2) return id(Blocks.dirt);
                // Patches of giant-mushroom flesh grown into the walls.
                if (depth == 1 && patch > .68) return id(patch > .8 ? Blocks.red_mushroom_block : Blocks.brown_mushroom_block, 14);
                if (ceiling && depth == 1 && patch > .45) return id(Blocks.dirt);
                return -1;
            case TAINT:
                if (!taintColumn) {
                    // Pocket rim under a healthy biome: scorched, lifeless rock, but no live taint.
                    if (floor && depth == 1) return patch > .7 ? id(Blocks.gravel) : patch > .4 ? id(Blocks.dirt, 1) : -1;
                    return -1;
                }
                // Fibres die when every neighbour is taint, so plain rock is left between patches.
                if (floor && depth == 1) return patch > .78 ? id(taint, 0) : patch > .48 ? id(taint, 1) : -1;
                if (floor && depth == 2 && patch > .6) return id(taint, 1);
                // Sparse tainted soil on walls; no flesh blocks in caves.
                if (depth == 1 && patch > .72) return id(taint, 1);
                return -1;
            default:
                return -1;
        }
    }

    // ---------------------------------------------------------------- decoration (after ores)

    public static void decorate(World world, int cx, int cz, int[] terrain, Context context) {
        if (context.empty()) return;
        lookupMbo();
        lookupThaumcraft();
        long seed = world.getSeed();
        int water = id(Blocks.water), lava = id(Blocks.lava);
        int[] original = terrain.clone();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (context.column[z * 16 + x] == null && context.ambientPocket[z * 16 + x] == null) continue;
            int wx = cx * 16 + x, wz = cz * 16 + z;
            double[] out = new double[1];
            for (int y = -58; y <= TOP - 3; y++) {
                Pocket pocket = context.source(z * 16 + x, y, out);
                double weight = out[0];
                if (pocket == null || weight < 0.15) continue;
                int i = index(x, y, z);
                if (original[i] != 0 || terrain[i] != 0) continue;
                long hash = mix(seed ^ pocket.seed, wx, y, wz);
                if (!patch(seed ^ 0xFADFL, wx, y, wz, weight)) continue;
                int below = original[i - 256], above = original[i + 256];
                boolean tainted = context.taintColumn[z * 16 + x];
                if (below != 0 && below != water && below != lava) decorateFloor(pocket, terrain, x, y, z, below, hash, tainted);
                else if (above != 0 && above != water && above != lava) decorateCeiling(pocket, terrain, x, y, z, above, hash, tainted);
            }
        }
        for (Pocket pocket : context.pockets) {
            pools(world, cx, cz, terrain, original, pocket, context);
            if (pocket.theme == Theme.SNOWY) crevasses(cx, cz, terrain, pocket, context);
        }
    }

    private static int base(int state) { return state & 0xFFFF; }

    private static void decorateFloor(Pocket pocket, int[] terrain, int x, int y, int z, int below, long hash,
                                      boolean taintColumn) {
        int i = index(x, y, z);
        int roll = (int) (hash & 1023);
        // Biome ambience keeps to the theme's main motif; accents belong to pockets.
        boolean ambient = pocket.radius == 0;
        if (ambient) roll = Math.min(1023, roll * 2);
        Block ground = Block.getBlockById(base(below));
        BiomeTraits traits = pocket.traits;
        if (traits.cobwebs > 0 && roll < 6 + traits.cobwebs) { terrain[i] = id(Blocks.web); return; }
        if (traits.berries > 0 && roll > 1000 && (ground == Blocks.dirt || ground == CaveBlocks.mossBlock)) {
            terrain[i] = berryBush(hash);
            return;
        }
        switch (pocket.theme) {
            case DESERT: case MESA:
                if (ground != Blocks.sand) return;
                if (roll < 18) terrain[i] = id(Blocks.deadbush);
                else if (roll < 60 + traits.dryPlants * 4) terrain[i] = id(CaveBlocks.dryGrass, roll < 45 ? 0 : 1);
                return;
            case SNOWY:
                if (ground == Blocks.packed_ice && roll < 26 && CaveBlocks.iceCrystal != null)
                    terrain[i] = id(CaveBlocks.iceCrystal, 1); // facing up
                else if ((ground == Blocks.snow || ground == Blocks.packed_ice) && roll < 220)
                    terrain[i] = id(Blocks.snow_layer, (int) (hash >>> 12 & 1));
                return;
            case TAIGA:
                if ((ground == Blocks.dirt || ground == CaveBlocks.rootedDirt) && roll < 40)
                    terrain[i] = berryBush(hash);
                else if (roll >= 40 && roll < 52) placeLichen(terrain, x, y, z);
                else if (!ambient && roll < 56) fallenLog(terrain, x, y, z, hash);
                return;
            case MAGICAL:
                if (!ambient && roll < 14 && tcCrystal != null && solid(terrain, x, y - 1, z)) {
                    terrain[i] = id(tcCrystal, (int) ((hash >>> 12) % 7)); // aspect clusters, upright by default
                    return;
                }
                if (ground == Blocks.grass) {
                    if (roll < 40) terrain[i] = tcPlant != null ? id(tcPlant, 2) : id(Blocks.red_flower, 1); // shimmerleaf
                    else if (roll < 64) terrain[i] = tcPlant != null ? id(tcPlant, 5) : id(Blocks.red_mushroom); // vishroom
                    else if (roll < 240) terrain[i] = id(Blocks.tallgrass, 1);
                    else if (roll < 262) terrain[i] = id(Blocks.red_flower, 2); // allium
                    return;
                }
                if (ground == CaveBlocks.mossBlock && roll < 260) terrain[i] = id(CaveBlocks.mossCarpet);
                else if (!ambient && roll < 300) placeLichen(terrain, x, y, z);
                return;
            case EERIE:
                if (ground == CaveBlocks.paleMossBlock && roll < 260) terrain[i] = id(CaveBlocks.paleMossCarpet);
                else if (!ambient && roll < 290) terrain[i] = id(Blocks.web);
                else if (!ambient && roll < 294 && tcUrn != null) terrain[i] = id(tcUrn, roll < 291 ? 1 : 0);
                return;
            case LUSH:
                if (ground != CaveBlocks.mossBlock) return;
                if (roll < 260) terrain[i] = id(CaveBlocks.mossCarpet);
                else if (roll < 340) terrain[i] = id(Blocks.tallgrass, 1);
                else if (!ambient && roll < 352 && y + 1 <= TOP - 1 && terrain[i + 256] == 0) {
                    terrain[i] = id(CaveBlocks.smallDripleaf, (int) (hash >>> 12 & 3));
                    terrain[i + 256] = id(CaveBlocks.smallDripleaf, 8 | (int) (hash >>> 12 & 3));
                }
                return;
            case SWAMP:
                if (ground == CaveBlocks.mud && roll < 30) terrain[i] = id(Blocks.brown_mushroom);
                else if (roll < 40) placeLichen(terrain, x, y, z);
                return;
            case SPOOKY:
                if (ground == CaveBlocks.paleMossBlock && roll < 300) terrain[i] = id(CaveBlocks.paleMossCarpet);
                else if (!ambient && roll < 320) terrain[i] = id(Blocks.web);
                return;
            case VOLCANIC:
                if (!ambient && roll < 8) pillar(terrain, x, y, z, 10, id(CaveBlocks.smoothBasalt));
                return;
            case JUNGLE:
                if (ground != CaveBlocks.mossBlock && ground != Blocks.dirt) return;
                if (roll < 190) terrain[i] = id(Blocks.tallgrass, 2); // fern
                else if (roll < 250) terrain[i] = id(Blocks.tallgrass, 1);
                else if (!ambient && roll < 256) terrain[i] = id(Blocks.melon_block);
                else if (!ambient && roll < 262) jungleRoot(terrain, x, y, z, hash);
                return;
            case MUSHROOM:
                if (ground != Blocks.mycelium) return;
                if (!ambient && roll < 5) { giantMushroom(terrain, x, y, z, hash); return; }
                if (roll < 70) terrain[i] = id((hash >>> 12 & 1) == 0 ? Blocks.brown_mushroom : Blocks.red_mushroom);
                else if (roll < 110 && BiomeTraits.bopMushrooms != null)
                    // BoP: toadstool, portobello, blue milk cap, glowshroom.
                    terrain[i] = id(BiomeTraits.bopMushrooms, (int) (hash >>> 12 & 3));
                else if (roll < 120) placeLichen(terrain, x, y, z);
                return;
            case TAINT:
                if (!taintColumn) {
                    if (roll < 14 && (ground == Blocks.dirt || ground == Blocks.gravel)) terrain[i] = id(Blocks.deadbush);
                    return;
                }
                // Fibres must touch a non-taint block, or they wither on the next neighbour update.
                if (ground == taint) return;
                if (roll < 190) terrain[i] = id(taintFibres, 1);
                else if (roll < 250) terrain[i] = id(taintFibres, 2);
                else if (!ambient && roll < 258) terrain[i] = id(taintFibres, 3);
                else if (roll < 300) terrain[i] = id(taintFibres, 0);
                return;
            default:
        }
    }

    /** Solid, opaque block in the generation array (vines and cocoa need a full face). */
    static boolean solid(int[] terrain, int x, int y, int z) {
        if (x < 0 || x > 15 || z < 0 || z > 15 || y < -64 || y > TOP) return false;
        int state = terrain[index(x, y, z)];
        return state != 0 && Block.getBlockById(base(state)).isOpaqueCube();
    }

    /** Vanilla vine side bits: 1 = wall at z+1, 2 = x-1, 4 = z-1, 8 = x+1. */
    static int vineSide(int[] terrain, int x, int y, int z, long hash) {
        int[] sides = {1, 2, 4, 8};
        int start = (int) (hash >>> 24 & 3);
        for (int n = 0; n < 4; n++) {
            int side = sides[(start + n) & 3];
            int dx = side == 2 ? -1 : side == 8 ? 1 : 0, dz = side == 1 ? 1 : side == 4 ? -1 : 0;
            if (solid(terrain, x + dx, y, z + dz)) return side;
        }
        return 0;
    }

    /** Jungle vine curtain from a ceiling corner down the wall while the wall continues. */
    static void vineCurtain(int[] terrain, int x, int y, int z, long hash) {
        int side = vineSide(terrain, x, y, z, hash);
        if (side == 0) return;
        int dx = side == 2 ? -1 : side == 8 ? 1 : 0, dz = side == 1 ? 1 : side == 4 ? -1 : 0;
        int length = 3 + (int) (hash >>> 14 & 7);
        for (int n = 0; n < length && y - n >= -58; n++) {
            int at = index(x, y - n, z);
            if (terrain[at] != 0 || !solid(terrain, x + dx, y - n, z + dz)) break;
            terrain[at] = id(Blocks.vine, side);
        }
    }

    /** Column of one block from the floor to a ceiling no higher than maxHeight. */
    private static boolean pillar(int[] terrain, int x, int y, int z, int maxHeight, int state) {
        int height = 0;
        while (height <= maxHeight && y + height <= TOP && terrain[index(x, y + height, z)] == 0) height++;
        if (height < 2 || height > maxHeight || !solid(terrain, x, y + height, z)) return false;
        for (int h = 0; h < height; h++) terrain[index(x, y + h, z)] = state;
        return true;
    }

    /** Spruce trunk lying on the floor, 3..5 long, along X or Z. */
    private static void fallenLog(int[] terrain, int x, int y, int z, long hash) {
        boolean alongX = (hash >>> 22 & 1) == 0;
        int length = 3 + (int) (hash >>> 23 & 3) % 3;
        for (int n = 0; n < length; n++) {
            int px = alongX ? x + n : x, pz = alongX ? z : z + n;
            if (px > 15 || pz > 15 || terrain[index(px, y, pz)] != 0 || !solid(terrain, px, y - 1, pz)) return;
        }
        for (int n = 0; n < length; n++)
            terrain[index(alongX ? x + n : x, y, alongX ? z : z + n)] = id(Blocks.log, 1 | (alongX ? 4 : 8));
    }

    /** Jungle log root from floor to a low ceiling, with a ripe cocoa pod on one side. */
    private static void jungleRoot(int[] terrain, int x, int y, int z, long hash) {
        if (x < 1 || x > 14 || z < 1 || z > 14) return;
        int height = 0;
        while (height <= 6 && y + height <= TOP && terrain[index(x, y + height, z)] == 0) height++;
        if (height < 2 || height > 6 || !solid(terrain, x, y + height, z)) return;
        for (int h = 0; h < height; h++) terrain[index(x, y + h, z)] = id(Blocks.log, 3);
        // Cocoa direction: the log lies at dir 0 = z+1, 1 = x-1, 2 = z-1, 3 = x+1 from the pod.
        int dir = (int) (hash >>> 26 & 3);
        int px = x + (dir == 1 ? 1 : dir == 3 ? -1 : 0), pz = z + (dir == 0 ? -1 : dir == 2 ? 1 : 0);
        int py = y + Math.min(height - 1, 1);
        if (terrain[index(px, py, pz)] == 0) terrain[index(px, py, pz)] = id(Blocks.cocoa, dir | 8);
    }

    /** Giant brown (flat cap) or red (domed cap) mushroom, only where all of it fits in the chunk. */
    static void giantMushroom(int[] terrain, int x, int y, int z, long hash) {
        if (x < 2 || x > 13 || z < 2 || z > 13) return;
        boolean red = (hash >>> 18 & 1) == 0;
        int height = 4 + (int) (hash >>> 20 & 3);
        if (y + height + 1 > TOP) return;
        Block block = red ? Blocks.red_mushroom_block : Blocks.brown_mushroom_block;
        List<int[]> cap = new ArrayList<int[]>();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
            boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            if (corner) continue;
            if (!red) cap.add(new int[]{dx, height, dz});
            else if (rim) { cap.add(new int[]{dx, height - 1, dz}); cap.add(new int[]{dx, height - 2, dz}); }
            else cap.add(new int[]{dx, height, dz});
        }
        for (int h = 0; h < height; h++) if (terrain[index(x, y + h, z)] != 0) return;
        for (int[] c : cap) if (terrain[index(x + c[0], y + c[1], z + c[2])] != 0) return;
        if (terrain[index(x, y + height + 1, z)] != 0 && !solid(terrain, x, y + height + 1, z)) return;
        for (int h = 0; h < height; h++) terrain[index(x, y + h, z)] = id(block, 10); // stem
        for (int[] c : cap) terrain[index(x + c[0], y + c[1], z + c[2])] = id(block, 14);
    }

    private static void decorateCeiling(Pocket pocket, int[] terrain, int x, int y, int z, int above, long hash,
                                        boolean taintColumn) {
        int i = index(x, y, z);
        int roll = (int) (hash & 1023);
        if (pocket.radius == 0) roll = Math.min(1023, roll * 2 + 60);
        Block roof = Block.getBlockById(base(above));
        if (pocket.traits.roots > 0 && roll > 990) { terrain[i] = id(CaveBlocks.hangingRoots); return; }
        switch (pocket.theme) {
            case EERIE:
                if (roof == CaveBlocks.paleMossBlock && roll < 200) {
                    int length = 1 + (int) (hash >>> 12 & 3);
                    for (int n = 0; n < length && y - n >= -58 && terrain[index(x, y - n, z)] == 0; n++)
                        terrain[index(x, y - n, z)] = id(CaveBlocks.paleHangingMoss);
                } else if (pocket.radius > 0 && roll < 240) terrain[i] = id(Blocks.web);
                return;
            case LUSH: case MAGICAL: {
                if (pocket.theme == Theme.MAGICAL && roll >= 60 && roll < 110) { placeLichen(terrain, x, y, z); return; }
                int blossoms = pocket.theme == Theme.MAGICAL ? 14 : 4;
                if (roll < blossoms) { terrain[i] = id(CaveBlocks.sporeBlossom); return; }
                if (roll < 140 && roof == CaveBlocks.mossBlock || roll < 60) {
                    int length = 1 + (int) (hash >>> 12 & 7);
                    for (int n = 0; n < length && y - n >= -58; n++) {
                        int at = index(x, y - n, z);
                        if (terrain[at] != 0) break;
                        // Lush cave vines carry berries on roughly 1 in 5 segments.
                        terrain[at] = id(CaveBlocks.caveVines, (mix(hash, x, n, z) % 5) == 0 ? 1 : 0);
                    }
                }
                return;
            }
            case JUNGLE:
                if (roll < 3) { terrain[i] = id(CaveBlocks.sporeBlossom); return; }
                // Curtains of vines down the walls; cave vines hang in the open.
                if (roll < 420 && vineSide(terrain, x, y, z, hash) != 0) { vineCurtain(terrain, x, y, z, hash); return; }
                if (roll < 90) {
                    int length = 2 + (int) (hash >>> 12 & 7);
                    for (int n = 0; n < length && y - n >= -58 && terrain[index(x, y - n, z)] == 0; n++)
                        terrain[index(x, y - n, z)] = id(CaveBlocks.caveVines, (mix(hash, x, n, z) % 4) == 0 ? 1 : 0);
                }
                return;
            case MUSHROOM:
                if (roll < 60) placeLichen(terrain, x, y, z);
                else if (roof == Blocks.dirt && roll < 200) terrain[i] = id(CaveBlocks.hangingRoots);
                return;
            case TAINT:
                if (taintColumn && roof != taint && roll < 200) terrain[i] = id(taintFibres, 0);
                return;
            case TAIGA: case SWAMP:
                if (roof == CaveBlocks.rootedDirt && roll < 300) terrain[i] = id(CaveBlocks.hangingRoots);
                else if (roll < 330) placeLichen(terrain, x, y, z);
                return;
            case SPOOKY:
                if (roof == CaveBlocks.paleMossBlock && roll < 220) {
                    int length = 1 + (int) (hash >>> 12 & 3);
                    for (int n = 0; n < length && y - n >= -58 && terrain[index(x, y - n, z)] == 0; n++)
                        terrain[index(x, y - n, z)] = id(CaveBlocks.paleHangingMoss);
                }
                return;
            case SNOWY:
                // icicle_cluster: icicles of 1..4 under packed ice ceilings.
                if (roof == Blocks.packed_ice && roll < 150 && CaveBlocks.icicle != null) {
                    int length = 1 + (int) (hash >>> 12 & 3);
                    for (int n = 0; n < length && y - n >= -58; n++) {
                        int at = index(x, y - n, z);
                        if (terrain[at] != 0 || terrain[at - 256] != 0 && n + 1 < length) break;
                        terrain[at] = id(CaveBlocks.icicle);
                    }
                }
                return;
            default:
        }
    }

    private static void placeLichen(int[] terrain, int x, int y, int z) {
        terrain[index(x, y, z)] = id(CaveBlocks.glowLichen);
    }

    // ---------------------------------------------------------------- pools

    private enum PoolKind { WATER, LAVA, POISON, ICE, QUICKSAND }

    /**
     * Many small pools inside a pocket, each picked from the pocket's traits. A biome with
     * poison lakes on the surface gets mostly poison puddles below; quicksand biomes get pits.
     * Pools only form where the floor is a closed basin, so they never spill.
     */
    private static void pools(World world, int cx, int cz, int[] terrain, int[] original, Pocket pocket,
                              Context context) {
        BiomeTraits traits = pocket.traits;
        List<PoolKind> kinds = new ArrayList<PoolKind>();
        if (traits.poisonLakes > 0 && BiomeTraits.poison != null)
            for (int n = 0; n < 2 + Math.min(4, traits.poisonLakes); n++) kinds.add(PoolKind.POISON);
        if (traits.quicksand && BiomeTraits.bopMud != null) { kinds.add(PoolKind.QUICKSAND); kinds.add(PoolKind.QUICKSAND); }
        if (traits.lavaLakes > 0 || pocket.theme == Theme.VOLCANIC) { kinds.add(PoolKind.LAVA); kinds.add(PoolKind.LAVA); }
        if (pocket.theme == Theme.SNOWY) { kinds.add(PoolKind.ICE); kinds.add(PoolKind.ICE); }
        if (traits.waterLakes > 0 || pocket.theme == Theme.LUSH || pocket.theme == Theme.MAGICAL
                || pocket.theme == Theme.SWAMP || pocket.theme == Theme.JUNGLE || pocket.theme == Theme.MUSHROOM) { kinds.add(PoolKind.WATER); kinds.add(PoolKind.WATER); }
        if (kinds.isEmpty()) return;
        Random random = new Random(pocket.seed ^ ((long) cx * 341873128712L) ^ ((long) cz * 132897987541L));
        int attempts = 3 + kinds.size();
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = 2 + random.nextInt(12), z = 2 + random.nextInt(12);
            double h = pocket.horizontal(cx * 16 + x + .5, cz * 16 + z + .5);
            if (h < 0.3) continue;
            int y = (int) Math.min(TOP - 3, pocket.y + pocket.half + 2);
            int bottom = (int) Math.max(-57, pocket.y - pocket.half - 4);
            while (y > bottom && !(original[index(x, y, z)] == 0 && original[index(x, y - 1, z)] != 0)) y--;
            if (y <= bottom || context.weight(z * 16 + x, y) < 1) continue;
            PoolKind kind = kinds.get(random.nextInt(kinds.size()));
            int radius = 1 + random.nextInt(2);
            pool(terrain, original, x, y - 1, z, radius, kind, pocket, random);
        }
    }

    private static void pool(int[] terrain, int[] original, int x, int floorY, int z, int radius,
                             PoolKind kind, Pocket pocket, Random random) {
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (dx * dx + dz * dz > radius * radius + 1) continue;
            int px = x + dx, pz = z + dz;
            if (px < 1 || px > 14 || pz < 1 || pz > 14) continue;
            int at = index(px, floorY, pz);
            if (original[at] == 0 || original[at - 256] == 0 || original[at + 256] != 0) continue;
            if (!enclosed(original, px, floorY, pz)) continue;
            switch (kind) {
                case POISON:
                    terrain[at] = id(BiomeTraits.poison);
                    break;
                case QUICKSAND:
                    terrain[at] = id(BiomeTraits.bopMud, 1);
                    terrain[at - 256] = id(BiomeTraits.bopMud, 1);
                    break;
                case LAVA:
                    terrain[at] = id(Blocks.lava);
                    break;
                case ICE:
                    terrain[at] = powderSnow != null && random.nextInt(3) == 0 ? id(powderSnow) : id(Blocks.ice);
                    break;
                default:
                    terrain[at] = id(Blocks.water);
                    if (pocket.theme == Theme.LUSH || pocket.theme == Theme.MAGICAL || pocket.theme == Theme.JUNGLE) {
                        terrain[at - 256] = id(Blocks.clay);
                        if (random.nextInt(4) == 0 && floorY + 4 <= TOP - 2) {
                            int height = 2 + random.nextInt(3), facing = random.nextInt(4);
                            terrain[at] = id(Blocks.clay);
                            for (int h = 1; h <= height && terrain[index(px, floorY + h, pz)] == 0; h++)
                                terrain[index(px, floorY + h, pz)] = id(CaveBlocks.bigDripleaf, facing);
                        }
                    } else if (pocket.theme == Theme.SWAMP || pocket.traits.lilies > 0) {
                        int top = index(px, floorY + 1, pz);
                        if (terrain[top] == 0 && random.nextInt(5) == 0)
                            terrain[top] = frogspawn != null && random.nextInt(8) == 0 ? id(frogspawn) : id(Blocks.waterlily);
                    }
            }
        }
    }

    /**
     * 26.4 ice_crevasse: a twisting trench in a cave floor, 6..10 deep, the bottom 4..6 blocks
     * water, capped at floor level with brittle ice. It looks like a frozen floor until it
     * cracks under whoever walks on it. Only built where every trench cell is enclosed by rock,
     * so the water never leaks.
     */
    private static void crevasses(int cx, int cz, int[] terrain, Pocket pocket, Context context) {
        if (CaveBlocks.brittleIce == null) return;
        Random random = new Random(pocket.seed ^ ((long) cx * 0x2F0B3A49L) ^ ((long) cz * 0x6C8E9CF5L) ^ 0xC2E7A55EL);
        int attempts = 1 + random.nextInt(2);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = 3 + random.nextInt(10), z = 3 + random.nextInt(10);
            if (pocket.horizontal(cx * 16 + x + .5, cz * 16 + z + .5) < 0.35) continue;
            int floor = findFloor(terrain, x, (int) Math.min(TOP - 4, pocket.y + pocket.half + 3), z, (int) (pocket.y - pocket.half - 6));
            if (floor == Integer.MIN_VALUE || context.weight(z * 16 + x, floor) < 1) continue;
            int depth = 6 + random.nextInt(5), fill = 4 + random.nextInt(3);
            if (floor - depth < -58) continue;
            // Twisting centre line; width tapers towards both ends.
            boolean[] trench = new boolean[256];
            int length = 8 + random.nextInt(9);
            double px = x + .5, pz = z + .5, angle = random.nextDouble() * Math.PI * 2, maxWidth = 1.5 + random.nextInt(3) * .5;
            for (int step = 0; step < length; step++) {
                double t = (double) step / length;
                double width = Math.max(0.6, maxWidth * Math.sin(Math.PI * Math.min(1, 0.15 + t * 0.85)));
                for (int ix = (int) (px - width); ix <= (int) (px + width); ix++)
                    for (int iz = (int) (pz - width); iz <= (int) (pz + width); iz++) {
                        if (ix < 1 || ix > 14 || iz < 1 || iz > 14) continue;
                        double dx = ix + .5 - px, dz = iz + .5 - pz;
                        if (dx * dx + dz * dz <= width * width) trench[iz * 16 + ix] = true;
                    }
                angle += (random.nextDouble() - .5) * 0.8;
                px += Math.cos(angle);
                pz += Math.sin(angle);
            }
            // Keep columns whose floor is at the same level and whose walls are rock all the way down.
            boolean[] keep = new boolean[256];
            int kept = 0;
            for (int column = 0; column < 256; column++) {
                if (!trench[column]) continue;
                int tx = column & 15, tz = column >> 4;
                if (!solidColumn(terrain, tx, tz, floor - depth, floor)) continue;
                if (terrain[index(tx, floor + 1, tz)] != 0) continue;
                keep[column] = true;
                kept++;
            }
            if (kept < 6) continue;
            boolean sealed = true;
            for (int column = 0; column < 256 && sealed; column++) {
                if (!keep[column]) continue;
                int tx = column & 15, tz = column >> 4;
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = tx + d[0], nz = tz + d[1];
                    if (keep[nz * 16 + nx]) continue;
                    if (!solidColumn(terrain, nx, nz, floor - depth, floor - 1)) { sealed = false; break; }
                }
            }
            if (!sealed) continue;
            int water = id(Blocks.water), ice = id(CaveBlocks.brittleIce);
            for (int column = 0; column < 256; column++) {
                if (!keep[column]) continue;
                int tx = column & 15, tz = column >> 4;
                for (int y = floor - depth + 1; y < floor; y++)
                    terrain[index(tx, y, tz)] = y <= floor - depth + fill ? water : 0;
                terrain[index(tx, floor, tz)] = ice;
            }
        }
    }

    private static int findFloor(int[] terrain, int x, int top, int z, int bottom) {
        for (int y = top; y > Math.max(-58, bottom); y--)
            if (terrain[index(x, y, z)] == 0 && terrain[index(x, y - 1, z)] != 0) return y - 1;
        return Integer.MIN_VALUE;
    }

    private static boolean solidColumn(int[] terrain, int x, int z, int from, int to) {
        int water = id(Blocks.water), lava = id(Blocks.lava);
        for (int y = from; y <= to; y++) {
            int state = terrain[index(x, y, z)];
            if (state == 0 || (state & 0xFFFF) == water || (state & 0xFFFF) == lava) return false;
        }
        return true;
    }

    private static boolean nearLiquid(int[] terrain, int x, int y, int z) {
        int water = id(Blocks.water), lava = id(Blocks.lava), flowing = id(Blocks.flowing_water);
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
            int nx = x + dx, ny = y + dy, nz = z + dz;
            if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < -64 || ny > TOP) continue;
            int state = terrain[index(nx, ny, nz)] & 0xFFFF;
            if (state == water || state == lava || state == flowing) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- combined array

    /** Builds Y=-64..63 from the negative terrain and the generator's upper block array. */
    public static int[] full(int[] lower, Block[] upper, boolean withUpper) {
        int[] full = new int[FULL];
        System.arraycopy(lower, 0, full, 0, lower.length);
        int stone = id(Blocks.stone);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y <= TOP; y++) {
            Block block = withUpper ? upper[((x * 16 + z) << 8) | y] : Blocks.stone;
            full[index(x, y, z)] = block == null || block == Blocks.air ? 0 : withUpper ? id(block) : stone;
        }
        return full;
    }

    /** Topmost ground per column (z * 16 + x), ignoring plants, logs and leaves. */
    public static int[] surface(Block[] upper) {
        int[] surface = new int[256];
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int column = (x * 16 + z) << 8, y = 255;
            for (; y > 0; y--) {
                Block block = upper[column | y];
                if (block == null || block == Blocks.air) continue;
                net.minecraft.block.material.Material m = block.getMaterial();
                if (m == net.minecraft.block.material.Material.leaves || m == net.minecraft.block.material.Material.wood
                        || m == net.minecraft.block.material.Material.plants || m == net.minecraft.block.material.Material.vine
                        || m == net.minecraft.block.material.Material.snow) continue;
                break;
            }
            surface[z * 16 + x] = y;
        }
        return surface;
    }

    /** Upper cells (x, y, z, state) changed in the combined array since {@code before}. */
    public static int[] upperEdits(int[] full, int[] before) {
        int[] edits = new int[64];
        int count = 0;
        for (int i = 64 * 256; i < FULL; i++) {
            if (full[i] == before[i]) continue;
            if (count + 2 > edits.length) edits = java.util.Arrays.copyOf(edits, edits.length * 2);
            edits[count++] = i;
            edits[count++] = full[i];
        }
        return java.util.Arrays.copyOf(edits, count);
    }

    private static boolean enclosed(int[] terrain, int x, int y, int z) {
        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int nx = x + d[0], nz = z + d[1];
            if (nx < 0 || nx > 15 || nz < 0 || nz > 15) return false;
            if (terrain[index(nx, y, nz)] == 0 && terrain[index(nx, y - 1, nz)] == 0) return false;
        }
        return true;
    }

    static void lookupThaumcraft() {
        if (thaumcraftLookedUp) return;
        thaumcraftLookedUp = true;
        if (!Loader.isModLoaded("Thaumcraft")) return;
        Block soil = GameRegistry.findBlock("Thaumcraft", "blockTaint");
        Block fibres = GameRegistry.findBlock("Thaumcraft", "blockTaintFibres");
        if (soil != null && fibres != null) { taint = soil; taintFibres = fibres; }
        tcPlant = GameRegistry.findBlock("Thaumcraft", "blockCustomPlant");
        tcCrystal = GameRegistry.findBlock("Thaumcraft", "blockCrystal");
        tcUrn = GameRegistry.findBlock("Thaumcraft", "blockLootUrn");
    }

    static void lookupMbo() {
        if (mboLookedUp) return;
        mboLookedUp = true;
        if (!Loader.isModLoaded("mbo")) return;
        // MBO already ports powder snow (freezing, bucket) and frogspawn (frogs); reuse them.
        powderSnow = GameRegistry.findBlock("mbo", "powder_snow");
        frogspawn = GameRegistry.findBlock("mbo", "frogspawn");
        froglight = GameRegistry.findBlock("mbo", "froglight");
        tuff = GameRegistry.findBlock("mbo", "BlockTuff");
    }

    static long mix(long seed, int x, int y, int z) {
        long n = seed ^ (x * 341873128712L) ^ (z * 132897987541L) ^ (y * 73428767L);
        n = (n ^ n >>> 30) * 0xbf58476d1ce4e5b9L;
        n = (n ^ n >>> 27) * 0x94d049bb133111ebL;
        return (n ^ n >>> 31) & Long.MAX_VALUE;
    }

    static int index(int x, int y, int z) { return ((y + 64) << 8) | (z << 4) | x; }
}
