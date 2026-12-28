package com.zonlong.loongauth;

import com.zonlong.loongauth.api.AuthEvents.*;
import com.zonlong.loongauth.api.AuthState;
import com.zonlong.loongauth.guard.Guard;
import com.zonlong.loongauth.store.*;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import static com.zonlong.loongauth.api.AuthState.*;

final class Login {
    final AuthServer s;
    final UUID id;
    final String name, ip;
    ServerPlayer player;
    AuthState state = CHECKING;
    volatile boolean closed;
    volatile boolean noTicket;
    private final LoginView display = new LoginView();
    private volatile long deadline;
    private long nextAttempt, requestAt;
    private boolean registering;
    private volatile int generation;
    private boolean changing;

    Login(AuthServer server, ServerPlayer p) {
        s = server;
        player = p;
        id = p.getUUID();
        name = p.getGameProfile().getName();
        ip = AuthServer.address(p);
    }

    void log(String event) {
        String address = s.cfg.showInLogs() && !ip.isEmpty() ? " ip=" + ip : "";
        AuthServer.LOG.info("LoongAuth player={} {}{}",name,event,address);
    }

    private void detail(String event) {
        if (s.cfg.detailed()) log(event);
    }

    boolean canResume() {
        return s.cfg.sessions() && !ip.isBlank()
            && (s.cfg.allowOperators() || !s.server.getPlayerList().isOp(player.getGameProfile()));
    }

    private boolean current() {
        return !closed && !s.stopping && s.online.get(id) == this && player.connection.getConnection().isConnected();
    }

    private <T> void async(String phase, AuthServer.Query<T> action, Consumer<T> result) {
        requestAt = AuthServer.now();
        long queued = requestAt;
        int request = generation;
        s.submit(db -> {
            if (closed || request != generation) return null;
            long start = AuthServer.now();
            try {
                return action.run(db);
            } finally {
                if (s.cfg.detailed()) log(phase + " queueMs=" + (start-queued)
                        + " workerMs=" + (AuthServer.now()-start));
            }
        }).whenCompleteAsync((value,error) -> {
            if (!current() || request != generation) return;
            changing = false;
            if (state != AUTHENTICATED && AuthServer.now() >= deadline) { deny("timeout"); return; }
            if (error == null) { result.accept(value); return; }
            Throwable t = AuthServer.cause(error);
            if (t instanceof IdentityConflictException) deny("conflict");
            else if (t instanceof InvalidInviteException) failed(PENDING_REGISTER,"invalidcode");
            else if (t instanceof RejectedExecutionException) deny("busy");
            else {
                AuthServer.LOG.error("Authentication storage operation failed ({})",t.getClass().getSimpleName());
                deny("unavailable");
            }
        },s.server);
    }

    void check() {
        detail("checking account");
        Guard.freeze(player);
        deadline = AuthServer.now() + s.cfg.loginSeconds()*1000L;
        boolean ticket = s.sessions.consume(id,ip,AuthServer.now()) && canResume();
        if (limited()) return;
        record Lookup(Account account, boolean resumed) {}
        async("lookup",db -> {
            Account a = db.find(id,name).orElse(null);
            boolean resume = a != null && !a.resetting() && ticket && !noTicket && !closed && s.cfg.sessions()
                    && AuthServer.now() < deadline;
            if (resume) db.markAuthenticated(id,ip,s.cfg.maxEntriesPerAccount());
            return new Lookup(a,resume);
        }, result -> {
            Account a = result.account();
            if (a == null) {
                if (s.cfg.registration().equals("CLOSED")) deny("closed");
                else waitFor(PENDING_REGISTER);
            } else if (a.resetting()) waitFor(PENDING_RESET);
            else if (result.resumed() && !noTicket && canResume()) complete(Reason.SESSION);
            else waitFor(PENDING_LOGIN);
        });
    }

    private void waitFor(AuthState target) {
        s.pending.add(this);
        registering = target == PENDING_REGISTER;
        state = target;
        detail("waiting " + target);
        nextAttempt = 0;
        deadline = AuthServer.now() + 1000L * (target == PENDING_REGISTER ? s.cfg.registerSeconds() : s.cfg.loginSeconds());
    }

