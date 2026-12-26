package br.com.rss.notificationengine.adapters.out.security;

import br.com.rss.notificationengine.config.NotificationProperties;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmSecretCryptoAdapterTest {

    @Test
    void shouldEncryptAndDecryptWithPassphraseAndRawBase64Aes256Key() {
        NotificationProperties props = new NotificationProperties();
        props.getSecurity().setEncryptionKey("my-strong-passphrase-for-tests");
        AesGcmSecretCryptoAdapter adapter = new AesGcmSecretCryptoAdapter(props);

        String encrypted1 = adapter.encrypt("re_super_secret_1234");
        String encrypted2 = adapter.encrypt("re_super_secret_1234");

        assertThat(encrypted1).startsWith(AesGcmSecretCryptoAdapter.ENCRYPTED_PREFIX);
        assertThat(encrypted1).isNotEqualTo(encrypted2);
        assertThat(adapter.encrypt(encrypted1)).isEqualTo(encrypted1);
        assertThat(adapter.decrypt(encrypted1)).isEqualTo("re_super_secret_1234");
        assertThat(adapter.decrypt(encrypted2)).isEqualTo("re_super_secret_1234");

        // Exact 32-byte Base64 key
        String base64Key = Base64.getEncoder().encodeToString(new byte[32]);
        props.getSecurity().setEncryptionKey(base64Key);
        String encWithRaw = adapter.encrypt("smtp-pass-999");
        assertThat(adapter.decrypt(encWithRaw)).isEqualTo("smtp-pass-999");
    }

    @Test
    void shouldHandleNullBlankLegacyPlaintextAndInvalidKeyOrCiphertext() {
        NotificationProperties props = new NotificationProperties();
        props.getSecurity().setEncryptionKey("key-one");
        AesGcmSecretCryptoAdapter adapter = new AesGcmSecretCryptoAdapter(props);

        assertThat(adapter.encrypt(null)).isNull();
        assertThat(adapter.encrypt("   ")).isEqualTo("   ");
        assertThat(adapter.decrypt(null)).isNull();
        assertThat(adapter.decrypt("legacy-plaintext-secret")).isEqualTo("legacy-plaintext-secret");

        String encrypted = adapter.encrypt("secret-value");

        // Wrong key fails authentication tag verification
        props.getSecurity().setEncryptionKey("different-key");
        assertThatThrownBy(() -> adapter.decrypt(encrypted))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NOTIFICATION_CRYPTO_KEY");

        // Corrupted / truncated payload
        assertThatThrownBy(() -> adapter.decrypt("enc:v1:abc"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> adapter.decrypt("enc:v1:!!!not-base64!!!"))
                .isInstanceOf(IllegalStateException.class);

        // Missing encryption key
        props.getSecurity().setEncryptionKey("   ");
        assertThatThrownBy(() -> adapter.encrypt("secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NOTIFICATION_CRYPTO_KEY");
    }
}
