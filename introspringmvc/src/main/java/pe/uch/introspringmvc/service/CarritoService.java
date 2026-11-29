package pe.uch.introspringmvc.service;

import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import pe.uch.introspringmvc.model.ItemPedido;
import pe.uch.introspringmvc.model.ProductoPrecio;
import pe.uch.introspringmvc.repository.ProductoPrecioRepository;


@Service
public class CarritoService {

    public static final String SESSION_CARRITO = "carrito";

    private final ProductoPrecioRepository ppRepo;

    public CarritoService(ProductoPrecioRepository ppRepo) {
        this.ppRepo = ppRepo;
    }

    @SuppressWarnings("unchecked")
    public List<ItemPedido> obtener(HttpSession session) {
        List<ItemPedido> carrito = (List<ItemPedido>) session.getAttribute(SESSION_CARRITO);
        if (carrito == null) {
            carrito = new ArrayList<>();
            session.setAttribute(SESSION_CARRITO, carrito);
        }
        return carrito;
    }

    public int cantidadTotal(List<ItemPedido> carrito) {
        return carrito.stream().mapToInt(ItemPedido::getCantidad).sum();
    }

    public double total(List<ItemPedido> carrito) {
        return carrito.stream().mapToDouble(ItemPedido::getSubtotal).sum();
    }

    
    public String agregar(HttpSession session, Integer idPrecio) {
        ProductoPrecio pp = ppRepo.findById(idPrecio).orElse(null);
        if (pp == null) return "El producto ya no existe.";
        if (!"DISPONIBLE".equals(pp.getEstado()) || pp.getStock() == null || pp.getStock() <= 0) {
            return pp.getProducto().getNombre() + " (" + pp.getTamano() + ") está agotado.";
        }
        List<ItemPedido> carrito = obtener(session);
        ItemPedido item = buscar(carrito, idPrecio);
        if (item != null) {
            item.setCantidad(item.getCantidad() + 1);
            item.setProductoPrecio(pp); // precio actualizado
        } else {
            carrito.add(new ItemPedido(pp, 1));
        }
        descontarStock(pp, 1);
        session.setAttribute(SESSION_CARRITO, carrito);
        return null;
    }

    
    public String aumentar(HttpSession session, Integer idPrecio) {
        if (buscar(obtener(session), idPrecio) == null) return null;
        return agregar(session, idPrecio);
    }

    
    public void disminuir(HttpSession session, Integer idPrecio) {
        List<ItemPedido> carrito = obtener(session);
        ItemPedido item = buscar(carrito, idPrecio);
        if (item == null) return;
        if (item.getCantidad() > 1) item.setCantidad(item.getCantidad() - 1);
        else carrito.remove(item);
        devolverStock(idPrecio, 1);
        session.setAttribute(SESSION_CARRITO, carrito);
    }

    
    public void eliminar(HttpSession session, Integer idPrecio) {
        List<ItemPedido> carrito = obtener(session);
        ItemPedido item = buscar(carrito, idPrecio);
        if (item == null) return;
        carrito.remove(item);
        devolverStock(idPrecio, item.getCantidad());
        session.setAttribute(SESSION_CARRITO, carrito);
    }

    
    public void vaciar(HttpSession session) {
        @SuppressWarnings("unchecked")
        List<ItemPedido> carrito = (List<ItemPedido>) session.getAttribute(SESSION_CARRITO);
        if (carrito != null) {
            for (ItemPedido item : carrito) {
                devolverStock(item.getProductoPrecio().getIdPrecio(), item.getCantidad());
            }
        }
        session.removeAttribute(SESSION_CARRITO);
    }

    private ItemPedido buscar(List<ItemPedido> carrito, Integer idPrecio) {
        for (ItemPedido item : carrito) {
            if (item.getProductoPrecio().getIdPrecio().equals(idPrecio)) return item;
        }
        return null;
    }

    private void descontarStock(ProductoPrecio pp, int cantidad) {
        pp.setStock(pp.getStock() - cantidad);
        if (pp.getStock() <= 0) {
            pp.setStock(0);
            pp.setEstado("AGOTADO");
        }
        ppRepo.save(pp);
    }

    private void devolverStock(Integer idPrecio, int cantidad) {
        ppRepo.findById(idPrecio).ifPresent(p -> {
            p.setStock(p.getStock() + cantidad);
            if (p.getStock() > 0) p.setEstado("DISPONIBLE");
            ppRepo.save(p);
        });
    }
}
