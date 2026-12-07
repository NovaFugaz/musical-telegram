package com.bexai.inventoryservice.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.inventoryservice.dto.SolicitudEstadoRequest;
import com.bexai.inventoryservice.dto.SolicitudRequest;
import com.bexai.inventoryservice.dto.SolicitudResponse;
import com.bexai.inventoryservice.dto.SolicitudUpdateRequest;
import com.bexai.inventoryservice.exception.EstadoInvalidoException;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.model.Ubicacion;
import com.bexai.inventoryservice.repository.InventarioSucursalRepository;
import com.bexai.inventoryservice.repository.SolicitudReposicionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class SolicitudReposicionService {

    private static final Map<String, Set<String>> TRANSICIONES = Map.of(
            "Pendiente", Set.of("Aprobada", "Cancelada"),
            "Aprobada", Set.of("En Tránsito", "Completada", "Cancelada"),
            "En Tránsito", Set.of("Completada", "Cancelada"));

    private final SolicitudReposicionRepository solicitudRepository;
    private final InventarioSucursalRepository inventarioRepository;

    @Transactional(readOnly = true)
    public List<SolicitudResponse> listarPorSucursal(Long sucursalId) {
        return solicitudRepository.findBySucursalIdOrderByFechaIsoDesc(sucursalId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SolicitudResponse emitir(SolicitudRequest request) {
        SolicitudReposicion solicitud = new SolicitudReposicion();
        solicitud.setSku(request.getSku().trim());
        solicitud.setNombreProducto(request.getNombreProducto().trim());
        solicitud.setCantidad(request.getCantidad());
        solicitud.setDestino(request.getDestino());
        solicitud.setPrioridad(request.getPrioridad());
        solicitud.setObservacion(request.getObservacion());
        solicitud.setEstado("Pendiente");
        solicitud.setFechaIso(LocalDateTime.now());
        solicitud.setSucursalId(request.getSucursalId());

        log.info("Solicitud emitida: sku={}, cantidad={}, sucursal={}",
                solicitud.getSku(), solicitud.getCantidad(), solicitud.getSucursalId());
        return toResponse(solicitudRepository.save(solicitud));
    }

    @Transactional
    public SolicitudResponse actualizar(Long id, SolicitudUpdateRequest request) {
        SolicitudReposicion s = buscar(id);
        exigirPendiente(s, "editada");
        s.setCantidad(request.getCantidad());
        s.setDestino(request.getDestino());
        s.setPrioridad(request.getPrioridad());
        s.setObservacion(request.getObservacion());
        log.info("Solicitud {} editada", id);
        return toResponse(solicitudRepository.save(s));
    }

    @Transactional
    public SolicitudResponse actualizarEstado(Long id, SolicitudEstadoRequest request) {
        SolicitudReposicion s = buscar(id);
        String nuevo = request.getEstado();
        if (!TRANSICIONES.getOrDefault(s.getEstado(), Set.of()).contains(nuevo)) {
            throw new EstadoInvalidoException(
                    "Transición no permitida: " + s.getEstado() + " -> " + nuevo);
        }
        s.setEstado(nuevo);
        if ("Completada".equals(nuevo) && inventarioRepository != null) {
            sumarStockRecibido(s);
        }
        log.info("Solicitud {} -> estado={}", id, nuevo);
        return toResponse(solicitudRepository.save(s));
    }

    private void sumarStockRecibido(SolicitudReposicion s) {
        String skuUpper = s.getSku().trim().toUpperCase();
        InventarioSucursal inv = inventarioRepository
                .findBySkuIgnoreCaseAndSucursalId(skuUpper, s.getSucursalId())
                .orElseGet(() -> {
                    InventarioSucursal nuevo = new InventarioSucursal();
                    nuevo.setSku(skuUpper);
                    nuevo.setSucursalId(s.getSucursalId());
                    nuevo.setStockTienda(0);
                    nuevo.setUbicacion(new Ubicacion("General", "P-01", "1", "1"));
                    return nuevo;
                });
        int actual = inv.getStockTienda() != null ? inv.getStockTienda() : 0;
        inv.setStockTienda(actual + (s.getCantidad() != null ? s.getCantidad() : 0));
        inventarioRepository.save(inv);
    }

    @Transactional
    public void eliminar(Long id) {
        SolicitudReposicion s = buscar(id);
        exigirPendiente(s, "eliminada");
        solicitudRepository.delete(s);
        log.info("Solicitud {} eliminada", id);
    }

    private SolicitudReposicion buscar(Long id) {
        return solicitudRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud no encontrada: " + id));
    }

    private void exigirPendiente(SolicitudReposicion s, String accion) {
        if (!"Pendiente".equals(s.getEstado())) {
            throw new EstadoInvalidoException(
                    "La solicitud solo puede ser " + accion + " si está Pendiente (estado actual: " + s.getEstado() + ")");
        }
    }

    private SolicitudResponse toResponse(SolicitudReposicion s) {
        return SolicitudResponse.builder()
                .id(s.getId())
                .sku(s.getSku())
                .nombreProducto(s.getNombreProducto())
                .cantidad(s.getCantidad())
                .destino(s.getDestino())
                .prioridad(s.getPrioridad())
                .observacion(s.getObservacion())
                .estado(s.getEstado())
                .fechaIso(s.getFechaIso().toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE))
                .fechaHora(s.getFechaIso())
                .sucursalId(s.getSucursalId())
                .build();
    }
}
