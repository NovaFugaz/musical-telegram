package com.bexai.authservice.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bexai.authservice.dto.PinResetRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionResponse;
import com.bexai.authservice.service.RecuperacionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/recuperaciones", "/api/auth/recuperaciones"})
@RequiredArgsConstructor
public class RecuperacionController {

    private final RecuperacionService recuperacionService;

    /**
     * Endpoint público para solicitar recuperación de PIN desde la pantalla de Login.
     */
    @PostMapping
    public ResponseEntity<SolicitudRecuperacionResponse> solicitar(
            @Valid @RequestBody SolicitudRecuperacionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(recuperacionService.crear(request));
    }

    @PreAuthorize("hasAnyRole('SOPORTE_IT','GERENCIA')")
    @GetMapping
    public ResponseEntity<List<SolicitudRecuperacionResponse>> listar(
            @RequestParam(required = false) Boolean atendida) {
        return ResponseEntity.ok(recuperacionService.listar(atendida));
    }

    @PreAuthorize("hasAnyRole('SOPORTE_IT','GERENCIA')")
    @PatchMapping("/{id}/resolver")
    public ResponseEntity<SolicitudRecuperacionResponse> resolver(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) PinResetRequest request) {
        String nuevoPin = request != null ? request.getNuevoPin() : null;
        return ResponseEntity.ok(recuperacionService.resolver(id, nuevoPin));
    }

    @PreAuthorize("hasAnyRole('SOPORTE_IT','GERENCIA')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        recuperacionService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
