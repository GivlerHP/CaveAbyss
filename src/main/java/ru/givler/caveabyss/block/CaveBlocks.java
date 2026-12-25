package ru.givler.caveabyss.block;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.common.Loader;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraftforge.oredict.OreDictionary;

public final class CaveBlocks {
    public static Block deepslate, reinforcedDeepslate;
    public static Block polishedCalcite, polishedCalciteBricks;
    public static Block cobbledDeepslate;
    public static Block polishedDeepslate;
    public static Block deepslateBricks;
    public static Block crackedDeepslateBricks;
    public static Block deepslateTiles;
    public static Block crackedDeepslateTiles;
    public static Block chiseledDeepslate;
    public static Block coalOre;
    public static Block ironOre;
    public static Block goldOre;
    public static Block redstoneOre;
    public static Block lapisOre;
    public static Block diamondOre;
    public static Block emeraldOre;
    public static Block smoothBasalt, calcite, amethystBlock, buddingAmethyst;
    public static Block[] amethystBuds = new Block[4];
    public static Block magma, seagrass, tallSeagrass, kelp;
    public static Block dripstoneBlock, pointedDripstone;
    public static Block[] aquamarineBuds = new Block[4];
    public static Item amethystShard, abyssalPearl;
    public static Block pearlVein;
    public static Block mossBlock, mossCarpet, paleMossBlock, paleMossCarpet, paleHangingMoss;
    public static Block caveVines, sporeBlossom, glowLichen, hangingRoots, rootedDirt, mud;
    public static Block bigDripleaf, smallDripleaf, dryGrass;
    public static Item glowBerries;
    public static Block brittleIce, icicle, iceCrystal, packedIceBricks, chiseledPackedIce, snowBricks;

    private static final java.util.List<BlockBase> BUILDING_BLOCKS = new java.util.ArrayList<>();

    private static Block building(BlockBase block) {
        BUILDING_BLOCKS.add(block);
        return register(block);
    }

    private CaveBlocks() { }

