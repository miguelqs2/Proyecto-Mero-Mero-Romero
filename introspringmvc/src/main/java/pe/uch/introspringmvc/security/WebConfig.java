package pe.uch.introspringmvc.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pe.uch.introspringmvc.repository.MeseraRepository;
import pe.uch.introspringmvc.service.CarritoService;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final MeseraRepository meseraRepo;
    private final CarritoService carritoService;

    public WebConfig(MeseraRepository meseraRepo, CarritoService carritoService) {
        this.meseraRepo = meseraRepo;
        this.carritoService = carritoService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        
        registry.addInterceptor(new AdminInterceptor()).addPathPatterns("/admin", "/admin/**");
        
        registry.addInterceptor(new MeseraInterceptor(true, meseraRepo, carritoService)).addPathPatterns("/menu");
        
        registry.addInterceptor(new MeseraInterceptor(false, meseraRepo, carritoService)).addPathPatterns(
                "/agregar", "/aumentar", "/disminuir", "/eliminar", "/carrito", "/vaciar",
                "/confirmar", "/exito", "/mis-pedidos", "/cobrarMesa", "/mesera/**", "/api/carrito", "/api/carrito/**");
    }
}
