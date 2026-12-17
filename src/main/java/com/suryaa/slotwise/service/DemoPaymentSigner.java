package com.suryaa.slotwise.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

@Component
public class DemoPaymentSigner {

    private static final String ALGORITHM = "HmacSHA256";
    private static final String KEY_DERIVATION_LABEL = "slotwise-demo-payment-v1";

    private final byte[] signingKey;

    public DemoPaymentSigner(
            @Value("${app.payment.demo-secret:${app.jwt.secret}}") String baseSecret) {

        if (baseSecret == null || baseSecret.isBlank()) {
            throw new IllegalStateException("Payment signing secret is not configured");
        }
        this.signingKey = hmac(
                baseSecret.trim().getBytes(StandardCharsets.UTF_8),
                KEY_DERIVATION_LABEL
        );
    }

    public String sign(String orderRef, String transactionRef) {
        String payload = orderRef + "|" + transactionRef;
        return HexFormat.of().formatHex(hmac(signingKey, payload));
    }

    public boolean verify(String orderRef, String transactionRef, String providedSignature) {
        if (orderRef == null || transactionRef == null
                || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        String expectedHex = sign(orderRef, transactionRef);
        String providedHex = providedSignature.trim().toLowerCase(Locale.ROOT);
        return MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                providedHex.getBytes(StandardCharsets.UTF_8)
        );
    }

    private byte[] hmac(byte[] key, String payload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC signature", ex);
        }
    }
}