package ru.givler.caveabyss.world;

import static ru.givler.caveabyss.world.BiomeCaves.id;
import static ru.givler.caveabyss.world.BiomeCaves.index;
import static ru.givler.caveabyss.world.BiomeCaves.mix;
import static ru.givler.caveabyss.world.BiomeCaves.solid;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import ru.givler.caveabyss.block.CaveBlocks;

/**
 * Rare cave systems below Y=0, one kind per biome theme: mushroom grotto, moon lake,
 * taint hive, jungle temple ruins, ice cathedral and underground oasis.
 *
 * A system is a set of carving nodes: rooms with flat floors, winding worm tunnels (like the
 * vanilla carver) that join the rooms and run out into the surrounding cave network, or a
 * honeycomb of small cells. Walls are styled by exposure (floor, wall, ceiling), so tunnels and
 * rooms read as one natural cave. Everything follows from the world seed and a coarse grid
 * cell, so each chunk builds its own columns without seams.
 */
public final class RareCaves {
    private static final long SALT = 0x8A4EC4DE5L;
    /** Grid cell size in blocks; at most one rare cave per cell. */
    private static final int CELL = 128;
    /** Largest horizontal reach of any system from its centre. */
    private static final int REACH = 64;
    private static final int MIN_Y = -60, MAX_Y = -4;

    private enum Kind { GROTTO, LAKE, HIVE, TEMPLE, CATHEDRAL, OASIS }

    private static final class Node {
        final double x, y, z, rh, rv;
        /** Rooms have a flat floor: no carving at or below it. */
        final int floor;
        final boolean room;

        Node(double x, double y, double z, double rh, double rv, int floor, boolean room) {
            this.x = x; this.y = y; this.z = z; this.rh = rh; this.rv = rv; this.floor = floor; this.room = room;
        }
    }

    private static final class Cave {
        Kind kind;
        long seed;
        int x, y, z;
        /** Main room radii and floor. */
        double rh, rv;
        int floorY;
        List<Node> nodes;
    }

    private RareCaves() { }