    void tick(long now) {
        if (state == AUTHENTICATED || !current()) return;
        if (now >= deadline) { deny("timeout"); return; }
        if (state == PENDING_REGISTER && s.cfg.registration().equals("CLOSED")) { deny("closed"); return; }
        Guard.tick(player);
        if (state == CHECKING || state == AUTHENTICATING) {
            if (now-requestAt >= 300)
                display.update(player,s.cfg,s.lang,"working",registering,now,deadline);
            return;
        }
        String key = switch (state) {
            case PENDING_REGISTER -> s.cfg.registration().equals("INVITE") ? "invite" : "register";
            case PENDING_RESET -> "reset";
            default -> "login";
        };
        display.update(player,s.cfg,s.lang,key,registering,now,deadline);
    }

    void logout(Exit reason, boolean reset) {
        s.payloads.revoke(player.connection);
        boolean wasOnline = state == AUTHENTICATED;
        generation++;
        changing = false;
        noTicket = true;
        s.sessions.revoke(id);
        waitFor(reset ? PENDING_RESET : PENDING_LOGIN);
        Guard.freeze(player);
        if (wasOnline) {
            log("logged out " + reason);
            NeoForge.EVENT_BUS.post(new PlayerLogoutEvent(player,reason));
        }
        s.tell(player,"loggedout");
    }

    void deny(String key) {
        if (closed) return;
        s.payloads.revoke(player.connection);
        s.pending.remove(this);
        if (key.equals("timeout")) key = registering ? "v11.register.timeout" : "v11.login.timeout";
        log("denied " + key);
        noTicket = true;
        closed = true;
        s.sessions.revoke(id);
        display.clear(player);
        player.connection.disconnect(s.message(player,key));
    }

    private boolean limited() {
        if (s.sessions.failures(id,ip,AuthServer.now()) < s.cfg.maxFailures()) return false;
        deny("cooldown");
        return true;
    }

    private void failed(AuthState back,String key) {
        state = back;
        long now = AuthServer.now();
        int left = s.cfg.maxFailures()-s.sessions.fail(id,name,ip,now,s.cfg.cooldownMinutes());
        detail("failed " + key + " remaining=" + Math.max(0,left));
        if (left <= 0) deny("cooldown");
        else {
            if (key.equals("wrong")) {
                display.wrong(left,now);
                s.tell(player,"v11.wrong.chat","attempts",left);
            } else {
                s.tell(player,key);
                s.tell(player,"wrong.hint","attempts",left);
            }
        }
    }

    private boolean validNew(String value,String confirm) {
        int length = value.codePointCount(0,value.length());
        if (!value.equals(confirm)) s.tell(player,"mismatch");
        else if (length < s.cfg.minLength() || length > s.cfg.maxLength() || value.codePoints().anyMatch(Character::isWhitespace))
            s.tell(player,"length","min_length",s.cfg.minLength(),"max_length",s.cfg.maxLength());
        else if (name.equalsIgnoreCase(value) || value.equalsIgnoreCase("password")
                || value.equals("12345678") || value.codePoints().distinct().limit(2).count()==1) s.tell(player,"weak");
        else return true;
        return false;
    }

