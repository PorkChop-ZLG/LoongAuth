package com.zonlong.loongauth;

import com.google.common.net.InetAddresses;
import com.zonlong.loongauth.api.AuthEvents.Exit;
import com.zonlong.loongauth.store.AccountStore;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.MutableComponent;
import com.zonlong.loongauth.store.Account;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

final class Admin {
    private final AuthServer s;
    private final Map<String,Long> confirmations = new HashMap<>();

    Admin(AuthServer server) { s = server; }

    private boolean owner(CommandSourceStack src) {
        return src.source == s.server || src.getPlayer() != null && s.owner(src.getPlayer());
    }

    private boolean permitted(CommandSourceStack src) {
        if (s.stopping) return false;
        ServerPlayer p = src.getPlayer();
        if (p == null) return src.source == s.server;
        return s.server.getPlayerList().getPlayer(p.getUUID()) == p && s.state(p).allowed()
                && (owner(src) || p.hasPermissions(3));
    }

    void prune(long now) { confirmations.values().removeIf(end -> end <= now); }

    private void send(CommandSourceStack src, String key,Object... args) {
        src.sendSystemMessage(s.message(src.getPlayer(),key,args));
    }

    private void raw(CommandSourceStack src,String text) {
        src.sendSystemMessage(Component.literal(text));
    }

    void help(CommandSourceStack src) {
        ServerPlayer player = src.getPlayer();
        if (player != null) {
            switch (s.state(player)) {
                case PENDING_REGISTER -> LoginView.prompt(player,s.cfg,s.lang,
                        s.cfg.registration().equals("INVITE") ? "invite" : "register");
                case PENDING_LOGIN -> LoginView.prompt(player,s.cfg,s.lang,"login");
                case PENDING_RESET -> LoginView.prompt(player,s.cfg,s.lang,"reset");
                case AUTHENTICATED -> send(src,"signedin.help");
                case EXEMPT -> { }
                default -> send(src,"working.hint");
            }
        }
        if (permitted(src)) {
            send(src,owner(src) ? "adminhelp" : "operator.help");
            send(src,"v11.ip.help");
        }
    }

    private <T> void query(CommandSourceStack src,AuthServer.Query<T> action,Consumer<T> reply) {
        s.submit(action).whenCompleteAsync((value,error) -> {
            if (error != null) AuthServer.LOG.warn("Account management failed ({})",AuthServer.cause(error).getClass().getSimpleName());
            if (!permitted(src)) return;
            AuthServer.LOG.info("LoongAuth operator={} databaseResult={}",src.getTextName(),
                    error != null ? "failed" : value == null || Boolean.FALSE.equals(value) ? "missing" : "ok");
            if (error != null) send(src,"failed");
            else if (value == null || Boolean.FALSE.equals(value)) send(src,"missing");
            else reply.accept(value);
        },s.server);
    }

    private boolean confirm(CommandSourceStack src,String[] a) {
        String command = a[0]+" "+a[1];
        String key = src.getTextName()+"/"+command;
        Long end = confirmations.remove(key);
        long now = AuthServer.now();
        if (a.length == 3 && a[2].equals("confirm") && end != null && now < end) return true;
        confirmations.put(key, now+30000);
        send(src,"confirm","command","/loongauth "+command+" confirm");
        return false;
    }

