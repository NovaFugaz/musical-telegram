package com.bexai.inventoryservice.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.inventoryservice.dto.ConteoRequest;
import com.bexai.inventoryservice.dto.ConteoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.exception.EstadoInvalidoException;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.exception.ReglaNegocioException;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.repository.ConteoFisicoRepository;
import com.bexai.inventoryservice.repository.InventarioSucursalRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConteoFisicoService {

    private static final Set<String> ESTADOS = Set.of("Pendiente", "Aprobado", "Rechazado");

    private final ConteoFisicoRepository conteoRepository;
    private final ProductoRepository productoRepository;
    private final ProductoService productoService;
    private final InventarioSucursalRepository inventarioRepository;

    @Transactional(readOnly = true)
    public List<ConteoResponse> listarPorSucursal(Long sucursalId) {
        return listar(sucursalId, null, null);
    }

    @Transactional(readOnly = true)
    public List<ConteoResponse> listar(Long sucursalId, String estado, Boolean soloDescalces) {
        boolean pedirTodos = estado != null && "todos".equalsIgnoreCase(estado.trim());
        String estadoEfectivo = (estado == null || estado.isBlank()) ? "Pendiente" : estado;
        boolean descalces = (soloDescalces != null) ? soloDescalces : !pedirTodos;

        List<ConteoFisico> base;
        if (pedirTodos) {
            base = conteoRepository.findBySucursalIdOrderByFechaHoraDesc(sucursalId);
        } else {
            base = conteoRepository.findBySucursalIdAndEstadoOrderByFechaHoraDesc(
                    sucursalId, normalizarEstado(estadoEfectivo));
        }
        return base.stream()
                .filter(c -> !descalces || nz(c.getDiferencia()) != 0)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ConteoResponse registrar(ConteoRequest request, String operadorAutenticado) {
        String sku = request.getSku().trim();
        if (!productoRepository.existsBySkuIgnoreCase(sku)) {
            throw new RecursoNoEncontradoException("Producto no encontrado: " + sku);
        }

        String operador = (request.getOperadorCodigo() != null && !request.getOperadorCodigo().isBlank())
                ? request.getOperadorCodigo().trim()
                : operadorAutenticado;

        ConteoFisico conteo = new ConteoFisico();
        conteo.setSku(sku);
        conteo.setStockTeorico(request.getStockTeorico());
        conteo.setConteoFisico(request.getConteoFisico());
        conteo.setDiferencia(request.getConteoFisico() - request.getStockTeorico());
        conteo.setMotivo(request.getMotivo());
        conteo.setOperadorCodigo(operador);
        conteo.setSucursalId(request.getSucursalId());
        conteo.setFechaHora(parsearFecha(request.getFechaIso()));
        conteo.setEstado("Pendiente");

        log.info("Conteo registrado: sku={}, sucursal={}, dif={}, operador={}",
                sku, request.getSucursalId(), conteo.getDiferencia(), operador);
        return toResponse(conteoRepository.save(conteo));
    }

    @Transactional
    public ConteoResponse aprobar(Long id) {
        ConteoFisico c = buscar(id);
        exigirPendiente(c);

        ProductoStockRequest stock = new ProductoStockRequest();
        stock.setSucursalId(c.getSucursalId());
        stock.setNuevoStock(c.getConteoFisico());
        productoService.actualizarStock(c.getSku(), stock);

        c.setEstado("Aprobado");
        log.info("Conteo {} aprobado: sku={}, sucursal={}, stock={}",
                id, c.getSku(), c.getSucursalId(), c.getConteoFisico());
        return toResponse(conteoRepository.save(c));
    }

    @Transactional
    public ConteoResponse rechazar(Long id) {
        ConteoFisico c = buscar(id);
        exigirPendiente(c);
        c.setEstado("Rechazado");
        log.info("Conteo {} rechazado", id);
        return toResponse(conteoRepository.save(c));
    }

    @Transactional
    public void eliminar(Long id) {
        ConteoFisico c = buscar(id);
        exigirPendiente(c);
        conteoRepository.delete(c);
        log.info("Conteo {} eliminado", id);
    }

    private ConteoFisico buscar(Long id) {
        return conteoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Conteo no encontrado: " + id));
    }

    private void exigirPendiente(ConteoFisico c) {
        if (!"Pendiente".equals(c.getEstado())) {
            throw new EstadoInvalidoException(
                    "El conteo ya no está Pendiente (estado actual: " + c.getEstado() + ")");
        }
    }

    private String normalizarEstado(String estado) {
        return ESTADOS.stream()
                .filter(e -> e.equalsIgnoreCase(estado.trim()))
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException(
                        "Estado inválido (Pendiente, Aprobado o Rechazado)"));
    }

    private LocalDateTime parsearFecha(String fechaIso) {
        if (fechaIso == null || fechaIso.isBlank()) {
            return LocalDateTime.now();
        }
        String f = fechaIso.trim();
        try {
            return LocalDateTime.parse(f);
        } catch (DateTimeParseException ignorada) {
            // puede venir solo la fecha
        }
        try {
            return LocalDate.parse(f).atTime(LocalTime.now());
        } catch (DateTimeParseException e) {
            throw new ReglaNegocioException("fechaIso inválida (use yyyy-MM-dd o yyyy-MM-ddTHH:mm:ss)");
        }
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private String resolverPasillo(ConteoFisico c) {
        if (inventarioRepository == null || c.getSku() == null || c.getSucursalId() == null) {
            return null;
        }
        return inventarioRepository.findBySkuIgnoreCaseAndSucursalId(c.getSku(), c.getSucursalId())
                .map(InventarioSucursal::getUbicacion)
                .map(u -> u.getPasillo())
                .orElse(null);
    }

    private ConteoResponse toResponse(ConteoFisico c) {
        return ConteoResponse.builder()
                .id(c.getId())
                .sku(c.getSku())
                .stockTeorico(c.getStockTeorico())
                .conteoFisico(c.getConteoFisico())
                .diferencia(c.getDiferencia())
                .motivo(c.getMotivo())
                .operadorCodigo(c.getOperadorCodigo())
                .pasillo(resolverPasillo(c))
                .sucursalId(c.getSucursalId())
                .estado(c.getEstado())
                .fechaIso(c.getFechaHora().toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE))
                .fechaHora(c.getFechaHora())
                .build();
    }
}
