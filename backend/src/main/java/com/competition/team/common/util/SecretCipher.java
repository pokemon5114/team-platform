package com.competition.team.common.util;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 敏感配置加解密工具:AES-256/GCM,密文格式 enc:v1:{Base64(IV + 密文 + 认证标签)}。
 * 通过前缀识别是否已加密,便于兼容历史明文数据。
 */
public final class SecretCipher {

    private static final String PREFIX = "enc:v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecretCipher() {
    }

    /** 由任意长度字符串派生 AES-256 密钥,加入固定用途前缀避免与其他密钥复用 */
    public static SecretKeySpec keyFrom(String secret) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(("team-platform-ai-config:" + secret).getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(hashed, "AES");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("AES 密钥派生失败", e);
        }
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    public static String encrypt(String plain, SecretKeySpec key) {
        if (plain == null || plain.isEmpty()) {
            return plain;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("敏感配置加密失败", e);
        }
    }

    public static String decrypt(String stored, SecretKeySpec key) throws GeneralSecurityException {
        if (!isEncrypted(stored)) {
            return stored;
        }
        byte[] payload = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
        if (payload.length <= IV_LENGTH) {
            throw new GeneralSecurityException("密文格式不合法");
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, payload, 0, IV_LENGTH));
        byte[] plain = cipher.doFinal(payload, IV_LENGTH, payload.length - IV_LENGTH);
        return new String(plain, StandardCharsets.UTF_8);
    }
}
