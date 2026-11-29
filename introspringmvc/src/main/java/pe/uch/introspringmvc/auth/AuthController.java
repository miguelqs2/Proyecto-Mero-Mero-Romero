package pe.uch.introspringmvc.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import pe.uch.introspringmvc.model.Mesera;
import pe.uch.introspringmvc.model.Usuario;
import pe.uch.introspringmvc.repository.MeseraRepository;
import pe.uch.introspringmvc.repository.UsuarioRepository;
import pe.uch.introspringmvc.security.AdminInterceptor;
import pe.uch.introspringmvc.security.MeseraInterceptor;
import pe.uch.introspringmvc.service.CarritoService;


@Controller
public class AuthController {

    private final UsuarioRepository usuarioRepo;
    private final MeseraRepository meseraRepo;
    private final CarritoService carritoService;
    private final PasswordEncoder encoder;
    
    private final String hashDummy;

    public AuthController(UsuarioRepository usuarioRepo, MeseraRepository meseraRepo,
                          CarritoService carritoService, PasswordEncoder encoder) {
        this.usuarioRepo = usuarioRepo;
        this.meseraRepo = meseraRepo;
        this.carritoService = carritoService;
        this.encoder = encoder;
        this.hashDummy = encoder.encode("dummy-no-usar");
    }

    @GetMapping("/login")
    public String mostrarLogin(HttpSession session) {
        if (MeseraInterceptor.esAdmin(session)) return "redirect:/admin";
        if (MeseraInterceptor.esMesera(session)) return "redirect:/mesera/mesa";
        if (session != null && session.getAttribute(AdminInterceptor.SESSION_COCINA) != null) return "redirect:/cocina";
        return "login";
    }

    @PostMapping("/login")
    public String procesarLogin(@RequestParam("usuario") String usuario,
                                @RequestParam("password") String password,
                                HttpServletRequest request,
                                Model model) {
        String usuarioLimpio = usuario == null ? "" : usuario.trim();

        
        Usuario admin = usuarioRepo.findByNombreUsuario(usuarioLimpio).orElse(null);
        if (admin != null) {
            if (Boolean.TRUE.equals(admin.getActivo()) && encoder.matches(password, admin.getPasswordHash())) {
                HttpSession session = iniciarSesion(request);
                
                if ("COCINA".equalsIgnoreCase(admin.getRol())) {
                    session.setAttribute(AdminInterceptor.SESSION_COCINA, admin.getNombreUsuario());
                    return "redirect:/cocina";
                }
                session.setAttribute(AdminInterceptor.SESSION_USUARIO, admin.getNombreUsuario());
                session.setAttribute(AdminInterceptor.SESSION_ROL, admin.getRol());
                return "redirect:/admin";
            }
            return error(model, usuario);
        }

        
        Mesera mesera = meseraRepo.findByUsuarioIgnoreCase(usuarioLimpio).orElse(null);
        if (mesera == null || mesera.getPasswordHash() == null) {
            encoder.matches(password, hashDummy); 
            return error(model, usuario);
        }
        if (!encoder.matches(password, mesera.getPasswordHash())) {
            return error(model, usuario);
        }
        if (!Boolean.TRUE.equals(mesera.getActiva())) {
            model.addAttribute("error", "Tu cuenta está desactivada. Consulta con el administrador.");
            model.addAttribute("usuarioIngresado", usuario);
            return "login";
        }
        HttpSession session = iniciarSesion(request);
        session.setAttribute(MeseraInterceptor.SESSION_MESERA, mesera.getNombre());
        session.setAttribute(MeseraInterceptor.SESSION_MESERA_ID, mesera.getIdMesera());
        session.removeAttribute(MeseraInterceptor.SESSION_MESA); // siempre elige la mesa al entrar
        return "redirect:/mesera/mesa";
    }

    
    @GetMapping("/mesera/salir")
    public String salirMesera(HttpSession session) {
        carritoService.vaciar(session);
        session.removeAttribute(MeseraInterceptor.SESSION_MESERA);
        session.removeAttribute(MeseraInterceptor.SESSION_MESERA_ID);
        session.removeAttribute(MeseraInterceptor.SESSION_MESA);
        return "redirect:/login";
    }

    
    @GetMapping("/cocina/salir")
    public String salirCocina(HttpSession session) {
        session.removeAttribute(AdminInterceptor.SESSION_COCINA);
        return "redirect:/login";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute(AdminInterceptor.SESSION_USUARIO);
        session.removeAttribute(AdminInterceptor.SESSION_ROL);
        session.removeAttribute(AdminInterceptor.SESSION_COCINA);
        return "redirect:/login";
    }

    
    private HttpSession iniciarSesion(HttpServletRequest request) {
        HttpSession session = request.getSession();
        request.changeSessionId();
        session.removeAttribute(AdminInterceptor.SESSION_USUARIO);
        session.removeAttribute(AdminInterceptor.SESSION_ROL);
        session.removeAttribute(AdminInterceptor.SESSION_COCINA);
        session.removeAttribute(MeseraInterceptor.SESSION_MESERA);
        session.removeAttribute(MeseraInterceptor.SESSION_MESERA_ID);
        return session;
    }

    private String error(Model model, String usuario) {
        model.addAttribute("error", "Usuario o contraseña incorrectos");
        model.addAttribute("usuarioIngresado", usuario);
        return "login";
    }
}
