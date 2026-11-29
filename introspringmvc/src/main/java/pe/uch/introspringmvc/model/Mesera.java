package pe.uch.introspringmvc.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "meseras")
public class Mesera {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_mesera")
    private Integer idMesera;

    @Column(nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(length = 60)
    private String apellido;

    @Column(unique = true, length = 80)
    private String usuario;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "fecha_creacion")
    private LocalDate fechaCreacion;

    private Boolean activa = true;

    public Integer getIdMesera() { return idMesera; }
    public void setIdMesera(Integer idMesera) { this.idMesera = idMesera; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }
    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public LocalDate getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDate fechaCreacion) { this.fechaCreacion = fechaCreacion; }
    public Boolean getActiva() { return activa; }
    public void setActiva(Boolean activa) { this.activa = activa; }
}
