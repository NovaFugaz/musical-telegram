package com.bexai.inventoryservice.controller;

import java.security.Principal;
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

import com.bexai.inventoryservice.dto.TareaAccionRequest;
import com.bexai.inventoryservice.dto.TareaRequest;
import com.bexai.inventoryservice.dto.TareaResponse;
import com.bexai.inventoryservice.security.JwtAuthenticationFilter;
import com.bexai.inventoryservice.service.TareaService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/api/tareas", "/tareas"})
@RequiredArgsConstructor
public class TareaController {

    private final TareaService tareaService;

    @GetMapping
    public ResponseEntity<List<TareaResponse>> listar(
            @RequestParam(required = false) String operadorCodigo,
            @RequestParam(required = false) Long sucursalId,
            Principal principal) {
        String codigo = (operadorCodigo == null && sucursalId == null && principal != null)
                ? principal.getName()
                : operadorCodigo;
        return ResponseEntity.ok(tareaService.listar(codigo, sucursalId));
    }

    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PostMapping
    public ResponseEntity<TareaResponse> crear(
            @Valid @RequestBody TareaRequest request,
            Principal principal) {
        if (request.getSucursalId() == null) {
            Long sid = JwtAuthenticationFilter.currentSucursalId();
            request.setSucursalId(sid != null ? sid : 1L);
        }
        if ((request.getOperadorCodigo() == null || request.getOperadorCodigo().isBlank()) && principal != null) {
            request.setOperadorCodigo(principal.getName());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(tareaService.crear(request));
    }

    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PatchMapping("/{id}/accion")
    public ResponseEntity<TareaResponse> actualizarAccion(
            @PathVariable Long id,
            @Valid @RequestBody TareaAccionRequest request) {
        return ResponseEntity.ok(tareaService.actualizarAccion(id, request));
    }

    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PatchMapping("/{id}/completar")
    public ResponseEntity<TareaResponse> completar(@PathVariable Long id) {
        return ResponseEntity.ok(tareaService.completar(id));
    }

    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        tareaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
