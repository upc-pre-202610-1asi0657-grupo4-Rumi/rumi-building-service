package com.rumi.buildingmanagement.infrastructure.invitation;

import com.rumi.buildingmanagement.domain.service.GeneratedInvitationToken;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SecureInvitationTokenGeneratorTest {

    private final SecureInvitationTokenGenerator generator = new SecureInvitationTokenGenerator();

    @Test
    void generatesAUrlSafeTokenOf32RandomBytesWithItsSha256() {
        GeneratedInvitationToken generated = generator.generate();

        assertThat(generated.token()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(generated.hash()).hasSize(64).matches("[0-9a-f]+");
        assertThat(generated.hash()).isEqualTo(generator.hash(generated.token()));
    }

    @Test
    void hashesWithSha256() {
        // SHA-256 of "abc", a standard test vector.
        assertThat(generator.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void neverRepeatsATokenAndNeverPrintsIt() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            GeneratedInvitationToken generated = generator.generate();
            assertThat(tokens.add(generated.token())).isTrue();
            assertThat(generated.toString()).doesNotContain(generated.token());
        }
    }
}
