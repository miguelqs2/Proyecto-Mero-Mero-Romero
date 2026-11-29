package pe.uch.introspringmvc.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;


public class AdminInterceptor implements HandlerInterceptor {

    public static final String SESSION_USUARIO = "adminUsuario";
    public static final String SESSION_ROL = "adminRol";
    public static final String SESSION_COCINA = "cocinaUsuario";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        HttpSession session = request.getSession(false);
        boolean logueado = session != null && session.getAttribute(SESSION_USUARIO) != null;
        if (!logueado) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        return true;
    }
}
