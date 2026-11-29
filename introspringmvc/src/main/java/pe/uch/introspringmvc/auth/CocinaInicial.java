package pe.uch.introspringmvc.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pe.uch.introspringmvc.model.Usuario;
import pe.uch.introspringmvc.repository.UsuarioRepository;


@Component
public class CocinaInicial implements CommandLineRunner {

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;

    @Value("${app.cocina.usuario:cocina}")
    private String usuario;

    @Value("${app.cocina.password:1234}")
    private String password;

    public CocinaInicial(UsuarioRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (repo.findByNombreUsuarioIgnoreCase(usuario).isEmpty()) {
            repo.save(new Usuario(usuario, encoder.encode(password), "COCINA"));
            System.out.println(">>> Usuario de cocina creado: " + usuario);
        }
    }
}
