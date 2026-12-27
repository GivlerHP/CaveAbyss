package ru.givler.caveabyss.world;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.biome.BiomeGenBase;
import java.util.Arrays;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import ru.givler.caveabyss.block.CaveBlocks;

public final class OceanSmoke {
    public static void main(String[] args) throws Exception {
        java.lang.reflect.Field uf=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        sun.misc.Unsafe unsafe=(sun.misc.Unsafe)uf.get(null);
        java.lang.reflect.Field loader=cpw.mods.fml.common.Loader.class.getDeclaredField("instance");
        loader.setAccessible(true);
        loader.set(null,unsafe.allocateInstance(cpw.mods.fml.common.Loader.class));
        java.lang.reflect.Field mods=cpw.mods.fml.common.Loader.class.getDeclaredField("namedMods");
        mods.setAccessible(true);
        mods.set(loader.get(null),new java.util.HashMap<>());
        net.minecraft.init.Bootstrap.func_151354_b();
        BiomeGenBase[] before=BiomeGenBase.getBiomeGenArray().clone();
        OceanTemplates.load();
        checkTreasureMaps();
        checkOpenSea();
        checkOceanClimate();
        if (!Arrays.equals(before,BiomeGenBase.getBiomeGenArray())) throw new AssertionError("Biome registration");
        for (String name:OceanTemplates.SHIPS) {
            OceanTemplates t=OceanTemplates.ALL.get(name);
            if (t.palettes.length!=8 || t.depth>28 || t.width!=9) throw new AssertionError(name);
        }
        for (int spacing:new int[]{20,24}) for (int rx=-4;rx<=4;rx++) for (int rz=-4;rz<=4;rz++) {
            int count=0;
            for (int dx=0;dx<spacing;dx++) for (int dz=0;dz<spacing;dz++)
                if (OceanGeneration.candidate(19733,rx*spacing+dx,rz*spacing+dz,spacing,spacing==20?8:4,14357621)) count++;
            if (count!=1) throw new AssertionError("Invalid region");
        }
        int towns = 0, markers = 0;
        for (String name : OceanTemplates.ALL.keySet()) {
            if (!name.startsWith("big_warm_") && !name.startsWith("big_brick_")) continue;
            int count = OceanTemplates.ALL.get(name).drownedMarkers();
            if (count == 0) throw new AssertionError("No sentry in " + name);
            towns++;
            markers += count;
        }
        if (towns != 8 || markers != 17) throw new AssertionError("Missing ruin sentries " + markers);
        OceanWorld ocean = (OceanWorld)unsafe.allocateInstance(OceanWorld.class);
        ocean.deepFromX=Integer.MAX_VALUE;
        checkRifts(ocean);
        ocean.deepFromX=Integer.MIN_VALUE;
        checkTrenches(ocean);
        checkFloor(ocean);
        checkLoot();
        java.lang.reflect.Field provider = net.minecraft.world.World.class.getDeclaredField("provider");
        provider.setAccessible(true);
        provider.set(ocean, new net.minecraft.world.WorldProviderSurface());
        ocean.mapStorage=new net.minecraft.world.storage.MapStorage(null);
        net.minecraft.item.ItemStack chart=ru.givler.caveabyss.api.CaveAbyssAPI.treasureMap(ocean,-65,191);
        net.minecraft.world.storage.MapData destination=(net.minecraft.world.storage.MapData)
                ocean.loadItemData(net.minecraft.world.storage.MapData.class,"map_"+chart.getItemDamage());
        if (destination==null || destination.scale!=1 || destination.dimension!=0
                || Math.abs(destination.xCenter+65)>119 || Math.abs(destination.zCenter-191)>119
                || chart.getTagCompound().getByte("TreasureX")!=-65-destination.xCenter
                || chart.getTagCompound().getByte("TreasureZ")!=191-destination.zCenter
                || chart.getItem()!=ru.givler.caveabyss.item.ItemTreasureMap.INSTANCE)
            throw new AssertionError("Existing destination on grid seam");
        java.lang.reflect.Field storage = net.minecraft.world.World.class.getDeclaredField("perWorldStorage");
        storage.setAccessible(true);
        storage.set(ocean, new net.minecraft.world.storage.MapStorage(null));
        net.minecraft.tileentity.TileEntityChest chest = new net.minecraft.tileentity.TileEntityChest();
        chest.setInventorySlotContents(0, TreasureMaps.create(ocean, 0, 0, new java.util.Random(53)));
        net.minecraft.item.ItemStack loot = chest.getStackInSlot(0);
        if (loot.getItem() != ru.givler.caveabyss.item.ItemTreasureMap.INSTANCE
                || !loot.getTagCompound().hasKey("TreasureX", 1) || !loot.getTagCompound().hasKey("TreasureZ", 1)
                || ocean.loadItemData(net.minecraft.world.storage.MapData.class, "map_" + loot.getItemDamage()) == null)
            throw new AssertionError("Treasure chart must be complete before pickup");
        checkSentries(ocean);
        ru.givler.caveabyss.handler.MagmaSmoke.check(unsafe);
        ru.givler.caveabyss.item.PearlSmoke.check();
        checkReef((ReefWorld)unsafe.allocateInstance(ReefWorld.class));
        TreasureMaps maps=new TreasureMaps("test");
        NBTTagCompound tag=new NBTTagCompound();
        int[] targets={-103,25,9,-39};
        tag.setIntArray("Targets",targets);
        tag.setIntArray("MarineLandmarks",new int[]{-320,240,142,-64,1040,500});
        maps.readFromNBT(tag);
        NBTTagCompound copy=new NBTTagCompound();
        maps.writeToNBT(copy);
        maps.readFromNBT(copy);
        if(!Arrays.equals(maps.nearest(120,-64),new int[]{142,-64}) || maps.nearest(3000,0)!=null)
            throw new AssertionError("Dolphin landmark lookup or persistence");
        if (!Arrays.equals(targets,copy.getIntArray("Targets"))) throw new AssertionError("Lost treasure");
        System.out.println("Ocean templates, biome registry, 17 large ruin markers, regions and buried targets OK");
    }

    static final class ReefWorld extends net.minecraft.world.WorldServer {
        ReefWorld() { super(null,null,"reef",0,null,null); }
        Block[][][] blocks;
        int count,top,fans;
        public int getHeightValue(int x,int z) { return 63; }
        public boolean blockExists(int x,int y,int z) { return true; }
        public int getBlockMetadata(int x,int y,int z) { return 0; }
        public Block getBlock(int x,int y,int z) {
            if(y<=40) return Blocks.sand;
            if(y>=63) return Blocks.air;
            Block b=blocks[x+15][y-40][z+15];
            return b==null ? Blocks.water : b;
        }
        public boolean setBlock(int x,int y,int z,Block b,int meta,int flags) {
            if(Math.abs(x)>14 || Math.abs(z)>14 || getBlock(x,y,z)!=Blocks.water)
                throw new AssertionError("Reef escaped or overwrote a block");
            if(b==Blocks.wool) {
                count++;
                top=Math.max(y,top);
                if(meta<0 || meta>4) throw new AssertionError("Coral family");
            } else {
                net.minecraftforge.common.util.ForgeDirection d=net.minecraftforge.common.util.ForgeDirection.getOrientation(meta);
                if(meta<2 || meta>5 || getBlock(x-d.offsetX,y,z-d.offsetZ)!=Blocks.wool)
                    throw new AssertionError("Detached fan");
                fans++;
            }
            blocks[x+15][y-40][z+15]=b;
            return true;
        }
    }

