package pe.uch.introspringmvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpSession;

import pe.uch.introspringmvc.model.ItemPedido;
import pe.uch.introspringmvc.model.Pedido;
import pe.uch.introspringmvc.model.ProductoPrecio;
import pe.uch.introspringmvc.repository.CategoriaRepository;
import pe.uch.introspringmvc.repository.PedidoRepository;
import pe.uch.introspringmvc.repository.ProductoPrecioRepository;
import pe.uch.introspringmvc.security.MeseraInterceptor;
import pe.uch.introspringmvc.service.CarritoService;

@Controller
public class RestauranteController {

    private final ProductoPrecioRepository ppRepo;
    private final PedidoRepository pedidoRepo;
    
    @Autowired
    private CategoriaRepository categoriaRepo;

    @Autowired
    private CarritoService carritoService;

    public RestauranteController(ProductoPrecioRepository ppRepo, PedidoRepository pedidoRepo) {
        this.ppRepo = ppRepo;
        this.pedidoRepo = pedidoRepo;
    }

    // =====================================================================
    // MENÚ DIGITAL 
    // =====================================================================
    @GetMapping("/menu")
    public String mostrarMenu(Model model, HttpSession session) {
        boolean esMesera = MeseraInterceptor.esMesera(session);
        Integer mesaActual = (Integer) session.getAttribute(MeseraInterceptor.SESSION_MESA);
        
        if (esMesera && mesaActual == null) return "redirect:/mesera/mesa";

        model.addAttribute("categorias", categoriaRepo.findAll());
        model.addAttribute("esMesera", esMesera);
        model.addAttribute("nombreMesera", session.getAttribute(MeseraInterceptor.SESSION_MESERA));
        model.addAttribute("mesaActual", mesaActual);
        
        List<ItemPedido> carrito = carritoService.obtener(session);
        model.addAttribute("totalItems", carritoService.cantidadTotal(carrito));
        return "menu";
    }

    
    @PostMapping("/agregar")
    public String agregarAlCarrito(@RequestParam("idPrecio") Integer idPrecio, HttpSession session) {
        carritoService.agregar(session, idPrecio);
        return "redirect:/menu";
    }

    @PostMapping("/aumentar")
    public String aumentarCantidad(@RequestParam("idPrecio") Integer idPrecio, HttpSession session) {
        carritoService.aumentar(session, idPrecio);
        return "redirect:/menu";
    }

    @PostMapping("/disminuir")
    public String disminuirCantidad(@RequestParam("idPrecio") Integer idPrecio, HttpSession session) {
        carritoService.disminuir(session, idPrecio);
        return "redirect:/menu";
    }

    @PostMapping("/eliminar")
    public String eliminarDelCarrito(@RequestParam("idPrecio") Integer idPrecio, HttpSession session) {
        carritoService.eliminar(session, idPrecio);
        return "redirect:/menu";
    }

    
    @GetMapping("/carrito")
    public String verCarrito() {
        return "redirect:/menu";
    }

    @GetMapping("/vaciar")
    public String vaciarCarrito(HttpSession session) {
        carritoService.vaciar(session);
        return "redirect:/menu";
    }

    
    @GetMapping("/api/carrito")
    @ResponseBody
    public Map<String, Object> apiCarrito(HttpSession session) {
        return resumenCarrito(session, null);
    }

    @PostMapping("/api/carrito/{accion}")
    @ResponseBody
    public Map<String, Object> apiAccionCarrito(@PathVariable("accion") String accion,
                                                @RequestParam(value = "idPrecio", required = false) Integer idPrecio,
                                                HttpSession session) {
        String error = null;
        switch (accion) {
            case "agregar":   if (idPrecio != null) error = carritoService.agregar(session, idPrecio); break;
            case "aumentar":  if (idPrecio != null) error = carritoService.aumentar(session, idPrecio); break;
            case "disminuir": if (idPrecio != null) carritoService.disminuir(session, idPrecio); break;
            case "eliminar":  if (idPrecio != null) carritoService.eliminar(session, idPrecio); break;
            case "vaciar":    carritoService.vaciar(session); break;
            default:          error = "Acción no válida.";
        }
        return resumenCarrito(session, error);
    }

