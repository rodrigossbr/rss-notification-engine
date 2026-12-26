package br.com.rss.notificationengine.adapters.out.security;

import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.ports.out.SecretCryptoPort;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class AesGcmSecretCryptoAdapter implements SecretCryptoPort {

    public static final String ENCRYPTED_PREFIX = "enc:v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int AES_256_KEY_BYTES = 32;

    private final NotificationProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AesGcmSecretCryptoAdapter(NotificationProperties properties) {
        this.properties = properties;
    }

    @Override
    public String encrypt(String plainText) {
        if (plainText == null || plainText.isBlank() || plainText.startsWith(ENCRYPTED_PREFIX)) {
            return plainText;
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, resolveSecretKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherBytes.length);
            buffer.put(iv);
            buffer.put(cipherBytes);

            return ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Falha ao criptografar segredo do provedor.", ex);
        }
    }

    @Override
    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank() || !cipherText.startsWith(ENCRYPTED_PREFIX)) {
            return cipherText;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(cipherText.substring(ENCRYPTED_PREFIX.length()));
            if (decoded.length <= IV_LENGTH_BYTES) {
                throw new IllegalStateException("Segredo criptografado inválido (tamanho insuficiente).");
            }

            ByteBuffer buffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[IV_LENGTH_BYTES];
            buffer.get(iv);
            byte[] encryptedBytes = new byte[buffer.remaining()];
            buffer.get(encryptedBytes);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, resolveSecretKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plainBytes = cipher.doFinal(encryptedBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "Não foi possível descriptografar o segredo do provedor. Verifique NOTIFICATION_CRYPTO_KEY.",
                    ex
            );
        }
    }

    private SecretKeySpec resolveSecretKey() throws GeneralSecurityException {
        String rawKey = properties.getSecurity().getEncryptionKey();
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalStateException(
                    "A propriedade 'notification.security.encryption-key' (NOTIFICATION_CRYPTO_KEY) é obrigatória."
            );
        }
        String trimmed = rawKey.trim();
        byte[] keyBytes = tryDecodeExactAes256Key(trimmed);
        if (keyBytes == null) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            keyBytes = digest.digest(trimmed.getBytes(StandardCharsets.UTF_8));
        }
        return new SecretKeySpec(keyBytes, "AES");
    }

    private byte[] tryDecodeExactAes256Key(String value) {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return decoded.length == AES_256_KEY_BYTES ? decoded : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
