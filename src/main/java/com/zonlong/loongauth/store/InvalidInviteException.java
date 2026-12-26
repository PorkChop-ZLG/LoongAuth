package com.zonlong.loongauth.store;

import java.sql.SQLException;

/** Keep invalid, expired, consumed, revoked and mismatched invitations indistinguishable. */
public final class InvalidInviteException extends SQLException {
    public InvalidInviteException() {
        super("Invitation is unavailable for this registration");
    }
}
