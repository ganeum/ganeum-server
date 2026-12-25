package com.ganeum.account.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 겉으로 봐서는 아무 정보도 알 수 없는(opaque) 무작위 문자열 토큰. 안에 회원 번호가 들어 있는 JWT와 달리,
 * 누구의 토큰인지는 DB에서 찾아야 알 수 있다. 비회원 토큰과 refresh 토큰이 이 방식을 쓴다.
 * DB가 유출돼도 토큰으로 쓸 수 없도록, 원래 값이 아니라 {@link #hash 해시}만 저장해야 한다.
 */
final class OpaqueToken {

    private static final int RANDOM_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private OpaqueToken() {}

    static String generate(String prefix) {
        byte[] randomBytes = new byte[RANDOM_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(randomBytes);
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