    @SuppressWarnings("unchecked")
    private static void checkReef(ReefWorld w) throws Exception {
        java.lang.reflect.Field f=ru.givler.caveabyss.integration.mbo.OceanContent.class.getDeclaredField("FANS");
        f.setAccessible(true);
        java.util.List<Block> fans=(java.util.List<Block>)f.get(null);
        Block fan=new ru.givler.mbo.block.fauna.BlockCoralPlant("brain_coral_fan");
        fans.add(fan);
        try {
            for(int seed=0;seed<64;seed++) {
                w.blocks=new Block[31][24][31];
                CoralReef.grow(w,new java.util.Random(seed),Blocks.wool,0,0,1);
            }
            if(w.fans<64 || w.count<6400 || w.top<47 || w.top>48) throw new AssertionError("Reef diversity");
            System.out.println("Reef 64 cores: blocks="+w.count+", wall fans="+w.fans+", height="+(w.top-40));
        } finally { fans.remove(fan); }
    }

    public static final class OceanWorld extends net.minecraft.world.WorldServer {
        OceanWorld() { super(null,null,"test",0,null,null); }
        int deepFromX;
        final static net.minecraft.world.biome.WorldChunkManager oceanProvider =
                new net.minecraft.world.biome.WorldChunkManagerHell(BiomeGenBase.deepOcean, .5F);
        public net.minecraft.world.biome.WorldChunkManager getWorldChunkManager() { return oceanProvider; }
        public BiomeGenBase getBiomeGenForCoords(int x,int z) {
            return x>=deepFromX ? BiomeGenBase.deepOcean : BiomeGenBase.ocean;
        }
        int spawned;
        public Block getBlock(int x,int y,int z) { return y<=40 ? Blocks.stone : Blocks.water; }
        public boolean setBlock(int x,int y,int z,Block block,int meta,int flags) { return false; }
        public net.minecraft.tileentity.TileEntity getTileEntity(int x,int y,int z) { return null; }
        public boolean checkNoEntityCollision(net.minecraft.util.AxisAlignedBB box) { return true; }
        public java.util.List getCollidingBoundingBoxes(net.minecraft.entity.Entity e,net.minecraft.util.AxisAlignedBB box) {
            return java.util.Collections.emptyList();
        }
        public boolean spawnEntityInWorld(net.minecraft.entity.Entity e) {
            if (!(e instanceof ru.givler.mbo.entity.monster.EntityMBODrowned) || e.posY <= 40)
                throw new AssertionError("Invalid ruin spawn");
            spawned++;
            return true;
        }
    }

    private static void checkOceanClimate() {
        // Serene Seasons makes the client precipitation hook true even for rain.
        BiomeGenBase rainy = new BiomeGenBase(BiomeGenBase.ocean.biomeID, false) {
            @Override public boolean getEnableSnow() { return true; }
        };
        rainy.biomeName = "Ocean";
        if (!OceanGeneration.warm(0,0,0,rainy))
            throw new AssertionError("Rain suppressed warm ocean reefs");
        if (OceanGeneration.warm(0,0,0,BiomeGenBase.frozenOcean))
            throw new AssertionError("Frozen ocean allowed reefs");
        rainy.biomeName = "Kelp Forest";
        if (OceanGeneration.warm(0,0,0,rainy))
            throw new AssertionError("Kelp forest allowed reefs");
        rainy.biomeName = "Coral Reef";
        if (!OceanGeneration.warm(0,0,480,rainy))
            throw new AssertionError("Dedicated reef lost its warm override");
    }

    private static void checkOpenSea() {
        BiomeGenBase ocean=BiomeGenBase.ocean, land=BiomeGenBase.forest;
        OpenSea.Samples pool=(x,z) -> x*x+z*z<100*100 ? ocean : land;
        OpenSea.Samples channel=(x,z) -> Math.abs(z)<74 ? ocean : land;
        OpenSea.Samples bay=(x,z) -> Math.abs(z)<60 && x>-48 || x>128 ? ocean : land;
        OpenSea.Samples neck=(x,z) -> x>=64 && x<=96 && Math.abs(z)>16 || x<0 ? land : ocean;
        for(OpenSea.Samples small:new OpenSea.Samples[]{pool,channel,bay,neck}) {
            if(OpenSea.reachesSea(small,0,0)) throw new AssertionError("Enclosed ocean accepted");
        }
        if(!OpenSea.reachesSea((x,z) -> x>=Math.abs(z) ? ocean : land,0,0)
                || !OpenSea.reachesSea((x,z) -> z<0 ? ocean : land,0,0)
                || !OpenSea.reachesSea((x,z) -> BiomeGenBase.deepOcean,-120,-160))
            throw new AssertionError("Open sea or ocean coast rejected");
        if(OpenSea.fits((x,z) -> x==7 && z==7 ? BiomeGenBase.river : ocean,0,0,15,15,0,false))
            throw new AssertionError("Reef crossing river");
        for(String name:OceanTemplates.SHIPS) {
            OceanTemplates t=OceanTemplates.ALL.get(name);
            for(int rotation=0;rotation<4;rotation++) {
                int edge=t.depth/2;
                int x0=rotation==1?edge:rotation==3?-edge:0;
                int z0=rotation==2?edge:rotation==0?-edge:0;
                if(OpenSea.fits((x,z) -> x==x0 && z==z0 ? BiomeGenBase.river : ocean,
                        0,0,t.width,t.depth,rotation,false)) throw new AssertionError("Hull crossing river "+name);
                if(!OpenSea.fits((x,z) -> ocean,0,0,t.width,t.depth,rotation,false))
                    throw new AssertionError("Open water rejected "+name);
            }
        }
        System.out.println("Small oceans, channels, narrows, open coasts and 80 rotated wreck footprints OK");
    }

