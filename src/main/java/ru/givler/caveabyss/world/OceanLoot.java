package ru.givler.caveabyss.world;

import cpw.mods.fml.common.FMLCommonHandler;
import java.util.Random;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraftforge.common.ChestGenHooks;

/** Public ChestGenHooks categories, also available to pack scripts. */
public final class OceanLoot {
    public static final String SUPPLY="CaveAbyssShipSupply", MAP="CaveAbyssShipMap",
        TREASURE="CaveAbyssShipTreasure", RUIN="CaveAbyssOceanRuin", BURIED="CaveAbyssBuriedTreasure";

    public static final String MARINE="CaveAbyssOceanFind", RUIN_GEAR="CaveAbyssRuinGear";

    static void register() {
        FMLCommonHandler.instance().bus().register(new TreasureMaps.Events());
        add(SUPPLY,Items.wheat,2,10,10);
        add(SUPPLY,Items.carrot,2,6,8);
        add(SUPPLY,Items.potato,2,6,8);
        add(SUPPLY,Items.coal,2,8,6);
        add(SUPPLY,Items.leather_boots,1,1,2);
        add(SUPPLY,Items.rotten_flesh,1,6,5);
        add(MAP,Items.paper,1,8,12);
        add(MAP,Items.book,1,3,4);
        add(MAP,Items.compass,1,1,1);
        add(MAP,Items.clock,1,1,1);
        add(RUIN,Items.iron_ingot,1,3,6);
        add(RUIN,Items.gold_nugget,3,9,5);
        add(RUIN,Items.emerald,1,2,3);
        add(RUIN,Items.gold_ingot,1,2,2);
        add(RUIN,Items.experience_bottle,1,3,3);
        add(RUIN_GEAR,Items.fishing_rod,1,1,2);
        add(RUIN_GEAR,Items.chainmail_boots,1,1,1);
        for (String id:new String[]{TREASURE,BURIED}) {
            add(id,Items.iron_ingot,1,4,8);
            add(id,Items.gold_ingot,1,3,5);
            add(id,Items.emerald,1,3,4);
            add(id,Items.diamond,1,1,1);
        }
        add(BURIED,Items.experience_bottle,1,3,2);
    }

    public static void add(String table,Item item,int min,int max,int weight) {
        if (item!=null) ChestGenHooks.addItem(table,new WeightedRandomChestContent(new ItemStack(item),min,max,weight));
    }

    static void fill(TileEntityChest chest,String marker,Random r) {
        fill(chest,marker,r,false);
    }

    static void fill(TileEntityChest chest,String marker,Random r,boolean large) {
        String table=marker.equals("map_chest")?MAP:marker.equals("supply_chest")?SUPPLY:
                marker.equals("treasure_chest")?TREASURE:marker.equals("buried")?BURIED:RUIN;
        for (int i=0;i<chest.getSizeInventory();i++) if (chest.getStackInSlot(i)!=null) return;
        if (table==RUIN) fillRuin(chest,r,large);
        else WeightedRandomChestContent.generateChestContents(r,ChestGenHooks.getItems(table,r),chest,
                (table==BURIED?6:table==MAP?2:3)+r.nextInt(4));
        if (table==MAP || (table==RUIN && r.nextInt(3)==0)) {
            int slot=freeSlot(chest,r);
            if (slot>=0) chest.setInventorySlotContents(slot,TreasureMaps.create(chest.getWorldObj(),chest.xCoord,chest.zCoord,r));
        }
        chest.markDirty();
    }

    static void fillRuin(TileEntityChest chest,Random r,boolean large) {
        int materials=(large?4:2)+r.nextInt(2);
        for (int i=0;i<materials;i++) put(chest,r,ChestGenHooks.getOneItem(RUIN,r));
        boolean marine=ChestGenHooks.getItems(MARINE,r).length>0;
        for (int i=0;i<(large?2:1);i++)
            put(chest,r,marine ? ChestGenHooks.getOneItem(MARINE,r) : new ItemStack(Items.fish,1,3));
        if (r.nextInt(100)<(large?8:4)) {
            ItemStack gear=ChestGenHooks.getOneItem(RUIN_GEAR,r);
            if (gear!=null) {
                if (gear.isItemStackDamageable()) gear.setItemDamage(gear.getMaxDamage()*(25+r.nextInt(36))/100);
                if (gear.getItem()==Items.fishing_rod)
                    gear.addEnchantment(net.minecraft.enchantment.Enchantment.field_151369_A,1); // Lure I
                put(chest,r,gear);
            }
        }
    }

    private static void put(TileEntityChest chest,Random r,ItemStack stack) {
        int slot=freeSlot(chest,r);
        if (stack!=null && slot>=0) chest.setInventorySlotContents(slot,stack);
    }

    private static int freeSlot(TileEntityChest chest,Random r) {
        int size=chest.getSizeInventory(), start=r.nextInt(size);
        for (int i=0;i<size;i++) if (chest.getStackInSlot((start+i)%size)==null) return (start+i)%size;
        return -1;
    }
}
