package com.almaanimal.api.controller;

import com.almaanimal.api.config.SecurityConfig;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtAuthFilter;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.service.*;
import io.jsonwebtoken.Claims;
import java.util.Optional;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ProductoController.class, ImagenProductoController.class,
        DescuentoController.class, BoletaController.class, UsuarioController.class, EnvioController.class, CategoriaController.class, PerfilController.class},
        properties = "app.cors.allowed-origins=http://localhost:5173")
@Import({SecurityConfig.class, JwtAuthFilter.class})
@ActiveProfiles("prod")
class PermisosEquipoTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwt;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean ProductoService productos;
    @MockitoBean ImagenProductoService imagenes;
    @MockitoBean DescuentoService descuentos;
    @MockitoBean CategoriaService categorias;
    @MockitoBean BoletaService pedidos;
    @MockitoBean UsuarioService usuarioService;
    @MockitoBean TarifaEnvioService envios;
    @MockitoBean PerfilService perfil;

    @Test void clienteEliminaSuCuentaConCsrf() throws Exception {
        mvc.perform(post("/api/v1/auth/perfil/eliminar").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"actual\":\"clave de prueba\",\"confirmacion\":\"ELIMINAR\"}"))
                .andExpect(status().isNoContent());
        verify(perfil).eliminarCuenta(eq("CLIENTE"), any());
    }
    @Test void cierreCuentaSinCsrfEsRechazado() throws Exception {
        mvc.perform(post("/api/v1/auth/perfil/eliminar").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE)))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(perfil);
    }
    @Test void equipoNoPuedeCerrarCuentaDesdePerfilCliente() throws Exception {
        mvc.perform(post("/api/v1/auth/perfil/eliminar").cookie(new Cookie("__Host-alma_session", token(Rol.ADMINISTRADOR)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(perfil);
    }
    @Test void webhookNoDisponibleEnProduccionNiConCsrf() throws Exception {
        mvc.perform(post("/api/v1/pagos/mercadopago/webhook")
                .cookie(new Cookie("__Host-alma_session", token(Rol.ADMINISTRADOR)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo"))
                .header("X-XSRF-TOKEN", "csrf-demo")).andExpect(status().isForbidden());
    }

    @Test void auditoriaNoExpuestaNiParaAdministrador() throws Exception {
        mvc.perform(get("/api/v1/auditoria")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auditoria").cookie(new Cookie("__Host-alma_session",token(Rol.CLIENTE)))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/auditoria").cookie(new Cookie("__Host-alma_session",token(Rol.VENDEDOR)))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/auditoria").cookie(new Cookie("__Host-alma_session",token(Rol.ADMINISTRADOR)))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/auditoria/1").cookie(new Cookie("__Host-alma_session",token(Rol.ADMINISTRADOR)))
            .cookie(new Cookie("__Host-alma_csrf","csrf-demo")).header("X-XSRF-TOKEN","csrf-demo")).andExpect(status().isForbidden());
    }

    private String token(Rol rol) {
        String correo = rol.name().toLowerCase(java.util.Locale.ROOT) + "@example.com";
        Usuario usuario = new Usuario();
        usuario.setId(1L); usuario.setCorreo(correo); usuario.setRol(rol); usuario.marcarCorreoVerificado();
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(correo);
        when(claims.get("rol", String.class)).thenReturn(rol.name());
        when(claims.get("uid")).thenReturn(1L);
        when(claims.get("mfa")).thenReturn(rol != Rol.CLIENTE);
        when(jwt.leer(rol.name())).thenReturn(claims);
        when(usuarios.findByCorreoIgnoreCase(correo)).thenReturn(Optional.of(usuario));
        return rol.name();
    }

    @Test void vendedorConsultaInventarioCompleto() throws Exception {
        mvc.perform(get("/api/v1/productos").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR)))).andExpect(status().isOk());
        verify(productos).listarTodos();
    }
    @Test void vendedorConsultaGaleriaAdministrativa() throws Exception {
        mvc.perform(get("/api/v1/productos/demo/imagenes").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR)))).andExpect(status().isOk());
        verify(imagenes).listar("demo", true);
    }
    @Test void vendedorDesactivaProducto() throws Exception {
        mvc.perform(delete("/api/v1/productos/demo").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")).andExpect(status().isNoContent());
        verify(productos).eliminar("demo");
    }
    @Test void clienteNoDesactivaProducto() throws Exception {
        mvc.perform(delete("/api/v1/productos/demo").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")).andExpect(status().isForbidden());
        verifyNoInteractions(productos);
    }
    @Test void visitanteConsultaCatalogoPublico() throws Exception {
        mvc.perform(get("/api/v1/productos")).andExpect(status().isOk());
        verify(productos).listar();
    }
    @Test void visitanteListaCategoriasPublicas() throws Exception {
        mvc.perform(get("/api/v1/categorias")).andExpect(status().isOk());
        verify(categorias).listar();
    }
    @Test void clienteNoConsultaCategoriasInternas() throws Exception {
        mvc.perform(get("/api/v1/categorias/gestion").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(categorias);
    }
    @Test void vendedorConsultaPeroNoModificaCategorias() throws Exception {
        String jwt = token(Rol.VENDEDOR);
        mvc.perform(get("/api/v1/categorias/gestion").cookie(new Cookie("__Host-alma_session", jwt)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/categorias").cookie(new Cookie("__Host-alma_session", jwt))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Juguetes\",\"activo\":true,\"orden\":0}"))
                .andExpect(status().isForbidden());
        verify(categorias).listarGestion(); verify(categorias, never()).crear(any());
    }
    @Test void administradorCreaCategoriaConCsrf() throws Exception {
        mvc.perform(post("/api/v1/categorias").cookie(new Cookie("__Host-alma_session", token(Rol.ADMINISTRADOR)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Juguetes\",\"activo\":true,\"orden\":0}"))
                .andExpect(status().isCreated());
        verify(categorias).crear(any());
    }
    @Test void clienteActualizaPerfilConCsrf() throws Exception {
        mvc.perform(put("/api/v1/auth/perfil").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Ana\",\"apellidos\":\"Demo\"}"))
                .andExpect(status().isOk());
        verify(perfil).actualizar(eq("CLIENTE"), any());
    }
    @Test void perfilSinCsrfNoSeEdita() throws Exception {
        mvc.perform(put("/api/v1/auth/perfil").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Ana\",\"apellidos\":\"Demo\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(perfil);
    }
    @Test void administradorNoUsaCambioClaveCliente() throws Exception {
        mvc.perform(post("/api/v1/auth/perfil/contrasena").cookie(new Cookie("__Host-alma_session", token(Rol.ADMINISTRADOR)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"actual\":\"anterior de prueba\",\"nueva\":\"nueva de prueba\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(perfil);
    }
    @Test void clienteCambiaClaveYRecibeCookieExpirada() throws Exception {
        mvc.perform(post("/api/v1/auth/perfil/contrasena").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE)))
                .cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"actual\":\"anterior de prueba\",\"nueva\":\"nueva de prueba\"}"))
                .andExpect(status().isNoContent())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie().maxAge("__Host-alma_session", 0));
        verify(perfil).cambiarClave(eq("CLIENTE"), any());
    }
    @Test void vendedorCreaCupon() throws Exception {
        mvc.perform(post("/api/v1/descuentos").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"DEMO10\",\"porcentaje\":10,\"activo\":true}"))
                .andExpect(status().isCreated());
        verify(descuentos).crear(any());
    }
    @Test void clienteNoListaCuponesInternos() throws Exception {
        mvc.perform(get("/api/v1/descuentos").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE)))).andExpect(status().isForbidden());
        verifyNoInteractions(descuentos);
    }
    @Test void vendedorNoAdministraUsuarios() throws Exception {
        mvc.perform(get("/api/v1/usuarios").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR)))).andExpect(status().isForbidden());
        verifyNoInteractions(usuarioService);
    }
    @Test void vendedorNoConfiguraTarifas() throws Exception {
        mvc.perform(get("/api/v1/envios/admin/tarifas").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR)))).andExpect(status().isForbidden());
        verifyNoInteractions(envios);
    }
    @Test void vendedorAvanzaDespacho() throws Exception {
        mvc.perform(patch("/api/v1/boletas/1/estado").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"En preparación\"}"))
                .andExpect(status().isOk());
        verify(pedidos).cambiarEstado(1L, "En preparación");
    }
    @Test void vendedorNoCancelaReserva() throws Exception {
        mvc.perform(patch("/api/v1/boletas/1/estado").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"Cancelado\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(pedidos);
    }
    @Test void vendedorNoConfirmaPago() throws Exception {
        mvc.perform(patch("/api/v1/boletas/1/estado").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"Confirmado\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(pedidos);
    }
    @Test void adminPuedeSolicitarCancelacion() throws Exception {
        mvc.perform(patch("/api/v1/boletas/1/estado").cookie(new Cookie("__Host-alma_session", token(Rol.ADMINISTRADOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"Cancelado\"}"))
                .andExpect(status().isOk());
        verify(pedidos).cambiarEstado(1L, "Cancelado");
    }
    @Test void clienteNoModificaDespacho() throws Exception {
        mvc.perform(patch("/api/v1/boletas/1/estado").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"En preparación\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(pedidos);
    }
    @Test void vendedorRegistraSeguimiento() throws Exception {
        mvc.perform(patch("/api/v1/boletas/1/seguimiento").cookie(new Cookie("__Host-alma_session", token(Rol.VENDEDOR))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"codigoSeguimiento\":\"DEMO123\"}"))
                .andExpect(status().isOk());
        verify(pedidos).actualizarSeguimiento(1L, "DEMO123");
    }
    @Test void cookieSinCsrfNoPuedeDesactivarProducto() throws Exception {
        mvc.perform(delete("/api/v1/productos/demo").cookie(new Cookie("__Host-alma_session",token(Rol.VENDEDOR))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(productos);
    }
    @Test void csrfIncorrectoNoPuedeDesactivarProducto() throws Exception {
        mvc.perform(delete("/api/v1/productos/demo").cookie(new Cookie("__Host-alma_session",token(Rol.VENDEDOR)))
                .cookie(new Cookie("__Host-alma_csrf","csrf-demo")).header("X-XSRF-TOKEN","otro"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(productos);
    }
    @Test void bearerYaNoAutorizaAcceso() throws Exception {
        mvc.perform(get("/api/v1/usuarios").header("Authorization","Bearer "+token(Rol.ADMINISTRADOR)))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(usuarioService);
    }
    @Test void registroAntiguoNoPuedeSaltarseCodigo() throws Exception {
        mvc.perform(post("/api/v1/auth/registro").cookie(new Cookie("__Host-alma_session", token(Rol.CLIENTE))).cookie(new Cookie("__Host-alma_csrf", "csrf-demo")).header("X-XSRF-TOKEN", "csrf-demo")
                .contentType(MediaType.APPLICATION_JSON).content("{}")) .andExpect(status().isForbidden());
    }
    @Test void documentacionNoDisponibleParaVisitantesEnProduccion() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }
    @Test void swaggerNoDisponibleNiParaAdminEnProduccion() throws Exception {
        mvc.perform(get("/swagger-ui/index.html").cookie(new Cookie("__Host-alma_session", token(Rol.ADMINISTRADOR))))
                .andExpect(status().isForbidden());
    }
}
