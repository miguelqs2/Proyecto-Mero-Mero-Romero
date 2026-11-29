package pe.uch.introspringmvc.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.uch.introspringmvc.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    Optional<Usuario> findByNombreUsuario(String nombreUsuario);
    Optional<Usuario> findByNombreUsuarioIgnoreCase(String nombreUsuario);
}
