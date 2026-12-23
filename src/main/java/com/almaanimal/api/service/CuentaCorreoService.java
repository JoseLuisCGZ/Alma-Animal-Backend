package com.almaanimal.api.service;

import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.TokenCorreo;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CuentaCorreoService {
    private static final Logger LOG = LoggerFactory.getLogger(CuentaCorreoService.class);
    private final UsuarioRepository usuarios;
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final ObjectProvider<JavaMailSender> correo;
    private final TransactionTemplate tx;
    private final boolean habilitado, local;
    private final String base, desde, destinatarioPrueba;
    private final ThreadPoolExecutor cola = new ThreadPoolExecutor(1, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(40), r -> { Thread t = new Thread(r, "alma-correo-cuenta"); t.setDaemon(true); return t; });
    private record Envio(String destino, String token, boolean activacion) {}

    public CuentaCorreoService(UsuarioRepository usuarios, JdbcTemplate db, PasswordEncoder encoder,
            ObjectProvider<JavaMailSender> correo, PlatformTransactionManager tm, Environment env,
            @Value("${app.auth.email.enabled:false}") boolean habilitado,
            @Value("${app.auth.email.base-url:}") String base,
            @Value("${spring.mail.username:}") String desde,
            @Value("${app.auth.email.test-recipient:}") String destinatarioPrueba) {
        this.usuarios=usuarios; this.db=db; this.encoder=encoder; this.correo=correo;
        this.tx=new TransactionTemplate(tm); this.habilitado=habilitado;
        this.local=env.acceptsProfiles(Profiles.of("local & !prod"));
        this.base=base.trim().replaceAll("/+$", ""); this.desde=desde.trim();
        this.destinatarioPrueba=normalizar(destinatarioPrueba);
        if (habilitado) {
            URI uri=URI.create(this.base);
            boolean urlLocal=local && "http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
            if (!(urlLocal || (!local && "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null))
                    || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null || !uri.getPath().isEmpty()
                    || !direccionValida(this.desde) || (local && !direccionValida(this.destinatarioPrueba))
                    || correo.getIfAvailable()==null) throw new IllegalStateException("Configura el correo de cuentas y su URL antes de habilitarlo");
        }
    }
    static String normalizar(String s) { return s==null ? "" : s.trim().toLowerCase(Locale.ROOT); }
    static boolean direccionValida(String s) { return s!=null && s.length()<=100 && s.matches("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}"); }
    private boolean permitido(String correo) { return direccionValida(correo) && (!local || destinatarioPrueba.equals(normalizar(correo))); }
    public void validarRegistro(String correo) {
        if (!habilitado) throw new BusinessException("El registro por correo no está disponible en este momento", HttpStatus.SERVICE_UNAVAILABLE);
        if (!permitido(correo)) throw new BusinessException(local ? "En pruebas utiliza el correo autorizado" : "Correo no válido", HttpStatus.BAD_REQUEST);
    }
    // El código nunca se devuelve en la API ni se escribe en logs. El envío ocurre después del commit.
    public void enviarCodigoRegistro(String direccion, String codigo) {
        validarRegistro(direccion);
        try {
            cola.execute(() -> {
                try {
                    SimpleMailMessage mensaje = new SimpleMailMessage();
                    mensaje.setFrom(desde); mensaje.setTo(direccion);
                    mensaje.setSubject((local ? "[PRUEBA] " : "") + "Alma Animal - Código de verificación");
                    mensaje.setText("Alma Animal\n\nTu código de verificación es: " + codigo
                            + "\n\nVence en 10 minutos. Escríbelo únicamente en la misma página donde iniciaste tu registro. "
                            + "No lo compartas con nadie. Si no solicitaste el registro, ignora este mensaje.");
                    correo.getObject().send(mensaje);
                } catch (RuntimeException ex) { LOG.warn("No se pudo enviar el código de registro ({})", ex.getClass().getSimpleName()); }
            });
        } catch (RejectedExecutionException ex) { LOG.warn("Cola de correo ocupada; solicita un código nuevo más tarde"); }
    }
    public void enviarCodigoInvitado(String direccion, String codigo) {
        validarRegistro(direccion);
        try {
            cola.execute(() -> {
                try {
                    SimpleMailMessage mensaje = new SimpleMailMessage();
                    mensaje.setFrom(desde); mensaje.setTo(direccion);
                    mensaje.setSubject((local ? "[PRUEBA] " : "") + "Alma Animal - Verificacion de compra como invitado");
                    mensaje.setText("Alma Animal\n\nTu codigo de compra como invitado es: " + codigo
                            + "\n\nVence en 10 minutos. Escribelo solamente en la pagina de compra. "
                            + "No lo compartas. Si no solicitaste esta compra, ignora el mensaje.");
                    correo.getObject().send(mensaje);
                } catch (RuntimeException ex) { LOG.warn("No se pudo enviar el codigo de invitado ({})", ex.getClass().getSimpleName()); }
            });
        } catch (RejectedExecutionException ex) { LOG.warn("Cola de correo ocupada; solicita otro codigo mas tarde"); }
    }
    public void solicitar(String direccion) {
        if (!habilitado || !permitido(direccion)) return;
        try { cola.execute(() -> prepararYEnviar(normalizar(direccion))); }
        catch (RejectedExecutionException ex) { LOG.warn("Cola de correo de cuentas ocupada; se requiere reintentar"); }
    }
    private void prepararYEnviar(String direccion) {
        try {
            Envio envio=tx.execute(status -> emitir(direccion));
            if (envio==null) return;
            SimpleMailMessage mensaje=new SimpleMailMessage();
            mensaje.setFrom(desde); mensaje.setTo(envio.destino());
            mensaje.setSubject((local ? "[PRUEBA] " : "") + "Alma Animal - " + (envio.activacion() ? "Activa tu cuenta" : "Recupera tu contraseña"));
            mensaje.setText("Alma Animal\n\nEstablece tu contraseña mediante este enlace de un solo uso:\n"
                    + base + "/confirmar-cuenta#token=" + envio.token() + "\n\nVence en "
                    + (envio.activacion() ? "24 horas" : "15 minutos") + ". Si no solicitaste el mensaje, ignóralo.\nNunca compartas el enlace.");
            correo.getObject().send(mensaje);
        } catch (RuntimeException ex) { LOG.warn("No se pudo procesar correo de cuenta ({})", ex.getClass().getSimpleName()); }
    }
    private Envio emitir(String direccion) {
        Usuario u=usuarios.buscarCorreoParaVincular(direccion).orElse(null);
        if (u==null || u.isBloqueado() || u.getRol()!=Rol.CLIENTE || !permitido(u.getCorreo())) return null;
        Integer recientes=db.queryForObject("SELECT COUNT(*) FROM recuperaciones_cuenta WHERE usuario_id=? AND creado_utc > UTC_TIMESTAMP(6) - INTERVAL 2 MINUTE", Integer.class, u.getId());
        if (recientes!=null && recientes>0) return null;
        String token=TokenCorreo.generar(); boolean activacion=!u.isCorreoVerificado();
        // Mantener enlaces previos vigentes evita que un tercero los invalide solicitando otros.
        // El bloqueo de usuario serializa emisión y consumo; máximo 5 enlaces simultáneos.
        db.update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=? AND expira_utc<=UTC_TIMESTAMP(6)",u.getId());
        Integer activos=db.queryForObject("SELECT COUNT(*) FROM recuperaciones_cuenta WHERE usuario_id=?",Integer.class,u.getId());
        if (activos!=null && activos>=5) return null;
        db.update("INSERT INTO recuperaciones_cuenta (usuario_id,token_hash,creado_utc,expira_utc,version_sesion) VALUES (?,?,UTC_TIMESTAMP(6),TIMESTAMPADD(MINUTE,?,UTC_TIMESTAMP(6)),?)",
                u.getId(),TokenCorreo.hash(token),activacion?1440:15,u.getVersionSesion());
        return new Envio(u.getCorreo(), token, activacion);
    }
    public void confirmar(String token,String nueva) {
        if (!habilitado) throw new BusinessException("La recuperación no está disponible en este momento",HttpStatus.SERVICE_UNAVAILABLE);
        if (nueva==null || nueva.isBlank() || nueva.length()<12 || nueva.length()>64 || nueva.getBytes(StandardCharsets.UTF_8).length>72)
            throw new BusinessException("Usa entre 12 y 64 caracteres y como máximo 72 bytes",HttpStatus.BAD_REQUEST);
        String hash=TokenCorreo.hash(token);
        // Codificar antes de bloquear registros; no aceptar ningún token vencido ni de otra versión.
        String nuevaHash=encoder.encode(nueva);
        tx.executeWithoutResult(status -> {
            var ids=db.queryForList("SELECT usuario_id FROM recuperaciones_cuenta WHERE token_hash=?",Long.class,hash);
            if (ids.size()!=1) throw invalido();
            Usuario u=usuarios.buscarParaAdministrar(ids.getFirst()).orElseThrow(CuentaCorreoService::invalido);
            if (u.isBloqueado() || u.getRol()!=Rol.CLIENTE || !permitido(u.getCorreo())) throw invalido();
            var validos=db.queryForList("SELECT usuario_id FROM recuperaciones_cuenta WHERE usuario_id=? AND token_hash=? AND version_sesion=? AND expira_utc>UTC_TIMESTAMP(6) FOR UPDATE",Long.class,u.getId(),hash,u.getVersionSesion());
            if (validos.size()!=1) throw invalido();
            u.establecerClaveVerificada(nuevaHash);
            usuarios.saveAndFlush(u);
            if(db.update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=? AND token_hash=?",u.getId(),hash)!=1) throw invalido();
            db.update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=?",u.getId());
        });
    }
    private static BusinessException invalido() { return new BusinessException("Enlace inválido o vencido. Solicita uno nuevo",HttpStatus.BAD_REQUEST); }
    @PreDestroy public void cerrar() { cola.shutdownNow(); }
}
