package ru.givler.caveabyss.block;

import cpw.mods.fml.common.DummyModContainer;
import cpw.mods.fml.common.LoadController;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.ModMetadata;
import cpw.mods.fml.common.registry.GameRegistry;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import ru.givler.mbo.integration.caveabyss.CaveBuildingBlocks;
import ru.givler.mbo.registry.BlockRegistry;
import ru.givler.mbo.recipes.registry.StonecutterRecipeRegistry;
import ru.givler.mbo.recipes.stonecutter.StonecutterRecipe;
import ru.givler.mbo.recipes.stonecutter.StonecutterRecipes;
import sun.misc.Unsafe;

public final class BuildingSmoke {
    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static ModContainer mod(String id) {
        ModMetadata info = new ModMetadata();
        info.modId = info.name = id;
        return new DummyModContainer(info);
    }

    private static void checkRecipe(Block block, int count) {
        for (Object entry : CraftingManager.getInstance().getRecipeList()) {
            ItemStack output = ((IRecipe) entry).getRecipeOutput();
            if (output != null && output.getItem() == Item.getItemFromBlock(block) && output.stackSize == count) return;
        }
        throw new AssertionError(block.getUnlocalizedName());
    }

    private static void checkNaturalBlocks(Unsafe unsafe) throws Exception {
        if (GameRegistry.findBlock("caveabyss", "dry_grass") != CaveBlocks.dryGrass
                || GameRegistry.findBlock("caveabyss", "ice_crystal") != CaveBlocks.iceCrystal
                || GameRegistry.findBlock("caveabyss", "pale_moss_carpet") != CaveBlocks.paleMossCarpet
                || CaveBlocks.pearlVein.getItemDropped(0, new Random(), 0) != CaveBlocks.abyssalPearl)
            throw new AssertionError("Registry or pearl drop");
        DripstoneSmoke.TestWorld world = (DripstoneSmoke.TestWorld) unsafe.allocateInstance(DripstoneSmoke.TestWorld.class);
        world.blocks = new HashMap<>();
        world.metadata = new HashMap<>();
        BlockBasicWall stone = (BlockBasicWall) GameRegistry.findBlock("caveabyss", "deepslate_wall");
        BlockBasicWall ice = (BlockBasicWall) GameRegistry.findBlock("caveabyss", "packed_ice_bricks_wall");
        world.put(1, stone, 0);
        world.put(2, ice, 0);
        if (!stone.canConnectWallTo(world, 0, 2, 0) || !ice.canConnectWallTo(world, 0, 1, 0)
                || stone.canConnectWallTo(world, 0, 3, 0) || stone.damageDropped(1) != 0)
            throw new AssertionError("Wall connections or drops");
        world.blocks.clear();
        world.metadata.clear();
        Random grow = new Random() {
            @Override public int nextInt(int bound) { return 0; }
        };
        for (Block plant : new Block[] {CaveBlocks.kelp, CaveBlocks.seagrass, CaveBlocks.tallSeagrass}) {
            world.put(1, plant, 8);
            if (plant.getCollisionBoundingBoxFromPool(world, 0, 1, 0) != null
                    || !plant.canRenderInPass(0) || !plant.canRenderInPass(1)
                    || !plant.removedByPlayer(world, null, 0, 1, 0, true)
                    || world.getBlock(0, 1, 0) != net.minecraft.init.Blocks.water)
                throw new AssertionError(plant.getUnlocalizedName());
        }
        world.put(0, CaveBlocks.kelp, 8);
        CaveBlocks.kelp.updateTick(world, 0, 0, 0, grow);
        if (world.getBlock(0, 1, 0) != CaveBlocks.kelp || world.getBlockMetadata(0, 1, 0) != 8
                || CaveBlocks.tallSeagrass.quantityDropped(9, 0, grow) != 0
                || CaveBlocks.tallSeagrass.quantityDropped(8, 0, grow) != 1
                || CaveBlocks.seagrass.damageDropped(10) != 2)
            throw new AssertionError("Kelp growth or seagrass drops");
        for (Block spike : new Block[] {CaveBlocks.icicle, CaveBlocks.pointedDripstone}) {
            net.minecraft.util.AxisAlignedBB box = spike.getCollisionBoundingBoxFromPool(world, 0, 0, 0);
            if (box.minX != .3125 || box.maxX != .6875 || box.minZ != .3125 || box.maxZ != .6875
                    || box.minY != 0 || box.maxY != 1 || !spike.getTickRandomly())
                throw new AssertionError(spike.getUnlocalizedName());
        }
        System.out.println("Natural blocks: registry, drops, water, growth and collisions OK");
    }

