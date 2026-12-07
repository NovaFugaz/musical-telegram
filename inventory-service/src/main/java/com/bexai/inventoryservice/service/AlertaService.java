package com.bexai.inventoryservice.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.inventoryservice.dto.AlertaRequest;
import com.bexai.inventoryservice.dto.AlertaResponse;
import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.enums.TipoTarea;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Jornada;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.Tarea;
import com.bexai.inventoryservice.repository.AlertaRepository;
import com.bexai.inventoryservice.repository.InventarioSucursalRepository;
import com.bexai.inventoryservice.repository.JornadaRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;
import com.bexai.inventoryservice.repository.TareaRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertaService {

    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final AlertaRepository alertaRepository;
    private final ProductoRepository productoRepository;
    private final TareaRepository tareaRepository;
    private final JornadaRepository jornadaRepository;
    private final InventarioSucursalRepository inventarioRepository;

    @Transactional(readOnly = true)
    public List<AlertaResponse> listar(Boolean atendida) {
        List<Alerta> alertas = (atendida == null)
                ? alertaRepository.findAllByOrderByFechaHoraDesc()
                : alertaRepository.findByAtendidaOrderByFechaHoraDesc(atendida);
        return alertas.stream().map(this::toResponse).toList();
    }

    @Transactional
    public AlertaResponse emitir(AlertaRequest request) {
        String id = (request.getId() != null && !request.getId().isBlank())
                ? request.getId().trim()
                : "ALT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        String ean13 = (request.getEan13() != null && !request.getEan13().isBlank())
                ? request.getEan13().trim()
                : null;
        String nombreProducto = (request.getNombreProducto() != null && !request.getNombreProducto().isBlank())
                ? request.getNombreProducto().trim()
                : null;

        if (ean13 == null || nombreProducto == null) {
            Producto prod = productoRepository.buscarPorCodigo(request.getSku().trim()).orElse(null);
            if (prod != null) {
                if (ean13 == null) ean13 = prod.getEan13();
                if (nombreProducto == null) nombreProducto = prod.getNombre();
            }
        }

        Alerta alerta = new Alerta();
        alerta.setId(id);
        alerta.setTituloAlerta(request.getTituloAlerta().trim());
        alerta.setSku(request.getSku().trim());
        alerta.setEan13(ean13);
        alerta.setNombreProducto(nombreProducto);
        alerta.setStockActual(request.getStockActual());
        alerta.setStockRequerido(request.getStockRequerido());
        alerta.setUbicacionNombre(request.getUbicacionNombre());
        alerta.setSeveridad(request.getSeveridad());
        alerta.setFechaHora(LocalDateTime.now());
        alerta.setAtendida(false);

        Alerta guardada = alertaRepository.save(alerta);
        log.info("Alerta emitida: {} (sku={})", id, alerta.getSku());

        asignarTareaSiCorresponde(guardada, request.getSucursalId());
        return toResponse(guardada);
    }

    private void asignarTareaSiCorresponde(Alerta alerta, Long sucursalIdParam) {
        if (tareaRepository == null) {
            return;
        }
        if (alerta.getSeveridad() != SeveridadAlerta.QUIEBRE_CRITICO
                && alerta.getSeveridad() != SeveridadAlerta.STOCK_CRITICO_INMINENTE) {
            return;
        }

        Long sucursalId = sucursalIdParam != null ? sucursalIdParam : 1L;
        boolean esQuiebre = alerta.getStockActual() != null && alerta.getStockActual() == 0;
        String nombreVisible = alerta.getNombreProducto() != null ? alerta.getNombreProducto() : alerta.getSku();
        String titulo = truncar(
                "Verificar " + (esQuiebre ? "quiebre" : "stock crítico") + ": " + nombreVisible,
                150);

        if (tareaRepository.existsByTituloIgnoreCaseAndCompletadaFalse(titulo)) {
            return;
        }

        List<Tarea> tareasSucursal = tareaRepository.findBySucursalIdOrderByIdAsc(sucursalId);
        Set<String> candidatos = new LinkedHashSet<>();
        if (jornadaRepository != null) {
            jornadaRepository.findBySucursalIdAndFechaFinIsNull(sucursalId).stream()
                    .map(Jornada::getOperadorCodigo)
                    .filter(c -> c != null && !c.isBlank())
                    .forEach(candidatos::add);
        }
        tareasSucursal.stream()
                .map(Tarea::getOperadorCodigo)
                .filter(c -> c != null && !c.isBlank())
                .forEach(candidatos::add);

        if (candidatos.isEmpty()) {
            return;
        }

        Map<String, Long> pendientesPorOperador = tareasSucursal.stream()
                .filter(t -> !t.isCompletada() && t.getOperadorCodigo() != null)
                .collect(Collectors.groupingBy(Tarea::getOperadorCodigo, Collectors.counting()));

        String elegido = candidatos.stream()
                .min(Comparator.<String, Long>comparing(op -> pendientesPorOperador.getOrDefault(op, 0L))
                        .thenComparing(Comparator.naturalOrder()))
                .orElse(null);

        if (elegido == null) {
            return;
        }

        String pasillo = null;
        if (inventarioRepository != null) {
            pasillo = inventarioRepository.findBySkuIgnoreCaseAndSucursalId(alerta.getSku(), sucursalId)
                    .map(InventarioSucursal::getUbicacion)
                    .map(u -> u.getPasillo())
                    .orElse(null);
        }

        String prefijoPasillo = (pasillo != null && !pasillo.isBlank()) ? "Pasillo " + pasillo + " · " : "";
        String detalle = prefijoPasillo + "Sistema: " + alerta.getStockActual()
                + " u. / Mín: " + alerta.getStockRequerido() + " u.";

        Tarea nueva = new Tarea();
        nueva.setOperadorCodigo(elegido);
        nueva.setTitulo(titulo);
        nueva.setDetalle(detalle);
        nueva.setAccion(AccionTarea.REVISAR);
        nueva.setTipo(TipoTarea.RECONTEO);
        nueva.setSucursalId(sucursalId);
        nueva.setPasillo(pasillo);
        nueva.setCompletada(false);
        tareaRepository.save(nueva);
        log.info("Tarea de reconteo asignada automáticamente a {} por alerta {}", elegido, alerta.getId());
    }

    private String truncar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    @Transactional
    public AlertaResponse atender(String id) {
        Alerta alerta = alertaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Alerta no encontrada: " + id));
        alerta.setAtendida(true);
        log.info("Alerta atendida: {}", id);
        return toResponse(alertaRepository.save(alerta));
    }

    @Transactional
    public void eliminar(String id) {
        Alerta alerta = alertaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Alerta no encontrada: " + id));
        alertaRepository.delete(alerta);
        log.info("Alerta eliminada: {}", id);
    }

    private AlertaResponse toResponse(Alerta a) {
        String fechaFormateada = a.getFechaHora() != null
                ? a.getFechaHora().toLocalDate().format(FECHA_FMT)
                : null;
        String horaFormateada = a.getFechaHora() != null
                ? a.getFechaHora().toLocalTime().format(HORA_FMT)
                : null;

        return AlertaResponse.builder()
                .id(a.getId())
                .tituloAlerta(a.getTituloAlerta())
                .sku(a.getSku())
                .ean13(a.getEan13())
                .nombreProducto(a.getNombreProducto())
                .stockActual(a.getStockActual())
                .stockRequerido(a.getStockRequerido())
                .ubicacionNombre(a.getUbicacionNombre())
                .severidad(a.getSeveridad())
                .fechaIso(fechaFormateada)
                .horaIso(horaFormateada)
                .fecha(fechaFormateada)
                .hora(horaFormateada)
                .fechaHora(a.getFechaHora())
                .atendida(a.getAtendida())
                .build();
    }
}
