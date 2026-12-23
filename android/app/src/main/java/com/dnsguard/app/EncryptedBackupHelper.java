package com.dnsguard.app;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Real AES-256-GCM encryption/decryption using:
 * 1) AndroidKeyStore hardware-backed key for local secret storage (e.g. BYOK Gemini key).
 * 2) PBKDF2WithHmacSHA256 passphrase-derived AES-256-GCM envelope for portable encrypted backups.
 */
public final class EncryptedBackupHelper {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "dnsguard_master_aes256_gcm";
    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;
    private static final int SALT_BYTES = 16;
    private static final int PBKDF2_ITERATIONS = 120_000;

    private EncryptedBackupHelper() {}

    public static SecretKey getOrCreateKeystoreKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            return (SecretKey) ks.getKey(KEY_ALIAS, null);
        }
        KeyGenerator keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        keyGenerator.init(spec);
        return keyGenerator.generateKey();
    }

    public static String encryptLocalSecret(String plaintext) throws Exception {
        SecretKey key = getOrCreateKeystoreKey();
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV();
        byte[] ct = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        JSONObject obj = new JSONObject();
        obj.put("alg", "AES-256-GCM-KEYSTORE");
        obj.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
        obj.put("ct", Base64.encodeToString(ct, Base64.NO_WRAP));
        return obj.toString();
    }

    public static String decryptLocalSecret(String envelopeJson) throws Exception {
        JSONObject obj = new JSONObject(envelopeJson);
        byte[] iv = Base64.decode(obj.getString("iv"), Base64.NO_WRAP);
        byte[] ct = Base64.decode(obj.getString("ct"), Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
    }

    public static String encryptWithPassphrase(String plaintextJson, String passphrase) throws Exception {
        if (passphrase == null || passphrase.length() < 6) {
            throw new IllegalArgumentException("Passphrase must be at least 6 characters.");
        }
        SecureRandom rng = new SecureRandom();
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        rng.nextBytes(salt);
        rng.nextBytes(iv);

        SecretKey key = deriveKey(passphrase, salt);
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] cipherBytes = cipher.doFinal(plaintextJson.getBytes(StandardCharsets.UTF_8));

        JSONObject envelope = new JSONObject();
        envelope.put("format", "dnsguard-backup-v1");
        envelope.put("kdf", "PBKDF2WithHmacSHA256");
        envelope.put("iterations", PBKDF2_ITERATIONS);
        envelope.put("cipher", "AES-256-GCM");
        envelope.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        envelope.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
        envelope.put("ciphertext", Base64.encodeToString(cipherBytes, Base64.NO_WRAP));
        return envelope.toString(2);
    }

    public static String decryptWithPassphrase(String envelopeJson, String passphrase) throws Exception {
        JSONObject envelope = new JSONObject(envelopeJson);
        byte[] salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP);
        byte[] iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP);
        byte[] ct = Base64.decode(envelope.getString("ciphertext"), Base64.NO_WRAP);

        SecretKey key = deriveKey(passphrase, salt);
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] plain = cipher.doFinal(ct);
        return new String(plain, StandardCharsets.UTF_8);
    }

    private static SecretKey deriveKey(String passphrase, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec = new PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256);
        byte[] encoded = factory.generateSecret(spec).getEncoded();
        return new SecretKeySpec(encoded, "AES");
    }
}
