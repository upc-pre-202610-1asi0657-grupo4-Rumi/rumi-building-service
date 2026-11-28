package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.domain.service.GeneratedInvitationToken;
import com.rumi.buildingmanagement.domain.service.InvitationTokenGenerator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Predictable tokens ("token-1", "token-2"...) hashed with SHA-256, as the real generator does.
 */
final class FakeInvitationTokenGenerator implements InvitationTokenGenerator {

    private int next = 1;

    @Override
    public GeneratedInvitationToken generate() {
        String token = "token-" + next++;
        return new GeneratedInvitationToken(token, hash(token));
    }

    @Override
    public String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