    // ------------------------------------------------------------------ placement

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
            shape(cave);
            build(world, cave, chunkX, chunkZ, terrain);
        }
    }

    /** Two rare caves of the same kind closer than this (centre to centre) keep only one. */
    private static final int SAME_KIND_SPACING = 256;
    private static final int SPACING_CELLS = (SAME_KIND_SPACING + CELL - 1) / CELL;

    /**
     * The rare cave of a grid cell, if any. Biomes with a high chance (mushroom fields, jungles)
     * would otherwise put the same kind in neighbouring cells only 64 blocks apart, so among
     * same-kind caves within {@link #SAME_KIND_SPACING} only the one with the highest seed stays.
     * Deterministic per cell, so generation, chests and locate agree.
     */
    private static Cave cave(World world, long seed, int gx, int gz) {
        Cave cave = rawCave(world, seed, gx, gz);
        if (cave == null) return null;
        for (int dx = -SPACING_CELLS; dx <= SPACING_CELLS; dx++) for (int dz = -SPACING_CELLS; dz <= SPACING_CELLS; dz++) {
            if (dx == 0 && dz == 0) continue;
            Cave other = rawCave(world, seed, gx + dx, gz + dz);
            if (other == null || other.kind != cave.kind) continue;
            long ox = other.x - cave.x, oz = other.z - cave.z;
            if (ox * ox + oz * oz < (long) SAME_KIND_SPACING * SAME_KIND_SPACING && other.seed > cave.seed) return null;
        }
        return cave;
    }

    private static Cave rawCave(World world, long seed, int gx, int gz) {
        Random random = new Random(seed ^ SALT ^ (gx * 341873128712L) ^ (gz * 132897987541L));
        int x = gx * CELL + 32 + random.nextInt(CELL - 64);
        int z = gz * CELL + 32 + random.nextInt(CELL - 64);
        int roll = random.nextInt(12);
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (biome == null || OceanCaves.isOceanBiome(biome) || MountainCaves.isMountain(biome)) return null;
        Kind kind;
        switch (BiomeCaves.classify(biome)) {
            case MUSHROOM: kind = roll < 7 ? Kind.GROTTO : null; break;
            case MAGICAL: kind = roll < 6 ? Kind.LAKE : null; break;
            case TAINT: kind = roll < 7 ? Kind.HIVE : null; break;
            case JUNGLE: kind = roll < 6 ? Kind.TEMPLE : null; break;
            case SNOWY: kind = roll < 5 ? Kind.CATHEDRAL : null; break;
            case DESERT: kind = roll < 4 ? Kind.OASIS : null; break;
            // Plain land now and then hides a mushroom grotto or a quiet lake.
            case NONE: kind = roll < 2 ? (random.nextBoolean() ? Kind.GROTTO : Kind.LAKE) : null; break;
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
            case GROTTO: cave.rh = 10 + random.nextInt(4); cave.rv = 6 + random.nextInt(3); cave.y = -40 + random.nextInt(20); break;
            case LAKE: cave.rh = 18 + random.nextInt(5); cave.rv = 6 + random.nextInt(2); cave.y = -40 + random.nextInt(22); break;
            case HIVE: cave.rh = 4; cave.rv = 3.5; cave.y = -36 + random.nextInt(20); break;
            case TEMPLE: cave.rh = 13 + random.nextInt(3); cave.rv = 7 + random.nextInt(2); cave.y = -36 + random.nextInt(18); break;
            case CATHEDRAL: cave.rh = 16 + random.nextInt(4); cave.rv = 14 + random.nextInt(4); cave.y = -32 + random.nextInt(6); break;
            default: cave.rh = 13 + random.nextInt(3); cave.rv = 7 + random.nextInt(3); cave.y = -38 + random.nextInt(18);
        }
        cave.floorY = kind == Kind.HIVE ? Integer.MIN_VALUE : cave.y - (int) (cave.rv * .6);
        return cave;
    }

    // ------------------------------------------------------------------ shapes

    private static void shape(Cave cave) {
        if (cave.nodes != null) return;
        Random r = new Random(cave.seed);
        List<Node> nodes = new ArrayList<Node>();
        cave.nodes = nodes;
        switch (cave.kind) {
            case GROTTO: {
                // A chain of mushroom halls joined by tunnels.
                nodes.add(new Node(cave.x, cave.y, cave.z, cave.rh, cave.rv, cave.floorY, true));
                rooms(r, nodes, cave, 2 + r.nextInt(2), 15, 22, 6, 10, 4, 6, 2.6, 3.3);
                outlets(r, nodes, cave, 2 + r.nextInt(2), 2.0, 2.8);
                break;
            }
            case LAKE: {
                // A wide, low hall over a still lake; two shallow bays bulge out of it and the
                // tunnels leave from the walls above the shore, never through the lake bed.
                nodes.add(new Node(cave.x, cave.y, cave.z, cave.rh, cave.rv, cave.floorY, true));
                double base = r.nextDouble() * Math.PI * 2;
                for (int n = 0; n < 2; n++) {
                    double angle = base + n * Math.PI + (r.nextDouble() - .5);
                    double distance = cave.rh * .7, rh = 7 + r.nextDouble() * 3, rv = 4 + r.nextDouble();
                    nodes.add(new Node(cave.x + Math.cos(angle) * distance, cave.floorY + rv * .55, cave.z + Math.sin(angle) * distance,
                            rh, rv, cave.floorY, true));
                }
                int exits = 2 + r.nextInt(2);
                for (int n = 0; n < exits; n++) {
                    double angle = base + Math.PI / 2 + n * Math.PI * 2 / exits + (r.nextDouble() - .5) * .6;
                    double distance = cave.rh * .85;
                    worm(r, nodes, cave.x + Math.cos(angle) * distance, cave.y, cave.z + Math.sin(angle) * distance,
                            angle, 0, 26 + r.nextInt(16), 2.2 + r.nextDouble() * .8, .85, .12);
                }
                break;
            }
            case HIVE: {
                // Honeycomb of small cells budding off each other.
                nodes.add(new Node(cave.x, cave.y, cave.z, 4.5, 4, Integer.MIN_VALUE, false));
                int cells = 12 + r.nextInt(8);
                for (int n = 0; n < cells; n++) {
                    Node from = nodes.get(r.nextInt(nodes.size()));
                    double radius = 2.5 + r.nextDouble() * 2;
                    double yaw = r.nextDouble() * Math.PI * 2, pitch = (r.nextDouble() - .5) * 1.1;
                    double step = from.rh + radius - 1.6;
                    double y = clampY(from.y + Math.sin(pitch) * step, radius);
                    nodes.add(new Node(from.x + Math.cos(yaw) * Math.cos(pitch) * step, y,
                            from.z + Math.sin(yaw) * Math.cos(pitch) * step, radius, radius * .85, Integer.MIN_VALUE, false));
                }
                outlets(r, nodes, cave, 2, 1.7, 2.3);
                break;
            }
            case TEMPLE: {
                nodes.add(new Node(cave.x, cave.y, cave.z, cave.rh, cave.rv, cave.floorY, true));
                rooms(r, nodes, cave, 1 + r.nextInt(2), 18, 24, 6, 9, 4, 5, 2.4, 3.0);
                outlets(r, nodes, cave, 2 + r.nextInt(2), 2.2, 3.0);
                break;
            }
            case CATHEDRAL: {
                nodes.add(new Node(cave.x, cave.y, cave.z, cave.rh, cave.rv, cave.floorY, true));
                // Balconies and alcoves at several heights around the vault.
                int alcoves = 3 + r.nextInt(3);
                for (int n = 0; n < alcoves; n++) {
                    double angle = (n + r.nextDouble() * .6) * Math.PI * 2 / alcoves;
                    double distance = cave.rh - 1 + r.nextDouble() * 4;
                    double ay = clampY(cave.y + (r.nextDouble() - .35) * cave.rv, 6);
                    double rh = 5 + r.nextDouble() * 3, rv = 4 + r.nextDouble() * 2;
                    nodes.add(new Node(cave.x + Math.cos(angle) * distance, ay, cave.z + Math.sin(angle) * distance,
                            rh, rv, (int) (ay - rv * .5), true));
                }
                outlets(r, nodes, cave, 2 + r.nextInt(2), 2.4, 3.2);
                break;
            }
            default: { // OASIS
                nodes.add(new Node(cave.x, cave.y, cave.z, cave.rh, cave.rv, cave.floorY, true));
                rooms(r, nodes, cave, 1, 16, 22, 6, 8, 4, 5, 2.6, 3.2);
                outlets(r, nodes, cave, 2 + r.nextInt(2), 2.2, 3.0);
            }
        }
    }

    /** Side rooms around the main one, each joined to it by a tunnel. */
    private static void rooms(Random r, List<Node> nodes, Cave cave, int count, int minDistance, int maxDistance,
                              int minRh, int maxRh, int minRv, int maxRv, double minTunnel, double maxTunnel) {
        double base = r.nextDouble() * Math.PI * 2;
        for (int n = 0; n < count; n++) {
            double angle = base + n * Math.PI * 2 / count + (r.nextDouble() - .5) * .8;
            double distance = minDistance + r.nextDouble() * (maxDistance - minDistance);
            double rh = minRh + r.nextDouble() * (maxRh - minRh), rv = minRv + r.nextDouble() * (maxRv - minRv);
            double x = cave.x + Math.cos(angle) * distance, z = cave.z + Math.sin(angle) * distance;
            double y = clampY(cave.y + (r.nextDouble() - .5) * 10, rv);
            nodes.add(new Node(x, y, z, rh, rv, (int) (y - rv * .55), true));
            double pitch = Math.atan2(y - cave.y, distance);
            worm(r, nodes, cave.x, cave.y - cave.rv * .3, cave.z, angle, pitch, (int) distance,
                    minTunnel + r.nextDouble() * (maxTunnel - minTunnel), .8, .06);
        }
    }

    /** Tunnels running out of the system, so it joins the ordinary cave network. */
    private static void outlets(Random r, List<Node> nodes, Cave cave, int count, double minRadius, double maxRadius) {
        for (int n = 0; n < count; n++) {
            Node from = nodes.get(r.nextInt(nodes.size()));
            worm(r, nodes, from.x, from.y, from.z, r.nextDouble() * Math.PI * 2, (r.nextDouble() - .5) * .5,
                    26 + r.nextInt(18), minRadius + r.nextDouble() * (maxRadius - minRadius), .85, .14);
        }
    }

    /** Vanilla-like winding tunnel: drifting yaw and pitch, radius swelling in the middle. */
    private static void worm(Random r, List<Node> nodes, double x, double y, double z, double yaw, double pitch,
                             int length, double radius, double vertical, double wander) {
        double yawDrift = 0, pitchDrift = 0;
        for (int i = 0; i < length; i++) {
            double t = (double) i / length;
            double rad = radius * (.75 + .5 * Math.sin(Math.PI * t));
            nodes.add(new Node(x, y, z, rad, rad * vertical, Integer.MIN_VALUE, false));
            x += Math.cos(yaw) * Math.cos(pitch);
            z += Math.sin(yaw) * Math.cos(pitch);
            y += Math.sin(pitch);
            if (y < MIN_Y + rad * vertical + 2 || y > MAX_Y - rad * vertical - 2) pitch = -pitch * .5;
            pitch *= .7;
            pitch += pitchDrift * .1;
            yaw += yawDrift * .1;
            pitchDrift = pitchDrift * .9 + r.nextGaussian() * wander * 2;
            yawDrift = yawDrift * .75 + r.nextGaussian() * wander * 4;
        }
    }

    private static double clampY(double y, double half) {
        return Math.max(MIN_Y + half + 2, Math.min(MAX_Y - half - 2, y));
    }

    // ------------------------------------------------------------------ build

    private static final int FLOOR = 1, WALL = 2, CEILING = 3, DEEP = 4;

    private static void build(World world, Cave cave, int chunkX, int chunkZ, int[] terrain) {
        int x0 = chunkX * 16, z0 = chunkZ * 16;
        List<Node> near = new ArrayList<Node>();
        for (Node n : cave.nodes)
            if (n.x + n.rh * 1.4 + 2 >= x0 && n.x - n.rh * 1.4 - 2 <= x0 + 15
                    && n.z + n.rh * 1.4 + 2 >= z0 && n.z - n.rh * 1.4 - 2 <= z0 + 15) near.add(n);
        if (near.isEmpty()) return;
        int bedrock = id(Blocks.bedrock);
        boolean pillars = cave.kind == Kind.GROTTO || cave.kind == Kind.OASIS || cave.kind == Kind.TEMPLE;
        boolean[] inside = new boolean[terrain.length];
        boolean[] shell = new boolean[terrain.length];
        boolean[] taintColumn = new boolean[256];
        if (cave.kind == Kind.HIVE) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BiomeGenBase biome = world.getBiomeGenForCoords(x0 + x, z0 + z);
            taintColumn[z * 16 + x] = biome != null && biome.getClass().getSimpleName().equals("BiomeGenTaint");
        }
        // Carve.
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int wx = x0 + x, wz = z0 + z;
            // Natural stone columns standing in the halls.
            boolean column = pillars && DeepWorldGenerator.noise(cave.seed ^ 0x9111A5L, wx / 4.5, 0, wz / 4.5) > .8;
            for (int y = MIN_Y - 2; y <= MAX_Y + 2; y++) {
                int i = index(x, y, z);
                if (terrain[i] == bedrock) continue;
                double in = 9, all = 9;
                boolean inRoom = false;
                for (Node n : near) {
                    double dx = (wx + .5 - n.x) / n.rh, dy = (y + .5 - n.y) / n.rv, dz = (wz + .5 - n.z) / n.rh;
                    double d = dx * dx + dy * dy + dz * dz;
                    if (d < all) all = d;
                    if (y > n.floor && d < in) { in = d; inRoom = n.room; }
                }
                if (all >= 2.2) continue;
                double wobble = (DeepWorldGenerator.noise(cave.seed, wx / 7D, y / 5D, wz / 7D) - .5) * .45;
                if (Math.sqrt(in) + wobble < 1 && y >= MIN_Y && y <= MAX_Y && !(column && inRoom)) {
                    terrain[i] = 0;
                    inside[i] = true;
                } else if (Math.sqrt(all) + wobble < 1.35) shell[i] = true;
            }
        }
        // Style the rock around the system by exposure.
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int wx = x0 + x, wz = z0 + z;
            for (int y = MIN_Y - 2; y <= MAX_Y + 2; y++) {
                int i = index(x, y, z);
                if (!shell[i] || terrain[i] == 0 || terrain[i] == bedrock) continue;
                int exposure = exposure(terrain, x, y, z);
                long hash = mix(cave.seed, wx, y, wz);
                int state = surface(cave, wx, y, wz, exposure, hash, taintColumn[z * 16 + x]);
                if (state >= 0) terrain[i] = state;
            }
        }
        if (cave.kind == Kind.TEMPLE) ruins(cave, x0, z0, terrain);
        if (cave.kind == Kind.CATHEDRAL) bridge(cave, x0, z0, terrain, inside);
        if (cave.kind == Kind.LAKE) islandTree(cave, x0, z0, terrain);
        // Dress floors and ceilings.
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int wx = x0 + x, wz = z0 + z;
            for (int y = MIN_Y; y <= MAX_Y; y++) {
                int i = index(x, y, z);
                if (!inside[i] || terrain[i] != 0) continue;
                long hash = mix(cave.seed ^ 0xDEC0L, wx, y, wz);
                if (cave.kind == Kind.LAKE && wx == cave.x + 2 && wz == cave.z) continue; // chest spot by the tree
                if (cave.kind == Kind.LAKE && terrain[i - 256] == id(Blocks.water)) {
                    if ((hash & 1023) < 70) terrain[i] = id(Blocks.waterlily);
                } else if (solid(terrain, x, y - 1, z)) floor(cave, terrain, x, y, z, hash, taintColumn[z * 16 + x]);
                else if (solid(terrain, x, y + 1, z)) ceiling(cave, terrain, x, y, z, hash, taintColumn[z * 16 + x]);
            }
        }
    }

    /** FLOOR (air above), CEILING (air below), WALL (air beside) or DEEP (one block further in). */
    private static int exposure(int[] terrain, int x, int y, int z) {
        if (terrain[index(x, y + 1, z)] == 0) return FLOOR;
        if (terrain[index(x, y - 1, z)] == 0) return CEILING;
        if (x > 0 && terrain[index(x - 1, y, z)] == 0 || x < 15 && terrain[index(x + 1, y, z)] == 0
                || z > 0 && terrain[index(x, y, z - 1)] == 0 || z < 15 && terrain[index(x, y, z + 1)] == 0) return WALL;
        return DEEP;
    }

    /** Rock style by exposure, or -1 to keep the rock. */
    private static int surface(Cave cave, int wx, int y, int wz, int exposure, long hash, boolean taintColumn) {
        int roll = (int) (hash & 1023);
        double hx = wx + .5 - cave.x, hz = wz + .5 - cave.z;
        double horizontal = Math.sqrt(hx * hx + hz * hz);
        switch (cave.kind) {
            case GROTTO:
                if (exposure == FLOOR) return y == cave.floorY && horizontal < cave.rh * .25 ? id(Blocks.water) : id(Blocks.mycelium);
                if (exposure == DEEP) return roll < 500 ? id(Blocks.dirt) : -1;
                if (exposure == CEILING) return roll < 450 ? id(Blocks.dirt) : id(Blocks.brown_mushroom_block, 14);
                return roll < 300 ? id(roll < 110 ? Blocks.red_mushroom_block : Blocks.brown_mushroom_block, 14)
                        : roll < 650 ? id(Blocks.dirt) : -1;
            case LAKE: {
                double lake = cave.rh * .5;
                boolean water = horizontal < lake && !island(cave, wx, wz, horizontal, lake);
                if (exposure == FLOOR) {
                    if (y == cave.floorY && water) return id(Blocks.water);
                    return roll < 820 ? id(Blocks.grass) : id(CaveBlocks.mossBlock);
                }
                if (exposure == DEEP) {
                    // Lake bed: shallow rim, two-deep middle, clay and sand below.
                    if (water && y == cave.floorY - 1) return horizontal < lake - 2 ? id(Blocks.water) : id(Blocks.clay);
                    if (water && y == cave.floorY - 2) return horizontal < lake - 5 ? id(Blocks.water) : id(Blocks.clay);
                    if (water && y == cave.floorY - 3) return roll < 600 ? id(Blocks.sand) : id(Blocks.clay);
                    return y >= cave.floorY - 2 ? id(Blocks.dirt) : -1;
                }
                // Scattered glowstone "stars" in the low vault.
                if (exposure == CEILING) return roll < 22 ? id(Blocks.glowstone) : roll < 300 ? id(CaveBlocks.mossBlock) : -1;
                return roll < 260 ? id(CaveBlocks.mossBlock) : roll < 380 ? id(Blocks.mossy_cobblestone) : -1;
            }
            case HIVE:
                if (!taintColumn) return exposure != DEEP && roll < 400 ? id(CaveBlocks.cobbledDeepslate) : -1;
                // Tainted soil and crust in patches; rock left between so fibres can cling.
                if (exposure == FLOOR) return roll < 340 ? id(BiomeCaves.taint, 1) : roll < 430 ? id(BiomeCaves.taint, 0) : -1;
                if (exposure == DEEP) return -1;
                return roll < 220 ? id(BiomeCaves.taint, 1) : -1;
            case TEMPLE:
                if (exposure == FLOOR) return roll < 600 ? id(CaveBlocks.mossBlock) : id(Blocks.dirt, 2);
                if (exposure == DEEP) return roll < 500 ? id(Blocks.dirt) : -1;
                return roll < 420 ? id(Blocks.mossy_cobblestone) : roll < 850 ? id(CaveBlocks.mossBlock) : -1;
            case CATHEDRAL:
                if (exposure == FLOOR) return BiomeCaves.powderSnow != null && roll < 18 ? id(BiomeCaves.powderSnow) : id(Blocks.snow);
                return Math.floorMod(y + (int) (horizontal / 3), 9) == 0 ? id(CaveBlocks.calcite) : id(Blocks.packed_ice);
            default: { // OASIS
                double pool = cave.rh * .3;
                if (exposure == FLOOR) {
                    if (y == cave.floorY && horizontal < pool) return id(Blocks.water);
                    return y == cave.floorY && horizontal < pool + 3.5 ? id(Blocks.grass) : id(Blocks.sand);
                }
                if (exposure == DEEP) return y == cave.floorY - 1 && horizontal < pool - 2 ? id(Blocks.water) : id(Blocks.sandstone);
                // A glowing "window" in the vault right above the pool.
                if (exposure == CEILING && horizontal < 3.5) return id(Blocks.glowstone);
                return id(Blocks.sandstone, roll < 200 ? 2 : 0);
            }
        }
    }

    // ------------------------------------------------------------------ built pieces

    /**
     * Overgrown temple ruins on the main hall floor: broken walls with gaps, pillars of uneven
     * height, a fallen column, cracked and mossy floor tiles, an altar for the loot chest and
     * shallow puddles where the floor dips.
     */
    private static void ruins(Cave cave, int x0, int z0, int[] terrain) {
        int fy = cave.floorY;
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            int wx = cave.x + dx, wz = cave.z + dz, x = wx - x0, z = wz - z0;
            if (x < 0 || x > 15 || z < 0 || z > 15) continue;
            long hash = mix(cave.seed ^ 0x7E3B1EL, wx, fy, wz);
            int floorIndex = index(x, fy, z);
            boolean onFloor = terrain[floorIndex] != 0 && terrain[index(x, fy + 1, z)] == 0;
            if (!onFloor) continue;
            if (Math.abs(dx) <= 6 && Math.abs(dz) <= 6 && hash % 10 < 7) terrain[floorIndex] = brick(hash >>> 4);
            boolean wall = Math.abs(dx) == 6 || Math.abs(dz) == 6;
            boolean pillar = (Math.abs(dx) == 3 || dx == 0) && (Math.abs(dz) == 3 || dz == 0) && !(dx == 0 && dz == 0);
            int height = 0;
            if (wall && Math.abs(dx) <= 6 && Math.abs(dz) <= 6) {
                // Broken wall: runs of 1..4 high with gaps, lower towards a few collapsed stretches.
                double n = DeepWorldGenerator.noise(cave.seed ^ 0x3A11L, wx / 3D, 0, wz / 3D);
                height = n < .35 ? 0 : (int) ((n - .35) * 7);
            } else if (pillar && (Math.abs(dx) == 3 && Math.abs(dz) == 3 || hash % 3 == 0)) height = 2 + (int) ((hash >>> 8) % 5);
            else if (dx == 0 && dz == 0) {
                terrain[index(x, fy + 1, z)] = id(Blocks.stonebrick, 3); // altar under the chest
                continue;
            }
            for (int h = 1; h <= height && fy + h <= MAX_Y; h++) {
                int at = index(x, fy + h, z);
                if (terrain[at] != 0) break;
                terrain[at] = pillar && h == 3 ? id(Blocks.stonebrick, 3) : brick(mix(hash, h, 0, 0));
            }
        }
        // A fallen column lying across the floor.
        Random r = new Random(cave.seed ^ 0xFA11L);
        boolean alongX = r.nextBoolean();
        int sx = cave.x + r.nextInt(7) - 3 + (alongX ? 0 : 4), sz = cave.z + r.nextInt(7) - 3 + (alongX ? 4 : 0);
        for (int n = 0; n < 4; n++) {
            int wx = alongX ? sx + n : sx, wz = alongX ? sz : sz + n, x = wx - x0, z = wz - z0;
            if (x < 0 || x > 15 || z < 0 || z > 15) continue;
            int at = index(x, fy + 1, z);
            if (terrain[at] == 0 && terrain[index(x, fy, z)] != 0) terrain[at] = id(Blocks.stonebrick, n == 1 ? 3 : 0);
        }
        // Puddles in the floor outside the ruins: water only where all four sides are solid.
        int water = id(Blocks.water);
        for (int z = 1; z < 15; z++) for (int x = 1; x < 15; x++) {
            int wx = x0 + x, wz = z0 + z;
            if (Math.abs(wx - cave.x) <= 7 && Math.abs(wz - cave.z) <= 7) continue;
            if (DeepWorldGenerator.noise(cave.seed ^ 0xB0D1L, wx / 5D, 0, wz / 5D) < .64) continue;
            int at = index(x, fy, z);
            if (terrain[at] == 0 || terrain[at] == water || terrain[index(x, fy + 1, z)] != 0 || terrain[index(x, fy - 1, z)] == 0) continue;
            if (terrain[index(x - 1, fy, z)] == 0 || terrain[index(x + 1, fy, z)] == 0
                    || terrain[index(x, fy, z - 1)] == 0 || terrain[index(x, fy, z + 1)] == 0) continue;
            terrain[at] = water;
        }
    }

    private static int brick(long hash) {
        int v = (int) Math.floorMod(hash, 10L);
        return id(Blocks.stonebrick, v < 4 ? 1 : v < 6 ? 2 : 0); // mossy, cracked, plain
    }

    /** Land inside the lake: the central island for the tree and a few noise islets. */
    private static boolean island(Cave cave, int wx, int wz, double horizontal, double lake) {
        if (horizontal < 4) return true;
        return horizontal < lake - 2.5 && DeepWorldGenerator.noise(cave.seed ^ 0x15A1DL, wx / 5D, 0, wz / 5D) > .66;
    }

    private static Block magicalLog, magicalLeaves;
    private static boolean magicalLookedUp;

    /**
     * Tree on the central island: a Thaumcraft silverwood when available, else an oak, with a
     * rounded canopy of non-decaying leaves that stops short of the vault.
     */
    private static void islandTree(Cave cave, int x0, int z0, int[] terrain) {
        if (!magicalLookedUp) {
            magicalLookedUp = true;
            if (cpw.mods.fml.common.Loader.isModLoaded("Thaumcraft")) {
                magicalLog = cpw.mods.fml.common.registry.GameRegistry.findBlock("Thaumcraft", "blockMagicalLog");
                magicalLeaves = cpw.mods.fml.common.registry.GameRegistry.findBlock("Thaumcraft", "blockMagicalLeaves");
                if (magicalLog == null || magicalLeaves == null) magicalLog = magicalLeaves = null;
            }
        }
        int log = magicalLog != null ? id(magicalLog, 1) : id(Blocks.log, 0);
        int leaves = magicalLeaves != null ? id(magicalLeaves, 1 | 4) : id(Blocks.leaves, 0 | 4);
        int base = cave.floorY + 1, height = 5 + (int) (cave.seed >>> 20 & 1), top = base + height;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int x = cave.x + dx - x0, z = cave.z + dz - z0;
            if (x < 0 || x > 15 || z < 0 || z > 15) continue;
            if (dx == 0 && dz == 0) {
                if (terrain[index(x, cave.floorY, z)] == 0) return; // island missing, no tree
                for (int y = base; y < top && y <= MAX_Y; y++) terrain[index(x, y, z)] = log;
            }
            for (int y = top - 3; y <= top + 1 && y <= MAX_Y; y++) {
                double ry = (y - (top - 1)) / 2.2, d = (dx * dx + dz * dz) / 9.5 + ry * ry;
                long hash = mix(cave.seed ^ 0x1EAFL, dx, y, dz);
                if (d > 1 || d > .75 && (hash & 3) == 0) continue;
                int at = index(x, y, z);
                if (terrain[at] == 0 && terrain[index(x, y + 1, z)] == 0) terrain[at] = leaves;
            }
        }
    }

    /** Bridge of packed ice bricks across the cathedral vault at mid height. */
    private static void bridge(Cave cave, int x0, int z0, int[] terrain, boolean[] inside) {
        int state = id(CaveBlocks.packedIceBricks != null ? CaveBlocks.packedIceBricks : Blocks.packed_ice);
        boolean alongX = (cave.seed & 1) == 0;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            double across = alongX ? z0 + z + .5 - cave.z : x0 + x + .5 - cave.x;
            if (Math.abs(across) > 1.5) continue;
            int i = index(x, cave.y, z);
            if (inside[i] && terrain[i] == 0) terrain[i] = state;
        }
    }

    // ------------------------------------------------------------------ dressing

    private static void floor(Cave cave, int[] terrain, int x, int y, int z, long hash, boolean taintColumn) {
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
            case LAKE:
                if (ground != Blocks.grass) return;
                if (roll < 230) terrain[i] = id(Blocks.tallgrass, 1);
                else if (roll < 290) terrain[i] = id(Blocks.red_flower, roll < 260 ? 1 : 2); // blue orchid, allium
                else if (roll < 320 && BiomeCaves.tcPlant != null) terrain[i] = id(BiomeCaves.tcPlant, 2); // shimmerleaf
                else if (roll < 340 && BiomeCaves.tcPlant != null) terrain[i] = id(BiomeCaves.tcPlant, 5); // vishroom
                else if (roll < 360) terrain[i] = id(Blocks.tallgrass, 2);
                return;
            case HIVE:
                if (!taintColumn || ground == BiomeCaves.taint) return;
                if (roll < 260) terrain[i] = id(BiomeCaves.taintFibres, 1);
                else if (roll < 340) terrain[i] = id(BiomeCaves.taintFibres, 2);
                else if (roll < 370) terrain[i] = id(BiomeCaves.taintFibres, 3); // spore stalks in the hive
                else if (roll < 470) terrain[i] = id(BiomeCaves.taintFibres, 0);
                return;
            case TEMPLE:
                if (ground == CaveBlocks.mossBlock || ground == Blocks.dirt) {
                    if (roll < 200) terrain[i] = id(Blocks.tallgrass, 2);
                    else if (roll < 260) terrain[i] = id(Blocks.tallgrass, 1);
                    else if (roll < 266) terrain[i] = id(Blocks.melon_block);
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
            case LAKE:
                if (roll < 90) terrain[i] = id(CaveBlocks.glowLichen);
                else if (roll < 140) terrain[i] = id(CaveBlocks.hangingRoots);
                else if (roll < 165) terrain[i] = id(CaveBlocks.caveVines, 1);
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
            case OASIS:
                if (roll < 40 && BiomeCaves.vineSide(terrain, x, y, z, hash) != 0) BiomeCaves.vineCurtain(terrain, x, y, z, hash);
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

    // ------------------------------------------------------------------ chests and locate

    /**
     * Loot chests of rare caves whose chest spot lies in this chunk's populate window
     * (x/z + 8..23): temple altar, oasis shore, cathedral bridge, lake island.
     */
    public static void placeChests(World world, int chunkX, int chunkZ) {
        long seed = world.getSeed();
        int minX = chunkX * 16 + 8, minZ = chunkZ * 16 + 8;
        int minGX = Math.floorDiv(minX - REACH, CELL), maxGX = Math.floorDiv(minX + 15 + REACH, CELL);
        int minGZ = Math.floorDiv(minZ - REACH, CELL), maxGZ = Math.floorDiv(minZ + 15 + REACH, CELL);
        for (int gx = minGX; gx <= maxGX; gx++) for (int gz = minGZ; gz <= maxGZ; gz++) {
            Cave cave = cave(world, seed, gx, gz);
            if (cave == null) continue;
            int x = cave.x, y, z = cave.z;
            String loot;
            switch (cave.kind) {
                case TEMPLE: y = cave.floorY + 2; loot = net.minecraftforge.common.ChestGenHooks.PYRAMID_JUNGLE_CHEST; break;
                case OASIS: x += (int) (cave.rh * .3) + 2; y = cave.floorY + 1; loot = net.minecraftforge.common.ChestGenHooks.PYRAMID_DESERT_CHEST; break;
                case CATHEDRAL: y = cave.y + 1; loot = net.minecraftforge.common.ChestGenHooks.DUNGEON_CHEST; break;
                case LAKE: x += 2; y = cave.floorY + 1; loot = net.minecraftforge.common.ChestGenHooks.STRONGHOLD_CROSSING; break;
                default: continue;
            }
            if (x < minX || x > minX + 15 || z < minZ || z > minZ + 15) continue;
            CaveStructures.lootChest(world, x, y, z, loot, cave.seed,cave.kind.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** Names accepted by /caveabyss locate. */
    public static final String[] KINDS = {"grotto", "lake", "hive", "temple", "cathedral", "oasis"};

    /**
     * Nearest rare cave of a kind, searching grid cells in growing rings around a position.
     * Returns {x, y, z} of the system centre (on the main floor where there is one) or null.
     */
    public static int[] locate(World world, String name, int fromX, int fromZ, int maxRings) {
        Kind wanted;
        try { wanted = Kind.valueOf(name.toUpperCase(java.util.Locale.ROOT)); } catch (IllegalArgumentException e) { return null; }
        long seed = world.getSeed();
        int cgx = Math.floorDiv(fromX, CELL), cgz = Math.floorDiv(fromZ, CELL);
        int[] best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int ring = 0; ring <= maxRings; ring++) {
            for (int gx = cgx - ring; gx <= cgx + ring; gx++) for (int gz = cgz - ring; gz <= cgz + ring; gz++) {
                if (Math.max(Math.abs(gx - cgx), Math.abs(gz - cgz)) != ring) continue;
                Cave cave = cave(world, seed, gx, gz);
                if (cave == null || cave.kind != wanted) continue;
                double dx = cave.x - fromX, dz = cave.z - fromZ, distance = dx * dx + dz * dz;
                int y = cave.floorY == Integer.MIN_VALUE ? cave.y : cave.floorY + 1;
                if (distance < bestDistance) { bestDistance = distance; best = new int[]{cave.x, y, cave.z}; }
            }
            // A closer cave can still sit one ring further out; stop once that ring is checked.
            if (best != null && Math.sqrt(bestDistance) < (ring - 1) * CELL) break;
        }
        return best;
    }
}
