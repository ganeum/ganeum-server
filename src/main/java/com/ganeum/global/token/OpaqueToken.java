package com.ganeum.global.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/** DB가 유출돼도 쓸 수 없도록 원문 대신 {@link #hash}만 저장한다. */
public final class OpaqueToken {

    private static final int RANDOM_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private OpaqueToken() {}

    public static String generate(String prefix) {
        byte[] randomBytes = new byte[RANDOM_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(randomBytes);
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
