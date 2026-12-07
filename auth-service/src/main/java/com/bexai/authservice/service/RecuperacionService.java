package com.bexai.authservice.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.authservice.dto.SolicitudRecuperacionRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionResponse;
import com.bexai.authservice.exception.RecursoNoEncontradoException;
import com.bexai.authservice.model.SolicitudRecuperacion;
import com.bexai.authservice.repository.OperadorRepository;
import com.bexai.authservice.repository.SolicitudRecuperacionRepository;
import com.bexai.authservice.security.FlexiblePasswordEncoder;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecuperacionService {

    private static final DateTimeFormatter FECHA_HORA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SolicitudRecuperacionRepository recuperacionRepository;
    private final OperadorRepository operadorRepository;
    private final FlexiblePasswordEncoder passwordEncoder;

    @Transactional
    public SolicitudRecuperacionResponse crear(SolicitudRecuperacionRequest request) {
        String codigo = request.getOperadorCodigo().trim().toUpperCase();
        String mensaje = (request.getMensaje() == null || request.getMensaje().isBlank())
                ? "Olvidó PIN de acceso"
                : request.getMensaje().trim();

        SolicitudRecuperacion solicitud = new SolicitudRecuperacion();
        solicitud.setOperadorCodigo(codigo);
        solicitud.setNombreOperador(request.getNombreOperador().trim());
        solicitud.setMensaje(mensaje);
        solicitud.setFechaHora(LocalDateTime.now());
        solicitud.setAtendida(false);

        log.info("Solicitud de recuperación de PIN creada para operador: {}", codigo);
        return toResponse(recuperacionRepository.save(solicitud));
    }

    @Transactional(readOnly = true)
    public List<SolicitudRecuperacionResponse> listar(Boolean atendida) {
        List<SolicitudRecuperacion> lista = (atendida == null)
                ? recuperacionRepository.findAllByOrderByFechaHoraDesc()
                : recuperacionRepository.findByAtendidaOrderByFechaHoraDesc(atendida);
        return lista.stream().map(this::toResponse).toList();
    }

    @Transactional
    public SolicitudRecuperacionResponse resolver(Long id, String nuevoPin) {
        SolicitudRecuperacion solicitud = recuperacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud de recuperación no encontrada: " + id));

        String pinFinal = (nuevoPin == null || nuevoPin.isBlank()) ? "123456" : nuevoPin.trim();

        operadorRepository.findByCodigoIgnoreCase(solicitud.getOperadorCodigo())
                .ifPresent(op -> {
                    op.setPin(passwordEncoder.encode(pinFinal));
                    operadorRepository.save(op);
                    log.info("PIN actualizado en auth_db por recuperación para operador: {}", op.getCodigo());
                });

        solicitud.setAtendida(true);
        solicitud.setNuevoPinGenerado(pinFinal);
        return toResponse(recuperacionRepository.save(solicitud));
    }

    @Transactional
    public void eliminar(Long id) {
        SolicitudRecuperacion solicitud = recuperacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud de recuperación no encontrada: " + id));
        recuperacionRepository.delete(solicitud);
        log.info("Solicitud de recuperación {} eliminada", id);
    }

    private SolicitudRecuperacionResponse toResponse(SolicitudRecuperacion s) {
        return SolicitudRecuperacionResponse.builder()
                .id(s.getId())
                .operadorCodigo(s.getOperadorCodigo())
                .nombreOperador(s.getNombreOperador())
                .mensaje(s.getMensaje())
                .fechaHora(s.getFechaHora() != null ? s.getFechaHora().format(FECHA_HORA_FMT) : null)
                .fechaCreacion(s.getFechaHora())
                .atendida(s.getAtendida())
                .nuevoPinGenerado(s.getNuevoPinGenerado())
                .build();
    }
}
