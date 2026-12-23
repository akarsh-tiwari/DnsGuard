package com.example.helpers;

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

public final class EncryptedBackupHelper {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "dnsguard_master_aes256_gcm";
    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int PBKDF2_ITERATIONS = 120_000;

    private EncryptedBackupHelper() {}

    public static String encryptWithPassphrase(String plaintextJson, String passphrase) throws Exception {
        if (passphrase == null || passphrase.length() < 6) {
            throw new IllegalArgumentException("Passphrase must be at least 6 characters.");
        }
        SecureRandom rng = new SecureRandom();
        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        rng.nextBytes(salt);
        rng.nextBytes(iv);

        SecretKey key = deriveKey(passphrase, salt);
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] ct = cipher.doFinal(plaintextJson.getBytes(StandardCharsets.UTF_8));

        JSONObject env = new JSONObject();
        env.put("format", "dnsguard-backup-v1");
        env.put("kdf", "PBKDF2WithHmacSHA256");
        env.put("iterations", PBKDF2_ITERATIONS);
        env.put("cipher", "AES-256-GCM");
        env.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        env.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
        env.put("ciphertext", Base64.encodeToString(ct, Base64.NO_WRAP));
        return env.toString(2);
    }

    public static String decryptWithPassphrase(String envelopeJson, String passphrase) throws Exception {
        JSONObject env = new JSONObject(envelopeJson);
        byte[] salt = Base64.decode(env.getString("salt"), Base64.NO_WRAP);
        byte[] iv = Base64.decode(env.getString("iv"), Base64.NO_WRAP);
        byte[] ct = Base64.decode(env.getString("ciphertext"), Base64.NO_WRAP);
        SecretKey key = deriveKey(passphrase, salt);
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
    }

    public static String encryptKeystoreSecret(String plaintext) throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        SecretKey key;
        if (ks.containsAlias(KEY_ALIAS)) {
            key = (SecretKey) ks.getKey(KEY_ALIAS, null);
        } else {
            KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
            gen.init(new KeyGenParameterSpec.Builder(
                    KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            key = gen.generateKey();
        }
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.ENCRYPT_MODE, key);
        JSONObject obj = new JSONObject();
        obj.put("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP));
        obj.put("ct", Base64.encodeToString(cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP));
        return obj.toString();
    }

    private static SecretKey deriveKey(String passphrase, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec = new PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256);
        return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
    }
}
