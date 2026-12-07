package com.bexai.authservice.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bexai.authservice.dto.OperadorCreateRequest;
import com.bexai.authservice.dto.OperadorResponse;
import com.bexai.authservice.dto.PerfilUpdateRequest;
import com.bexai.authservice.dto.PinResetRequest;
import com.bexai.authservice.enums.Rol;
import com.bexai.authservice.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/operadores", "/api/auth/operadores"})
@RequiredArgsConstructor
public class OperadorController {

    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<OperadorResponse>> listar(
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Rol rol) {
        return ResponseEntity.ok(authService.listarOperadores(sucursalId, rol));
    }

    @GetMapping("/{codigo}")
    public ResponseEntity<OperadorResponse> obtener(@PathVariable String codigo) {
        return ResponseEntity.ok(authService.obtenerOperador(codigo));
    }

    @PreAuthorize("hasAnyRole('SOPORTE_IT','GERENCIA')")
    @PostMapping
    public ResponseEntity<OperadorResponse> crear(@Valid @RequestBody OperadorCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.crearOperador(request));
    }

    @PatchMapping("/{codigo}/perfil")
    public ResponseEntity<OperadorResponse> actualizarPerfil(
            @PathVariable String codigo,
            @Valid @RequestBody PerfilUpdateRequest request,
            Principal principal,
            Authentication authentication) {
        boolean esPropio = principal != null && codigo.equalsIgnoreCase(principal.getName());
        boolean esAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SOPORTE_IT".equals(a.getAuthority()) || "ROLE_GERENCIA".equals(a.getAuthority()));
        if (!esPropio && !esAdmin) {
            throw new AccessDeniedException("No tienes permisos para modificar el perfil de otro operador");
        }
        return ResponseEntity.ok(authService.actualizarPerfil(codigo, request));
    }

    @PreAuthorize("hasAnyRole('SOPORTE_IT','GERENCIA')")
    @PatchMapping("/{codigo}/pin")
    public ResponseEntity<OperadorResponse> resetearPin(
            @PathVariable String codigo,
            @Valid @RequestBody(required = false) PinResetRequest request) {
        String nuevoPin = request != null ? request.getNuevoPin() : null;
        return ResponseEntity.ok(authService.resetearPin(codigo, nuevoPin));
    }
}