    private static void checkSentries(OceanWorld world) throws Exception {
        ru.givler.mbo.entity.monster.EntityMBODrowned mob=new ru.givler.mbo.entity.monster.EntityMBODrowned(world);
        java.lang.reflect.Field wet=net.minecraft.entity.Entity.class.getDeclaredField("inWater");
        java.lang.reflect.Field jumping=net.minecraft.entity.EntityLivingBase.class.getDeclaredField("isJumping");
        wet.setAccessible(true);
        jumping.setAccessible(true);
        for (boolean submerged:new boolean[]{false,true,false}) {
            wet.setBoolean(mob,submerged);
            mob.getJumpHelper().setJumping();
            mob.getJumpHelper().doJump();
            if (jumping.getBoolean(mob)==submerged) throw new AssertionError("Drowned swim task water="+submerged+" jar="+mob.getClass().getProtectionDomain().getCodeSource());
        }
        world.difficultySetting = net.minecraft.world.EnumDifficulty.NORMAL;
        java.util.Random rng = new java.util.Random(12);
        OceanTemplates.ALL.get("big_brick_1").populate(world,rng,0,39,0,0);
        if (world.spawned != 0) throw new AssertionError("Standalone ruin spawned an entity");
        net.minecraft.entity.EntityList.stringToClassMapping.put("MBODrowned",ru.givler.mbo.entity.monster.EntityMBODrowned.class);
        for (String name : OceanTemplates.ALL.keySet())
            if (name.startsWith("big_warm_") || name.startsWith("big_brick_"))
                OceanTemplates.ALL.get(name).populate(world,rng,0,39,0,rng.nextInt(4));
        if (world.spawned != 17) throw new AssertionError("Expected 17 drowned, got "+world.spawned);
        world.difficultySetting = net.minecraft.world.EnumDifficulty.PEACEFUL;
        OceanTemplates.ALL.get("big_brick_1").populate(world,rng,0,39,0,0);
        if (world.spawned != 17) throw new AssertionError("Peaceful sentries");
        net.minecraft.entity.EntityList.stringToClassMapping.remove("MBODrowned");
    }

    private static void checkLavaFloor(OceanWorld world,int[] flat,double[] share,int stone,int water) {
        int[] reference=flat.clone(), lake=flat.clone();
        OceanFloor.shape(world,12345,0,0,reference,share,share);
        int col=0;
        while(col<256 && reference[100*256+col]!=water) col++;
        if(col==256) throw new AssertionError("Missing basin fixture");
        int bed=100*256+col;
        while(reference[bed]==water) bed-=256;
        int lava=Block.getIdFromBlock(Blocks.lava);
        for(int dy=-4;dy<=3;dy++) lake[bed+dy*256]=lava;
        lake[bed+4*256]=Block.getIdFromBlock(Blocks.flowing_lava);
        lake[bed+5*256]=Block.getIdFromBlock(Blocks.flowing_water);
        int ore=Block.getIdFromBlock(Blocks.iron_ore);
        int protectedCol=(col+1)%256;
        lake[103*256+protectedCol]=ore;
        OceanFloor.shape(world,12345,0,0,lake,share,share);
        for(int i=bed;i<=104*256+col;i+=256)
            if(lake[i]!=reference[i]) throw new AssertionError("Lava pillar");
        for(int dy=1;dy<=3;dy++)
            if(lake[bed-dy*256]!=stone) throw new AssertionError("Unsealed lava");
        if(lake[bed-4*256]!=lava || lake[103*256+protectedCol]!=ore)
            throw new AssertionError("Buried lake or ore lost");
    }

    private static void checkFloor(OceanWorld world) {
        int stone=Block.getIdFromBlock(Blocks.stone), water=Block.getIdFromBlock(Blocks.water);
        int gravel=Block.getIdFromBlock(Blocks.gravel);
        int[] flat=new int[128*256];
        Arrays.fill(flat,0,104*256,stone);
        Arrays.fill(flat,104*256,105*256,gravel);
        Arrays.fill(flat,105*256,127*256,water);
        double[] share=new double[256];
        int[] coast=flat.clone();
        OceanFloor.shape(world,12,-1,0,coast,share,share);
        if (!Arrays.equals(flat,coast)) throw new AssertionError("Coast changed");
        Arrays.fill(share,1);
        checkLavaFloor(world,flat,share,stone,water);
        double maxStep=0;
        for(int x=-256;x<256;x++) for(int z=-256;z<256;z++) {
            double h=OceanFloor.relief(12345,x,z);
            maxStep=Math.max(maxStep,Math.abs(h-OceanFloor.relief(12345,x+1,z)));
            maxStep=Math.max(maxStep,Math.abs(h-OceanFloor.relief(12345,x,z+1)));
        }
        System.out.println("Maximum relief step: "+maxStep);
        if(maxStep>1) throw new AssertionError("Rough seabed");
        int min=64,max=0,low=64,high=0;
        long shelfSum=0,deepSum=0;
        int variedChunks=0;
        int[] heights=new int[256*256];
        double[] shelf=new double[256];
        for (int cx=-8;cx<8;cx++) for (int cz=-8;cz<8;cz++) {
            int[] full=flat.clone(), repeat=flat.clone();
            OceanFloor.shape(world,12345,cx,cz,full,share,shelf);
            OceanFloor.shape(world,12345,cx,cz,repeat,share,shelf);
            if (!Arrays.equals(full,repeat)) throw new AssertionError("Unstable relief");
            repeat=flat.clone();
            OceanFloor.shape(world,12345,cx,cz,repeat,share,OceanFloor.deepShare(world,cx,cz,share));
            int bottom=64,peak=0;
            for (int col=0;col<256;col++) {
                int y=62;
                while (full[(y+64)*256+col]==water) y--;
                if (full[(y+64)*256+col]!=gravel || y>57 || y<14) throw new AssertionError("Invalid seabed");
                int h=62;
                while(repeat[(h+64)*256+col]==water) h--;
                if(h<7 || repeat[(h+64)*256+col]!=gravel) throw new AssertionError("Deep seabed");
                low=Math.min(low,h);
                high=Math.max(high,h);
                bottom=Math.min(bottom,h);
                peak=Math.max(peak,h);
                int x=(cx+8)*16+(col&15), z=(cz+8)*16+(col>>4);
                heights[z*256+x]=h;
                shelfSum+=y;
                deepSum+=h;
                min=Math.min(min,y);
                max=Math.max(max,y);
            }
            if(peak-bottom>=4) variedChunks++;
        }
        System.out.println("Deep ocean chunks with >=4 blocks of relief: "+variedChunks+"/256");
        if(variedChunks<128 || high-low<18) throw new AssertionError("Flat deep ocean");
        int steepest=0,topWidth=0;
        for(int i=0,width=0;i<heights.length;i++) {
            if(i%256!=0) steepest=Math.max(steepest,Math.abs(heights[i]-heights[i-1]));
            if(i>=256) steepest=Math.max(steepest,Math.abs(heights[i]-heights[i-256]));
            width=heights[i]<33 ? 0 : i%256==0 ? 1 : width+1;
            topWidth=Math.max(topWidth,width);
        }
        System.out.println("Plateau width "+topWidth+", maximum adjacent step "+steepest);
        if(steepest<4 || steepest>15 || topWidth<24) throw new AssertionError("Invalid deep ocean plateau");
        if (min>32 || max<47) throw new AssertionError("Flat seabed");
        if (shelfSum-deepSum<16*65536L) throw new AssertionError("Basin too shallow");
        System.out.println("Floor from Y=40: shelf "+min+".."+max+" mean "+shelfSum/65536.0
                +", deep "+low+".."+high+" mean "+deepSum/65536.0);
        world.deepFromX=0;
        double previous=0;
        for(int cx=-4;cx<4;cx++) {
            double[] blend=OceanFloor.deepShare(world,cx,0,share);
            for(int x=0;x<16;x++) {
                if(blend[x]<previous-1e-8 || blend[x]>previous+.04) throw new AssertionError("Biome seam");
                previous=blend[x];
            }
        }
        if(previous<.999) throw new AssertionError("No transition");
        world.deepFromX=Integer.MIN_VALUE;
    }

