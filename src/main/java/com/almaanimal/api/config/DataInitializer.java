package com.almaanimal.api.config;

import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local & !prod")
public class DataInitializer implements CommandLineRunner {

    private static final Logger log =
            LoggerFactory.getLogger(DataInitializer.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean habilitado;
    private final String claveEjemplo;

    public DataInitializer(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.enabled:false}") boolean habilitado,
            @Value("${app.seed.password:}") String claveEjemplo
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.habilitado = habilitado;
        this.claveEjemplo = claveEjemplo;
    }

    @Override
    @Transactional
    public void run(String... args) {

        if (!habilitado) {
            return;
        }

        if (usuarioRepository.count() > 0) {
            log.info("La base de datos ya contiene usuarios.");
            return;
        }

        if (claveEjemplo == null ||
                claveEjemplo.length() < 12 ||
                claveEjemplo.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                ).length > 72) {

            throw new IllegalStateException(
                    "Configura una contraseña de prueba válida en app.seed.password"
            );
        }

        crearUsuario(
                "111111111",
                "Administrador",
                "Demo",
                "admin@example.com",
                Rol.ADMINISTRADOR
        );

        crearUsuario(
                "222222222",
                "Vendedor",
                "Demo",
                "vendedor@example.com",
                Rol.VENDEDOR
        );

        crearUsuario(
                "333333333",
                "Cliente",
                "Demo",
                "cliente@example.com",
                Rol.CLIENTE
        );

        log.info("Usuarios de prueba de Alma Animal creados correctamente.");
    }

    private void crearUsuario(
            String run,
            String nombre,
            String apellidos,
            String correo,
            Rol rol
    ) {

        Usuario usuario = new Usuario();

        usuario.setRun(run);
        usuario.setNombre(nombre);
        usuario.setApellidos(apellidos);
        usuario.setCorreo(correo);
        usuario.setContrasenaHash(
                passwordEncoder.encode(claveEjemplo)
        );
        usuario.setRol(rol);

        usuarioRepository.save(usuario);
    }
}