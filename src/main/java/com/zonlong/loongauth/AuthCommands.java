package com.zonlong.loongauth;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Identify allowed commands by the actual Brigadier handler, never by a text prefix. */
final class AuthCommands implements Command<CommandSourceStack> {
    private static final Map<String,String> ALIASES = Map.of("la","loongauth","l","login","reg","register","cp","changepassword");
    private final String root;

    private AuthCommands(String root) { this.root = root; }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String literal : new String[]{"register","login","changepassword","logout","loongauth","la","l","reg","cp"}) {
            if (dispatcher.getRoot().getChild(literal) != null) {
                AuthServer.LOG.warn("Command /{} already registered, keeping existing handler",literal);
                continue;
            }
            var handler = new AuthCommands(ALIASES.getOrDefault(literal,literal));
            dispatcher.register(Commands.literal(literal)
                .requires(source -> {
                    var s = LoongAuth.get(source.getServer());
                    return s != null && s.enabled && (!ALIASES.containsKey(literal) || s.aliases);
                }).executes(handler)
                .then(Commands.argument("arguments",StringArgumentType.greedyString()).executes(handler)));
        }
    }

    @Override public int run(CommandContext<CommandSourceStack> ctx) {
        var source = ctx.getSource();
        var s = LoongAuth.get(source.getServer());
        if (s == null || !s.enabled || s.stopping) return 0;
        var player = source.getPlayer();
        // A delegated /execute context must not act as another player's credentials or as console.
        if (source.source != player && (source.source != s.server || player != null)) return 0;
        String[] args = ctx.getNodes().size() > 1
                ? StringArgumentType.getString(ctx,"arguments").split(" +") : new String[0];
        String cmd = root;
        if (root.equals("loongauth")) {
            if (args.length == 0 || args[0].equals("help")) {
                s.admin.help(source);
                return 1;
            }
            if (!args[0].equals("reset")) return s.admin.run(source,args);
            cmd = "reset";
            args = Arrays.copyOfRange(args,1,args.length);
        }
        if (player == null) return 0;
        Login login = s.online.get(player.getUUID());
        if (login == null || login.player != player) {
            s.tell(player,"loaded");
            return 0;
        }
        login.execute(cmd,args);
        return 1;
    }
}
