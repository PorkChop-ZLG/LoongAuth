package com.zonlong.loongauth;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SessionsTest {
    final Sessions sessions = new Sessions();
    final UUID id = UUID.randomUUID();

    @Test void sessionCanOnlyBeUsedOnce() {
        sessions.issue(id,"A",345,10);
        assertTrue(sessions.consume(id,"A",600344));
        assertFalse(sessions.consume(id,"A",600344));
        sessions.issue(id,"A",345,10);
        assertFalse(sessions.consume(id,"A",600345));
    }
    @Test void changedOrUnknownAddressDoesNotResume() {
        sessions.issue(id,"A",0,1);
        assertFalse(sessions.consume(id,"B",1));
        assertFalse(sessions.consume(id,"A",2));
        sessions.issue(id,"",0,1);
        assertFalse(sessions.consume(id,"",1));
    }
    @Test void shorteningAndExtendingNeverReviveTickets() {
        sessions.issue(id,"A",100,10);
        sessions.restrict(2);
        sessions.restrict(60);
        assertFalse(sessions.consume(id,"A",120100));
        sessions.issue(id,"A",100,10);
        sessions.restrict(0);
        assertFalse(sessions.consume(id,"A",101));
    }
    @Test void manualRevocationAndTimeoutPurge() {
        sessions.issue(id,"A",100,10);
        sessions.revoke(id);
        assertFalse(sessions.consume(id,"A",102));
        sessions.issue(id,"A",100,10);
        sessions.prune(900000);
        assertFalse(sessions.consume(id,"A",103));
    }
    @Test void canUnlockAPendingRegistrationWithoutAnAccount() {
        sessions.fail(id,"Alex","A",0,1);
        assertFalse(sessions.unlockName("Other"));
        assertTrue(sessions.unlockName("alex"));
        assertEquals(0,sessions.failures(id,"A",1));
    }

    @Test void cooldownFollowsAccountAndOriginAcrossReconnects() {
        assertEquals(1,sessions.fail(id,"Alex","A",0,1));
        assertEquals(2,sessions.fail(id,"Alex","A",10,1));
        assertEquals(0,sessions.failures(id,"B",100));
        assertEquals(0,sessions.failures(UUID.randomUUID(),"A",100));
        assertEquals(2,sessions.failures(id,"A",59999));
        assertEquals(0,sessions.failures(id,"A",60010));
        sessions.fail(id,"Alex","A",60011,1);
        sessions.unlock(id);
        assertEquals(0,sessions.failures(id,"A",60012));
    }
}
