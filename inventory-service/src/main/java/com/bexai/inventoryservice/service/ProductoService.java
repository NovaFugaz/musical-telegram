package com.bexai.inventoryservice.service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.inventoryservice.dto.EstadoRequest;
import com.bexai.inventoryservice.dto.PageResponse;
import com.bexai.inventoryservice.dto.ProductoRequest;
import com.bexai.inventoryservice.dto.ProductoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.dto.ProductoUpdateRequest;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.enums.UnidadMedida;
import com.bexai.inventoryservice.exception.RecursoDuplicadoException;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.Ubicacion;
import com.bexai.inventoryservice.repository.AlertaRepository;
import com.bexai.inventoryservice.repository.ConteoFisicoRepository;
import com.bexai.inventoryservice.repository.InventarioSucursalRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;
import com.bexai.inventoryservice.repository.SucursalRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductoService {

    private static final int TAMANO_MAXIMO = 100;

    private static final String ZONA_DEFECTO = "General";
    private static final String PASILLO_DEFECTO = "P-01";
    private static final String ESTANTE_DEFECTO = "1";
    private static final String NIVEL_DEFECTO = "1";

    private final ProductoRepository productoRepository;
    private final InventarioSucursalRepository inventarioRepository;
    private final SucursalRepository sucursalRepository;
    private final ConteoFisicoRepository conteoRepository;
    private final AlertaRepository alertaRepository;

    @Transactional(readOnly = true)
    public PageResponse<ProductoResponse> listar(String q, int page, int size) {
        return listar(q, page, size, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductoResponse> listar(String q, int page, int size, Long sucursalId) {
        String filtro = (q == null) ? "" : q.trim();
        int pagina = Math.max(page, 0);
        int tamano = Math.min(Math.max(size, 1), TAMANO_MAXIMO);

        Page<Producto> resultado = productoRepository.buscar(filtro, PageRequest.of(pagina, tamano, Sort.by("nombre")));

        if (sucursalId == null) {
            return PageResponse.from(resultado.map(this::toResponse));
        }

        Map<String, InventarioSucursal> stockPorSku = inventarioRepository
                .findBySucursalIdOrderBySkuAsc(sucursalId).stream()
                .collect(Collectors.toMap(i -> i.getSku().toUpperCase(), i -> i, (a, b) -> a));

        return PageResponse.from(resultado.map(
                p -> toResponse(p, sucursalId, stockPorSku.get(p.getSku().toUpperCase()))));
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorSku(String sku) {
        return obtenerPorSku(sku, null);
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorSku(String sku, Long sucursalId) {
        return conStock(buscarSku(sku), sucursalId);
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorCodigo(String codigo) {
        return obtenerPorCodigo(codigo, null);
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorCodigo(String codigo, Long sucursalId) {
        Producto producto = productoRepository.buscarPorCodigo(codigo.trim())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un producto activo con código: " + codigo));
        return conStock(producto, sucursalId);
    }

    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        String sku = request.getSku().trim();
        String eanLimpio = limpiarEan(request.getEan13());

        if (productoRepository.existsBySkuIgnoreCase(sku)) {
            throw new RecursoDuplicadoException("Ya existe un producto con SKU: " + sku);
        }
        if (eanLimpio != null && productoRepository.existsByEan13(eanLimpio)) {
            throw new RecursoDuplicadoException("Ya existe un producto con código de barras/QR: " + eanLimpio);
        }
        if (request.getSucursalId() != null) {
            validarSucursal(request.getSucursalId());
        }

        Producto producto = new Producto();
        producto.setSku(sku);
        producto.setEan13(eanLimpio);
        producto.setNombre(request.getNombre().trim());
        producto.setDescripcion(request.getDescripcion());
        producto.setUnidadMedida(request.getUnidadMedida() != null ? request.getUnidadMedida() : UnidadMedida.UN);
        producto.setValor(request.getValor() != null ? request.getValor() : 0.0);
        producto.setStockMinimo(request.getStockMinimo() != null ? request.getStockMinimo() : 5);
        producto.setActivo(request.getActivo() != null ? request.getActivo() : true);

        Producto guardado = productoRepository.save(producto);
        log.info("Producto creado: {}", sku);

        if (request.getSucursalId() == null) {
            return toResponse(guardado);
        }

        InventarioSucursal inv = new InventarioSucursal();
        inv.setSku(guardado.getSku().toUpperCase());
        inv.setSucursalId(request.getSucursalId());
        inv.setStockTienda(request.getStockTienda() == null ? 0 : request.getStockTienda());
        inv.setUbicacion(ubicacion(request.getZona(), request.getPasillo(), request.getEstante(), request.getNivel()));

        InventarioSucursal stock = inventarioRepository.save(inv);
        return toResponse(guardado, request.getSucursalId(), stock);
    }

    @Transactional
    public ProductoResponse actualizar(String sku, ProductoUpdateRequest request) {
        Producto producto = buscarSku(sku);
        String eanLimpio = limpiarEan(request.getEan13());

        if (eanLimpio != null
                && productoRepository.existsByEan13AndIdNot(eanLimpio, producto.getId())) {
            throw new RecursoDuplicadoException("Ya existe otro producto con código de barras/QR: " + eanLimpio);
        }

        if (request.getEan13() != null) {
            producto.setEan13(eanLimpio);
        }
        producto.setNombre(request.getNombre().trim());
        producto.setDescripcion(request.getDescripcion());
        if (request.getUnidadMedida() != null) {
            producto.setUnidadMedida(request.getUnidadMedida());
        }
        if (request.getValor() != null) {
            producto.setValor(request.getValor());
        }
        if (request.getStockMinimo() != null) {
            producto.setStockMinimo(request.getStockMinimo());
        }
        if (request.getActivo() != null) {
            producto.setActivo(request.getActivo());
        }

        log.info("Producto actualizado: {}", producto.getSku());
        return toResponse(productoRepository.save(producto));
    }

    @Transactional
    public ProductoResponse cambiarEstado(String sku, EstadoRequest request) {
        Producto producto = buscarSku(sku);
        producto.setActivo(request.getActivo());

        log.info("Producto {} -> activo={}", producto.getSku(), request.getActivo());
        return toResponse(productoRepository.save(producto));
    }

    @Transactional
    public void eliminar(String sku) {
        Producto producto = buscarSku(sku);
        if (Boolean.TRUE.equals(producto.getActivo())) {
            producto.setActivo(false);
            productoRepository.save(producto);
        }
        log.info("Producto dado de baja: {}", producto.getSku());
    }

    @Transactional
    public ProductoResponse actualizarStock(String sku, ProductoStockRequest request) {
        return actualizarStock(sku, request, null);
    }

    @Transactional
    public ProductoResponse actualizarStock(String sku, ProductoStockRequest request, String operadorCodigo) {
        Producto producto = buscarSku(sku);
        validarSucursal(request.getSucursalId());

        String skuInventario = producto.getSku().toUpperCase();
        InventarioSucursal existente = inventarioRepository
                .findBySkuIgnoreCaseAndSucursalId(skuInventario, request.getSucursalId())
                .orElse(null);

        int stockAnterior = (existente != null && existente.getStockTienda() != null)
                ? existente.getStockTienda()
                : 0;

        InventarioSucursal inv = existente != null ? existente : crearInventarioPorDefecto(skuInventario, request.getSucursalId());
        inv.setStockTienda(request.getNuevoStock());
        InventarioSucursal guardado = inventarioRepository.save(inv);

        if (operadorCodigo != null && !operadorCodigo.isBlank() && conteoRepository != null) {
            int nuevoStock = request.getNuevoStock();
            int dif = nuevoStock - stockAnterior;
            ConteoFisico conteo = new ConteoFisico();
            conteo.setSku(producto.getSku());
            conteo.setStockTeorico(stockAnterior);
            conteo.setConteoFisico(nuevoStock);
            conteo.setDiferencia(dif);
            conteo.setMotivo(dif == 0 ? "Conteo conforme" : "Rectificación directa");
            conteo.setOperadorCodigo(operadorCodigo.trim());
            conteo.setSucursalId(request.getSucursalId());
            conteo.setFechaHora(LocalDateTime.now());
            conteo.setEstado("Aprobado");
            conteoRepository.save(conteo);
        }

        if (operadorCodigo != null && alertaRepository != null) {
            verificarYEmitirAlertaStock(producto, guardado);
        }

        log.info("Stock fijado: sku={}, sucursal={}, stock={}", skuInventario, request.getSucursalId(), request.getNuevoStock());
        return toResponse(producto, request.getSucursalId(), guardado);
    }

    private InventarioSucursal crearInventarioPorDefecto(String skuInventario, Long sucursalId) {
        InventarioSucursal nuevo = new InventarioSucursal();
        nuevo.setSku(skuInventario);
        nuevo.setSucursalId(sucursalId);
        nuevo.setUbicacion(ubicacion(null, null, null, null));
        return nuevo;
    }

    private void verificarYEmitirAlertaStock(Producto producto, InventarioSucursal inv) {
        int stockActual = inv.getStockTienda() != null ? inv.getStockTienda() : 0;
        int stockMin = producto.getStockMinimo() != null ? producto.getStockMinimo() : 0;
        if (stockActual > stockMin) {
            return;
        }
        if (alertaRepository.existsBySkuIgnoreCaseAndAtendidaFalse(producto.getSku())) {
            return;
        }
        Ubicacion u = inv.getUbicacion();
        String ubicacionTexto = u != null
                ? "Pasillo " + u.getPasillo() + " - Zona " + u.getZona()
                : "Sucursal " + inv.getSucursalId();

        Alerta alerta = new Alerta();
        alerta.setId("ALT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        alerta.setTituloAlerta(stockActual == 0 ? "QUIEBRE ACTIVO" : "STOCK CRÍTICO INMINENTE");
        alerta.setSku(producto.getSku());
        alerta.setEan13(producto.getEan13());
        alerta.setNombreProducto(producto.getNombre());
        alerta.setStockActual(stockActual);
        alerta.setStockRequerido(stockMin);
        alerta.setUbicacionNombre(ubicacionTexto);
        alerta.setSeveridad(stockActual == 0 ? SeveridadAlerta.QUIEBRE_CRITICO : SeveridadAlerta.STOCK_CRITICO_INMINENTE);
        alerta.setFechaHora(LocalDateTime.now());
        alerta.setAtendida(false);
        alertaRepository.save(alerta);
    }

    private String limpiarEan(String ean) {
        if (ean == null || ean.isBlank()) {
            return null;
        }
        return ean.trim();
    }

    private Producto buscarSku(String sku) {
        return productoRepository.findBySkuIgnoreCase(sku.trim())
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado: " + sku));
    }

    private void validarSucursal(Long sucursalId) {
        if (!sucursalRepository.existsById(sucursalId)) {
            throw new RecursoNoEncontradoException("Sucursal no encontrada: " + sucursalId);
        }
    }

    private ProductoResponse conStock(Producto producto, Long sucursalId) {
        if (sucursalId == null) {
            return toResponse(producto);
        }
        InventarioSucursal inv = inventarioRepository
                .findBySkuIgnoreCaseAndSucursalId(producto.getSku(), sucursalId)
                .orElse(null);
        return toResponse(producto, sucursalId, inv);
    }

    private Ubicacion ubicacion(String zona, String pasillo, String estante, String nivel) {
        return new Ubicacion(
                valorOpcional(zona, ZONA_DEFECTO),
                valorOpcional(pasillo, PASILLO_DEFECTO),
                valorOpcional(estante, ESTANTE_DEFECTO),
                valorOpcional(nivel, NIVEL_DEFECTO));
    }

    private String valorOpcional(String valor, String defecto) {
        return (valor == null || valor.isBlank()) ? defecto : valor.trim();
    }

    private ProductoResponse toResponse(Producto p) {
        return ProductoResponse.builder()
                .sku(p.getSku())
                .ean13(p.getEan13())
                .nombre(p.getNombre())
                .descripcion(p.getDescripcion())
                .unidadMedida(p.getUnidadMedida())
                .valor(p.getValor())
                .stockMinimo(p.getStockMinimo())
                .activo(p.getActivo())
                .build();
    }

    private ProductoResponse toResponse(Producto p, Long sucursalId, InventarioSucursal inv) {
        ProductoResponse r = toResponse(p);
        r.setSucursalId(sucursalId);
        if (inv != null) {
            r.setStockTienda(inv.getStockTienda());
            Ubicacion u = inv.getUbicacion();
            if (u != null) {
                r.setPasillo(u.getPasillo());
                r.setEstante(u.getEstante());
                r.setNivel(u.getNivel());
                r.setZona(u.getZona());
            }
        }
        return r;
    }
}