    public static void register() {
        deepslate = building(new BlockDeepslate());
        cobbledDeepslate = decorative("cobbled_deepslate");
        polishedDeepslate = decorative("polished_deepslate");
        deepslateBricks = decorative("deepslate_bricks");
        crackedDeepslateBricks = decorative("cracked_deepslate_bricks");
        deepslateTiles = decorative("deepslate_tiles");
        crackedDeepslateTiles = decorative("cracked_deepslate_tiles");
        chiseledDeepslate = decorative("chiseled_deepslate");
        OreDictionary.registerOre("stone", deepslate);
        OreDictionary.registerOre("cobblestone", cobbledDeepslate);
        coalOre = ore("deepslate_coal_ore", Blocks.coal_ore, 0);
        ironOre = ore("deepslate_iron_ore", Blocks.iron_ore, 1);
        goldOre = ore("deepslate_gold_ore", Blocks.gold_ore, 2);
        redstoneOre = ore("deepslate_redstone_ore", Blocks.redstone_ore, 2);
        lapisOre = ore("deepslate_lapis_ore", Blocks.lapis_ore, 1);
        diamondOre = ore("deepslate_diamond_ore", Blocks.diamond_ore, 2);
        emeraldOre = ore("deepslate_emerald_ore", Blocks.emerald_ore, 2);
        // No dedicated basalt sprite was supplied; reuse the existing dark
        // deepslate texture while keeping basalt a separate block.
        smoothBasalt = decorative("smooth_basalt", "deepslate");
        calcite = decorative("calcite");
        polishedCalcite = calciteVariant("polished_calcite", calcite);
        polishedCalciteBricks = calciteVariant("polished_calcite_bricks", polishedCalcite);
        reinforcedDeepslate = register(new BlockReinforcedDeepslate());
        dripstoneBlock = decorative("dripstone_block");
        pointedDripstone = register(new BlockPointedDripstone(), "pointed_dripstone");
        GameRegistry.addRecipe(new net.minecraft.item.ItemStack(dripstoneBlock),
                "XX", "XX", 'X', pointedDripstone);
        amethystBlock = decorative("amethyst_block");
        buddingAmethyst = register(new BlockBuddingAmethyst());
        String[] stages = {"small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster"};
        for (int i = 0; i < stages.length; i++)
            amethystBuds[i] = register(new BlockAmethystBud(stages[i], i));
        amethystShard = new Item().setCreativeTab(CaveCreativeTab.INSTANCE).setUnlocalizedName("amethyst_shard")
                .setTextureName("caveabyss:amethyst_shard");
        GameRegistry.registerItem(amethystShard, "amethyst_shard");
        magma = register(new BlockMagma());
        registerModernPlants();
        seagrass = new BlockSeagrass(false);
        tallSeagrass = new BlockSeagrass(true);
        GameRegistry.registerBlock(seagrass, ItemBlockSeagrass.class, "seagrass");
        GameRegistry.registerBlock(tallSeagrass, ItemBlockSeagrass.class, "tall_seagrass");
        kelp = register(new BlockKelp());
        if (cpw.mods.fml.common.Loader.isModLoaded("minefantasy2")) {
            String[] aquamarineStages = {"small_aquamarine_bud", "medium_aquamarine_bud",
                    "large_aquamarine_bud", "aquamarine_cluster"};
            for (int i = 0; i < aquamarineStages.length; i++)
                aquamarineBuds[i] = register(new BlockAmethystBud(aquamarineStages[i], i, true));
        }
        abyssalPearl = new ru.givler.caveabyss.item.ItemAbyssalPearl();
        GameRegistry.registerItem(abyssalPearl, "abyssal_pearl");
        pearlVein = register(new BlockBase(Material.rock, "pearl_vein") {
            @Override public Item getItemDropped(int meta, java.util.Random r, int fortune) {
                return abyssalPearl;
            }
            @Override protected boolean canSilkHarvest() { return false; }
        });
        pearlVein.setHardness(3F).setResistance(6F).setLightLevel(7F / 15F);
        pearlVein.setHarvestLevel("pickaxe", 2);

        for (BlockBase source : BUILDING_BLOCKS) {
            BlockBasicStairs stairs = BlockBasicStairs.register(source);
            BlockBasicSlab slab = BlockBasicSlab.registerPair(source);
            boolean hasWall = source != chiseledDeepslate && source != chiseledPackedIce && source != amethystBlock;
            BlockBasicWall wall = hasWall ? BlockBasicWall.register(source) : null;
            CaveCreativeTab.INSTANCE.addFamily(source, stairs, slab, wall);
        }
    }

    /** Blocks ported from modern lush, dripstone and pale garden content (26.3 behaviour). */
    private static void registerModernPlants() {
        mossBlock = register(new BlockMoss(false));
        mossCarpet = register(new BlockMossCarpet(false));
        paleMossBlock = register(new BlockMoss(true));
        paleMossCarpet = register(new BlockMossCarpet(true));
        paleHangingMoss = register(new BlockHangingPlant("pale_hanging_moss", true));
        hangingRoots = register(new BlockHangingPlant("hanging_roots", false));
        rootedDirt = register(new BlockSoil(false));
        mud = register(new BlockSoil(true));
        caveVines = register(new BlockCaveVines());
        sporeBlossom = register(new BlockSporeBlossom());
        glowLichen = register(new BlockGlowLichen());
        bigDripleaf = register(new BlockDripleaf(true));
        smallDripleaf = register(new BlockDripleaf(false));
        dryGrass = new BlockDryGrass();
        GameRegistry.registerBlock(dryGrass, ItemBlockMeta.class, "dry_grass");
        glowBerries = new ItemGlowBerries("glow_berries", caveVines).setCreativeTab(CaveCreativeTab.INSTANCE);
        GameRegistry.registerItem(glowBerries, "glow_berries");
        // Plants placed by their items are not obtainable as blocks in survival.
        caveVines.setCreativeTab(null);
        GameRegistry.addShapedRecipe(new net.minecraft.item.ItemStack(mossCarpet, 3), "MM", 'M', mossBlock);
        GameRegistry.addShapedRecipe(new net.minecraft.item.ItemStack(paleMossCarpet, 3), "MM", 'M', paleMossBlock);
        GameRegistry.addShapelessRecipe(new net.minecraft.item.ItemStack(Blocks.mossy_cobblestone),
                Blocks.cobblestone, mossBlock);
        GameRegistry.addShapelessRecipe(new net.minecraft.item.ItemStack(Blocks.stonebrick, 1, 1),
                new net.minecraft.item.ItemStack(Blocks.stonebrick, 1, 0), mossBlock);
        registerIce();
    }