    int run(CommandSourceStack src,String[] a) {
        if (!permitted(src)) { send(src,"forbidden"); return 0; }
        String action = a[0];
        ServerPlayer actor = src.getPlayer();
        boolean root = owner(src);
        if (!root && switch (action) {
            case "invite","unregister","resetpassword","reload","backup" -> true;
            default -> false;
        }) { send(src,"forbidden"); return 0; }
        try {
            switch (action) {
                case "version" -> raw(src,"LoongAuth " + ModList.get().getModContainerById("loongauth")
                        .orElseThrow().getModInfo().getVersion());
                case "stats" -> query(src,db -> db.count(),count -> send(src,"stats","total",count,"online",
                        s.server.getPlayerCount(),"pending",s.pending.size()));
                case "reload" -> {
                    s.settings(false);
                    send(src,"reloaded");
                }
                case "backup" -> query(src,db -> db.backup(s.cfg.keep()),path -> send(src,"backup","file",path.getFileName()));
                case "setfirstspawn" -> {
                    if (actor == null) { send(src,"usage"); return 0; }
                    var point = FirstSpawn.at(actor);
                    point.write(s.spawnFile);
                    s.firstSpawn = point;
                    send(src,"done");
                }
                case "clearfirstspawn" -> {
                    Files.deleteIfExists(s.spawnFile);
                    s.firstSpawn = null;
                    send(src,"cleared");
                }
                case "invite" -> invite(src,a);
                case "info","ip","iphistory","iplookup","alts" -> {
                    if (!addressQuery(src,a)) return 0;
                }
                case "clearsession","unlock","logout","resetpassword","unregister" -> {
                    if (a.length < 2) { send(src,"usage"); return 0; }
                    if (action.equals("unlock") && s.sessions.unlockName(a[1])) {
                        send(src,"cleared");
                    } else if (action.equals("clearsession") && a[1].equals("all")) {
                        s.sessions.restrict(0);
                        s.online.values().forEach(l -> l.noTicket = true);
                        send(src,"cleared");
                    } else {
                        if ((action.equals("unregister") || action.equals("resetpassword")) && !confirm(src,a)) return 0;
                        query(src,db -> db.byName(a[1]).orElse(null),account -> manage(src,action,account));
                    }
                }
                default -> { send(src,"usage"); return 0; }
            }
            AuthServer.LOG.info("LoongAuth operator={} action={}",src.getTextName(),action);
            return 1;
        } catch (Exception e) {
            AuthServer.LOG.warn("LoongAuth {} failed ({})",action,e.getClass().getSimpleName());
            send(src,"failed");
            return 0;
        }
    }

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private String time(long millis) {
        return millis == 0 ? "—" : TIME.format(Instant.ofEpochMilli(millis));
    }

    private boolean addressQuery(CommandSourceStack src,String[] args) {
        String cmd = args[0];
        boolean single = cmd.equals("info") || cmd.equals("ip");
        if (args.length < 2 || args.length > (single ? 2 : 3) || args[1].length() > 64
                || args[1].codePoints().anyMatch(Character::isISOControl)) {
            send(src,"v11.ip.help");
            return false;
        }
        String input = args[1];
        if (single) {
            query(src,db -> db.profile(input),profile -> describe(src,profile,cmd.equals("ip")));
            return true;
        }
        int page;
        String target;
        try {
            page = args.length == 3 ? Integer.parseInt(args[2]) : 1;
            if (page < 1) throw new IllegalArgumentException();
            target = cmd.equals("iplookup") ? InetAddresses.toAddrString(InetAddresses.forString(input)) : input;
        } catch (IllegalArgumentException badInput) {
            send(src,"v11.ip.help");
            return false;
        }
        query(src,db -> switch (cmd) {
            case "iplookup" -> db.lookup(target,page);
            case "iphistory" -> db.history(target,page);
            default -> db.related(target,page);
        }, result -> renderPage(src,cmd,target,page,result));
        return true;
    }

    private void describe(CommandSourceStack src,AccountStore.Profile profile,boolean addresses) {
        Login login = s.online.get(profile.uuid());
        String state = login == null ? (profile.resetting() ? "RESET" : "OFFLINE") : login.state.name();
        send(src,"account","player",profile.name(),"uuid",profile.uuid(),"state",state);
        if (!addresses) {
            send(src,"v11.account.detail","created",time(profile.created()),"last",time(profile.lastAuth()),
                    "count",profile.count());
            return;
        }
        String unknown = s.message(src.getPlayer(),"v11.ip.unknown").getString();
        privateReply(src,s.message(src.getPlayer(),"v11.ip.detail",
                "current",login == null || login.ip.isEmpty() ? unknown : login.ip,
                "registration",profile.registeredIp() == null ? unknown : profile.registeredIp(),
                "last",profile.lastIp() == null ? unknown : profile.lastIp()));
    }

