package br.com.rss.notificationengine.core.ports.out;

public interface SecretCryptoPort {

    String encrypt(String plainText);

    String decrypt(String cipherText);
}