    /** 26.4 ice cave content. */
    private static void registerIce() {
        brittleIce = register(new BlockBrittleIce(), "brittle_ice");
        icicle = register(new BlockIcicle(), "icicle");
        iceCrystal = register(new BlockIceCrystal());
        packedIceBricks = iceDecor("packed_ice_bricks", Material.packedIce, 0.98F, 0.5F);
        chiseledPackedIce = iceDecor("chiseled_packed_ice", Material.packedIce, 0.98F, 0.5F);
        snowBricks = iceDecor("snow_bricks", Material.craftedSnow, 0.6F, 0.4F);
        GameRegistry.addShapedRecipe(new net.minecraft.item.ItemStack(packedIceBricks, 4), "##", "##", '#', Blocks.packed_ice);
        GameRegistry.addShapedRecipe(new net.minecraft.item.ItemStack(snowBricks, 4), "##", "##", '#', Blocks.snow);
        GameRegistry.addShapedRecipe(new net.minecraft.item.ItemStack(chiseledPackedIce, 2), "#", "#", '#', packedIceBricks);
    }

    private static Block iceDecor(String name, Material material, float slipperiness, float hardness) {
        BlockBase block = new BlockBase(material, name);
        block.setHardness(hardness).setStepSound(material == Material.craftedSnow ? Block.soundTypeSnow : Block.soundTypeGlass);
        block.slipperiness = slipperiness;
        block.setHarvestLevel(material == Material.craftedSnow ? "shovel" : "pickaxe", 0);
        return building(block);
    }

    private static Block ore(String name, Block vanilla, int level) {
        Block block = register(new BlockDeepslateOre(name, vanilla, level), name);
        String material = name.substring("deepslate_".length(), name.length() - "_ore".length());
        OreDictionary.registerOre("ore" + Character.toUpperCase(material.charAt(0))
                + material.substring(1), block);
        return block;
    }

    private static Block calciteVariant(String name, Block input) {
        BlockBase block = new BlockBase(Material.rock, name);
        block.setHardness(0.75F).setResistance(1.25F).setStepSound(Block.soundTypeStone);
        block.setHarvestLevel("pickaxe", 0);
        building(block);
        GameRegistry.addShapedRecipe(new net.minecraft.item.ItemStack(block, 4), "##", "##", '#', input);
        return block;
    }

    private static Block decorative(String name) {
        return decorative(name, name);
    }

    private static Block decorative(String name, String texture) {
        BlockBase block = new BlockBase(Material.rock, name, texture);
        block.setHardness(3.5F).setResistance(6.0F).setStepSound(Block.soundTypeStone);
        block.setHarvestLevel("pickaxe", Loader.isModLoaded("minefantasy2")
                && name.contains("deepslate") ? 5 : 0);
        return building(block);
    }

    private static Block register(BlockBase block) {
        return register(block, block.name);
    }

    private static Block register(Block block, String name) {
        GameRegistry.registerBlock(block, name);
        return block;
    }
}
