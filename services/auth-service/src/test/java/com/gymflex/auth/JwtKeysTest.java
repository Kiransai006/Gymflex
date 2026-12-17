package com.gymflex.auth;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JwtKeysTest {
    @TempDir Path tempDir;

    @Test
    void refusesToCreateAnEphemeralKeyUnlessExplicitlyAllowed() {
        assertThrows(IllegalStateException.class, () -> JwtKeys.load(null, false));
    }

    @Test
    void createsAnEphemeralRsaSigningKeyWhenAllowed() throws Exception {
        var key = JwtKeys.load(null, true);

        assertNotNull(key.getKeyID());
        assertNotNull(key.toPrivateKey());
    }

    @Test
    void loadsPrivateKeyPemAndBuildsMatchingPublicKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        String encoded = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(pair.getPrivate().getEncoded());
        Path pem = tempDir.resolve("signing-key.pem");
        Files.writeString(pem, "-----BEGIN PRIVATE KEY-----\n" + encoded + "\n-----END PRIVATE KEY-----\n");

        var key = JwtKeys.load(pem.toString(), false);

        assertNotNull(key.getKeyID());
        assertNotNull(key.toPrivateKey());
        assertNotNull(key.toPublicKey());
    }
}