    void execute(String cmd,String[] args) {
        if (!current()) return;
        if (cmd.equals("logout") && args.length == 0 && state == AUTHENTICATED) {
            logout(Exit.LOGOUT,false);
            return;
        }
        if (changing || state == CHECKING || state == AUTHENTICATING || AuthServer.now() < nextAttempt) {
            s.tell(player,"busy");
            return;
        }
        if (limited()) return;
        if (state != AUTHENTICATED && AuthServer.now() >= deadline) { deny("timeout"); return; }
        if (cmd.equals("register") && state == PENDING_REGISTER) {
            String policy = s.cfg.registration();
            if (policy.equals("CLOSED")) { deny("closed"); return; }
            boolean invite = policy.equals("INVITE");
            if (args.length != (invite ? 3 : 2)) { LoginView.prompt(player,s.cfg,s.lang,invite ? "invite" : "register"); return; }
            if (!validNew(args[0],args[1])) return;
            begin();
            boolean auto = s.cfg.autoLogin();
            async("register",db -> {
                String hash = Passwords.hash(args[0]);
                if (closed || !policy.equals(s.cfg.registration()) || AuthServer.now() >= deadline) return false;
                db.register(id,name,hash,invite ? args[2] : null,ip,auto,s.cfg.maxEntriesPerAccount());
                return true;
            }, ok -> {
                if (!ok) { deny("closed"); return; }
                NeoForge.EVENT_BUS.post(new PlayerRegisterEvent(player));
                if (s.cfg.firstSpawn() && s.firstSpawn != null && !s.firstSpawn.place(player)) {
                    AuthServer.LOG.warn("Cannot place player {} at the configured first spawn",id);
                    s.tell(player,"spawnfailed");
                }
                if (auto) complete(Reason.REGISTER);
                else {
                    log("registered, awaiting login");
                    s.tell(player,"v11.registered.manual");
                    Guard.freeze(player);
                    waitFor(PENDING_LOGIN);
                }
            });
        } else if (cmd.equals("login") && state == PENDING_LOGIN && args.length == 1) {
            begin();
            async("login",db -> {
                Account account = db.find(id,name).orElseThrow();
                if (account.resetting() || !Passwords.matches(args[0],account.hash())) return false;
                if (closed || AuthServer.now() >= deadline) return false;
                db.markAuthenticated(id,ip,s.cfg.maxEntriesPerAccount());
                return true;
            }, ok -> {
                if (ok) complete(Reason.LOGIN);
                else failed(PENDING_LOGIN,"wrong");
            });
        } else if (cmd.equals("reset") && state == PENDING_RESET && args.length == 3) {
            if (!validNew(args[1],args[2])) return;
            begin();
            async("reset",db -> {
                String hash = Passwords.hash(args[1]);
                if (closed || AuthServer.now() >= deadline) return false;
                return db.resetAndAuthenticate(id,args[0],hash,ip,s.cfg.maxEntriesPerAccount());
            }, ok -> {
                if (ok) complete(Reason.RESET);
                else failed(PENDING_RESET,"invalidcode");
            });
        } else if (cmd.equals("changepassword") && state == AUTHENTICATED && args.length == 2) {
            if (!validNew(args[1],args[1])) return;
            changing = true;
            noTicket = true;
            nextAttempt = AuthServer.now()+750;
            s.sessions.revoke(id);
            async("change-password",db -> {
                Account a = db.find(id,name).orElseThrow();
                return !a.resetting() && Passwords.matches(args[0],a.hash())
                    && db.change(id,a.hash(),Passwords.hash(args[1]));
            }, ok -> {
                if (ok) {
                    s.sessions.unlock(id);
                    log("password changed");
                    s.tell(player,"changed");
                } else failed(AUTHENTICATED,"wrong");
            });
        } else if (cmd.equals("login") && state == PENDING_LOGIN) {
            LoginView.prompt(player,s.cfg,s.lang,"login");
        } else s.tell(player,state == AUTHENTICATED && cmd.equals("login") ? "loaded" : "usage");
    }

    private void begin() {
        state = AUTHENTICATING;
        nextAttempt = AuthServer.now()+750;
    }

    private void complete(Reason reason) {
        s.sessions.unlock(id);
        noTicket = reason == Reason.RESET;
        display.clear(player);
        Guard.release(player);
        s.pending.remove(this);
        state = AUTHENTICATED;
        s.payloads.allow(player.connection);
        log("authenticated " + reason);
        nextAttempt = 0;
        String message = switch (reason) {
            case SESSION -> "resumed";
            case REGISTER -> "v11.registered";
            case LOGIN -> "v11.signedin";
            case RESET -> "v11.reset.done";
        };
        var feedback = s.message(player,message,"player",name);
        player.displayClientMessage(feedback,s.cfg.actionBar());
        if (reason == Reason.LOGIN) NeoForge.EVENT_BUS.post(new PlayerLoginEvent(player));
        if (reason == Reason.SESSION) NeoForge.EVENT_BUS.post(new PlayerSessionRestoreEvent(player));
        NeoForge.EVENT_BUS.post(new PlayerAuthenticatedEvent(player,reason));
    }
}
