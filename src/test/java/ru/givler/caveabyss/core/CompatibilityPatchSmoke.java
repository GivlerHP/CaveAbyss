package ru.givler.caveabyss.core;

import java.io.InputStream;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Verifies optional-provider hooks without loading RTG or CraftBukkit. */
public final class CompatibilityPatchSmoke implements Opcodes {
    public static void check() {
        checkBundledRtg();
        checkRtgDevRegistration();
        checkBukkit("org.bukkit.craftbukkit.CraftWorld", "getBlockAt", "(III)Ljava/lang/Object;", false);
        checkBukkit("org.bukkit.craftbukkit.CraftChunk", "getBlock", "(III)Ljava/lang/Object;", false);
        checkBukkit("org.bukkit.craftbukkit.block.CraftBlock", "getTypeId", "()I", true);
    }

    private static void checkRtgDevRegistration() {
        try (JarFile jar = new JarFile("libs/RTG-Ariamis-dev.jar")) {
            ClassNode node = new ClassNode();
            try(InputStream in=jar.getInputStream(jar.getJarEntry("rtg/RTG.class"))) {
                new ClassReader(in).accept(node,0);
            }
            int verified=0;
            for(MethodNode method:node.methods)if(method.name.equals("preInit"))
                for(AbstractInsnNode i:method.instructions.toArray())if(i instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)i;
                    if(!call.owner.equals("net/minecraft/world/gen/structure/MapGenStructureIO"))continue;
                    boolean exists=false;
                    for(java.lang.reflect.Method target:net.minecraft.world.gen.structure.MapGenStructureIO.class.getDeclaredMethods())
                        if(target.getName().equals(call.name) && org.objectweb.asm.Type.getMethodDescriptor(target).equals(call.desc))exists=true;
                    if(!exists)throw new AssertionError("RTG dev linkage missing: "+call.name+call.desc);
                    verified++;
                }
            if(verified!=2)throw new AssertionError("Expected both RTG structure registrations");
            System.out.println("RTG preInit: both structure registration calls resolve against actual dev Minecraft methods");
        }catch(Exception error){throw new AssertionError("Cannot validate RTG dev linkage",error);}
    }

    private static void checkBundledRtg() {
        try (InputStream in = CompatibilityPatchSmoke.class.getResourceAsStream("/rtg/world/gen/ChunkProviderRTG.class")) {
            ClassNode provider = new ClassNode();
            new ClassReader(in).accept(provider, 0);
            java.util.List<String> stages = new java.util.ArrayList<>();
            for (MethodNode method : provider.methods) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (call.owner.equals("rtg/integration/ChunkExtension") && !call.name.equals("current"))
                        stages.add(method.name + "." + call.name);
                    if (method.name.equals("provideChunk") && call.owner.equals("net/minecraft/world/chunk/Chunk")
                            && call.name.equals("<init>")) stages.add("newChunk");
                    if (method.name.equals("doPopulate") && call.owner.endsWith("/MapGenMineshaft")
                            && call.name.equals("generateStructuresInChunk")) stages.add("vanillaMineshafts");
                }
            }
            if (!stages.equals(java.util.Arrays.asList("provideChunk.prepareTerrain", "provideChunk.prepareMineshafts",
                    "newChunk", "provideChunk.attachTerrain", "vanillaMineshafts", "doPopulate.populateMineshafts")))
                throw new AssertionError("Unexpected RTG extension stages: " + stages);
            System.out.println("RTG source integration stages: " + stages);
        } catch (Exception error) {
            throw new AssertionError("Cannot check active RTG", error);
        }
    }

    private static void checkBukkit(String name, String methodName, String desc, boolean fieldY) {
        ClassNode node = new ClassNode();
        node.version = V1_6;
        node.access = ACC_PUBLIC;
        node.name = name.replace('.', '/');
        node.superName = "java/lang/Object";
        MethodNode method = new MethodNode(ACC_PUBLIC, methodName, desc, null, null);
        if (fieldY) {
            node.fields.add(new org.objectweb.asm.tree.FieldNode(ACC_PRIVATE, "y", "I", null, null));
            method.instructions.add(new VarInsnNode(ALOAD, 0));
            method.instructions.add(new FieldInsnNode(GETFIELD, node.name, "y", "I"));
        } else method.instructions.add(new VarInsnNode(ILOAD, 2));
        method.instructions.add(new IntInsnNode(SIPUSH, 255));
        method.instructions.add(new InsnNode(IAND));
        method.instructions.add(new InsnNode(POP));
        if (desc.endsWith("I")) {
            method.instructions.add(new InsnNode(ICONST_0));
            method.instructions.add(new InsnNode(IRETURN));
        } else {
            method.instructions.add(new InsnNode(ACONST_NULL));
            method.instructions.add(new InsnNode(ARETURN));
        }
        node.methods.add(method);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        ClassNode patched = new ClassNode();
        new ClassReader(new CauldronBukkitTransformer().transform(name, name, writer.toByteArray()))
                .accept(patched, 0);
        for (MethodNode changed : patched.methods)
            for (AbstractInsnNode insn = changed.instructions.getFirst(); insn != null; insn = insn.getNext())
                if (insn.getOpcode() == IAND) throw new AssertionError("Bukkit still masks Y: " + name);
    }
}
