package com.bexai.authservice.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.authservice.dto.AuthResponse;
import com.bexai.authservice.dto.LoginRequest;
import com.bexai.authservice.dto.OperadorCreateRequest;
import com.bexai.authservice.dto.OperadorResponse;
import com.bexai.authservice.dto.PerfilUpdateRequest;
import com.bexai.authservice.enums.Rol;
import com.bexai.authservice.exception.OperadorInactivoException;
import com.bexai.authservice.exception.RecursoDuplicadoException;
import com.bexai.authservice.exception.RecursoNoEncontradoException;
import com.bexai.authservice.model.Operador;
import com.bexai.authservice.repository.OperadorRepository;
import com.bexai.authservice.security.FlexiblePasswordEncoder;
import com.bexai.authservice.security.JwtService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final OperadorRepository operadorRepository;
    private final FlexiblePasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String codigo = request.getCodigo().trim().toUpperCase();
        log.info("Intento de login para operador: {}", codigo);

        Operador operador = operadorRepository.findByCodigo(codigo)
                .orElseThrow(() -> new BadCredentialsException("Código de operador o PIN incorrecto"));

        if (Boolean.FALSE.equals(operador.getActivo())) {
            throw new OperadorInactivoException("El operador " + codigo + " se encuentra inactivo");
        }

        if (!passwordEncoder.matches(request.getPin(), operador.getPin())) {
            throw new BadCredentialsException("Código de operador o PIN incorrecto");
        }

        // Actualizar último login
        operador.setUltimoLogin(LocalDateTime.now());
        operadorRepository.save(operador);

        // Generar JWT
        String token = jwtService.generateToken(operador);

        return AuthResponse.builder()
                .token(token)
                .tipo("Bearer")
                .codigo(operador.getCodigo())
                .nombre(operador.getNombre())
                .pNombre(operador.getPNombre())
                .apPaterno(operador.getApPaterno())
                .rol(operador.getRol())
                .sucursalId(operador.getSucursalId())
                .turno(operador.getTurno())
                .build();
    }

    @Transactional(readOnly = true)
    public OperadorResponse getPerfil(String codigo) {
        Operador operador = operadorRepository.findByCodigo(codigo)
                .orElseThrow(() -> new UsernameNotFoundException("Operador no encontrado: " + codigo));

        return toResponse(operador);
    }

    @Transactional(readOnly = true)
    public List<OperadorResponse> listarOperadores(Long sucursalId, Rol rol) {
        List<Operador> operadores;
        if (sucursalId != null && rol != null) {
            operadores = operadorRepository.findBySucursalIdAndRolOrderByCodigoAsc(sucursalId, rol);
        } else if (sucursalId != null) {
            operadores = operadorRepository.findBySucursalIdOrderByCodigoAsc(sucursalId);
        } else if (rol != null) {
            operadores = operadorRepository.findByRolOrderByCodigoAsc(rol);
        } else {
            operadores = operadorRepository.findAllByOrderByCodigoAsc();
        }
        return operadores.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OperadorResponse obtenerOperador(String codigo) {
        Operador operador = operadorRepository.findByCodigoIgnoreCase(codigo.trim())
                .orElseThrow(() -> new RecursoNoEncontradoException("Operador no encontrado: " + codigo));
        return toResponse(operador);
    }

    @Transactional
    public OperadorResponse crearOperador(OperadorCreateRequest request) {
        String codigo = request.getCodigo().trim().toUpperCase();
        if (operadorRepository.existsByCodigoIgnoreCase(codigo)) {
            throw new RecursoDuplicadoException("Ya existe un operador con código: " + codigo);
        }

        String nombreLimpio = request.getNombre().trim();
        String[] partes = nombreLimpio.split("\\s+");
        String pNombre = partes.length > 0 ? partes[0] : nombreLimpio;
        String apPaterno = partes.length > 1 ? partes[1] : "";
        String apMaterno = partes.length > 2
                ? String.join(" ", java.util.Arrays.copyOfRange(partes, 2, partes.length))
                : "";

        Operador nuevo = new Operador();
        nuevo.setCodigo(codigo);
        nuevo.setNombre(nombreLimpio);
        nuevo.setPNombre(truncar(pNombre, 50));
        nuevo.setApPaterno(truncar(apPaterno, 50));
        nuevo.setApMaterno(truncar(apMaterno, 50));
        nuevo.setPin(passwordEncoder.encode(request.getPin().trim()));
        nuevo.setRol(request.getRol());
        nuevo.setSucursalId(request.getSucursalId());
        nuevo.setTurno(request.getTurno());
        nuevo.setFechaIngreso(LocalDate.now());
        nuevo.setActivo(true);

        log.info("Operador registrado: {} (rol={}, sucursal={})", codigo, nuevo.getRol(), nuevo.getSucursalId());
        return toResponse(operadorRepository.save(nuevo));
    }

    @Transactional
    public OperadorResponse actualizarPerfil(String codigo, PerfilUpdateRequest request) {
        Operador operador = operadorRepository.findByCodigoIgnoreCase(codigo.trim())
                .orElseThrow(() -> new RecursoNoEncontradoException("Operador no encontrado: " + codigo));

        String nombreLimpio = request.getNombre().trim();
        String[] partes = nombreLimpio.split("\\s+");
        operador.setNombre(nombreLimpio);
        operador.setPNombre(truncar(partes.length > 0 ? partes[0] : nombreLimpio, 50));
        operador.setApPaterno(truncar(partes.length > 1 ? partes[1] : "", 50));
        operador.setApMaterno(truncar(partes.length > 2
                ? String.join(" ", java.util.Arrays.copyOfRange(partes, 2, partes.length))
                : "", 50));

        if (request.getPin() != null && !request.getPin().isBlank()) {
            operador.setPin(passwordEncoder.encode(request.getPin().trim()));
        }

        log.info("Perfil actualizado para operador: {}", operador.getCodigo());
        return toResponse(operadorRepository.save(operador));
    }

    @Transactional
    public OperadorResponse resetearPin(String codigo, String nuevoPin) {
        Operador operador = operadorRepository.findByCodigoIgnoreCase(codigo.trim())
                .orElseThrow(() -> new RecursoNoEncontradoException("Operador no encontrado: " + codigo));

        String pinFinal = (nuevoPin == null || nuevoPin.isBlank()) ? "123456" : nuevoPin.trim();
        operador.setPin(passwordEncoder.encode(pinFinal));
        log.info("PIN restablecido para operador: {}", operador.getCodigo());
        return toResponse(operadorRepository.save(operador));
    }

    public boolean validarToken(String token) {
        return jwtService.isTokenValid(token);
    }

    private String truncar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private OperadorResponse toResponse(Operador op) {
        return OperadorResponse.builder()
                .id(op.getId())
                .codigo(op.getCodigo())
                .nombre(op.getNombre())
                .pNombre(op.getPNombre())
                .apPaterno(op.getApPaterno())
                .apMaterno(op.getApMaterno())
                .rol(op.getRol())
                .sucursalId(op.getSucursalId())
                .turno(op.getTurno())
                .fechaIngreso(op.getFechaIngreso())
                .ultimoLogin(op.getUltimoLogin())
                .activo(op.getActivo())
                .build();
    }
}
