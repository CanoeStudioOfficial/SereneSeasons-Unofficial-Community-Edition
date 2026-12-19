package sereneseasons.asm.transformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import net.minecraft.launchwrapper.IClassTransformer;

public class DSurroundWeatherTransformer implements IClassTransformer
{
    private static final String SEASON_INFO_SERENE_SEASONS = "org.orecruncher.dsurround.capabilities.season.SeasonInfoSereneSeasons";
    private static final String SEASON_INFO = "org/orecruncher/dsurround/capabilities/season/SeasonInfo";
    private static final String PRECIPITATION_TYPE = "org/orecruncher/dsurround/capabilities/season/PrecipitationType";
    private static final String BIOME_INFO = "org/orecruncher/dsurround/registry/biome/BiomeInfo";
    private static final String CLIENT_CHUNK_CACHE = "org/orecruncher/lib/chunk/ClientChunkCache";
    private static final String BLOCK_ACCESS_EX = "org/orecruncher/lib/chunk/IBlockAccessEx";
    private static final String BIOME_UTIL = "org/orecruncher/dsurround/registry/biome/BiomeUtil";
    private static final String CLIENT_WEATHER_HELPER = "sereneseasons/season/ClientWeatherHelper";

    private static final String GET_PRECIPITATION_TYPE_DESC = "(Lnet/minecraft/util/math/BlockPos;Lorg/orecruncher/dsurround/registry/biome/BiomeInfo;)Lorg/orecruncher/dsurround/capabilities/season/PrecipitationType;";
    private static final String PRECIPITATION_TYPE_DESC = "Lorg/orecruncher/dsurround/capabilities/season/PrecipitationType;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass)
    {
        if (basicClass == null || !SEASON_INFO_SERENE_SEASONS.equals(transformedName))
        {
            return basicClass;
        }

        return transformSeasonInfo(basicClass);
    }

    private byte[] transformSeasonInfo(byte[] bytes)
    {
        ClassNode classNode = new ClassNode();
        new ClassReader(bytes).accept(classNode, 0);
        boolean transformed = false;

        for (MethodNode methodNode : classNode.methods)
        {
            if ("getPrecipitationType".equals(methodNode.name) && GET_PRECIPITATION_TYPE_DESC.equals(methodNode.desc))
            {
                rebuildGetPrecipitationType(methodNode);
                transformed = true;
                break;
            }
        }

        if (!transformed)
        {
            return bytes;
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES)
        {
            @Override
            protected String getCommonSuperClass(String type1, String type2)
            {
                return "java/lang/Object";
            }
        };
        classNode.accept(writer);
        return writer.toByteArray();
    }

    private void rebuildGetPrecipitationType(MethodNode methodNode)
    {
        methodNode.instructions.clear();
        methodNode.tryCatchBlocks.clear();
        methodNode.localVariables.clear();
        if (methodNode.visibleLocalVariableAnnotations != null) methodNode.visibleLocalVariableAnnotations.clear();
        if (methodNode.invisibleLocalVariableAnnotations != null) methodNode.invisibleLocalVariableAnnotations.clear();

        LabelNode start = new LabelNode();
        LabelNode haveBiomeInfo = new LabelNode();
        LabelNode returnType = new LabelNode();
        LabelNode returnNone = new LabelNode();
        LabelNode biomeResolved = new LabelNode();
        LabelNode allowPrecipitation = new LabelNode();

        InsnList insns = methodNode.instructions;
        insns.add(start);

        // PrecipitationType type = super.getPrecipitationType(pos, biomeInfo);
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 2));
        insns.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, SEASON_INFO, "getPrecipitationType", GET_PRECIPITATION_TYPE_DESC, false));
        insns.add(new VarInsnNode(Opcodes.ASTORE, 3));

        // Preserve NONE and DUST (e.g. dust storms in arid biomes).
        insns.add(new VarInsnNode(Opcodes.ALOAD, 3));
        insns.add(new FieldInsnNode(Opcodes.GETSTATIC, PRECIPITATION_TYPE, "NONE", PRECIPITATION_TYPE_DESC));
        insns.add(new JumpInsnNode(Opcodes.IF_ACMPEQ, returnType));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 3));
        insns.add(new FieldInsnNode(Opcodes.GETSTATIC, PRECIPITATION_TYPE, "DUST", PRECIPITATION_TYPE_DESC));
        insns.add(new JumpInsnNode(Opcodes.IF_ACMPEQ, returnType));

        // Resolve BiomeInfo when caller passed null.
        insns.add(new VarInsnNode(Opcodes.ALOAD, 2));
        insns.add(new JumpInsnNode(Opcodes.IFNONNULL, haveBiomeInfo));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_CHUNK_CACHE, "instance", "()L" + BLOCK_ACCESS_EX + ";", false));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insns.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, BLOCK_ACCESS_EX, "func_180494_b", "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;", true));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BIOME_UTIL, "getBiomeData", "(Lnet/minecraft/world/biome/Biome;)L" + BIOME_INFO + ";", false));
        insns.add(new VarInsnNode(Opcodes.ASTORE, 2));
        insns.add(haveBiomeInfo);

        // Biome biome = biomeInfo.getBiome();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 2));
        insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BIOME_INFO, "getBiome", "()Lnet/minecraft/world/biome/Biome;", false));
        insns.add(new VarInsnNode(Opcodes.ASTORE, 4));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 4));
        insns.add(new JumpInsnNode(Opcodes.IFNONNULL, biomeResolved));
        insns.add(new JumpInsnNode(Opcodes.GOTO, returnType));
        insns.add(biomeResolved);

        // Respect SereneSeasons seasonal/dry-biome/API precipitation rules.
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, SEASON_INFO, "getWorld", "()Lnet/minecraft/world/World;", false));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 4));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_WEATHER_HELPER, "shouldAllowPrecipitation", "(Lnet/minecraft/world/World;Lnet/minecraft/world/biome/Biome;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, allowPrecipitation));
        insns.add(new JumpInsnNode(Opcodes.GOTO, returnNone));
        insns.add(allowPrecipitation);

        insns.add(returnType);
        insns.add(new VarInsnNode(Opcodes.ALOAD, 3));
        insns.add(new InsnNode(Opcodes.ARETURN));
        insns.add(returnNone);
        insns.add(new FieldInsnNode(Opcodes.GETSTATIC, PRECIPITATION_TYPE, "NONE", PRECIPITATION_TYPE_DESC));
        insns.add(new InsnNode(Opcodes.ARETURN));

        methodNode.maxLocals = Math.max(methodNode.maxLocals, 5);
    }
}
