/*******************************************************************************
 * Copyright 2016, the Biomes O' Plenty Team
 *
 * This work is licensed under a Creative Commons Attribution-NonCommercial-NoDerivatives 4.0 International Public License.
 *
 * To view a copy of this license, visit http://creativecommons.org/licenses/by-nc-nd/4.0/.
 ******************************************************************************/
package sereneseasons.asm;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public class ASMHelper
{
    public static boolean methodEquals(MethodNode methodNode, String[] names, String desc)
    {
        boolean nameMatches = false;

        for (String name : names)
        {
            if (methodNode.name.equals(name))
            {
                nameMatches = true;
                break;
            }
        }

        return nameMatches && methodNode.desc.equals(desc);
    }

    public static void clearNextInstructions(MethodNode methodNode, AbstractInsnNode insnNode)
    {
        Iterator<AbstractInsnNode> iterator = methodNode.instructions.iterator(methodNode.instructions.indexOf(insnNode));

        while (iterator.hasNext())
        {
            iterator.next();
            iterator.remove();
        }
    }

    public static MethodInsnNode getUniqueMethodInsnNode(MethodNode methodNode, int opcode, String owner, String[] names, String desc)
    {
        List<MethodInsnNode> matchedMethodNodes = matchMethodInsnNodes(methodNode, opcode, owner, names, desc);

        if (matchedMethodNodes.isEmpty()) throw new RuntimeException("No method instruction node found in " + methodNode.name + methodNode.desc + " matching " + owner + " " + names[0] + " " + desc);
        if (matchedMethodNodes.size() > 1) throw new RuntimeException("Multiple method instruction nodes found in " + methodNode.name + methodNode.desc + " matching " + owner + " " + names[0] + " " + desc);

        return matchedMethodNodes.get(0);
    }

    public static List<MethodInsnNode> matchMethodInsnNodes(MethodNode methodNode, int opcode, String owner, String[] names, String desc)
    {
        ArrayList<MethodInsnNode> matches = new ArrayList<MethodInsnNode>();

        for (AbstractInsnNode insnNode : methodNode.instructions.toArray())
        {
            if (insnNode instanceof MethodInsnNode && insnNode.getOpcode() == opcode)
            {
                MethodInsnNode methodInsnNode = (MethodInsnNode) insnNode;

                if (methodInsnNode.owner.equals(owner) && matchesName(methodInsnNode.name, names) && methodInsnNode.desc.equals(desc))
                {
                    matches.add(methodInsnNode);
                }
            }
        }

        return matches;
    }

    public static boolean matchesName(String name, String[] names)
    {
        for (String candidate : names)
        {
            if (candidate.equals(name))
            {
                return true;
            }
        }

        return false;
    }

    public static AbstractInsnNode getPreviousRealInstruction(AbstractInsnNode insnNode)
    {
        AbstractInsnNode current = insnNode.getPrevious();

        while (current != null && isPseudoInstruction(current))
        {
            current = current.getPrevious();
        }

        return current;
    }

    public static AbstractInsnNode getNextRealInstruction(AbstractInsnNode insnNode)
    {
        AbstractInsnNode current = insnNode.getNext();

        while (current != null && isPseudoInstruction(current))
        {
            current = current.getNext();
        }

        return current;
    }

    public static boolean isPseudoInstruction(AbstractInsnNode insnNode)
    {
        return insnNode instanceof LabelNode || insnNode instanceof LineNumberNode || insnNode instanceof FrameNode;
    }
}
