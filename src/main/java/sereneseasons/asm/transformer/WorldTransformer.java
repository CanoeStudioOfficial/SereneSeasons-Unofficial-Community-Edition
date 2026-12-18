/*******************************************************************************
 * Copyright 2016, the Biomes O' Plenty Team
 *
 * This work is licensed under a Creative Commons Attribution-NonCommercial-NoDerivatives 4.0 International Public License.
 *
 * To view a copy of this license, visit http://creativecommons.org/licenses/by-nc-nd/4.0/.
 ******************************************************************************/
package sereneseasons.asm.transformer;

import java.util.ArrayList;
import java.util.List;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import net.minecraft.launchwrapper.IClassTransformer;
import sereneseasons.asm.SSASMHelper;

public class WorldTransformer implements IClassTransformer
{
    private static final String[] GET_CELESTIAL_ANGLE_NAMES = { "getCelestialAngle", "func_72826_c" };
    private static final String[] GET_SUN_BRIGHTNESS_NAMES = { "getSunBrightness", "func_72971_b" };
    private static final String[] GET_STAR_BRIGHTNESS_NAMES = { "getStarBrightness", "func_72880_h" };
    private static final String[] CAN_SNOW_AT_NAMES = { "canSnowAt", "func_175708_f" };
    private static final String[] CAN_BLOCK_FREEZE_NAMES = { "canBlockFreeze", "func_175670_e" };
    private static final String[] IS_RAINING_AT_NAMES = { "isRainingAt", "func_175727_C" };
    private static final String[] GET_BIOME_NAMES = { "getBiome", "func_180494_b" };

    private static final String WORLD = "net/minecraft/world/World";
    private static final String BLOCK_POS = "net/minecraft/util/math/BlockPos";
    private static final String BIOME = "net/minecraft/world/biome/Biome";
    private static final String SEASON_HELPER = "sereneseasons/season/SeasonASMHelper";
    private static final String CELESTIAL_ANGLE = "sereneseasons/season/SeasonalCelestialAngle";

    private static final String CELESTIAL_ANGLE_DESC = "(Lnet/minecraft/world/World;F)F";
    private static final String BRIGHTNESS_DESC = "(Lnet/minecraft/world/World;F)F";
    private static final String SNOW_FREEZE_DESC = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Z";
    private static final String RAINING_AT_DESC = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z";
    private static final String GET_BIOME_DESC = "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass)
    {
        if (basicClass == null) return null;

        if (transformedName.equals("net.minecraft.world.World"))
        {
            return transformWorld(basicClass);
        }

        return basicClass;
    }

    private byte[] transformWorld(byte[] bytes)
    {
        ClassNode classNode = new ClassNode();
        ClassReader classReader = new ClassReader(bytes);
        classReader.accept(classNode, 0);

        List<String> successfulTransformations = new ArrayList<String>();

        for (MethodNode methodNode : classNode.methods)
        {
            if (SSASMHelper.methodEquals(classNode.name, methodNode, GET_CELESTIAL_ANGLE_NAMES, "(F)F"))
            {
                InsnList insnList = new InsnList();
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insnList.add(new VarInsnNode(Opcodes.FLOAD, 1));
                insnList.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CELESTIAL_ANGLE, "calculateForWorld", CELESTIAL_ANGLE_DESC, false));
                insnList.add(new InsnNode(Opcodes.FRETURN));
                replaceMethod(methodNode, insnList);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
            else if (SSASMHelper.methodEquals(classNode.name, methodNode, CAN_SNOW_AT_NAMES, "(Lnet/minecraft/util/math/BlockPos;Z)Z"))
            {
                InsnList insnList = new InsnList();
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 1));
                insnList.add(new VarInsnNode(Opcodes.ILOAD, 2));
                insnList.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SEASON_HELPER, "canSnowAtInSeason", SNOW_FREEZE_DESC, false));
                insnList.add(new InsnNode(Opcodes.IRETURN));
                replaceMethod(methodNode, insnList);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
            else if (SSASMHelper.methodEquals(classNode.name, methodNode, CAN_BLOCK_FREEZE_NAMES, "(Lnet/minecraft/util/math/BlockPos;Z)Z"))
            {
                InsnList insnList = new InsnList();
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 1));
                insnList.add(new VarInsnNode(Opcodes.ILOAD, 2));
                insnList.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SEASON_HELPER, "canBlockFreezeInSeason", SNOW_FREEZE_DESC, false));
                insnList.add(new InsnNode(Opcodes.IRETURN));
                replaceMethod(methodNode, insnList);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
            else if (SSASMHelper.methodEquals(classNode.name, methodNode, IS_RAINING_AT_NAMES, "(Lnet/minecraft/util/math/BlockPos;)Z"))
            {
                MethodInsnNode invokeMethodNode = SSASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, WORLD, GET_BIOME_NAMES, GET_BIOME_DESC);

                AbstractInsnNode positionLoad = SSASMHelper.getPreviousRealInstruction(invokeMethodNode);
                AbstractInsnNode thisLoad = positionLoad == null ? null : SSASMHelper.getPreviousRealInstruction(positionLoad);

                if (!(thisLoad instanceof VarInsnNode) || thisLoad.getOpcode() != Opcodes.ALOAD)
                {
                    throw new RuntimeException("Failed to locate start of isRainingAt season injection");
                }

                InsnList insnList = new InsnList();
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 1));
                insnList.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SEASON_HELPER, "isRainingAtInSeason", RAINING_AT_DESC, false));
                insnList.add(new InsnNode(Opcodes.IRETURN));

                methodNode.instructions.insertBefore(thisLoad, insnList);
                SSASMHelper.clearNextInstructions(methodNode, thisLoad);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
            else if (SSASMHelper.methodEquals(classNode.name, methodNode, GET_SUN_BRIGHTNESS_NAMES, "(F)F"))
            {
                InsnList insnList = new InsnList();
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insnList.add(new VarInsnNode(Opcodes.FLOAD, 1));
                insnList.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CELESTIAL_ANGLE, "applySunBrightnessForWorld", BRIGHTNESS_DESC, false));
                insnList.add(new InsnNode(Opcodes.FRETURN));
                replaceMethod(methodNode, insnList);
            }
            else if (SSASMHelper.methodEquals(classNode.name, methodNode, GET_STAR_BRIGHTNESS_NAMES, "(F)F"))
            {
                InsnList insnList = new InsnList();
                insnList.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insnList.add(new VarInsnNode(Opcodes.FLOAD, 1));
                insnList.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CELESTIAL_ANGLE, "applyStarBrightnessForWorld", BRIGHTNESS_DESC, false));
                insnList.add(new InsnNode(Opcodes.FRETURN));
                replaceMethod(methodNode, insnList);
            }
        }

        if (successfulTransformations.size() < 4)
        {
            throw new RuntimeException("An error occurred transforming World. Applied transformations: " + successfulTransformations);
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        classNode.accept(writer);
        return writer.toByteArray();
    }

    private static void replaceMethod(MethodNode methodNode, InsnList insnList)
    {
        methodNode.instructions.clear();
        methodNode.tryCatchBlocks.clear();
        methodNode.instructions.add(insnList);
    }
}
