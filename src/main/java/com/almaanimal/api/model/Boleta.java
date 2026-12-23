package com.almaanimal.api.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "pedidos")
public class Boleta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "invitado_id", updatable = false)
    private Long invitadoId;

    // Solo se guardan en el servidor; no forman parte de BoletaResponse.
    @Column(name = "solicitud_id", length = 36, updatable = false)
    private String solicitudId;
    @Column(name = "solicitud_huella", length = 64, updatable = false)
    private String solicitudHuella;

    @Column(name = "version_condiciones", length = 40, updatable = false)
    private String versionCondiciones;
    @Column(name = "condiciones_aceptadas_utc", updatable = false)
    private LocalDateTime condicionesAceptadasUtc;

    public String getVersionCondiciones() { return versionCondiciones; }
    public LocalDateTime getCondicionesAceptadasUtc() { return condicionesAceptadasUtc; }
    public void registrarCondiciones(String version, LocalDateTime fechaUtc) {
        if (versionCondiciones != null || condicionesAceptadasUtc != null || version == null || fechaUtc == null)
            throw new IllegalStateException("Aceptación de condiciones inválida o ya registrada");
        versionCondiciones = version;
        condicionesAceptadasUtc = fechaUtc;
    }

    @Column(name = "cliente_nombre", length = 150)
    private String clienteNombre;
    @Column(name = "cliente_correo", length = 100)
    private String clienteCorreo;
    @Column(name = "cliente_telefono", length = 20)
    private String clienteTelefono;
    @Column(name = "envio_region", length = 100)
    private String envioRegion;
    @Column(name = "envio_comuna", length = 100)
    private String envioComuna;
    @Column(name = "envio_direccion", length = 300)
    private String envioDireccion;
    @Column(length = 30)
    private String cupon;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal descuento = BigDecimal.ZERO;
    @Column(name = "costo_envio", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoEnvio = BigDecimal.ZERO;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;
    @Column(nullable = false, length = 30)
    private String estado = "Pendiente de pago";
    @Column(name = "codigo_seguimiento", length = 100)
    private String codigoSeguimiento;
    @Column(name = "fecha_expiracion")
    private LocalDateTime fechaExpiracion;
    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha;

    @OneToMany(mappedBy = "boleta", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleBoleta> detalles = new ArrayList<>();

    @PrePersist
    void antesDeGuardar() {
        if (fecha == null) fecha = LocalDateTime.now();
    }

    public void agregarDetalle(DetalleBoleta detalle) {
        detalles.add(detalle);
        detalle.setBoleta(this);
    }

    public List<DetalleBoleta> getDetalles() { return detalles; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public Long getInvitadoId() { return invitadoId; }
    public void setInvitadoId(Long invitadoId) { this.invitadoId = invitadoId; }
    public String getSolicitudId() { return solicitudId; }
    public void setSolicitudId(String solicitudId) { this.solicitudId = solicitudId; }
    public String getSolicitudHuella() { return solicitudHuella; }
    public void setSolicitudHuella(String solicitudHuella) { this.solicitudHuella = solicitudHuella; }
    public String getClienteNombre() { return clienteNombre; }
    public void setClienteNombre(String clienteNombre) { this.clienteNombre = clienteNombre; }
    public String getClienteCorreo() { return clienteCorreo; }
    public void setClienteCorreo(String clienteCorreo) { this.clienteCorreo = clienteCorreo; }
    public String getClienteTelefono() { return clienteTelefono; }
    public void setClienteTelefono(String clienteTelefono) { this.clienteTelefono = clienteTelefono; }
    public String getEnvioRegion() { return envioRegion; }
    public void setEnvioRegion(String envioRegion) { this.envioRegion = envioRegion; }
    public String getEnvioComuna() { return envioComuna; }
    public void setEnvioComuna(String envioComuna) { this.envioComuna = envioComuna; }
    public String getEnvioDireccion() { return envioDireccion; }
    public void setEnvioDireccion(String envioDireccion) { this.envioDireccion = envioDireccion; }
    public String getCupon() { return cupon; }
    public void setCupon(String cupon) { this.cupon = cupon; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getDescuento() { return descuento; }
    public void setDescuento(BigDecimal descuento) { this.descuento = descuento; }
    public BigDecimal getCostoEnvio() { return costoEnvio; }
    public void setCostoEnvio(BigDecimal costoEnvio) { this.costoEnvio = costoEnvio; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getCodigoSeguimiento() { return codigoSeguimiento; }
    public void setCodigoSeguimiento(String codigoSeguimiento) { this.codigoSeguimiento = codigoSeguimiento; }
    public LocalDateTime getFechaExpiracion() { return fechaExpiracion; }
    public void setFechaExpiracion(LocalDateTime fechaExpiracion) { this.fechaExpiracion = fechaExpiracion; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
}
