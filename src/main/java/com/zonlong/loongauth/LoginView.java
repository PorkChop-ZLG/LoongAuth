package com.zonlong.loongauth;

import com.zonlong.loongauth.config.Messages;
import com.zonlong.loongauth.config.Settings;
import net.minecraft.ChatFormatting;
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

    void update(ServerPlayer p, Settings cfg, Messages lang, String key, long now, long deadline) {
        String locale = p.getLanguage();
        if (now < errorUntil) key = "wrong";
        var color = switch (key) {
            case "wrong" -> ChatFormatting.RED;
            case "register","invite" -> ChatFormatting.GOLD;
            default -> ChatFormatting.AQUA;
        };
        boolean change = !key.equals(lastKey);
        boolean hint = !key.equals("working") && !key.equals("wrong");
        if ((change || now >= nextChat) && hint && (cfg.chat() || !cfg.subtitle())) {
            p.sendSystemMessage(Component.literal(lang.text(locale,key+".hint")).withStyle(ChatFormatting.GREEN));
            nextChat = cfg.chatReminderSeconds() == 0 ? Long.MAX_VALUE : now+cfg.chatReminderSeconds()*1000L;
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
        } else if (sentTitle) clear(p);
        if (cfg.actionBar() && (change || now >= nextBar)) {
            long remaining = Math.max(0, (deadline - now + 999) / 1000);
            p.displayClientMessage(Component.literal(lang.text(locale,"timer","time",remaining))
                .withStyle(remaining <= 10 ? ChatFormatting.RED : ChatFormatting.YELLOW),true);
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
