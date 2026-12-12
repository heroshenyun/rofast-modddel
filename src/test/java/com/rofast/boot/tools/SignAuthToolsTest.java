package com.rofast.boot.tools;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SignAuthToolsTest {

    @Test
    void genToken_shouldReturnConsistentResult() {
        var token1 = SignAuthTools.genToken("data1", "secret1");
        var token2 = SignAuthTools.genToken("data1", "secret1");
        assertEquals(token1, token2);
    }

    @Test
    void genToken_differentDataDifferentToken() {
        var token1 = SignAuthTools.genToken("data1", "secret1");
        var token2 = SignAuthTools.genToken("data2", "secret1");
        assertNotEquals(token1, token2);
    }

    @Test
    void genToken_differentSecretDifferentToken() {
        var token1 = SignAuthTools.genToken("data1", "secret1");
        var token2 = SignAuthTools.genToken("data1", "secret2");
        assertNotEquals(token1, token2);
    }

    @Test
    void genToken_withTimestampAndContent() {
        var token = SignAuthTools.genToken("partner1", "mySecret", "1700000000", "hello");
        assertNotNull(token);
        assertFalse(token.isEmpty());
    }

    @Test
    void auth_validToken() {
        var secret = "test-secret";
        var timestamp = "1700000000";
        var content = "test-content";
        var partner = "partner-A";
        var token = SignAuthTools.genToken(partner, secret, timestamp, content);
        assertTrue(SignAuthTools.auth(partner, secret, timestamp, token, content));
    }

    @Test
    void auth_invalidToken() {
        assertFalse(SignAuthTools.auth("partner-A", "secret", "123", "wrong-token", "content"));
    }

    @Test
    void genToken_withTntId() {
        var token1 = SignAuthTools.genToken("p1", "tnt1", "secret", "123", "data");
        var token2 = SignAuthTools.genToken("p1", null, "secret", "123", "data");
        assertNotEquals(token1, token2);
    }

    @Test
    void auth_withTntId() {
        var secret = "sec";
        var tntId = "tnt-001";
        var timestamp = "999";
        var content = "payload";
        var partner = "P1";
        var token = SignAuthTools.genToken(partner, tntId, secret, timestamp, content);
        assertTrue(SignAuthTools.auth(partner, tntId, secret, timestamp, token, content));
    }
}
