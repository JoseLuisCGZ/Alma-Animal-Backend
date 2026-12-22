package com.almaanimal.api.auditoria;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditoriaMvcTest {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<AuditoriaRegistro> proveedor=mock(ObjectProvider.class);
    private final AuditoriaRegistro registro=mock(AuditoriaRegistro.class);
    private final AuditoriaMvc.Interceptor interceptor=new AuditoriaMvc.Interceptor(proveedor);

    private void simular(String rol, int estado, boolean recuperacion) {
        var req=new MockHttpServletRequest("POST","/api/v1/auth/login");
        var res=new MockHttpServletResponse();
        req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE,"/api/v1/auth/login");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        try {
            assertTrue(interceptor.preHandle(req,res,new Object()));
            AuditoriaContexto.login(12L,rol);
            if(recuperacion) AuditoriaContexto.recuperacionVerificada("a".repeat(32));
            res.setStatus(estado);
            interceptor.afterCompletion(req,res,new Object(),null);
        } finally { RequestContextHolder.resetRequestAttributes(); }
    }
    @Test void registraAccesoEquipo() {
        when(proveedor.getIfAvailable()).thenReturn(registro);
        simular("ADMINISTRADOR",200,false);
        verify(registro).registrar(new AuditoriaContexto.Actor(12,"ADMINISTRADOR"),AuditoriaAccion.LOGIN,200);
    }
    @Test void registraRechazoEquipo() {
        when(proveedor.getIfAvailable()).thenReturn(registro);
        simular("VENDEDOR",401,false);
        verify(registro).registrar(new AuditoriaContexto.Actor(12,"VENDEDOR"),AuditoriaAccion.LOGIN,401);
    }
    @Test void registraRecuperacionExitosaSinCodigo() {
        when(proveedor.getIfAvailable()).thenReturn(registro);
        simular("ADMINISTRADOR",200,true);
        verify(registro).registrar(new AuditoriaContexto.Actor(12,"ADMINISTRADOR"),AuditoriaAccion.RECUPERACION_MFA,200);
    }
    @Test void ignoraSolicitudMfaYCliente() {
        simular("ADMINISTRADOR",409,false);
        simular("CLIENTE",200,false);
        verifyNoInteractions(proveedor,registro);
    }
    @Test void ignoraOperacionesComerciales() {
        assertNull(AuditoriaAccion.identificar("PUT","/api/v1/productos/{id}"));
        assertNull(AuditoriaAccion.identificar("POST","/api/v1/descuentos"));
        assertNull(AuditoriaAccion.identificar("GET","/api/v1/auth/login"));
        assertNull(AuditoriaAccion.identificar("PATCH","/api/v1/boletas/{id}/estado"));
    }
}
