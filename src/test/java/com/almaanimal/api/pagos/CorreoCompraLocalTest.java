package com.almaanimal.api.pagos;

import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.dto.DetalleResponse;
import com.almaanimal.api.service.BoletaService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CorreoCompraLocalTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final BoletaService boletas = mock(BoletaService.class);
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final CorreoCompraLocal servicio = new CorreoCompraLocal(db, boletas, mail, "demo@example.com", "prueba@example.com", 4);
    private static final String INSERT = "INSERT INTO correos_compra (pedido_id, estado, creado_utc, actualizado_utc) VALUES (?, 'enviando', UTC_TIMESTAMP(), UTC_TIMESTAMP())";
    private static final String ENVIADO = "UPDATE correos_compra SET estado='enviado', enviado_utc=UTC_TIMESTAMP(), actualizado_utc=UTC_TIMESTAMP() WHERE pedido_id=? AND estado='enviando'";
    private static final String REVISION = "UPDATE correos_compra SET estado='revision', actualizado_utc=UTC_TIMESTAMP() WHERE pedido_id=? AND estado='enviando'";

    private BoletaResponse pedido(String estado) {
        var precio = new BigDecimal("12990"); var envio = new BigDecimal("3990");
        return new BoletaResponse(5L, 1L, "Demo", "cliente@example.com", null, "Metropolitana", "Santiago", "Demo", precio, precio.add(envio), estado, null,
                List.of(new DetalleResponse(1L, "demo", "Equilibrio", 1, precio, precio)), null, BigDecimal.ZERO, envio, null, null);
    }
    @Test void resumenSoloAlDestinatarioDePrueba() {
        var m = CorreoCompraLocal.mensaje(pedido("Confirmado"), "demo@example.com", "prueba@example.com");
        assertArrayEquals(new String[]{"prueba@example.com"}, m.getTo());
        assertTrue(m.getSubject().contains("#5"));
        assertTrue(m.getText().contains("Equilibrio"));
        assertTrue(m.getText().contains("16.980"));
        assertFalse(m.getText().contains("cliente@example.com"));
    }
    @Test void registraAntesDeEnviar() {
        when(boletas.obtener(5L)).thenReturn(pedido("Confirmado"));
        servicio.enviar(5L);
        var orden = inOrder(db, mail);
        orden.verify(db).update(INSERT, 5L);
        orden.verify(mail).send(any(SimpleMailMessage.class));
        orden.verify(db).update(ENVIADO, 5L);
    }
    @Test void noDuplicaCorreo() {
        when(boletas.obtener(5L)).thenReturn(pedido("Confirmado"));
        when(db.update(INSERT, 5L)).thenThrow(new DuplicateKeyException("duplicado"));
        servicio.enviar(5L);
        verifyNoInteractions(mail);
    }
    @Test void errorSmtpQuedaEnRevision() {
        when(boletas.obtener(5L)).thenReturn(pedido("Confirmado"));
        doThrow(new MailSendException("error")).when(mail).send(any(SimpleMailMessage.class));
        servicio.enviar(5L);
        verify(db).update(REVISION, 5L);
        verify(db, never()).update(ENVIADO, 5L);
    }
    @Test void noEnviaPedidoPendiente() {
        when(boletas.obtener(5L)).thenReturn(pedido("Pendiente de pago"));
        servicio.enviar(5L);
        verifyNoInteractions(mail, db);
    }
}