    private static void checkLoot() {
        OceanLoot.add(OceanLoot.RUIN,net.minecraft.init.Items.iron_ingot,1,3,1);
        OceanLoot.add(OceanLoot.RUIN_GEAR,net.minecraft.init.Items.fishing_rod,1,1,1);
        java.util.Random r=new java.util.Random(789);
        for (boolean large:new boolean[]{false,true}) {
            if (large) OceanLoot.add(OceanLoot.MARINE,net.minecraft.init.Items.quartz,1,3,1);
            int gear=0;
            for(int i=0;i<5000;i++) {
                net.minecraft.tileentity.TileEntityChest chest=new net.minecraft.tileentity.TileEntityChest();
                OceanLoot.fillRuin(chest,r,large);
                int marine=0,materials=0;
                for (int j=0;j<27;j++) {
                    net.minecraft.item.ItemStack stack=chest.getStackInSlot(j);
                    if (stack==null) continue;
                    if (stack.getItem()==net.minecraft.init.Items.fishing_rod) {
                        if(!stack.isItemDamaged() || !stack.isItemEnchanted()) throw new AssertionError("Rod");
                        gear++;
                    } else if (stack.getItem()==net.minecraft.init.Items.iron_ingot) materials++;
                    else if (stack.getItem()==(large?net.minecraft.init.Items.quartz:net.minecraft.init.Items.fish)) marine++;
                }
                if (marine!=(large?2:1) || materials<(large?4:2)) throw new AssertionError("Lost reward");
            }
            if (Math.abs(gear-(large?400:200))>70) throw new AssertionError("Gear frequency");
            System.out.println("Ruin gear per 5000 chests: "+gear);
        }
    }

