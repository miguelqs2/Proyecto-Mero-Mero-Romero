package pe.uch.introspringmvc.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;
import pe.uch.introspringmvc.repository.MeseraRepository;
import pe.uch.introspringmvc.service.CarritoService;


public class MeseraInterceptor implements HandlerInterceptor {

    private final boolean permitirAdmin;
    private final MeseraRepository meseraRepo;
    private final CarritoService carritoService;

    public MeseraInterceptor(boolean permitirAdmin, MeseraRepository meseraRepo, CarritoService carritoService) {
        this.permitirAdmin = permitirAdmin;
        this.meseraRepo = meseraRepo;
        this.carritoService = carritoService;
    }


    private void revocarSiCuentaNoValida(HttpSession session) {
        if (!esMesera(session)) return;
        Object id = session.getAttribute(SESSION_MESERA_ID);
        boolean valida = id instanceof Integer
                && meseraRepo.findById((Integer) id).map(m -> Boolean.TRUE.equals(m.getActiva())).orElse(false);
        if (!valida) {
            carritoService.vaciar(session);
            session.removeAttribute(SESSION_MESERA);
            session.removeAttribute(SESSION_MESERA_ID);
            session.removeAttribute(SESSION_MESA);
        }
    }

    public static final String SESSION_MESERA = "meseraLogueada";     // nombre de la mesera (el que se guarda en los pedidos)
    public static final String SESSION_MESERA_ID = "meseraLogueadaId";
    public static final String SESSION_MESA = "mesaActual";            // mesa que está atendiendo

    public static boolean esMesera(HttpSession session) {
        return session != null && session.getAttribute(SESSION_MESERA) != null;
    }

    public static boolean esAdmin(HttpSession session) {
        return session != null && session.getAttribute(AdminInterceptor.SESSION_USUARIO) != null;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        HttpSession session = request.getSession(false);
        revocarSiCuentaNoValida(session);
        if (esMesera(session) || (permitirAdmin && esAdmin(session))) {
            return true;
        }
        boolean esApi = request.getRequestURI().startsWith(request.getContextPath() + "/api/");
        if (esApi) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED); 
        } else if (esAdmin(session)) {
            response.sendRedirect(request.getContextPath() + "/admin"); 
        } else {
            response.sendRedirect(request.getContextPath() + "/login");
        }
        return false;
    }
}
