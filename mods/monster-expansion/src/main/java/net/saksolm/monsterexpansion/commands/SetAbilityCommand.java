package net.saksolm.monsterexpansion.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.world.entity.Entity;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class SetAbilityCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("monsterability").requires(source -> source.hasPermission(2)))
            .then(
               Commands.argument("targets", EntityArgument.entities())
                  .then(Commands.argument("abilityName", StringArgumentType.word()).executes(SetAbilityCommand::execute))
            )
      );
   }

   private static int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
      // $VF: Couldn't be decompiled
      // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
      // java.lang.NullPointerException: Cannot invoke "org.jetbrains.java.decompiler.struct.gen.VarType.isGeneric()" because "newRet" is null
      //   at org.jetbrains.java.decompiler.modules.decompiler.exps.InvocationExprent.getInferredExprType(InvocationExprent.java:634)
      //   at org.jetbrains.java.decompiler.modules.decompiler.ExprProcessor.getCastedExprent(ExprProcessor.java:966)
      //   at org.jetbrains.java.decompiler.modules.decompiler.exps.AssignmentExprent.toJava(AssignmentExprent.java:154)
      //   at org.jetbrains.java.decompiler.modules.decompiler.ExprProcessor.listToJava(ExprProcessor.java:895)
      //   at org.jetbrains.java.decompiler.modules.decompiler.stats.BasicBlockStatement.toJava(BasicBlockStatement.java:90)
      //   at org.jetbrains.java.decompiler.modules.decompiler.ExprProcessor.jmpWrapper(ExprProcessor.java:833)
      //   at org.jetbrains.java.decompiler.modules.decompiler.stats.SequenceStatement.toJava(SequenceStatement.java:107)
      //   at org.jetbrains.java.decompiler.modules.decompiler.ExprProcessor.jmpWrapper(ExprProcessor.java:833)
      //   at org.jetbrains.java.decompiler.modules.decompiler.stats.IfStatement.toJava(IfStatement.java:241)
      //   at org.jetbrains.java.decompiler.modules.decompiler.ExprProcessor.jmpWrapper(ExprProcessor.java:833)
      //   at org.jetbrains.java.decompiler.modules.decompiler.stats.DoStatement.toJava(DoStatement.java:148)
      //   at org.jetbrains.java.decompiler.modules.decompiler.ExprProcessor.jmpWrapper(ExprProcessor.java:833)
      //   at org.jetbrains.java.decompiler.modules.decompiler.stats.SequenceStatement.toJava(SequenceStatement.java:107)
      //   at org.jetbrains.java.decompiler.modules.decompiler.stats.RootStatement.toJava(RootStatement.java:36)
      //   at org.jetbrains.java.decompiler.main.ClassWriter.writeMethod(ClassWriter.java:1283)
      //
      // Bytecode:
      // 00: aload 0
      // 01: ldc "targets"
      // 03: invokestatic net/minecraft/commands/arguments/EntityArgument.getEntities (Lcom/mojang/brigadier/context/CommandContext;Ljava/lang/String;)Ljava/util/Collection;
      // 06: astore 1
      // 07: aload 0
      // 08: ldc "abilityName"
      // 0a: invokestatic com/mojang/brigadier/arguments/StringArgumentType.getString (Lcom/mojang/brigadier/context/CommandContext;Ljava/lang/String;)Ljava/lang/String;
      // 0d: astore 2
      // 0e: bipush 0
      // 0f: istore 3
      // 10: aload 1
      // 11: invokeinterface java/util/Collection.iterator ()Ljava/util/Iterator; 1
      // 16: astore 4
      // 18: aload 4
      // 1a: invokeinterface java/util/Iterator.hasNext ()Z 1
      // 1f: ifeq c7
      // 22: aload 4
      // 24: invokeinterface java/util/Iterator.next ()Ljava/lang/Object; 1
      // 29: checkcast net/minecraft/world/entity/Entity
      // 2c: astore 5
      // 2e: aload 5
      // 30: instanceof net/saksolm/monsterexpansion/entity/custom/AbstractLargeMonster
      // 33: ifeq c4
      // 36: aload 5
      // 38: checkcast net/saksolm/monsterexpansion/entity/custom/AbstractLargeMonster
      // 3b: astore 6
      // 3d: aload 6
      // 3f: invokevirtual net/saksolm/monsterexpansion/entity/custom/AbstractLargeMonster.getNoneAbility ()Ljava/lang/Enum;
      // 42: invokevirtual java/lang/Enum.getDeclaringClass ()Ljava/lang/Class;
      // 45: invokevirtual java/lang/Class.getEnumConstants ()[Ljava/lang/Object;
      // 48: astore 7
      // 4a: bipush 0
      // 4b: istore 8
      // 4d: aload 7
      // 4f: astore 9
      // 51: aload 9
      // 53: arraylength
      // 54: istore 10
      // 56: bipush 0
      // 57: istore 11
      // 59: iload 11
      // 5b: iload 10
      // 5d: if_icmpge a4
      // 60: aload 9
      // 62: iload 11
      // 64: aaload
      // 65: astore 12
      // 67: aload 12
      // 69: checkcast java/lang/Enum
      // 6c: astore 13
      // 6e: aload 13
      // 70: invokevirtual java/lang/Enum.name ()Ljava/lang/String;
      // 73: aload 2
      // 74: invokevirtual java/lang/String.equalsIgnoreCase (Ljava/lang/String;)Z
      // 77: ifeq 9e
      // 7a: aload 6
      // 7c: aload 13
      // 7e: invokevirtual net/saksolm/monsterexpansion/entity/custom/AbstractLargeMonster.setCurrentAbility (Ljava/lang/Enum;)V
      // 81: aload 0
      // 82: invokevirtual com/mojang/brigadier/context/CommandContext.getSource ()Ljava/lang/Object;
      // 85: checkcast net/minecraft/commands/CommandSourceStack
      // 88: aload 5
      // 8a: aload 13
      // 8c: invokedynamic get (Lnet/minecraft/world/entity/Entity;Ljava/lang/Enum;)Ljava/util/function/Supplier; bsm=java/lang/invoke/LambdaMetafactory.metafactory (Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite; args=[ ()Ljava/lang/Object;, net/saksolm/monsterexpansion/commands/SetAbilityCommand.lambda$execute$1 (Lnet/minecraft/world/entity/Entity;Ljava/lang/Enum;)Lnet/minecraft/network/chat/Component;, ()Lnet/minecraft/network/chat/Component; ]
      // 91: bipush 1
      // 92: invokevirtual net/minecraft/commands/CommandSourceStack.sendSuccess (Ljava/util/function/Supplier;Z)V
      // 95: iinc 3 1
      // 98: bipush 1
      // 99: istore 8
      // 9b: goto a4
      // 9e: iinc 11 1
      // a1: goto 59
      // a4: iload 8
      // a6: ifne c4
      // a9: aload 0
      // aa: invokevirtual com/mojang/brigadier/context/CommandContext.getSource ()Ljava/lang/Object;
      // ad: checkcast net/minecraft/commands/CommandSourceStack
      // b0: aload 2
      // b1: aload 5
      // b3: invokevirtual net/minecraft/world/entity/Entity.getType ()Lnet/minecraft/world/entity/EntityType;
      // b6: invokevirtual net/minecraft/world/entity/EntityType.getDescriptionId ()Ljava/lang/String;
      // b9: invokedynamic makeConcatWithConstants (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String; bsm=java/lang/invoke/StringConcatFactory.makeConcatWithConstants (Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite; args=[ "Ability '\u0001' not found for \u0001" ]
      // be: invokestatic net/minecraft/network/chat/Component.literal (Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;
      // c1: invokevirtual net/minecraft/commands/CommandSourceStack.sendFailure (Lnet/minecraft/network/chat/Component;)V
      // c4: goto 18
      // c7: iload 3
      // c8: ireturn
   }
}
