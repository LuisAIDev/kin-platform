package com.kinplatform.common.ai.redaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhiRedactorTest {

    private final PhiRedactor redactor = new PhiRedactor();

    @Test
    void redactaEmail() {
        assertEquals("Contacto: [[EMAIL]]", redactor.redact("Contacto: juan.perez@example.com"));
    }

    @Test
    void redactaTelefonoInternacional() {
        String redacted = redactor.redact("Tel +34 600 123 456");
        assertEquals("Tel [[PHONE]]", redacted);
        assertTrue(!redacted.contains("600"));
    }

    @Test
    void redactaTelefonoAgrupado() {
        assertEquals("Llamar al [[PHONE]]", redactor.redact("Llamar al 600 123 456"));
    }

    @Test
    void redactaDocumentoDeIdentidad() {
        assertEquals("DNI [[DOC]]", redactor.redact("DNI 12345678Z"));
        assertEquals("ID [[DOC]]", redactor.redact("ID 87654321"));
    }

    @Test
    void redactaFecha() {
        assertEquals("Nacio el [[DATE]]", redactor.redact("Nacio el 15/03/1985"));
    }

    @Test
    void textoClinicoSinIdentificadores_noCambia() {
        assertEquals("Glucosa 110 mg/dL", redactor.redact("Glucosa 110 mg/dL"));
    }

    @Test
    void nuloOVacio_noFalla() {
        assertNull(redactor.redact(null));
        assertEquals("", redactor.redact(""));
        assertEquals("   ", redactor.redact("   "));
    }
}
