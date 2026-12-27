package ru.givler.caveabyss.data;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkDataEvent;
import sun.misc.Unsafe;

/** Exercises the compact block and light codecs without starting Minecraft. */
public final class StorageSmoke {
    private StorageSmoke() { }

    public static void check() throws Exception {
        MinusOneLayer.LiquidBudget budget = new MinusOneLayer.LiquidBudget();
        for (int i = 0; i < 12; i++) if (!budget.admit(0)) throw new AssertionError("early liquid cap");
        if (budget.admit(0) || !budget.admit(1)) throw new AssertionError("liquid count cap");
        budget.charge(3_000_000L);
        if (budget.admit(1) || !budget.admit(2)) throw new AssertionError("liquid time cap");
        Class<?> layerType = Class.forName("ru.givler.caveabyss.data.MinusOneLayer$Layer");
        Constructor<?> constructor = layerType.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object layer = constructor.newInstance();
        Method setState = MinusOneLayer.class.getDeclaredMethod("setState", layerType, int.class, int.class);
        Method state = MinusOneLayer.class.getDeclaredMethod("state", layerType, int.class);
        Method legacyLight = MinusOneLayer.class.getDeclaredMethod("readLegacyLight", byte[].class);
        setState.setAccessible(true);
        state.setAccessible(true);
        legacyLight.setAccessible(true);

        int[] ids = {1, 255, 256, 4095};
        for (int i = 0; i < ids.length; i++) {
            int encoded = ids[i] | (i << 16);
            setState.invoke(null, layer, i, encoded);
            int decoded = (Integer) state.invoke(null, layer, i);
            if (decoded != encoded) throw new AssertionError("Block state round trip failed: " + encoded);
        }
        setState.invoke(null, layer, 1, 0);
        if ((Integer) state.invoke(null, layer, 1) != 0) throw new AssertionError("Block removal failed");
        if ((Integer) state.invoke(null, layer, 0) != 1) throw new AssertionError("Adjacent nibble changed");
        if ((Integer) state.invoke(null, layer, 2) != (256 | (2 << 16)))
            throw new AssertionError("High ID or metadata changed");

        byte[] old = new byte[16384];
        for (int i = 0; i < old.length; i++) old[i] = (byte) (i & 15);
        byte[] packed = (byte[]) legacyLight.invoke(null, (Object) old);
        if (packed.length != 8192) throw new AssertionError("Old light size not compressed");
        for (int i = 0; i < old.length; i++) {
            int value = (i & 1) == 0 ? packed[i >> 1] & 15 : (packed[i >> 1] & 255) >>> 4;
            if (value != (old[i] & 15)) throw new AssertionError("Light migration failed at " + i);
        }
        Field blockIds = layerType.getDeclaredField("ids");
        blockIds.setAccessible(true);
        if (((byte[]) blockIds.get(layer)).length != 16384) throw new AssertionError("Unexpected ID storage size");
        checkMigrationMarker();
        checkConcurrentLayers();
        System.out.println("Packed negative storage round trip passed");
    }

    private static void checkConcurrentLayers() throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        WorldServer world = (WorldServer) unsafe.allocateInstance(WorldServer.class);
        Field provider = net.minecraft.world.World.class.getDeclaredField("provider");
        provider.setAccessible(true);
        provider.set(world, new WorldProviderSurface());
        Chunk chunk = new Chunk(world, 0, 0);
        Chunk reloaded = new Chunk(world, 0, 0);
        Method layer = MinusOneLayer.class.getDeclaredMethod("layer", Chunk.class);
        layer.setAccessible(true);
        Field table = MinusOneLayer.class.getDeclaredField("LAYERS");
        table.setAccessible(true);
        ExecutorService workers = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch start = new CountDownLatch(1);
            Future<?>[] results = new Future<?>[8];
            for (int i = 0; i < results.length; i++) {
                results[i] = workers.submit(() -> {
                    start.await();
                    return layer.invoke(null, chunk);
                });
            }
            start.countDown();
            Object first = results[0].get(5, TimeUnit.SECONDS);
            for (Future<?> result : results)
                if (result.get(5, TimeUnit.SECONDS) != first) throw new AssertionError("Duplicate chunk layer");

