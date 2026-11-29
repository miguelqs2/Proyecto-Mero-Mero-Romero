package pe.uch.introspringmvc;

import java.util.*;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import pe.uch.introspringmvc.model.Pedido;
import pe.uch.introspringmvc.repository.PedidoRepository;
import pe.uch.introspringmvc.security.MeseraInterceptor;


@Controller
public class MeseraController {

    public static final int TOTAL_MESAS = 25;
    private static final List<String> ESTADOS_ACTIVOS = List.of("PENDIENTE", "EN PROCESO", "SERVIDO");

    private final PedidoRepository pedidoRepo;

    public MeseraController(PedidoRepository pedidoRepo) {
        this.pedidoRepo = pedidoRepo;
    }

    
    private Map<Integer, String> mesasOcupadas() {
        Map<Integer, String> ocupadas = new HashMap<>();
        for (Pedido p : pedidoRepo.findByEstadoInOrderByIdPedidoAsc(ESTADOS_ACTIVOS)) {
            ocupadas.putIfAbsent(p.getNumeroMesa(), p.getNombreMesera());
        }
        return ocupadas;
    }

    @GetMapping("/mesera/mesa")
    public String elegirMesa(HttpSession session, Model model) {
        if (!MeseraInterceptor.esMesera(session)) return "redirect:/login";
        String mesera = (String) session.getAttribute(MeseraInterceptor.SESSION_MESERA);
        Map<Integer, String> ocupadas = mesasOcupadas();

        List<Map<String, Object>> mesas = new ArrayList<>();
        for (int n = 1; n <= TOTAL_MESAS; n++) {
            String atendidaPor = ocupadas.get(n);
            Map<String, Object> mesa = new HashMap<>();
            mesa.put("numero", n);
            if (atendidaPor == null) {
                mesa.put("estado", "LIBRE");
            } else if (atendidaPor.equalsIgnoreCase(mesera)) {
                mesa.put("estado", "MIA");
            } else {
                mesa.put("estado", "OCUPADA");
                mesa.put("mesera", atendidaPor);
            }
            mesas.add(mesa);
        }
        model.addAttribute("mesas", mesas);
        model.addAttribute("nombreMesera", mesera);
        model.addAttribute("mesaActual", session.getAttribute(MeseraInterceptor.SESSION_MESA));
        return "mesa";
    }

    @PostMapping("/mesera/mesa")
    public String guardarMesa(@RequestParam Integer mesa, HttpSession session, RedirectAttributes ra) {
        if (!MeseraInterceptor.esMesera(session)) return "redirect:/login";
        String mesera = (String) session.getAttribute(MeseraInterceptor.SESSION_MESERA);
        if (mesa == null || mesa < 1 || mesa > TOTAL_MESAS) {
            ra.addFlashAttribute("error", "Selecciona una mesa válida.");
            return "redirect:/mesera/mesa";
        }
        String atendidaPor = mesasOcupadas().get(mesa);
        if (atendidaPor != null && !atendidaPor.equalsIgnoreCase(mesera)) {
            ra.addFlashAttribute("error", "La mesa " + mesa + " ya está siendo atendida por " + atendidaPor + ".");
            return "redirect:/mesera/mesa";
        }
        session.setAttribute(MeseraInterceptor.SESSION_MESA, mesa);
        return "redirect:/menu";
    }
}
