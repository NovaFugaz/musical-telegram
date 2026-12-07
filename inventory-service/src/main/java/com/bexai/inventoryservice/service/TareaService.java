package com.bexai.inventoryservice.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.inventoryservice.dto.TareaAccionRequest;
import com.bexai.inventoryservice.dto.TareaRequest;
import com.bexai.inventoryservice.dto.TareaResponse;
import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Tarea;
import com.bexai.inventoryservice.repository.TareaRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class TareaService {

    private final TareaRepository tareaRepository;

    @Transactional(readOnly = true)
    public List<TareaResponse> listar(String operadorCodigo, Long sucursalId) {
        List<Tarea> tareas;
        if (operadorCodigo != null && !operadorCodigo.isBlank()) {
            tareas = tareaRepository.findByOperadorCodigoOrderByIdAsc(operadorCodigo.trim());
        } else if (sucursalId != null) {
            tareas = tareaRepository.findBySucursalIdOrderByIdAsc(sucursalId);
        } else {
            tareas = tareaRepository.findAll();
        }
        return tareas.stream().map(this::toResponse).toList();
    }

    @Transactional
    public TareaResponse crear(TareaRequest request) {
        Tarea tarea = new Tarea();
        tarea.setOperadorCodigo(request.getOperadorCodigo() != null ? request.getOperadorCodigo().trim() : null);
        tarea.setTitulo(request.getTitulo().trim());
        tarea.setDetalle(request.getDetalle());
        tarea.setAccion(request.getAccion() != null ? request.getAccion() : AccionTarea.INICIAR);
        tarea.setTipo(request.getTipo());
        tarea.setSucursalId(request.getSucursalId() != null ? request.getSucursalId() : 1L);
        tarea.setPasillo(request.getPasillo() != null && !request.getPasillo().isBlank() ? request.getPasillo().trim() : null);
        tarea.setCompletada(false);

        log.info("Tarea creada: {} -> operador={}", tarea.getTitulo(), tarea.getOperadorCodigo());
        return toResponse(tareaRepository.save(tarea));
    }

    @Transactional
    public TareaResponse actualizarAccion(Long id, TareaAccionRequest request) {
        Tarea tarea = tareaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tarea no encontrada: " + id));
        tarea.setAccion(request.getAccion());
        log.info("Tarea {} -> accion={}", id, request.getAccion());
        return toResponse(tareaRepository.save(tarea));
    }

    @Transactional
    public TareaResponse completar(Long id) {
        Tarea tarea = tareaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tarea no encontrada: " + id));
        tarea.setCompletada(true);
        log.info("Tarea {} completada", id);
        return toResponse(tareaRepository.save(tarea));
    }

    @Transactional
    public void eliminar(Long id) {
        Tarea tarea = tareaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tarea no encontrada: " + id));
        tareaRepository.delete(tarea);
        log.info("Tarea {} eliminada", id);
    }

    private TareaResponse toResponse(Tarea t) {
        return TareaResponse.builder()
                .id(t.getId())
                .operadorCodigo(t.getOperadorCodigo())
                .titulo(t.getTitulo())
                .detalle(t.getDetalle())
                .accion(t.getAccion())
                .tipo(t.getTipo())
                .sucursalId(t.getSucursalId())
                .pasillo(t.getPasillo())
                .completada(t.isCompletada())
                .build();
    }
}