            int[] terrain = new int[16384];
            terrain[0] = 1 | (7 << 16);
            for (int i=1; i<4; i++) terrain[i*4096+37*i]=1;
            MinusOneLayer.fillGeneratedChunk(chunk, terrain);
            for (int sy=-4; sy<0; sy++) {
                java.util.function.IntFunction<net.minecraft.block.Block> view=MinusOneLayer.rgbSection(chunk,sy);
                for (int i=0; i<4096; i++)
                    if (view.apply(i)!=MinusOneLayer.getBlock(chunk,i&15,sy*16+(i>>8),(i>>4)&15))
                        throw new AssertionError("RGB section differs at "+sy+"/"+i);
            }
            if (MinusOneLayer.rgbSection(reloaded,-4).apply(0)!=net.minecraft.init.Blocks.air
                    || MinusOneLayer.rgbSection(chunk,0)!=null || MinusOneLayer.rgbSection(chunk,-5)!=null)
                throw new AssertionError("Invalid RGB layer fallback");
            MinusOneLayer.setLight(chunk, EnumSkyBlock.Block, 0, -64, 0, 12);
            if (MinusOneLayer.getMetadata(reloaded, 0, -64, 0) != 0)
                throw new AssertionError("Layers leaked across chunk instances");
            MinusOneLayer storage = new MinusOneLayer();
            NBTTagCompound saved = new NBTTagCompound();
            // A worker reading or saving must not contend on the table monitor.
            synchronized (table.get(null)) {
                workers.submit(() -> {
                    if (MinusOneLayer.getLight(chunk, EnumSkyBlock.Block, 0, -64, 0) != 12)
                        throw new AssertionError("Light not published");
                    storage.onSave(new ChunkDataEvent.Save(chunk, saved));
                }).get(5, TimeUnit.SECONDS);
            }
            Object before = layer.invoke(null, reloaded);
            storage.onLoad(new ChunkDataEvent.Load(reloaded, saved));
            if (layer.invoke(null, reloaded) == before
                    || MinusOneLayer.getMetadata(reloaded, 0, -64, 0) != 7
                    || MinusOneLayer.getLight(reloaded, EnumSkyBlock.Block, 0, -64, 0) != 12)
                throw new AssertionError("Stale layer after NBT load");
            System.out.println("Concurrent negative storage, identity, lighting and NBT reload passed");
        } finally {
            workers.shutdownNow();
        }
    }

    private static void checkMigrationMarker() {
        NBTTagCompound chunk = new NBTTagCompound();
        if (!MinusOneLayer.needsMigration(chunk)) throw new AssertionError("Vanilla chunk migration skipped");
        NBTTagCompound empty = new NBTTagCompound();
        empty.setByte("Format", (byte) 2);
        chunk.setTag("CaveAbyssNegative", empty);
        if (!MinusOneLayer.needsMigration(chunk)) throw new AssertionError("Empty saved layer migration skipped");
        byte[] ids = new byte[16384];
        ids[0] = 1;
        empty.setByteArray("Ids", ids);
        if (MinusOneLayer.needsMigration(chunk)) throw new AssertionError("Existing lower layer overwritten");
        chunk.removeTag("CaveAbyssNegative");
        NBTTagCompound legacy = new NBTTagCompound();
        legacy.setIntArray("Blocks", new int[] {1});
        chunk.setTag("CaveAbyssMinusOne", legacy);
        if (MinusOneLayer.needsMigration(chunk)) throw new AssertionError("Legacy lower layer overwritten");
        legacy.setIntArray("Blocks", new int[0]);
        if (!MinusOneLayer.needsMigration(chunk)) throw new AssertionError("Empty legacy layer migration skipped");
    }
}