    private static void checkCut(Block input, Block output, int count) {
        int matches = 0;
        for (StonecutterRecipe recipe : StonecutterRecipes.getRecipes(new ItemStack(input))) {
            ItemStack result = recipe.getOutput();
            if (!result.isItemEqual(new ItemStack(output))) continue;
            if (result.stackSize != count) throw new AssertionError("Wrong yield: " + output.getUnlocalizedName());
            matches++;
        }
        if (matches != 1) throw new AssertionError("Stonecutter recipes for " + output.getUnlocalizedName() + ": " + matches);
    }

    private static void checkCalciteAndDeepslate() {
        Block reinforced = CaveBlocks.reinforcedDeepslate;
        if (reinforced.getBlockHardness(null, 0, 0, 0) != 55F || reinforced.getMobilityFlag() != 2
                || reinforced.getExplosionResistance(null) != 1200F
                || reinforced.quantityDropped(new Random()) != 0
                || reinforced.canSilkHarvest(null, null, 0, 0, 0, 0)
                || GameRegistry.findBlock("caveabyss", "reinforced_deepslate_slab") != null)
            throw new AssertionError("Reinforced deepslate properties");
        net.minecraft.client.renderer.texture.IIconRegister atlas =
                path -> new net.minecraft.client.renderer.texture.TextureAtlasSprite(path) {};
        reinforced.registerBlockIcons(atlas);
        for (int side = 0; side < 6; side++) {
            String face = side == 0 ? "bottom" : side == 1 ? "top" : "side";
            if (!reinforced.getIcon(side, 0).getIconName().equals("caveabyss:reinforced_deepslate_" + face))
                throw new AssertionError(face);
        }
        checkRecipe(CaveBlocks.polishedCalcite, 4);
        checkRecipe(CaveBlocks.polishedCalciteBricks, 4);
        Block half = GameRegistry.findBlock("caveabyss", "polished_calcite_slab");
        Block full = GameRegistry.findBlock("caveabyss", "polished_calcite_slab_double");
        CaveBlocks.polishedCalcite.registerBlockIcons(atlas);
        half.registerBlockIcons(atlas);
        full.registerBlockIcons(atlas);
        if (!half.getIcon(2, 8).getIconName().equals("caveabyss:polished_calcite_slab_side")
                || !half.getIcon(1, 0).getIconName().equals("caveabyss:polished_calcite")
                || full.getIcon(2, 0) != half.getIcon(1, 0)) throw new AssertionError("Calcite slab icons");
    }

