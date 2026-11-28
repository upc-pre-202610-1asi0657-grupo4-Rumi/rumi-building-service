package com.rumi.buildingmanagement.infrastructure.invitation;

import com.rumi.buildingmanagement.domain.service.GeneratedInvitationToken;
import com.rumi.buildingmanagement.domain.service.InvitationTokenGenerator;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Tokens of 32 random bytes from SecureRandom in URL-safe Base64 without padding (43 characters), stored as
 * their SHA-256 in hexadecimal (64 characters).
 */
@Component
public class SecureInvitationTokenGenerator implements InvitationTokenGenerator {

    static final int TOKEN_BYTES = 32;

    private final SecureRandom random = new SecureRandom();

    @Override
    public GeneratedInvitationToken generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new GeneratedInvitationToken(token, hash(token));
    }

    @Override
    public String hash(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
