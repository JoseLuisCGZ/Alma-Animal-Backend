package com.almaanimal.api.service;

import com.almaanimal.api.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import static org.junit.jupiter.api.Assertions.*;

class ImagenProductoServiceTest {
    private MockMultipartFile png(int ancho, int alto) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB), "png", out);
        return new MockMultipartFile("archivos", "foto.png", "image/png", out.toByteArray());
    }
    @Test void conviertePngAJpeg() throws Exception {
        byte[] resultado = ImagenProductoService.convertir(png(20, 30));
        assertEquals(20, ImageIO.read(new ByteArrayInputStream(resultado)).getWidth());
        assertEquals(255, resultado[0] & 255);
        assertEquals(216, resultado[1] & 255);
    }
    @Test void rechazaArchivoDisfrazadoDeImagen() {
        assertThrows(BusinessException.class, () -> ImagenProductoService.convertir(
                new MockMultipartFile("archivos", "foto.jpg", "image/jpeg", new byte[]{1,2,3})));
    }
    @Test void rechazaDimensionesExcesivas() throws Exception {
        MockMultipartFile archivo = png(2001, 2);
        assertThrows(BusinessException.class, () -> ImagenProductoService.convertir(archivo));
    }
}
