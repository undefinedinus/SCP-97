package scp97;

import com.mojang.brigadier.CommandDispatcher;
//? if >=26.4
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import scp97.entity.FamilyEvent;

/** {@code /scp97:reset_cooldown}: lets SCP-97 have a child again right away. */
public final class ResetCooldownCommand {
    private ResetCooldownCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("scp97:reset_cooldown")
            .requires(Commands.hasPermission(/*? if >=26.4 {*/CommandPermissionLevels/*?} else {*//*Commands*//*?}*/.LEVEL_GAMEMASTERS))
            .executes(context -> {
                FamilyEvent.resetCooldown(context.getSource().getServer());
                context.getSource().sendSuccess(() -> Component.translatable("scp97.cooldown.reset"), true);
                return 1;
            }));
    }
}
