package com.vigilmod;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
        event.getDispatcher().register(root);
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
