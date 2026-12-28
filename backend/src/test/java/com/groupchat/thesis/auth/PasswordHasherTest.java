package com.groupchat.thesis.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

  @Test
  void hashAndVerifyRoundTrip() {
    String hash = PasswordHasher.hash("secret123");
    assertTrue(hash.startsWith("pbkdf2$"));
    assertTrue(PasswordHasher.verify("secret123", hash));
    assertFalse(PasswordHasher.verify("wrong", hash));
  }

  @Test
  void randomSaltAndMalformedStoredValue() {
    assertNotEquals(PasswordHasher.hash("same"), PasswordHasher.hash("same"));
    assertFalse(PasswordHasher.verify("same", "not-a-hash"));
    assertFalse(PasswordHasher.verify("same", null));
  }
}
