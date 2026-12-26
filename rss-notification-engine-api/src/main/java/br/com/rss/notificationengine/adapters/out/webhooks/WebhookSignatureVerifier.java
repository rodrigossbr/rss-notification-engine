package br.com.rss.notificationengine.adapters.out.webhooks;

import br.com.rss.notificationengine.core.exception.BusinessException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

public final class WebhookSignatureVerifier {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private WebhookSignatureVerifier() {
    }

    public static JsonNode readJson(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new BusinessException("Corpo do webhook está vazio.");
        }
        try {
            return JSON_MAPPER.readTree(rawBody);
        } catch (Exception ex) {
            throw new BusinessException("Payload JSON de webhook inválido: " + ex.getMessage());
        }
    }

    public static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static boolean verifyHmacSha256Hex(String secret, String payload, String signatureHeader, String prefix) {
        if (secret == null || secret.isBlank() || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        String provided = prefix != null && signatureHeader.startsWith(prefix)
                ? signatureHeader.substring(prefix.length())
                : signatureHeader;
        byte[] digest = hmac("HmacSHA256", secret.getBytes(StandardCharsets.UTF_8), payload);
        String expected = HexFormat.of().formatHex(digest);
        return constantTimeEquals(expected.toLowerCase(), provided.trim().toLowerCase());
    }

    public static boolean verifySvixSignature(
            String secret,
            String svixId,
            String svixTimestamp,
            String rawBody,
            String signatureHeader
    ) {
        if (secret == null || secret.isBlank()
                || svixId == null || svixId.isBlank()
                || svixTimestamp == null || svixTimestamp.isBlank()
                || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        byte[] keyBytes;
        if (secret.startsWith("whsec_")) {
            keyBytes = Base64.getDecoder().decode(secret.substring("whsec_".length()));
        } else {
            keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        String signedPayload = svixId + "." + svixTimestamp + "." + (rawBody == null ? "" : rawBody);
        String expected = Base64.getEncoder().encodeToString(hmac("HmacSHA256", keyBytes, signedPayload));

        for (String token : signatureHeader.trim().split("\\s+")) {
            String[] parts = token.split(",", 2);
            if (parts.length == 2 && "v1".equals(parts[0]) && constantTimeEquals(expected, parts[1])) {
                return true;
            }
        }
        return false;
    }

    public static boolean verifyTwilioSignature(
            String authToken,
            String requestUrl,
            Map<String, String> formParams,
            String signatureHeader
    ) {
        if (authToken == null || authToken.isBlank()
                || requestUrl == null || requestUrl.isBlank()
                || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        StringBuilder data = new StringBuilder(requestUrl);
        if (formParams != null && !formParams.isEmpty()) {
            TreeMap<String, String> sorted = new TreeMap<>(formParams);
            sorted.forEach((k, v) -> data.append(k).append(v == null ? "" : v));
        }
        byte[] digest = hmac("HmacSHA1", authToken.getBytes(StandardCharsets.UTF_8), data.toString());
        String expected = Base64.getEncoder().encodeToString(digest);
        return constantTimeEquals(expected, signatureHeader.trim());
    }

    public static String headerIgnoreCase(Map<String, String> headers, String name) {
        if (headers == null || name == null) {
            return null;
        }
        String direct = headers.get(name.toLowerCase());
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static byte[] hmac(String algorithm, byte[] keyBytes, String data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(keyBytes, algorithm));
            return mac.doFinal((data == null ? "" : data).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Falha ao calcular assinatura HMAC: " + ex.getMessage(), ex);
        }
    }
}
