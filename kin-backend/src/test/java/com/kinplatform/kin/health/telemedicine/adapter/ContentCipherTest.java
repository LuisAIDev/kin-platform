package com.kinplatform.kin.health.telemedicine.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class ContentCipherTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final int IV_LENGTH = 12;

    @Test
    void cifraYDescifraPreservandoTildesYEnes() {
        ContentCipher cipher = new ContentCipher(SECRET, "dev");
        String original = "Historia clínica del niño José Muñoz: fiebre y náuseas.";
        assertEquals(original, cipher.decrypt(cipher.encrypt(original)));
    }

    @Test
    void ivAleatorioGeneraCiphertextsDistintos() {
        ContentCipher cipher = new ContentCipher(SECRET, "dev");
        String plaintext = "mismo texto médico";
        String first = cipher.encrypt(plaintext);
        String second = cipher.encrypt(plaintext);

        assertNotEquals(first, second, "El IV aleatorio debe producir ciphertexts distintos");
        assertFalse(Arrays.equals(ivOf(first), ivOf(second)), "Los IV de dos cifrados del mismo texto deben diferir");

        assertEquals(plaintext, cipher.decrypt(first));
        assertEquals(plaintext, cipher.decrypt(second));
    }

    private static byte[] ivOf(String ciphertext) {
        return Arrays.copyOf(Base64.getDecoder().decode(ciphertext), IV_LENGTH);
    }
}
