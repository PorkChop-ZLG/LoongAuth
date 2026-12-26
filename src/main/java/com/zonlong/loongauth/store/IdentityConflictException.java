package com.zonlong.loongauth.store;

import java.sql.SQLException;

/** An existing UUID or normalized name is bound to a different identity. Never offer registration. */
public final class IdentityConflictException extends SQLException {
    public IdentityConflictException() {
        super("Account name and UUID do not match a unique stored identity");
    }
}