    private static void checkImpactSurface(OceanWorld world,int[] base,int[] flat,double[] share,
                                           int water,int magma) throws Exception {
        long seed=6679547908601843881L;
        MagmaTrenches.Plan p=MagmaTrenches.choose(world.getWorldChunkManager(),seed,207,-208);
        int radius=p.axis.radius, centerX=p.axis.x, centerZ=p.axis.z;
        int[] bands=new int[5];
        java.awt.image.BufferedImage map=new java.awt.image.BufferedImage(2*radius+1,2*radius+1,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        for(int cx=(centerX-radius)>>4;cx<=(centerX+radius)>>4;cx++)
            for(int cz=(centerZ-radius)>>4;cz<=(centerZ+radius)>>4;cz++) {
                int[] lower=base.clone(),full=flat.clone();
                MagmaTrenches.carve(world,seed,cx,cz,lower,full,share,share,p);
                for(int col=0;col<256;col++) {
                    int dx=cx*16+(col&15)-centerX,dz=cz*16+(col>>4)-centerZ;
                    if(Math.abs(dx)>radius || Math.abs(dz)>radius) continue;
                    int y=62;
                    while((y<0?lower:full)[(64+y)*256+col]==water) y--;
                    boolean hot=(y<0?lower:full)[(64+y)*256+col]==magma;
                    if(Math.hypot(dx,dz)<=radius*.21) {
                        if(hot) throw new AssertionError("Magma on meteor");
                        if(dx==0 && dz==0) for(int k=-37;k<=y;k++)
                            if(lower[(64+k)*256+col]!=Block.getIdFromBlock(Blocks.stone))
                                throw new AssertionError("Hollow or non-stone meteor");
                    }
                    if(hot) bands[(int)(5*Math.hypot(dx,dz)/radius)]++;
                    map.setRGB(dx+radius,dz+radius,hot?0xff792c:0x10202d+(y+40)*0x010101);
                }
            }
        javax.imageio.ImageIO.write(map,"png",new java.io.File("build/impact-surface.png"));
        if(bands[0]!=0 || bands[1]<100 || bands[2]<10) throw new AssertionError("Crater magma mix");
    }

    private static void checkImpactDeposits(int deep,int stone) {
        Block[] palette={Blocks.iron_ore,Blocks.lapis_ore,Blocks.gold_ore,Blocks.redstone_ore};
        int[] column=new int[512];
        int[] hot=new int[5],area=new int[5];
        int adjacent=0;
        for(int sample=0;sample<=60;sample++) {
            boolean replay=sample==0;
            MagmaTrenches.Axis a=new MagmaTrenches.Axis(replay?6679547908601843881L:6L*sample,
                    replay?207:0,replay?-208:0);
            MagmaTrenches.Impact impact=new MagmaTrenches.Impact(a,palette);
            int[] counts=new int[4];
            int exposed=0,vents=0;
            for(int x=-a.radius;x<=a.radius;x++) for(int z=-a.radius;z<=a.radius;z++) {
                double r=Math.hypot(x,z)/a.radius;
                if(r>=1) continue;
                int band=(int)(r*5);
                area[band]++;
                if(impact.vent(x,z,r)) {
                    if(r<=.21) throw new AssertionError("Hot core");
                    if(impact.vent(x+1,z,Math.hypot(x+1,z)/a.radius)) adjacent++;
                    vents++; hot[band]++;
                }
                if(r>=.205) continue;
                column[0]=column[256]=deep;
                impact.deposit(column,256,x,z,stone,deep);
                if(column[256]!=deep) exposed++;
                for(int i=0;i<4;i++) for(int k=0;k<=256;k+=256)
                    if(column[k]==Block.getIdFromBlock(palette[i])) counts[i]++;
            }
            if(replay) System.out.println("Impact replay "+a.x+","+a.z+" radial bands="+Arrays.toString(hot)
                    +" magma="+vents+" ore="+Arrays.toString(counts)+" exposed="+exposed);
            if(vents<18 || exposed<6 || impact.height(0,.5)!=-24) throw new AssertionError("Impact layout");
            for(int count:counts) if(count<3) throw new AssertionError("Missing impact ore");
        }
        if(hot[0]!=0 || adjacent*2>=hot[1]+hot[2]+hot[3]+hot[4])
            throw new AssertionError("Magma must be mixed with ordinary rock");
        double previous=1.01;
        for(int i=1;i<5;i++) {
            double density=hot[i]/(double)area[i];
            System.out.println("Magma coverage band "+i+" = "+density);
            if(density>=previous || (i==1 && (density<.25 || density>.48)) || (i==4 && density>.05))
                throw new AssertionError("Impact heat falloff");
            previous=density;
        }
    }

    private static void checkFaultVariants(OceanWorld world,int[] base,int[] flat,double[] share,int water) {
        long replaySeed=6679547908601843881L;
        int[] hit=MagmaTrenches.locateCrater(world.getWorldChunkManager(),replaySeed,3320,-3330,24);
        if(!Arrays.equals(hit,new int[]{3326,-23,-3326,80})) throw new AssertionError("Crater locate replay");
        net.minecraft.world.biome.WorldChunkManager coast=
                new net.minecraft.world.biome.WorldChunkManagerHell(BiomeGenBase.deepOcean,.5F) {
                    @Override public BiomeGenBase getBiomeGenAt(int x,int z) {
                        return x==3326+96 && z==-3326 ? BiomeGenBase.ocean : BiomeGenBase.deepOcean;
                    }
                };
        if(MagmaTrenches.locateCrater(coast,replaySeed,3326,-3326,0)!=null)
            throw new AssertionError("Reported fallback trench as crater");
        int[] next=MagmaTrenches.locateCrater(coast,replaySeed,3326,-3326,24);
        if(next==null || !MagmaTrenches.choose(coast,replaySeed,next[0]>>4,next[2]>>4).crater())
            throw new AssertionError("Locate failed to continue beyond coast");
        ru.givler.caveabyss.command.CommandCaveAbyss command=new ru.givler.caveabyss.command.CommandCaveAbyss();
        if(!command.addTabCompletionOptions(null,new String[]{"locate","cr"}).contains("crater")
                || !command.addTabCompletionOptions(null,new String[]{"locate","met"}).contains("meteor"))
            throw new AssertionError("Crater command completion");
        System.out.println("Crater locate: replay, coast fallback, next region and command completion OK");
        int narrow=0,wide=0;
        for(int seed=0;seed<6;seed++) {
            MagmaTrenches.Plan p=MagmaTrenches.choose(world.getWorldChunkManager(),seed,0,0);
            if(p==null || p.crater()!=(seed==0)) throw new AssertionError("Missing fault variant");
            MagmaTrenches.Axis a=p.axis;
            if(seed==2) narrow=a.width;
            if(seed==4) wide=a.width;
            int x=a.x,z=a.z;
            if(MagmaTrenches.barren(world,seed,x,z,5)!=p.crater()
                    || MagmaTrenches.barren(world,seed,x+110,z,5)) throw new AssertionError("Crater vegetation mask");
            if(!p.crater()) {
                if(p.start+p.end<272) throw new AssertionError("Short fault");
                x-=(int)Math.round(a.bend(0)*a.sin);
                z+=(int)Math.round(a.bend(0)*a.cos);
            }
            for(int side=0;side<(p.crater()?5:1);side++) {
                int px=x+(side==1?1:side==2?-1:0)*a.radius/4;
                int pz=z+(side==3?1:side==4?-1:0)*a.radius/4;
                int col=(pz&15)*16+(px&15);
                int[] lower=base.clone(), full=flat.clone();
                boolean[] mask=MagmaTrenches.carve(world,seed,px>>4,pz>>4,lower,full,share,share);
                int y=62;
                while(y>-55 && (y<0?lower:full)[(y+64)*256+col]==water) y--;
                if(!mask[col] || y>-24 || y< -53 || (side>0 && y>-34))
                    throw new AssertionError("Unexpected fault bed "+seed+" at "+y);
            }
        }
        if(wide-narrow<24) throw new AssertionError("Uniform fault widths");
        System.out.println("Six regional variants: narrow/wide radii "+narrow+"/"+wide+", crater mask and radial depths OK");
    }

    private static void checkTrenches(OceanWorld world) throws Exception {
        int stone=Block.getIdFromBlock(Blocks.stone), water=Block.getIdFromBlock(Blocks.water);
        int deep=Block.getIdFromBlock(CaveBlocks.deepslate), magma=Block.getIdFromBlock(CaveBlocks.magma);
        int[] flat=new int[128*256], base=new int[64*256];
        Arrays.fill(flat,64*256,105*256,stone);
        Arrays.fill(flat,105*256,127*256,water);
        Arrays.fill(base,deep);
        Arrays.fill(base,0,5*256,Block.getIdFromBlock(Blocks.bedrock));
        double[] share=new double[256];
        Arrays.fill(share,1);
        int obsidian=Block.getIdFromBlock(Blocks.obsidian);
        int[] heat=new int[3], glass=new int[3];
        for(int seed=0;seed<64;seed++) for(int a=-150;a<=150;a++) {
            for(int band=0;band<3;band++) {
                int hot=MagmaTrenches.trenchSurface(seed,a,band*4,band*4,10,100,magma,obsidian);
                if(hot==magma) heat[band]++;
                if(hot==obsidian) glass[band]++;
            }
            if(MagmaTrenches.trenchSurface(seed,a,10,10,10,100,magma,obsidian)!=0
                    || MagmaTrenches.trenchSurface(seed,a,0,0,10,25,magma,obsidian)!=0)
                throw new AssertionError("Hot wall or tip");
        }
        System.out.println("Fault magma "+Arrays.toString(heat)+", obsidian "+Arrays.toString(glass));
        if(heat[0]<8500 || heat[0]>10000 || heat[0]<=heat[1] || heat[1]<=heat[2] || heat[2]>1200
                || glass[0]<3500 || glass[0]>5000 || glass[0]<=glass[1] || glass[1]<=glass[2])
            throw new AssertionError("Fault falloff");
        checkImpactDeposits(deep,stone);
        checkImpactSurface(world,base,flat,share,water,magma);
        checkFaultVariants(world,base,flat,share,water);
        if (MagmaTrenches.slope(.2)>.07 || MagmaTrenches.slope(.4)>.16 || MagmaTrenches.slope(.9)<.90)
            throw new AssertionError("Abrupt trench wall");
        boolean[] guard=new boolean[256];
        guard[0]=true;
        int[] late=flat.clone();
        System.arraycopy(base,0,late,0,base.length);
        int k=30*256;
        late[k]=0;
        late[k+1]=0;
        late[k+256]=water;
        late[k+512]=Block.getIdFromBlock(Blocks.diamond_ore);
        MagmaTrenches.protectWalls(guard,base,late);
        if(late[k]!=deep || late[k+1]!=0 || late[k+256]!=deep || late[k+512]!=Block.getIdFromBlock(Blocks.diamond_ore))
            throw new AssertionError("Late cave protection");
        int ordinary=0;
        int pearls=0, plain=0, dark=0, obsidianCount=0;
        int pearlId=Block.getIdFromBlock(CaveBlocks.pearlVein);
        int[][] crust=new int[512][512];
        java.lang.reflect.Field prism=ru.givler.caveabyss.integration.mbo.OceanContent.class.getDeclaredField("prismarine");
        prism.setAccessible(true);
        Object previous=prism.get(null);
        prism.set(null,Blocks.lapis_block);
        int prismId=Block.getIdFromBlock(Blocks.lapis_block);
        java.util.List<int[]> patches=new java.util.ArrayList<>();
        java.util.List<int[]> cores=new java.util.ArrayList<>();
        int vents=0, passages=0, deepest=0, seams=0, liveVents=0;
        boolean[][] channel=new boolean[512][512];
        boolean[][] mouth=new boolean[512][512];
        int[][] bedY=new int[512][512];
        MagmaTrenches.Axis axis=new MagmaTrenches.Axis(12345L,0,0);
        int crystal=Block.getIdFromBlock(Blocks.emerald_block);
        CaveBlocks.aquamarineBuds[3]=Blocks.emerald_block;
        int caveGems=0;
        net.minecraft.world.biome.WorldChunkManager smallSea =
                new net.minecraft.world.biome.WorldChunkManagerHell(BiomeGenBase.deepOcean,.5F) {
                    public BiomeGenBase getBiomeGenAt(int x,int z) {
                        return Math.hypot(x-axis.x,z-axis.z)<100 ? BiomeGenBase.deepOcean : BiomeGenBase.ocean;
                    }
                };
        checkTrenchRouting(axis,smallSea);
        if(axis.reach(smallSea,-1)+axis.reach(smallSea,1)>=272) throw new AssertionError("Short trench accepted");
        for(int cx=0;cx<32;cx++) for(int cz=0;cz<32;cz++) {
            int[] lower=base.clone(),full=flat.clone();
            int[] shallow=base.clone();
            // Even at an extreme blend value the local biome must be Deep Ocean.
            world.deepFromX=Integer.MAX_VALUE;
            int[] untouched=flat.clone();
            MagmaTrenches.carve(world,12345L,cx,cz,shallow,untouched,share,share);
            if(!Arrays.equals(untouched,flat) || !Arrays.equals(shallow,base)) throw new AssertionError("Ordinary ocean trench");
            world.deepFromX=Integer.MIN_VALUE;
            for(int col=0;col<256;col++) if(shallow[26*256+col]==water) ordinary++;
            boolean[] reserved=MagmaTrenches.carve(world,12345L,cx,cz,lower,full,share,share);
            if(Arrays.equals(full,flat)) continue;
            int[] again=base.clone(), repeat=flat.clone();
            MagmaTrenches.carve(world,12345L,cx,cz,again,repeat,share,share);
            if(!Arrays.equals(again,lower) || !Arrays.equals(repeat,full)) throw new AssertionError("Trench seed");
            // Simulate an underground network spanning chunk borders under the fault.
            int[] network=base.clone(), roof=flat.clone();
            Arrays.fill(network,10*256,64*256,water);
            Arrays.fill(network,27*256,36*256,0);
            Arrays.fill(roof,64*256,68*256,water);
            MagmaTrenches.carve(world,12345L,cx,cz,network,roof,share,share);
            OceanRifts.carve(world,12345L,cx,cz,network,roof,share,reserved);
            for(int col=0;col<256;col++) if(reserved[col]) {
                for(int y=-56;y<=40;y++) {
                    int i=(y+64)*256+col;
                    int expected=(y<0?lower:full)[i], actual=(y<0?network:roof)[i];
                    if ((expected==water)!=(actual==water) || actual==0)
                        throw new AssertionError("Cave connected to large trench at "+y);
                }
            }
            int[] combined=flat.clone(), layers=base.clone();
            OceanCaves.generate(world,12345L,cx,cz,layers,new Block[65536],combined);
            for(int i=0;i<layers.length;i++) if((layers[i]&65535)==crystal) {
                if(reserved[i&255] || !OceanCaves.hasRoof(layers,i,stone,deep))
                    throw new AssertionError("Exposed aquamarine");
                caveGems++;
            }
            for(int col=0;col<256;col++) {
                int y=62;
                while(y>=-64 && (y<0?lower:full)[(y+64)*256+col]==water) y--;
                if (y < -53 || lower[4*256+col]!=base[4*256+col]) throw new AssertionError("Trench bedrock");
                mouth[cx*16+(col&15)][cz*16+(col>>4)]=y<40;
                int topId=y<0 ? lower[(y+64)*256+col]&65535 : 0;
                boolean mineral=topId==prismId || topId==Block.getIdFromBlock(CaveBlocks.pearlVein);
                if(y > -38 && !mineral) continue;
                channel[cx*16+(col&15)][cz*16+(col>>4)]=true;
                int h=62;
                while(h>=-53 && ((h<0?layers:combined)[(h+64)*256+col]&65535)==water) h--;
                int rise=0;
                int wx=cx*16+(col&15), wz=cz*16+(col>>4);
                if(mineral) {
                    if(topId==pearlId) throw new AssertionError("Exposed pearl");
                    int coreY=0;
                    for(int sy=y;sy>=-56;sy--) {
                        int idx=(sy+64)*256+col, id=lower[idx]&65535;
                        if(id!=prismId && id!=pearlId) break;
                        if(layers[idx]!=lower[idx]) throw new AssertionError("Changed prismarine layer");
                        if(id==pearlId) {
                            if(coreY!=0) throw new AssertionError("Duplicate core");
                            coreY=sy;
                        }
                        rise=y-sy;
                    }
                    if(rise<1 || rise>5) throw new AssertionError("Invalid mound height "+rise);
                    crust[wx][wz]=y;
                    if(coreY!=0) {
                        if(coreY!=y-rise+1 || y-coreY<2) throw new AssertionError("Thin shell");
                        cores.add(new int[]{wx,wz,coreY});
                        pearls++;
                    }
                }
                bedY[wx][wz]=h-rise;
                deepest=Math.min(deepest,y);
                if(topId==obsidian) obsidianCount++;
                int bed=lower[(y+64)*256+col];
                if ((bed&65535)==prismId) {
                    if(h!=y || layers[(h+64)*256+col]!=bed) throw new AssertionError("Buried prismarine");
                    if(bed==prismId) plain++;
                    else if(bed==(prismId | 2<<16)) dark++;
                    else throw new AssertionError("Prismarine variant");
                    patches.add(new int[]{cx*16+(col&15),cz*16+(col>>4)});
                }
                if(lower[(y+64)*256+col]==magma) {
                    vents++;
                    if(h<=-38 && layers[(h+64)*256+col]==magma) liveVents++;
                }
                else passages++;
            }
        }
        CaveBlocks.aquamarineBuds[3]=null;
        prism.set(null,previous);
        for(int[] patch:patches) {
            boolean near=false;
            for(int[] core:cores) if(Math.hypot(core[0]-patch[0],core[1]-patch[1])<=6) near=true;
            if(!near) throw new AssertionError("Stray prismarine");
        }
        System.out.println("Pearl veins on synthetic trench bed: "+pearls+", prismarine="+plain+", dark="+dark);
        for (int[] core : cores) {
            for (int[] offset : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                int x=core[0]+offset[0], z=core[1]+offset[1];
                if(crust[x][z]==0 || crust[x][z]<core[2] || bedY[x][z]>core[2])
                    throw new AssertionError("Exposed side of pearl");
            }
        }
        if(plain==0 || dark==0 || plain+dark<24*pearls || plain+dark>100*pearls)
            throw new AssertionError("Prismarine coverage");
        System.out.println("Obsidian on trench bed: "+obsidianCount);
        if(obsidianCount<10) throw new AssertionError("Missing obsidian");
        if(pearls<2 || pearls>4) throw new AssertionError("Pearl distribution");
        if(caveGems==0) throw new AssertionError("Aquamarine missing from caves");
        int span=axis.length-32, minWidth=100;
        for (int a=-span;a<=span;a++) {
            int width=0;
            for(int offset=-16;offset<=16;offset++) {
                double across=axis.bend(a)+offset;
                int x=axis.x+(int)Math.round(a*axis.cos-across*axis.sin);
                int z=axis.z+(int)Math.round(a*axis.sin+across*axis.cos);
                int target=-46+(int)Math.round(5*Math.sin(axis.phase+a*.055));
                boolean onBed=Math.abs(bedY[x][z]-target)<=1;
                int required=Math.abs(a)<=axis.length*.65 ? 5 : 2;
                if(Math.abs(offset)<=required && !onBed) throw new AssertionError("Broken bed at "+a+" / "+offset);
                if(onBed) width++;
            }
            minWidth=Math.min(width,minWidth);
        }
        System.out.println("Continuous bed length="+(2*span)+", minimum width="+minWidth+", cave gems="+caveGems);
        for(int x=1;x<512;x++) for(int z=1;z<512;z++) if(channel[x][z]) {
            if(x%16==0 && channel[x-1][z]) seams++;
            if(z%16==0 && channel[x][z-1]) seams++;
        }
        System.out.println("Vents with continuous water through both layers after ocean generation: "+liveVents);
        System.out.println("Deep channel area vs ordinary: "+(vents+passages)+" vs "+ordinary);
        if(ordinary!=0 || vents+passages<10*2*span || vents+passages>18000) throw new AssertionError("Trench density");
        if(liveVents<10 || vents<10 || passages<vents || deepest>-49 || seams<10) throw new AssertionError("Trench shape");
        int middle=sectionWidth(axis,channel,0);
        for(int sign:new int[]{-1,1}) {
            MagmaTrenches.Tip end=new MagmaTrenches.Tip(axis,sign*axis.length);
            for(int row=-1;row<=3;row++) {
                int count=0;
                for(int offset=-8;offset<=8;offset++) {
                    int x=end.x+(end.byX?row*Integer.signum(end.dx):offset);
                    int z=end.z+(end.byX?offset:row*Integer.signum(end.dz));
                    if(mouth[x][z]) count++;
                }
                if(count!=(row<0?0:1)) throw new AssertionError("End row "+row+" width "+count);
            }
            int shoulder=sectionWidth(axis,channel,sign*axis.length*2/3);
            int tip=sectionWidth(axis,channel,sign*(axis.length-34));
            System.out.println("Deep floor from middle to 34 blocks before tip: "+middle+" / "+shoulder+" / "+tip+"; final four rows 1 each");
            if(middle<10 || shoulder>=middle || tip>=shoulder || tip<1) throw new AssertionError("Blunt trench end");
        }
        // Reproduce the two-block lava lens beneath the gravel shelf at (-702,736).
        int[] lens=flat.clone(), under=base.clone();
        int lensColumn=2;
        for(int y=16;y<=62;y++) lens[(y+64)*256+lensColumn]=water;
        lens[79*256+lensColumn]=Block.getIdFromBlock(Blocks.gravel);
        lens[67*256+lensColumn]=lens[68*256+lensColumn]=Block.getIdFromBlock(Blocks.lava);
        MagmaTrenches.carve(world,7497279814815891608L,-44,46,under,lens,share,share);
        int level=62;
        while(level>=-53 && (level<0?under:lens)[(level+64)*256+lensColumn]==water) level--;
        System.out.println("Replayed lava lens at -702,736: floor Y="+level);
        if(level>-38) throw new AssertionError("Lava lens ridge");
        for(Block fluid:new Block[]{Blocks.lava,Blocks.flowing_lava,Blocks.flowing_water}) {
            int[] lower=base.clone(), full=flat.clone();
            for(int col=0;col<16;col++) {
                full[67*256+col]=full[68*256+col]=Block.getIdFromBlock(fluid);
                lower[18*256+col]=Block.getIdFromBlock(fluid);
                MagmaTrenches.carveColumn(lower,full,col,1,-46,0,water);
                for(int y=-45;y<=62;y++)
                    if((y<0?lower:full)[(y+64)*256+col]!=water) throw new AssertionError("Ridge above fluid");
                if(lower[18*256+col]!=deep) throw new AssertionError("Unsealed contact");
            }
        }
        for(Block protectedBlock:new Block[]{Blocks.diamond_ore,Blocks.chest,Blocks.bedrock}) {
            int[] lower=base.clone(), full=flat.clone();
            lower[30*256]=Block.getIdFromBlock(protectedBlock);
            int[] saved=lower.clone();
            MagmaTrenches.carveColumn(lower,full,0,1,-46,magma,water);
            if(!Arrays.equals(saved,lower) || !Arrays.equals(full,flat)) throw new AssertionError("Partial cut");
        }
        System.out.println("Trench depth Y="+deepest+", vents="+vents+", clear="+passages+", crossings="+seams);
    }

    private static void checkTrenchRouting(MagmaTrenches.Axis original,
            net.minecraft.world.biome.WorldChunkManager smallSea) {
        if(MagmaTrenches.choose(smallSea,12345L,0,0)!=null) throw new AssertionError("Small ocean");
        net.minecraft.world.biome.WorldChunkManager strait =
                new net.minecraft.world.biome.WorldChunkManagerHell(BiomeGenBase.deepOcean,.5F) {
                    public BiomeGenBase getBiomeGenAt(int x,int z) {
                        double along=(x-original.x)*original.cos+(z-original.z)*original.sin;
                        return Math.abs(along)<85 ? BiomeGenBase.deepOcean : BiomeGenBase.ocean;
                    }
                };
        if(original.reach(strait,1)+original.reach(strait,-1)>=272) throw new AssertionError("Control axis");
        MagmaTrenches.Plan rerouted=MagmaTrenches.choose(strait,12345L,0,0);
        if(rerouted==null || rerouted.start+rerouted.end<272) throw new AssertionError("No alternative axis");
        MagmaTrenches.Plan same=MagmaTrenches.choose(strait,12345L,31,31);
        if(same==null || same.axis.sin!=rerouted.axis.sin) throw new AssertionError("Regional mismatch");
        net.minecraft.world.biome.WorldChunkManager shifted =
                new net.minecraft.world.biome.WorldChunkManagerHell(BiomeGenBase.deepOcean,.5F) {
                    public BiomeGenBase getBiomeGenAt(int x,int z) {
                        return (z&511)>=320 && (z&511)<=470 ? BiomeGenBase.deepOcean : BiomeGenBase.ocean;
                    }
                };
        for(int region=-2;region<=1;region++) {
            int c=region*32;
            MagmaTrenches.Plan p=MagmaTrenches.choose(shifted,12345L,c,c);
            MagmaTrenches.Plan q=MagmaTrenches.choose(shifted,12345L,c+31,c+31);
            if(p==null || q==null || p.start+p.end<272 || (p.axis.z&511)<320
                    || p.axis.x!=q.axis.x || p.axis.z!=q.axis.z || p.axis.sin!=q.axis.sin
                    || p.start!=q.start || p.end!=q.end) throw new AssertionError("Off-centre trench");
            for(int d=-p.start;d<=p.end;d++) for(int side:new int[]{-1,1}) {
                double r=p.axis.bend(d)+side*(p.rim(Math.min(p.start+d,p.end-d))+5);
                int x=p.axis.x+(int)Math.round(d*p.axis.cos-r*p.axis.sin);
                int z=p.axis.z+(int)Math.round(d*p.axis.sin+r*p.axis.cos);
                if((x>>9)!=region || (z>>9)!=region) throw new AssertionError("Clipped trench");
            }
        }
        MagmaTrenches.Plan open=new MagmaTrenches.Plan(original,original.length,original.length);
        for(int side:new int[]{-1,1}) {
            double across=original.bend(0)+side*(original.width+6);
            int x=original.x-(int)Math.round(across*original.sin);
            int z=original.z+(int)Math.round(across*original.cos);
            double shift=open.displacement(x,z);
            if(Math.abs(across-shift-original.bend(0))>2) throw new AssertionError("Chamber did not move outside wall");
            int farX=x-(int)Math.round(90*side*original.sin);
            int farZ=z+(int)Math.round(90*side*original.cos);
            if(open.displacement(farX,farZ)!=0) throw new AssertionError("Distant chamber moved");
        }
        int before=0,after=0;
        for(int seed=0;seed<128;seed++) {
            MagmaTrenches.Axis initial=new MagmaTrenches.Axis(seed,0,0);
            if(initial.reach(strait,1)+initial.reach(strait,-1)>=272) before++;
            if(MagmaTrenches.choose(strait,seed,0,0)!=null) after++;
        }
        if(after<=before) throw new AssertionError("No gain from alternative bearings");
        System.out.println("Synthetic long deep ocean, 128 seeds: original="+before+", with alternatives="+after);
    }

    private static int sectionWidth(MagmaTrenches.Axis axis,boolean[][] channel,int a) {
        int width=0;
        for(int offset=-45;offset<=45;offset++) {
            double across=axis.bend(a)+offset;
            int x=axis.x+(int)Math.round(a*axis.cos-across*axis.sin);
            int z=axis.z+(int)Math.round(a*axis.sin+across*axis.cos);
            if(channel[x][z]) width++;
        }
        return width;
    }

    private static void checkRifts(OceanWorld world) {
        int stone = Block.getIdFromBlock(Blocks.stone), water = Block.getIdFromBlock(Blocks.water);
        int deep = Block.getIdFromBlock(Blocks.cobblestone);
        CaveBlocks.deepslate = Blocks.cobblestone;
        CaveBlocks.magma = Blocks.redstone_block;
        CaveBlocks.pearlVein = Blocks.gold_block;
        CaveBlocks.kelp = CaveBlocks.tallSeagrass = CaveBlocks.seagrass = Blocks.water;
        int[] baseline = new int[128 * 256];
        Arrays.fill(baseline,stone);
        Arrays.fill(baseline,104*256,105*256,Block.getIdFromBlock(Blocks.gravel));
        Arrays.fill(baseline,105*256,127*256,water);
        int[] lower = new int[64 * 256];
        Arrays.fill(lower,deep);
        int[] full = baseline.clone();
        if (OceanRifts.column(lower,full,0,4,stone,deep,water) || !Arrays.equals(full,baseline))
            throw new AssertionError("Rift without a wet cave");
        Arrays.fill(lower,40*256,48*256,water);
        full[80*256] = Block.getIdFromBlock(Blocks.lava);
        if (OceanRifts.column(lower,full,0,4,stone,deep,water)) throw new AssertionError("Cut through lava");
        full = baseline.clone();
        if (!OceanRifts.column(lower,full,0,4,stone,deep,water)) throw new AssertionError("No connection");
        for (int y=-20; y<=62; y++)
            if ((y<0?lower:full)[(y+64)*256]!=water) throw new AssertionError("Rift blocked at "+y);
        if (BiomeCaves.upperEdits(full,baseline).length!=82) throw new AssertionError("Upper edit count");
        // Exercise the real ocean noise field on either side of zero, without generating neighbours.
        int shafts=0, chunks=0;
        for (int cx=-8;cx<8;cx++) for (int cz=-8;cz<8;cz++) {
            OceanRifts.Path path=new OceanRifts.Path(12345L,cx,cz);
            if (Math.abs(cx*16+8-path.cx)>44 || Math.abs(cz*16+8-path.cz)>44) continue;
            full=baseline.clone();
            Arrays.fill(lower,deep);
            // Isolate the cave entrances: a trench ledge crossing Y=0 can legitimately
            // stop above Y=-12, whereas a shaft must always reach the flooded chamber.
            OceanCaves.generate(world,12345L,cx,cz,lower,new Block[65536],null);
            double[] share=OceanCaves.oceanShare(world,cx,cz);
            OceanFloor.shape(world,12345L,cx,cz,full,share,new double[256]);
            OceanRifts.carve(world,12345L,cx,cz,lower,full,share,new boolean[256]);
            boolean opened=false;
            for (int col=0;col<256;col++) {
                if (full[64*256+col]!=water) continue;
                for (int y=-12;y<=62;y++) {
                    int state=(y<0?lower:full)[(y+64)*256+col];
                    if ((state & 65535)!=water) throw new AssertionError("Discontinuous shaft "+y);
                }
                shafts++;
                opened=true;
            }
            if (opened) chunks++;
        }
        if (chunks<2 || shafts<8) throw new AssertionError("No usable rift network");
        System.out.println("Ocean rift columns open down to Y=-12: "+shafts+" in "+chunks+" chunks");
    }

    private static void checkTreasureMaps() {
        for (int x=-2048+9;x<=2048;x+=16) {
            int center=TreasureMaps.gridCenter(x);
            if (Math.abs(x-center)>126 || Math.floorMod(center,256)!=64)
                throw new AssertionError("Treasure outside map at "+x);
        }
        if (TreasureMaps.gridCenter(-65)!=-192 || TreasureMaps.gridCenter(-64)!=64
                || TreasureMaps.gridCenter(192)!=320) throw new AssertionError("Map grid");
        byte[] sea=new byte[16384];
        Arrays.fill(sea,(byte)2);
        net.minecraft.world.storage.MapData map=new net.minecraft.world.storage.MapData("map_53");
        map.scale=1;
        TreasureMaps.preview(map,sea);
        if (map.colors[128+4]!=0 || map.colors[256+14]!=62 || map.colors[256+2]!=61
                || map.colors[256+34]!=60 || map.colors[0]!=0)
            throw new AssertionError("Ocean wave palette");
        sea[256+14]=0;
        if (TreasureMaps.outline(sea,14,2)!=105) throw new AssertionError("Coast");
        Arrays.fill(sea,(byte)0);
        sea[256+14]=1;
        if (TreasureMaps.outline(sea,14,2)!=63 || TreasureMaps.outline(sea,13,2)!=107)
            throw new AssertionError("Inland water");
        System.out.println("Treasure map grid, outline and coast passed");
    }
}