    private static void checkTab(boolean mbo) {
        CaveCreativeTab tab = CaveCreativeTab.INSTANCE;
        java.util.List<ItemStack> items = new java.util.ArrayList<>();
        tab.displayAllReleventItems(items);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ItemStack stack : items) {
            String key = Item.itemRegistry.getNameForObject(stack.getItem()) + ":" + stack.getItemDamage();
            if (stack.getItem().getCreativeTab() != tab || !seen.add(key) || key.contains("_slab_double"))
                throw new AssertionError("Wrong tab or duplicate: " + key);
        }
        if (!seen.contains("caveabyss:dry_grass:1") || !seen.contains("caveabyss:seagrass:2")
                || seen.contains("caveabyss:cave_vines:0") || tab.getTabIconItem() == null)
            throw new AssertionError("Creative tab variants");
        int width = mbo ? 6 : 3;
        int i = 0;
        for (int family = 0; family < 17; family++) {
            String name = GameRegistry.findUniqueIdentifierFor(items.get(i).getItem()).name;
            String suffix = "_caveabyss_" + name + "_0";
            String[] expected = { name, name + "_stairs", name + "_slab", "VerticalSlab" + suffix,
                    "QuarterColumn" + suffix, "QuarterCube" + suffix };
            for (int j = 0; j < width; j++) {
                if (items.get(i + j).getItem() != GameRegistry.findItem(j < 3 ? "caveabyss" : "mbo", expected[j]))
                    throw new AssertionError("Creative tab order: " + expected[j]);
            }
            i += width;
            Item wall = GameRegistry.findItem("caveabyss", name + "_wall");
            if (wall != null && items.get(i++).getItem() != wall) throw new AssertionError("Wall order: " + name);
        }
        if (i != 17 * width + 14) throw new AssertionError("Expected 14 walls");
        System.out.println("CaveAbyss tab: " + items.size() + " entries, MBO=" + mbo);
    }

    private static java.util.Properties russianNames() throws java.io.IOException {
        java.util.Properties names = new java.util.Properties();
        for (String mod : new String[] {"caveabyss", "mbo"}) {
            String path = "/assets/" + mod + "/lang/ru_RU.lang";
            try (java.io.InputStream stream = BuildingSmoke.class.getResourceAsStream(path)) {
                if (stream == null) throw new AssertionError(path);
                names.load(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        return names;
    }

    public static void main(String[] args) throws Exception {
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        Loader loader = (Loader) unsafe.allocateInstance(Loader.class);
        field(Loader.class, "instance").set(null, loader);
        Map<String, ModContainer> mods = new HashMap<>();
        field(Loader.class, "namedMods").set(loader, mods);
        field(cpw.mods.fml.relauncher.FMLRelaunchLog.class, "side").set(null, cpw.mods.fml.relauncher.Side.SERVER);
        Bootstrap.func_151354_b();
        LoadController controller = new LoadController(loader);
        field(Loader.class, "modController").set(loader, controller);
        Field active = field(LoadController.class, "activeContainer");
        if (!CaveBuildingBlocks.sources().isEmpty()) throw new AssertionError("Missing mod");
        mods.put("caveabyss", mod("caveabyss"));
        active.set(controller, mods.get("caveabyss"));
        CaveBlocks.register();
        checkNaturalBlocks(unsafe);
        checkCalciteAndDeepslate();
        checkTab(false);
        mods.put("mbo", mod("mbo"));
        active.set(controller, mods.get("mbo"));
        BlockRegistry.registerCaveAbyssShapes();
        BlockRegistry.orderCreativeTabs();
        checkTab(true);
        // Only the CaveAbyss blocks are initialized in this isolated registry.
        java.lang.reflect.Method cuts = StonecutterRecipeRegistry.class.getDeclaredMethod("registerCutShapes");
        cuts.setAccessible(true);
        cuts.invoke(null);
        if (BlockRegistry.getVerticalSlabs().size() != 17) throw new AssertionError("Family count");
        java.util.Properties names = russianNames();
        for (Block source : CaveBuildingBlocks.sources()) {
            String name = GameRegistry.findUniqueIdentifierFor(source).name;
            Block half = GameRegistry.findBlock("caveabyss", name + "_slab");
            Block full = GameRegistry.findBlock("caveabyss", name + "_slab_double");
            Block wall = GameRegistry.findBlock("caveabyss", name + "_wall");
            boolean omitted = name.startsWith("chiseled_") || name.equals("amethyst_block");
            if ((wall == null) != omitted) throw new AssertionError("Unexpected wall registration: " + name);
            if (wall != null) {
                checkRecipe(wall, 6);
                checkCut(source, wall, 1);
            }
            checkRecipe(half, 6);
            checkRecipe(GameRegistry.findBlock("caveabyss", name + "_stairs"), 4);
            Random random = new Random(1);
            if (((BlockBasicSlab) full).canSilkHarvest() || half.quantityDropped(random) != 1 || full.quantityDropped(random) != 2
                    || full.getItemDropped(0, random, 0) != Item.getItemFromBlock(half)
                    || half.damageDropped(8) != 0) throw new AssertionError(name);
            String suffix = "_caveabyss_" + name + "_0";
            Block vertical = GameRegistry.findBlock("mbo", "VerticalSlab" + suffix);
            Block column = GameRegistry.findBlock("mbo", "QuarterColumn" + suffix);
            Block cube = GameRegistry.findBlock("mbo", "QuarterCube" + suffix);
            checkCut(source, GameRegistry.findBlock("caveabyss", name + "_stairs"), 1);
            if (source == CaveBlocks.polishedCalcite || source == CaveBlocks.polishedCalciteBricks) {
                for (Block input : new Block[] {CaveBlocks.calcite, CaveBlocks.polishedCalcite}) {
                    if (input == source) continue;
                    checkCut(input, source, 1);
                    checkCut(input, GameRegistry.findBlock("caveabyss", name + "_stairs"), 1);
                    checkCut(input, wall, 1);
                    checkCut(input, half, 2);
                    checkCut(input, vertical, 2);
                    checkCut(input, column, 4);
                    checkCut(input, cube, 8);
                }
            }
            checkCut(source, half, 2);
            checkCut(source, vertical, 2);
            checkCut(source, column, 4);
            checkCut(source, cube, 8);
            checkCut(vertical, column, 2);
            checkCut(vertical, cube, 4);
            checkCut(column, cube, 2);
            java.util.List<Block> shapes = new java.util.ArrayList<>(java.util.Arrays.asList(
                    half, full, GameRegistry.findBlock("caveabyss", name + "_stairs"), vertical, column, cube));
            if (wall != null) shapes.add(wall);
            for (Block shape : shapes) {
                if (shape == null) throw new AssertionError(name);
                String key = shape.getUnlocalizedName() + ".name";
                String label = names.getProperty(key);
                if (label == null || label.contains("%s") || label.contains("[") || label.contains(":"))
                    throw new AssertionError("Missing or generic Russian shape name: " + key);
                if (Item.getItemFromBlock(shape) == null || shape.stepSound != source.stepSound
                        || shape.slipperiness != source.slipperiness || shape.getMaterial() != source.getMaterial()
                        || shape.getHarvestLevel(0) != source.getHarvestLevel(0))
                    throw new AssertionError(name + " " + shape);
            }
        }
        System.out.println("CaveAbyss + MBO: 17 building families, 171 stonecutter recipes OK");
    }
}
