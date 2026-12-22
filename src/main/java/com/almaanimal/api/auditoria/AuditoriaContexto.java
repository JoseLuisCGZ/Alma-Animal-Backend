package com.almaanimal.api.auditoria;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class AuditoriaContexto {
    private AuditoriaContexto() {}
    static final String ACTOR = AuditoriaContexto.class.getName()+".actor";
    static final String ACCION = AuditoriaContexto.class.getName()+".accion";
    static final String RECUPERACION = AuditoriaContexto.class.getName()+".recuperacion";
    public record Actor(long id, String rol) {}
    private static HttpServletRequest actual() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
    }
    public static void login(Long id, String rol) {
        HttpServletRequest req = actual();
        if (req != null && req.getAttribute(ACCION)==AuditoriaAccion.LOGIN && id != null && id > 0
                && ("ADMINISTRADOR".equals(rol) || "VENDEDOR".equals(rol))) {
            req.setAttribute(ACTOR, new Actor(id, rol));
        }
    }
    public static void recuperacionVerificada(String codigo) {
        HttpServletRequest req = actual();
        if (req != null && req.getAttribute(ACCION)==AuditoriaAccion.LOGIN
                && codigo != null && codigo.matches("[0-9a-fA-F]{32}")) {
            // Solo una bandera; nunca se conserva el código.
            req.setAttribute(RECUPERACION, Boolean.TRUE);
        }
    }
}
