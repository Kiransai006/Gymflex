package com.gymflex.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.RSAKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** RS256 signing key. Only this service holds the private half; others fetch the public half as JWKS. */
final class JwtKeys {
    private static final Logger log = LoggerFactory.getLogger(JwtKeys.class);

    private JwtKeys() {}

    static RSAKey load(String pemFile, boolean allowEphemeral)
            throws GeneralSecurityException, IOException, JOSEException {
        if (pemFile != null && !pemFile.isBlank()) {
            String base64 = Files.readString(Path.of(pemFile))
                    .replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            KeyFactory factory = KeyFactory.getInstance("RSA");
            var privateKey = (RSAPrivateCrtKey) factory.generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
            var publicKey = (RSAPublicKey) factory.generatePublic(
                    new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
            return new RSAKey.Builder(publicKey).privateKey(privateKey).keyIDFromThumbprint().build();
        }
        if (!allowEphemeral) {
            throw new IllegalStateException("Set JWT_PRIVATE_KEY_FILE (or JWT_ALLOW_EPHEMERAL_KEY=true for development)");
        }
        log.warn("Using an ephemeral signing key. Tokens stop working when this service restarts.");
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        return new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey(pair.getPrivate()).keyIDFromThumbprint().build();
    }
}
