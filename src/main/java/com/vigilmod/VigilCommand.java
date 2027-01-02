package com.vigilmod;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Locale;

/** /drenched status | reset | skip | clear | watch | window | scare | hunt  (needs cheats) */
public class VigilCommand {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("drenched").requires(s -> s.hasPermission(2));
        for (String action : new String[]{"status", "reset", "skip", "clear", "watch", "window", "scare", "hunt"}) {
            root.then(Commands.literal(action).executes(c -> run(c.getSource(), action)));
        }
        // /drenched breakblocks [on|off]  (no argument flips it)
        root.then(Commands.literal("breakblocks")
                .executes(c -> breaking(c.getSource(), !VigilConfig.BREAK_BLOCKS.get()))
                .then(Commands.literal("on").executes(c -> breaking(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> breaking(c.getSource(), false))));
        // /drenched blocks        -> flip it
        // /drenched blocks on|off -> set it
        root.then(Commands.literal("blocks")
                .executes(c -> blocks(c.getSource(), !VigilConfig.BREAK_BLOCKS.get()))
                .then(Commands.literal("on").executes(c -> blocks(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> blocks(c.getSource(), false))));
        event.getDispatcher().register(root);
    }

    private static int breaking(CommandSourceStack source, boolean on) {
        VigilConfig.BREAK_BLOCKS.set(on);
        VigilConfig.BREAK_BLOCKS.save();  // remembered after restarting
        source.sendSuccess(() -> Component.literal("Block breaking is now " + (on ? "ON" : "OFF")), true);
        return 1;
    }

    private static int blocks(CommandSourceStack source, boolean on) {
        VigilConfig.BREAK_BLOCKS.set(on);
        VigilConfig.BREAK_BLOCKS.save();  // remembered after a restart
        boolean griefing = source.getLevel().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        String text = !on ? "Block breaking: OFF" : griefing ? "Block breaking: ON"
                : "Block breaking: ON, but also run /gamerule mobGriefing true";
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int run(CommandSourceStack source, String action) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        HauntData data = HauntData.get(p.server);
        long today = p.serverLevel().getDayTime() / 24000L;
        String reply;
        switch (action) {
            case "status" -> reply = "Days watched: " + data.daysKnown(p.getUUID(), today) + " / "
                    + VigilConfig.OBSERVE_DAYS.get() + (HauntDirector.isHunting(p) ? " (hunting)" : " (observing)");
            case "reset" -> { data.set(p.getUUID(), today); reply = "It is only watching again."; }
            case "skip" -> { data.set(p.getUUID(), today - VigilConfig.OBSERVE_DAYS.get()); reply = "It is done waiting."; }
            case "clear" -> { HauntDirector.clear(p); reply = "Cleared."; }
            default -> {
                HauntDirector.clear(p);
                boolean ok = HauntDirector.spawn(p, VigilEntity.Mode.valueOf(action.toUpperCase(Locale.ROOT)));
                reply = ok ? "..." : action.equals("window") ? "No usable window nearby." : "No room to appear here.";
            }
        }
        String text = reply;
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
