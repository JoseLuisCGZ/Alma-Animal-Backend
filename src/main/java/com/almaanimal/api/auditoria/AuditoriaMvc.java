package com.almaanimal.api.auditoria;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AuditoriaMvc implements WebMvcConfigurer {
    private final ObjectProvider<AuditoriaRegistro> registro;
    public AuditoriaMvc(ObjectProvider<AuditoriaRegistro> registro) { this.registro=registro; }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new Interceptor(registro)).addPathPatterns("/api/v1/auth/login");
    }
    static final class Interceptor implements HandlerInterceptor {
        private final ObjectProvider<AuditoriaRegistro> registro;
        Interceptor(ObjectProvider<AuditoriaRegistro> registro) {this.registro=registro;}
        @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler) {
            Object patron=req.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            AuditoriaAccion a=AuditoriaAccion.identificar(req.getMethod(),patron==null?"":patron.toString());
            if(a!=null) {
                req.setAttribute(AuditoriaContexto.ACCION,a);
                req.removeAttribute(AuditoriaContexto.ACTOR);
                req.removeAttribute(AuditoriaContexto.RECUPERACION);
            }
            return true;
        }
        @Override public void afterCompletion(HttpServletRequest req,HttpServletResponse res,Object handler,Exception ex) {
            if(req.getAttribute(AuditoriaContexto.ACCION)!=AuditoriaAccion.LOGIN
                    || !(req.getAttribute(AuditoriaContexto.ACTOR) instanceof AuditoriaContexto.Actor actor)) return;
            int http=res.getStatus();
            if(ex!=null && http<400) http=500;
            // La petición del segundo factor no es un fallo de acceso.
            if(http==409 || http<200 || (http>=300 && http<400)) return;
            AuditoriaAccion a=http<300 && Boolean.TRUE.equals(req.getAttribute(AuditoriaContexto.RECUPERACION))
                    ? AuditoriaAccion.RECUPERACION_MFA : AuditoriaAccion.LOGIN;
            try {
                AuditoriaRegistro r=registro.getIfAvailable();
                if(r!=null) r.registrar(actor,a,http);
                else LoggerFactory.getLogger(AuditoriaMvc.class).error("Registro de acceso no disponible");
            } catch(RuntimeException error) {
                // No volcar datos privados ni cambiar el resultado del acceso ya procesado.
                LoggerFactory.getLogger(AuditoriaMvc.class).error("Fallo de registro de acceso: accion={}, actorId={}, tipo={}",a,actor.id(),error.getClass().getSimpleName());
            }
        }
    }
}
