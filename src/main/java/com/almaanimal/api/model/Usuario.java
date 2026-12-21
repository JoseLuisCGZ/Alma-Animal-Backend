package com.almaanimal.api.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuarios")
public class Usuario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // Campos históricos: no se solicitan ni se devuelven en el registro nuevo.
    @Column(unique = true, length = 9)
    private String run;
    @Column(nullable = false, length = 50)
    private String nombre;
    @Column(nullable = false, length = 100)
    private String apellidos;
    @Column(nullable = false, unique = true, length = 100)
    private String correo;
    @Column(name = "contrasena_hash", nullable = false)
    private String contrasenaHash;
    @Column(name = "google_sub", unique = true, length = 255)
    private String googleSub;
    @Column(length = 20)
    private String telefono;
    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;
    @Convert(converter = RolConverter.class)
    @Column(name = "tipo_usuario", nullable = false, length = 20)
    private Rol rol = Rol.CLIENTE;
    @Column(length = 100)
    private String region;
    @Column(length = 100)
    private String comuna;
    @Column(length = 300)
    private String direccion;
    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;
    @Column(name = "correo_verificado", nullable = false)
    private boolean correoVerificado;
    @Column(nullable = false)
    private boolean bloqueado;
    @Column(name = "version_sesion", nullable = false)
    private long versionSesion;
    @PrePersist void antesDeGuardar() {
        if (fechaRegistro == null) fechaRegistro = LocalDateTime.now();
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRun() { return run; }
    public void setRun(String run) { this.run = run; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getContrasenaHash() { return contrasenaHash; }
    public void setContrasenaHash(String contrasenaHash) { this.contrasenaHash = contrasenaHash; }
    public String getGoogleSub() { return googleSub; }
    public void setGoogleSub(String googleSub) { this.googleSub = googleSub; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public void setFechaNacimiento(LocalDate fechaNacimiento) { this.fechaNacimiento = fechaNacimiento; }
    public Rol getRol() { return rol; }
    public void setRol(Rol rol) { this.rol = rol; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getComuna() { return comuna; }
    public void setComuna(String comuna) { this.comuna = comuna; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(LocalDateTime fechaRegistro) { this.fechaRegistro = fechaRegistro; }
    public boolean isCorreoVerificado() { return correoVerificado; }
    public void marcarCorreoVerificado() { correoVerificado = true; }
    public boolean accesoHabilitado() { return !bloqueado && (rol != Rol.CLIENTE || correoVerificado); }
    public void establecerClaveVerificada(String hash) {
        contrasenaHash = java.util.Objects.requireNonNull(hash);
        correoVerificado = true;
        versionSesion = Math.incrementExact(versionSesion);
    }
    public boolean isBloqueado() { return bloqueado; }
    public long getVersionSesion() { return versionSesion; }
    public void revocarSesiones() { versionSesion = Math.incrementExact(versionSesion); }
    public void cambiarBloqueo(boolean valor) {
        if (bloqueado != valor) {
            bloqueado = valor;
            versionSesion = Math.incrementExact(versionSesion);
        }
    }
}