    private void renderPage(CommandSourceStack src,String cmd,String target,int page,AccountStore.Page result) {
        if (result.entries().isEmpty()) { send(src,"missing"); return; }
        var p = src.getPlayer();
        privateReply(src,s.message(p,"v11.ip.page","query",cmd,"target",target,"page",page));
        for (var row : result.entries()) {
            privateReply(src,s.message(p,"v11."+cmd+".row","label",row.label(),"first",time(row.first()),
                    "last",time(row.last()),"count",row.count()));
        }
        if (cmd.equals("alts")) send(src,"v11.ip.shared");
        if (page > 1 || result.more()) {
            var buttons = Component.empty();
            String command = "/loongauth " + cmd + " " + target + " ";
            if (page > 1) buttons.append(link(p,"v11.previous",command + (page-1)));
            if (result.more()) buttons.append(link(p,"v11.next",command + (page+1)));
            privateReply(src,buttons);
        }
    }

    private MutableComponent link(ServerPlayer p,String key,String command) {
        if (p == null) return Component.literal(command + "  ");
        return Component.literal("[" + s.message(p,key).getString() + "] ")
                .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command)));
    }

    private void manage(CommandSourceStack src,String action,Account a) {
        var l = s.online.get(a.uuid());
        AuthServer.LOG.info("LoongAuth {} target={}",action,a.uuid());
        switch (action) {
            case "unlock" -> {
                s.sessions.unlock(a.uuid());
                send(src,"cleared");
            }
            case "clearsession" -> {
                s.sessions.revoke(a.uuid());
                if (l != null) l.noTicket = true;
                send(src,"cleared");
            }
            case "logout" -> {
                if (l == null || !l.state.allowed()) send(src,"missing");
                else {
                    l.logout(Exit.ADMIN,false);
                    send(src,"done");
                }
            }
            case "resetpassword" -> {
                String code = Passwords.token();
                query(src,db -> {
                    db.beginReset(a.uuid(),code,System.currentTimeMillis()+900000L);
                    return true;
                }, ok -> {
                    s.sessions.revoke(a.uuid());
                    s.sessions.unlock(a.uuid());
                    Login target = s.online.get(a.uuid());
                    if (target != null) target.logout(Exit.ADMIN,true);
                    deliver(src,a.name(),code);
                });
            }
            case "unregister" -> query(src,db -> {
                db.backup(s.cfg.keep());
                return db.delete(a.uuid());
            },ok -> {
                s.sessions.revoke(a.uuid());
                Login target = s.online.get(a.uuid());
                if (target != null) target.deny("closed");
                send(src,"done");
            });
        }
    }

    private void invite(CommandSourceStack src,String[] a) {
        if (a.length == 2 && a[1].equals("list")) {
            query(src,db -> db.invitations(),items -> {
                if (items.isEmpty()) send(src,"noinvite");
                else items.forEach(item -> raw(src,item));
            });
        } else if (a.length == 3 && a[1].equals("create")) {
            String code = Passwords.token();
            long expires = System.currentTimeMillis()+s.cfg.inviteHours()*3600000L;
            query(src,db -> db.invite(a[2],code,expires),id -> {
                raw(src,"#"+id);
                deliver(src,a[2],code);
            });
        } else if (a.length == 3 && a[1].equals("revoke")) {
            long id = Long.parseLong(a[2]);
            query(src,db -> db.revoke(id),ok -> send(src,"cleared"));
        } else send(src,"usage");
    }

    private void deliver(CommandSourceStack src,String name,String code) {
        privateReply(src,s.message(src.getPlayer(),"code","player",name,"code",code));
    }

    // Avoid the server log appender for private results requested at the console.
    private void privateReply(CommandSourceStack src,Component message) {
        if (src.getPlayer() != null) {
            src.getPlayer().sendSystemMessage(message);
        } else if (System.console() != null) {
            System.console().writer().println(message.getString());
            System.console().writer().flush();
        } else {
            OperatorOutput.OUT.println(message.getString());
        }
    }

    private static final class OperatorOutput {
        static final java.io.PrintStream OUT = new java.io.PrintStream(
            new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8);
    }
}
