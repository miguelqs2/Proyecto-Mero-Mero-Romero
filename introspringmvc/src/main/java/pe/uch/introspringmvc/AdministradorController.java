package pe.uch.introspringmvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;


import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import pe.uch.introspringmvc.model.*;
import pe.uch.introspringmvc.repository.*;
import pe.uch.introspringmvc.security.AdminInterceptor;
import pe.uch.introspringmvc.util.ExcelSimple;

@Controller
public class AdministradorController {
    private final PedidoRepository pedidoRepo;
    private final ProductoPrecioRepository precioRepo;
    private final CategoriaRepository categoriaRepo;
    private final MeseraRepository meseraRepo;
    private final UsuarioRepository usuarioRepo;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public AdministradorController(PedidoRepository pedidoRepo, ProductoPrecioRepository precioRepo,
                                   CategoriaRepository categoriaRepo, MeseraRepository meseraRepo,
                                   UsuarioRepository usuarioRepo) {
        this.pedidoRepo = pedidoRepo;
        this.precioRepo = precioRepo;
        this.categoriaRepo = categoriaRepo;
        this.meseraRepo = meseraRepo;
        this.usuarioRepo = usuarioRepo;
    }

    @GetMapping("/admin")
    public String panel(@RequestParam(defaultValue = "inicio") String seccion,
                        @RequestParam(required = false) String fecha,
                        @RequestParam(required = false) Integer mesa,
                        @RequestParam(required = false) String mesera,
                        @RequestParam(required = false) Integer editar,
                        HttpSession session,
                        Model model) {
        model.addAttribute("adminUsuario", session.getAttribute(AdminInterceptor.SESSION_USUARIO));
        model.addAttribute("adminRol", session.getAttribute(AdminInterceptor.SESSION_ROL));
        LocalDate hoy = LocalDate.now();
        LocalDate fechaFiltro = (fecha == null || fecha.isBlank()) ? hoy : LocalDate.parse(fecha);
        List<Pedido> todos = pedidoRepo.findAll();
        List<ProductoPrecio> presentaciones = precioRepo.findAll();
        List<Mesera> personal = meseraRepo.findAll();
        List<Pedido> pedidosHoy = todos.stream().filter(p -> p.getFechaHoraPedido() != null && p.getFechaHoraPedido().toLocalDate().equals(hoy)).collect(Collectors.toList());
        List<Pedido> cobradosHoy = todos.stream().filter(p -> "REALIZADO".equalsIgnoreCase(p.getEstado()) && p.getFechaHoraRealizado() != null && p.getFechaHoraRealizado().toLocalDate().equals(hoy)).collect(Collectors.toList());
        List<Pedido> activos = todos.stream().filter(p -> List.of("PENDIENTE", "EN PROCESO", "SERVIDO").contains(p.getEstado())).sorted(Comparator.comparing(Pedido::getIdPedido).reversed()).collect(Collectors.toList());

        double totalHoy = cobradosHoy.stream().mapToDouble(Pedido::getTotal).sum();
        model.addAttribute("seccion", seccion);
        model.addAttribute("fechaHoy", hoy.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", new Locale("es", "PE"))));
        model.addAttribute("fechaActual", hoy.toString());
        model.addAttribute("totalHoy", totalHoy);
        model.addAttribute("cantidadCobrados", cobradosHoy.size());
        model.addAttribute("platosVendidos", cobradosHoy.stream().flatMap(p -> p.getItems().stream()).mapToInt(ItemPedido::getCantidad).sum());
        model.addAttribute("pendientes", activos.stream().filter(p -> "PENDIENTE".equals(p.getEstado())).count());
        model.addAttribute("enPreparacion", activos.stream().filter(p -> "EN PROCESO".equals(p.getEstado())).count());
        model.addAttribute("agotados", presentaciones.stream().filter(p -> p.getStock() == null || p.getStock() <= 0 || "AGOTADO".equalsIgnoreCase(p.getEstado())).count());
        model.addAttribute("pedidosRecientes", todos.stream().sorted(Comparator.comparing(Pedido::getIdPedido).reversed()).limit(4).collect(Collectors.toList()));
        model.addAttribute("pedidosActivos", activos);
        model.addAttribute("presentaciones", presentaciones);
        model.addAttribute("categorias", categoriaRepo.findAll());
        model.addAttribute("personal", personal);
        model.addAttribute("cuentasCocina", usuarioRepo.findAll().stream().filter(u -> "COCINA".equalsIgnoreCase(u.getRol())).collect(Collectors.toList()));
        model.addAttribute("fechaFiltro", fechaFiltro.toString());
        model.addAttribute("filtroMesa", mesa == null ? 0 : mesa);
        model.addAttribute("filtroMesera", mesera == null ? "" : mesera);
        
        TreeSet<String> nombresHistorial = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        personal.forEach(m -> { if (m.getNombre() != null) nombresHistorial.add(m.getNombre()); });
        todos.forEach(p -> { if (p.getNombreMesera() != null && !p.getNombreMesera().isBlank()) nombresHistorial.add(p.getNombreMesera()); });
        model.addAttribute("meserasHistorial", new ArrayList<>(nombresHistorial));

        List<Pedido> cobradosFecha = todos.stream().filter(p -> "REALIZADO".equalsIgnoreCase(p.getEstado()) && p.getFechaHoraRealizado() != null && p.getFechaHoraRealizado().toLocalDate().equals(fechaFiltro))
                .filter(p -> mesa == null || mesa == 0 || Objects.equals(p.getNumeroMesa(), mesa))
                .filter(p -> mesera == null || mesera.isBlank() || (p.getNombreMesera() != null && p.getNombreMesera().equalsIgnoreCase(mesera)))
                .sorted(Comparator.comparing(Pedido::getFechaHoraRealizado).reversed()).collect(Collectors.toList());
        model.addAttribute("historial", cobradosFecha);
        model.addAttribute("totalFecha", cobradosFecha.stream().mapToDouble(Pedido::getTotal).sum());

        Map<String, Double> pagos = new LinkedHashMap<>();
        for (String metodo : List.of("Efectivo", "Yape", "Plin", "Tarjeta")) {
            pagos.put(metodo, cobradosHoy.stream().filter(p -> metodo.equalsIgnoreCase(p.getMetodoPago())).mapToDouble(Pedido::getTotal).sum());
        }
        model.addAttribute("ventasPago", pagos);
        Map<String, Double> ventasMesera = new LinkedHashMap<>();
        cobradosHoy.stream().filter(p -> p.getNombreMesera() != null).forEach(p -> ventasMesera.merge(p.getNombreMesera(), p.getTotal(), Double::sum));
        model.addAttribute("ventasMesera", ventasMesera);

        Map<String, Integer> ranking = new HashMap<>();
        cobradosHoy.stream().flatMap(p -> p.getItems().stream()).forEach(i -> {
            String nombre = i.getProductoPrecio().getProducto().getNombre() + " · " + i.getProductoPrecio().getTamano();
            ranking.merge(nombre, i.getCantidad(), Integer::sum);
        });
        List<Map.Entry<String, Integer>> masVendidos = ranking.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(5).collect(Collectors.toList());
        model.addAttribute("masVendidos", masVendidos);
        model.addAttribute("editarMesera", editar == null ? null : meseraRepo.findById(editar).orElse(null));
        model.addAttribute("fechaFormato", FECHA);
        model.addAttribute("horaFormato", HORA);
        return "admin";
    }

    
    @GetMapping("/admin/ventas/exportar")
    public ResponseEntity<byte[]> exportarVentas(@RequestParam(required = false) String fecha) {
        LocalDate hoy = (fecha == null || fecha.isBlank()) ? LocalDate.now() : LocalDate.parse(fecha);
        List<Pedido> cobradosHoy = pedidoRepo.findAll().stream()
                .filter(p -> "REALIZADO".equalsIgnoreCase(p.getEstado()) && p.getFechaHoraRealizado() != null
                        && p.getFechaHoraRealizado().toLocalDate().equals(hoy))
                .sorted(Comparator.comparing(Pedido::getFechaHoraRealizado))
                .collect(Collectors.toList());

        List<String> encabezados = List.of("Pedido", "Mesa", "Mesera", "Productos", "Total (S/)",
                "Metodo de pago", "Hora", "Tiempo de preparacion");
        List<List<Object>> filas = new ArrayList<>();
        for (Pedido p : cobradosHoy) {
            String productos = p.getItems().stream()
                    .map(i -> i.getCantidad() + " x " + i.getProductoPrecio().getProducto().getNombre()
                            + " (" + i.getProductoPrecio().getTamano() + ")")
                    .collect(Collectors.joining(" | "));
            List<Object> fila = new ArrayList<>();
            fila.add(p.getIdPedido());                                            
            fila.add(p.getNumeroMesa());                                          
            fila.add(p.getNombreMesera() == null ? "-" : p.getNombreMesera());    
            fila.add(productos);                                                  
            fila.add(p.getTotal() == null ? 0.0 : p.getTotal());                  
            fila.add(p.getMetodoPago() == null ? "-" : p.getMetodoPago());        
            fila.add(p.getFechaHoraRealizado().format(HORA));                     
            fila.add(p.getDuracionPreparacion());                                 
            filas.add(fila);
        }

        int[] anchos = {9, 7, 14, 60, 11, 16, 8, 22};
        byte[] excel = ExcelSimple.crear("Ventas " + hoy.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")),
                encabezados, filas, anchos);

        String nombreArchivo = "ventas_" + hoy + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombreArchivo + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }

    @GetMapping("/admin/salir")
    public String salirDelPanel(HttpSession session) {
        
        session.removeAttribute(AdminInterceptor.SESSION_USUARIO);
        session.removeAttribute(AdminInterceptor.SESSION_ROL);
        return "redirect:/login";
    }

    @PostMapping("/admin/stock")
    public String actualizarStock(@RequestParam Integer idPrecio, @RequestParam Integer nuevoStock, RedirectAttributes ra) {
        precioRepo.findById(idPrecio).ifPresent(pp -> {
            pp.setStock(Math.max(0, nuevoStock));
            pp.setEstado(pp.getStock() == 0 ? "AGOTADO" : "DISPONIBLE");
            precioRepo.save(pp);
        });
        ra.addFlashAttribute("mensaje", "Stock actualizado correctamente.");
        return "redirect:/admin?seccion=platos";
    }

    @PostMapping("/admin/precio")
    public String actualizarPrecio(@RequestParam Integer idPrecio, @RequestParam Double nuevoPrecio, RedirectAttributes ra) {
        if (nuevoPrecio != null && nuevoPrecio > 0) {
            precioRepo.findById(idPrecio).ifPresent(pp -> { pp.setPrecio(nuevoPrecio); precioRepo.save(pp); });
            ra.addFlashAttribute("mensaje", "Precio actualizado correctamente.");
        } else ra.addFlashAttribute("error", "Ingresa un precio mayor que cero.");
        return "redirect:/admin?seccion=precios";
    }

    @PostMapping("/admin/meseras/guardar")
    public String guardarMesera(@RequestParam(required = false) Integer idMesera,
                                @RequestParam String nombre, @RequestParam String apellido,
                                @RequestParam String usuario, @RequestParam(required = false) String password,
                                @RequestParam(required = false) String confirmarPassword,
                                RedirectAttributes ra) {
        boolean editando = idMesera != null;
        String nombreLimpio = nombre == null ? "" : nombre.trim();
        String apellidoLimpio = apellido == null ? "" : apellido.trim();
        
        String usuarioLimpio = usuario == null ? "" : usuario.trim();

        
        Map<String, String> datos = new HashMap<>();
        datos.put("nombre", nombreLimpio);
        datos.put("apellido", apellidoLimpio);
        datos.put("usuario", usuarioLimpio);
        String destinoError = editando ? "redirect:/admin?seccion=cuentas&editar=" + idMesera : "redirect:/admin?seccion=cuentas";
        String atributoDatos = editando ? "datosEdicion" : "datosNueva";

        String error = null;
        Mesera m = editando ? meseraRepo.findById(idMesera).orElse(null) : new Mesera();
        if (m == null) {
            ra.addFlashAttribute("error", "La cuenta que intentas editar ya no existe.");
            return "redirect:/admin?seccion=cuentas";
        }
        if (nombreLimpio.isEmpty() || apellidoLimpio.isEmpty() || usuarioLimpio.isEmpty()) {
            error = "Completa nombres, apellidos y usuario.";
        } else if (meseraRepo.findByNombreIgnoreCase(nombreLimpio).filter(x -> !Objects.equals(x.getIdMesera(), idMesera)).isPresent()) {
            error = "Ya existe una mesera registrada con ese nombre.";
        } else if (meseraRepo.findByUsuarioIgnoreCase(usuarioLimpio).filter(x -> !Objects.equals(x.getIdMesera(), idMesera)).isPresent()) {
            
            error = "Ese nombre de usuario ya está en uso.";
        } else if (usuarioRepo.findByNombreUsuarioIgnoreCase(usuarioLimpio).isPresent()) {
            error = "Ese nombre de usuario pertenece a un administrador. Elige otro.";
        } else if (!editando && (password == null || password.isEmpty())) {
            error = "Escribe una contraseña.";
        } else if (!editando && password.length() < 8) {
            error = "La contraseña debe tener mínimo 8 caracteres.";
        } else if (!editando && !password.equals(confirmarPassword)) {
            error = "Las contraseñas no coinciden.";
        } else if (editando && password != null && !password.isBlank() && password.length() < 8) {
            error = "La nueva contraseña debe tener mínimo 8 caracteres.";
        } else if (editando && password != null && !password.isBlank() && !password.equals(confirmarPassword)) {
            error = "Las contraseñas no coinciden.";
        }
        if (error != null) {
            ra.addFlashAttribute("error", error);
            ra.addFlashAttribute(atributoDatos, datos);
            return destinoError;
        }

        m.setNombre(nombreLimpio);
        m.setApellido(apellidoLimpio);
        m.setUsuario(usuarioLimpio);
        // Al editar, si la contraseña se deja vacía se conserva la actual
        if (password != null && !password.isBlank()) m.setPasswordHash(encoder.encode(password));
        if (m.getFechaCreacion() == null) m.setFechaCreacion(LocalDate.now());
        if (m.getActiva() == null) m.setActiva(true);
        meseraRepo.save(m);
        ra.addFlashAttribute("mensaje", editando ? "Cuenta actualizada correctamente." : "Cuenta creada correctamente.");
        return "redirect:/admin?seccion=cuentas";
    }

    
    @PostMapping("/admin/meseras/eliminar")
    public String eliminarMesera(@RequestParam Integer idMesera, RedirectAttributes ra) {
        Mesera m = meseraRepo.findById(idMesera).orElse(null);
        if (m == null) {
            ra.addFlashAttribute("error", "La cuenta que intentas eliminar ya no existe.");
            return "redirect:/admin?seccion=cuentas";
        }
        String nombreCompleto = (m.getNombre() + " " + (m.getApellido() == null ? "" : m.getApellido())).trim();
        meseraRepo.delete(m);
        ra.addFlashAttribute("mensaje", "Cuenta de " + nombreCompleto + " eliminada. Sus ventas anteriores se conservan en el historial.");
        return "redirect:/admin?seccion=cuentas";
    }

    
    @PostMapping("/admin/cocina/guardar")
    public String guardarCocina(@RequestParam Integer idUsuario, @RequestParam String usuario,
                                @RequestParam(required = false) String password,
                                @RequestParam(required = false) String confirmarPassword,
                                RedirectAttributes ra) {
        Usuario u = usuarioRepo.findById(idUsuario).filter(x -> "COCINA".equalsIgnoreCase(x.getRol())).orElse(null);
        if (u == null) {
            ra.addFlashAttribute("error", "La cuenta de cocina que intentas editar ya no existe.");
            return "redirect:/admin?seccion=cuentas";
        }
        String usuarioLimpio = usuario == null ? "" : usuario.trim();
        boolean cambiaPassword = password != null && !password.isBlank();
        String error = null;
        if (usuarioLimpio.isEmpty()) {
            error = "Escribe el usuario de cocina.";
        } else if (usuarioRepo.findByNombreUsuarioIgnoreCase(usuarioLimpio).filter(x -> !Objects.equals(x.getIdUsuario(), idUsuario)).isPresent()) {
            error = "Ese nombre de usuario ya está en uso.";
        } else if (meseraRepo.findByUsuarioIgnoreCase(usuarioLimpio).isPresent()) {
            error = "Ese nombre de usuario pertenece a una mesera. Elige otro.";
        } else if (cambiaPassword && password.length() < 4) {
            error = "La nueva contraseña debe tener mínimo 4 caracteres.";
        } else if (cambiaPassword && !password.equals(confirmarPassword)) {
            error = "Las contraseñas no coinciden.";
        }
        if (error != null) {
            ra.addFlashAttribute("error", error);
            return "redirect:/admin?seccion=cuentas";
        }
        u.setNombreUsuario(usuarioLimpio);
        
        if (cambiaPassword) u.setPasswordHash(encoder.encode(password));
        usuarioRepo.save(u);
        ra.addFlashAttribute("mensaje", "Cuenta de cocina actualizada correctamente.");
        return "redirect:/admin?seccion=cuentas";
    }

    @PostMapping("/admin/meseras/estado")
    public String cambiarEstadoMesera(@RequestParam Integer idMesera, @RequestParam Boolean activa, RedirectAttributes ra) {
        meseraRepo.findById(idMesera).ifPresent(m -> { m.setActiva(activa); meseraRepo.save(m); });
        ra.addFlashAttribute("mensaje", "Estado de la cuenta actualizado.");
        return "redirect:/admin?seccion=cuentas";
    }
}
