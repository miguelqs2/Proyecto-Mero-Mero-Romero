package pe.uch.introspringmvc.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.uch.introspringmvc.model.Mesera;

public interface MeseraRepository extends JpaRepository<Mesera, Integer> {
    Optional<Mesera> findByUsuario(String usuario);
    boolean existsByUsuario(String usuario);
    
    Optional<Mesera> findByUsuarioIgnoreCase(String usuario);
    Optional<Mesera> findByNombreIgnoreCase(String nombre);
}
