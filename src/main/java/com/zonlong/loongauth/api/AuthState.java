package com.zonlong.loongauth.api;

public enum AuthState {
    UNKNOWN, CHECKING, PENDING_REGISTER, PENDING_LOGIN, PENDING_RESET, AUTHENTICATING,
    AUTHENTICATED, EXEMPT;

    public boolean allowed() {
        return this == AUTHENTICATED || this == EXEMPT;
    }
}
