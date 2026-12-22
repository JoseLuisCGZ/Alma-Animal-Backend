package com.almaanimal.api.auditoria;

/** Registro técnico limitado a la autenticación del equipo. */
public enum AuditoriaAccion {
    LOGIN, RECUPERACION_MFA;
    public static AuditoriaAccion identificar(String metodo, String patron) {
        return "POST".equals(metodo) && "/api/v1/auth/login".equals(patron) ? LOGIN : null;
    }
}
