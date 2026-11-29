package pe.uch.introspringmvc.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pe.uch.introspringmvc.model.Usuario;
import pe.uch.introspringmvc.repository.UsuarioRepository;


@Component
public class AdminInicial implements CommandLineRunner {

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;

    @Value("${app.admin.usuario:admin}")
    private String usuario;

    @Value("${app.admin.password:admin123}")
    private String password;

    public AdminInicial(UsuarioRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (repo.count() == 0) {
            repo.save(new Usuario(usuario, encoder.encode(password), "ADMIN"));
            System.out.println(">>> Usuario administrador inicial creado: " + usuario
                    + " (cambia la contraseña en application.properties)");
        }
    }
}