    private Map<String, Object> resumenCarrito(HttpSession session, String error) {
        List<ItemPedido> carrito = carritoService.obtener(session);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ItemPedido item : carrito) {
            ProductoPrecio pp = item.getProductoPrecio();
            Map<String, Object> fila = new HashMap<>();
            fila.put("idPrecio", pp.getIdPrecio());
            fila.put("nombre", pp.getProducto().getNombre());
            fila.put("tamano", pp.getTamano());
            fila.put("precio", pp.getPrecio());
            fila.put("cantidad", item.getCantidad());
            fila.put("subtotal", item.getSubtotal());
            items.add(fila);
        }
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("items", items);
        respuesta.put("cantidad", carritoService.cantidadTotal(carrito));
        respuesta.put("total", carritoService.total(carrito));
        respuesta.put("error", error);
        return respuesta;
    }

    
    @GetMapping("/api/platos")
    @ResponseBody
    public List<Map<String, Object>> apiPlatos() {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (ProductoPrecio pp : ppRepo.findAll()) {
            Map<String, Object> fila = new HashMap<>();
            fila.put("idPrecio", pp.getIdPrecio());
            fila.put("stock", pp.getStock());
            fila.put("estado", pp.getEstado());
            lista.add(fila);
        }
        return lista;
    }

    @PostMapping("/confirmar")
    public String confirmarPedido(@RequestParam(value = "observaciones", required = false) String observaciones,
                                  HttpSession session, RedirectAttributes ra) {
        
        String cliente = (String) session.getAttribute(MeseraInterceptor.SESSION_MESERA);
        Integer mesa = (Integer) session.getAttribute(MeseraInterceptor.SESSION_MESA);
        if (mesa == null) return "redirect:/mesera/mesa";

        List<ItemPedido> carrito = carritoService.obtener(session);
        if (carrito.isEmpty()) return "redirect:/menu";

        List<Pedido> pedidosActivosMesa = pedidoRepo.findByNumeroMesaAndEstadoIn(mesa, List.of("PENDIENTE", "EN PROCESO", "SERVIDO"));
        if (!pedidosActivosMesa.isEmpty()) {
            Pedido pedidoExistente = pedidosActivosMesa.get(0);
            if (!pedidoExistente.getNombreMesera().equalsIgnoreCase(cliente)) {
                ra.addFlashAttribute("errorMesa", "La mesa " + mesa + " ya está siendo atendida por " + pedidoExistente.getNombreMesera() + ".");
                ra.addFlashAttribute("observacionesTemp", observaciones);
                return "redirect:/menu";
            }
        }

        List<Pedido> pedidosMesa = pedidoRepo.findByNumeroMesaAndEstadoIn(mesa, List.of("PENDIENTE"));
        Pedido pedidoActual;

        if (!pedidosMesa.isEmpty()) {
            pedidoActual = pedidosMesa.get(0);
        } else {
            pedidoActual = new Pedido(mesa, cliente, 0.0);
        }

        for (ItemPedido item : carrito) {
            ProductoPrecio ppFresco = ppRepo.findById(item.getProductoPrecio().getIdPrecio()).orElse(null);
            if (ppFresco != null) {
                boolean encontrado = false;
                for (ItemPedido itemExistente : pedidoActual.getItems()) {
                    if (itemExistente.getProductoPrecio().getIdPrecio().equals(ppFresco.getIdPrecio())) {
                        itemExistente.setCantidad(itemExistente.getCantidad() + item.getCantidad());
                        encontrado = true;
                        break;
                    }
                }
                if (!encontrado) {
                    ItemPedido nuevoItem = new ItemPedido(ppFresco, item.getCantidad());
                    nuevoItem.setPedido(pedidoActual);
                    pedidoActual.getItems().add(nuevoItem);
                }
            }
        }

        double nuevoTotal = pedidoActual.getItems().stream().mapToDouble(ItemPedido::getSubtotal).sum();
        pedidoActual.setTotal(nuevoTotal);
        pedidoActual.setNombreMesera(cliente);

        if (observaciones != null && !observaciones.trim().isEmpty()) {
            pedidoActual.setObservaciones(observaciones);
        }

        pedidoRepo.save(pedidoActual);

        session.setAttribute("meseraActual", cliente);
        session.setAttribute(MeseraInterceptor.SESSION_MESA, mesa);
        
        session.removeAttribute(CarritoService.SESSION_CARRITO);
        return "redirect:/exito?mesa=" + mesa;
    }

    @GetMapping("/exito")
    public String pedidoExitoso(@RequestParam("mesa") Integer mesa, Model model) {
        model.addAttribute("mesa", mesa);
        return "exito";
    }

    @PostMapping("/cobrarMesa")
    public String cobrarMesa(@RequestParam("numeroMesa") Integer numeroMesa, 
                             @RequestParam("metodoPago") String metodoPago,
                             HttpSession session) {
        List<Pedido> pedidosMesa = pedidoRepo.findByNumeroMesaAndEstadoIn(numeroMesa, List.of("PENDIENTE", "EN PROCESO", "SERVIDO"));
        
        String mesera = (String) session.getAttribute(MeseraInterceptor.SESSION_MESERA);
        if (mesera == null || pedidosMesa.stream().anyMatch(p -> !mesera.equalsIgnoreCase(p.getNombreMesera()))) {
            return "redirect:/mis-pedidos";
        }
        
        boolean todosServidos = pedidosMesa.stream().allMatch(p -> "SERVIDO".equals(p.getEstado()));
        
        if (todosServidos && !pedidosMesa.isEmpty()) {
            for (Pedido p : pedidosMesa) {
                p.setEstado("REALIZADO");
                p.setMetodoPago(metodoPago);
                pedidoRepo.save(p);
            }
        }
        return "redirect:/mis-pedidos"; 
    }

    @GetMapping("/cocina")
    public String verCocina(Model model) {
        model.addAttribute("listaPlatos", ppRepo.findAll());
        return "cocina";
    }

    @GetMapping("/api/pedidos-activos")
    @ResponseBody
    public List<Pedido> apiPedidosActivos() {
        return pedidoRepo.findByEstadoInOrderByIdPedidoAsc(List.of("PENDIENTE", "EN PROCESO"));
    }

    @PostMapping("/cambiarEstado")
    public String cambiarEstado(@RequestParam("idPedido") Long idPedido, @RequestParam("nuevoEstado") String nuevoEstado) {
        pedidoRepo.findById(idPedido).ifPresent(p -> {
            p.setEstado(nuevoEstado);
            pedidoRepo.save(p);
        });
        return "redirect:/cocina";
    }

    @PostMapping("/api/item-servido")
    @ResponseBody
    public String marcarItemServido(@RequestParam("idItem") Long idItem) {
        Pedido p = pedidoRepo.findByItemsId(idItem);
        if (p == null) return "no-encontrado";
        for (ItemPedido item : p.getItems()) {
            if (item.getId().equals(idItem)) item.setServido(true);
        }
        
        boolean todos = p.getItems().stream().allMatch(ItemPedido::getServido);
        if (todos) p.setEstado("SERVIDO");
        pedidoRepo.save(p);
        return "ok";
    }

    @PostMapping("/actualizarPlato")
    public String actualizarPlato(@RequestParam("idPrecio") Integer idPrecio, @RequestParam("nuevoStock") Integer nuevoStock, @RequestParam("nuevoEstado") String nuevoEstado) {
        ppRepo.findById(idPrecio).ifPresent(pp -> {
            if (nuevoStock <= 0) {
                pp.setStock(0);
                pp.setEstado("AGOTADO");
            } else {
                pp.setStock(nuevoStock);
                pp.setEstado(nuevoEstado);
            }
            ppRepo.save(pp);
        });
        return "redirect:/cocina";
    }

    @GetMapping("/api/historial-pedidos")
    @ResponseBody
    public List<Pedido> apiHistorialPedidos(
            @RequestParam(value = "mesa", required = false) Integer mesa, 
            @RequestParam(value = "mesera", required = false) String mesera,
            @RequestParam(value = "fecha", required = false) String fechaStr) {
        
        LocalDate fecha = (fechaStr == null || fechaStr.isEmpty()) ? LocalDate.now() : LocalDate.parse(fechaStr);
        LocalDateTime inicio = fecha.atStartOfDay();
        LocalDateTime fin = fecha.atTime(23, 59, 59);

        List<Pedido> pedidosRealizados = pedidoRepo.findByEstadoAndFechaHoraRealizadoBetween("REALIZADO", inicio, fin).stream()
                .filter(p -> mesa == null || mesa == 0 || p.getNumeroMesa().equals(mesa))
                .filter(p -> mesera == null || mesera.trim().isEmpty() || p.getNombreMesera().equalsIgnoreCase(mesera.trim()))
                .collect(Collectors.toList());

        Map<String, List<Pedido>> agrupados = pedidosRealizados.stream()
                .collect(Collectors.groupingBy(p -> p.getNumeroMesa() + "_" + p.getFechaHoraRealizado().withSecond(0).withNano(0)));

        List<Pedido> historialAgrupado = new ArrayList<>();

        for (List<Pedido> grupo : agrupados.values()) {
            Pedido pedidoUnificado = new Pedido();
            Pedido primero = grupo.get(0);
            Pedido ultimo = grupo.get(grupo.size() - 1);

            pedidoUnificado.setIdPedido(ultimo.getIdPedido()); 
            pedidoUnificado.setNumeroMesa(primero.getNumeroMesa());
            pedidoUnificado.setNombreMesera(ultimo.getNombreMesera());
            pedidoUnificado.setEstado("REALIZADO");
            pedidoUnificado.setFechaHoraPedido(primero.getFechaHoraPedido());
            pedidoUnificado.setFechaHoraRealizado(primero.getFechaHoraRealizado());
            pedidoUnificado.setMetodoPago(primero.getMetodoPago());
            pedidoUnificado.setObservaciones(primero.getObservaciones());

            double totalSumado = 0;
            List<ItemPedido> todosLosItems = new ArrayList<>();
            for (Pedido p : grupo) {
                todosLosItems.addAll(p.getItems());
                totalSumado += p.getTotal();
            }
            pedidoUnificado.setItems(todosLosItems);
            pedidoUnificado.setTotal(totalSumado);
            historialAgrupado.add(pedidoUnificado);
        }

        return historialAgrupado.stream()
                .sorted((a, b) -> b.getFechaHoraRealizado().compareTo(a.getFechaHoraRealizado()))
                .collect(Collectors.toList());
    }

    @GetMapping("/mis-pedidos")
    public String verMisPedidos(@RequestParam(value = "mesera", required = false) String mesera, HttpSession session, Model model) {
        
        mesera = (String) session.getAttribute(MeseraInterceptor.SESSION_MESERA);

        if (mesera != null && !mesera.isEmpty()) {
            List<Pedido> mis = pedidoRepo.findByNombreMeseraOrderByIdPedidoDesc(mesera);
            
            List<Pedido> activos = mis.stream()
                    .filter(p -> !"REALIZADO".equals(p.getEstado()))
                    .collect(Collectors.toList());

            Map<Integer, List<Pedido>> agrupadosActivos = activos.stream()
                    .collect(Collectors.groupingBy(Pedido::getNumeroMesa));

            List<Pedido> pedidosActivosUnificados = new ArrayList<>();
            Map<Long, String> estadosItems = new HashMap<>();
            Map<Integer, List<String>> notasPorMesa = new HashMap<>();
            
            for (Map.Entry<Integer, List<Pedido>> entry : agrupadosActivos.entrySet()) {
                List<Pedido> pedidosDeLaMesa = entry.getValue();
                Pedido pedidoUnificado = new Pedido();
                pedidoUnificado.setIdPedido(pedidosDeLaMesa.get(pedidosDeLaMesa.size() - 1).getIdPedido()); 
                pedidoUnificado.setNumeroMesa(entry.getKey());
                pedidoUnificado.setNombreMesera(mesera);
                
                pedidosDeLaMesa.sort(Comparator.comparing(Pedido::getIdPedido));
                
                List<String> listaNotas = new ArrayList<>();
                for (Pedido p : pedidosDeLaMesa) {
                    if (p.getObservaciones() != null && !p.getObservaciones().trim().isEmpty()) {
                        listaNotas.add(p.getObservaciones());
                    }
                }
                notasPorMesa.put(entry.getKey(), listaNotas);
                
                boolean todosServidos = pedidosDeLaMesa.stream().allMatch(p -> "SERVIDO".equals(p.getEstado()));
                pedidoUnificado.setEstado(todosServidos ? "SERVIDO" : "EN PROCESO");
                
                double totalSumado = 0;
                List<ItemPedido> todosLosItems = new ArrayList<>();
                
                for (Pedido p : pedidosDeLaMesa) {
                    for (ItemPedido item : p.getItems()) {
                        todosLosItems.add(item);
                        estadosItems.put(item.getId(), item.getServido() ? "SERVIDO" : p.getEstado()); 
                    }
                    totalSumado += p.getTotal();
                }
                
                pedidoUnificado.setItems(todosLosItems);
                pedidoUnificado.setTotal(totalSumado);
                pedidosActivosUnificados.add(pedidoUnificado);
            }

            List<Pedido> terminados = mis.stream()
                    .filter(p -> "REALIZADO".equals(p.getEstado()))
                    .collect(Collectors.toList());

            Map<String, List<Pedido>> agrupadosTerminados = terminados.stream()
                    .collect(Collectors.groupingBy(p -> 
                        p.getNumeroMesa() + "_" + p.getFechaHoraRealizado().withSecond(0).withNano(0)
                    ));

            List<Pedido> pedidosTerminadosUnificados = new ArrayList<>();
            
            for (Map.Entry<String, List<Pedido>> entry : agrupadosTerminados.entrySet()) {
                List<Pedido> pedidosDeLaMesa = entry.getValue();
                
                pedidosDeLaMesa.sort(Comparator.comparing(Pedido::getIdPedido));
                
                Pedido pedidoUnificado = new Pedido();
                pedidoUnificado.setIdPedido(pedidosDeLaMesa.get(pedidosDeLaMesa.size() - 1).getIdPedido()); 
                pedidoUnificado.setNumeroMesa(pedidosDeLaMesa.get(0).getNumeroMesa());
                pedidoUnificado.setNombreMesera(mesera);
                pedidoUnificado.setEstado("REALIZADO");
                pedidoUnificado.setFechaHoraPedido(pedidosDeLaMesa.get(0).getFechaHoraPedido());
                pedidoUnificado.setFechaHoraRealizado(pedidosDeLaMesa.get(0).getFechaHoraRealizado());
                pedidoUnificado.setMetodoPago(pedidosDeLaMesa.get(0).getMetodoPago());
                
                List<String> listaNotas = new ArrayList<>();
                for (Pedido p : pedidosDeLaMesa) {
                    if (p.getObservaciones() != null && !p.getObservaciones().trim().isEmpty()) {
                        listaNotas.add(p.getObservaciones());
                    }
                }
                pedidoUnificado.setListaNotasSeparadas(listaNotas);
                
                double totalSumado = 0;
                List<ItemPedido> todosLosItems = new ArrayList<>();
                for (Pedido p : pedidosDeLaMesa) {
                    todosLosItems.addAll(p.getItems());
                    totalSumado += p.getTotal();
                }
                pedidoUnificado.setItems(todosLosItems);
                pedidoUnificado.setTotal(totalSumado);
                pedidosTerminadosUnificados.add(pedidoUnificado);
            }

            pedidosTerminadosUnificados.sort((a, b) -> b.getFechaHoraRealizado().compareTo(a.getFechaHoraRealizado()));

            model.addAttribute("pedidosActivos", pedidosActivosUnificados);
            model.addAttribute("estadosItems", estadosItems);
            model.addAttribute("notasPorMesa", notasPorMesa);
            model.addAttribute("pedidosTerminados", pedidosTerminadosUnificados);
            model.addAttribute("nombreMesera", mesera);
        } else {
            model.addAttribute("pedidosActivos", new ArrayList<Pedido>());
            model.addAttribute("pedidosTerminados", new ArrayList<Pedido>());
            model.addAttribute("nombreMesera", "No identificada");
        }
        
        model.addAttribute("mesaActual", session.getAttribute(MeseraInterceptor.SESSION_MESA));
        return "mis-pedidos";
    }
}