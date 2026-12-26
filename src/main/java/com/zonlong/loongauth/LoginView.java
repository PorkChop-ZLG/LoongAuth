package com.zonlong.loongauth;

import com.zonlong.loongauth.config.Messages;
import com.zonlong.loongauth.config.Settings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;

/** Once a connection leaves the waiting state this view is never refreshed. */
final class LoginView {
    private boolean sentTitle;
    private boolean sentBar;
    private long nextTitle, nextChat, nextBar, errorUntil;
    private int tries;
    private String lastKey = "";

    void wrong(int remaining,long now) {
        tries = remaining;
        errorUntil = now + 1800;
        nextTitle = 0;
    }

    static void prompt(ServerPlayer p, Settings cfg, Messages lang, String key) {
        String locale = p.getLanguage();
        String prefix = switch (key) {
            case "login" -> "/login ";
            case "reset" -> "/loongauth reset ";
            default -> "/register ";
        };
        // Only suggest the fixed verb. No translated text, codes or player inputs enter the command.
        String marker = "\u0000";
        String text = lang.text(locale,"v11."+key+".chat","command",marker,"min_length",cfg.minLength());
        String[] parts = text.split(marker,-1);
        var line = Component.literal(parts[0]).withStyle(ChatFormatting.GREEN);
        for (int i = 1; i < parts.length; i++) {
            line.append(Component.literal(lang.text(locale,"v11."+key+".usage"))
                    .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,prefix))));
            line.append(parts[i]);
        }
        p.sendSystemMessage(line);
    }

    void update(ServerPlayer p, Settings cfg, Messages lang, String key, boolean registering, long now, long deadline) {
        String locale = p.getLanguage();
        if (key.equals("working")) errorUntil = 0;
        else if (now < errorUntil) key = "wrong";
        var color = switch (key) {
            case "wrong" -> ChatFormatting.RED;
            case "register","invite" -> ChatFormatting.GOLD;
            default -> ChatFormatting.AQUA;
        };
        boolean change = !key.equals(lastKey);
        boolean hint = !key.equals("working") && !key.equals("wrong");
        if ((change || now >= nextChat) && hint && (cfg.chat() || !cfg.subtitle())) {
            prompt(p,cfg,lang,key);
            nextChat = cfg.chatReminderSeconds() == 0 ? Long.MAX_VALUE : now+cfg.chatReminderSeconds()*1000L;
        }
        if (change && key.equals("working") && !cfg.title() && !cfg.subtitle()) {
            p.sendSystemMessage(Component.literal(lang.text(locale,"working")));
        }
        if (cfg.title() || cfg.subtitle()) {
            if (change || now >= nextTitle) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(0,20,0));
                p.connection.send(new ClientboundSetSubtitleTextPacket(cfg.subtitle()
                    ? Component.literal(lang.text(locale,key+".hint","attempts",tries)).withStyle(ChatFormatting.WHITE)
                    : Component.empty()));
                p.connection.send(new ClientboundSetTitleTextPacket(cfg.title()
                    ? Component.literal(lang.text(locale,key)).withStyle(color) : Component.empty()));
                sentTitle = true;
                nextTitle = now+500;
            }
        } else if (sentTitle) {
            p.connection.send(new ClientboundClearTitlesPacket(true));
            sentTitle = false;
        }
        if (sentBar && !cfg.actionBar()) {
            p.displayClientMessage(Component.empty(),true);
            sentBar = false;
        }
        if (cfg.actionBar() && (change || now >= nextBar)) {
            long remaining = Math.max(0, (deadline - now + 999) / 1000);
            String clock = (remaining < 600 ? "0" : "") + (remaining / 60)
                    + ":" + (remaining % 60 < 10 ? "0" : "") + (remaining % 60);
            String timer = registering ? "v11.register.timer" : "v11.login.timer";
            p.displayClientMessage(Component.literal(lang.text(locale,timer,"time",clock))
                .withStyle(remaining <= 10 ? ChatFormatting.RED
                        : remaining <= 30 ? ChatFormatting.YELLOW : ChatFormatting.WHITE),true);
            nextBar = now+1000;
            sentBar = true;
        }
        lastKey = key;
    }

    void clear(ServerPlayer p) {
        if (sentTitle) p.connection.send(new ClientboundClearTitlesPacket(true));
        if (sentBar) p.displayClientMessage(Component.empty(),true);
        sentBar = sentTitle = false;
        lastKey = "";
        errorUntil = 0;
    }
}
