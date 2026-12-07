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

import com.bexai.inventoryservice.dto.ConteoRequest;
import com.bexai.inventoryservice.dto.ConteoResponse;
import com.bexai.inventoryservice.service.ConteoFisicoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/api/conteos", "/conteos"})
@RequiredArgsConstructor
public class ConteoFisicoController {

    private final ConteoFisicoService conteoService;

    @GetMapping
    public ResponseEntity<List<ConteoResponse>> listar(
            @RequestParam(defaultValue = "1") Long sucursalId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Boolean soloDescalces) {
        return ResponseEntity.ok(conteoService.listar(sucursalId, estado, soloDescalces));
    }

    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PostMapping
    public ResponseEntity<ConteoResponse> registrar(
            @Valid @RequestBody ConteoRequest request,
            Principal principal) {
        String operador = (principal != null) ? principal.getName() : "SISTEMA";
        return ResponseEntity.status(HttpStatus.CREATED).body(conteoService.registrar(request, operador));
    }

    @PreAuthorize("hasAnyRole('BODEGA','GERENCIA','SOPORTE_IT')")
    @PatchMapping("/{id}/aprobar")
    public ResponseEntity<ConteoResponse> aprobar(@PathVariable Long id) {
        return ResponseEntity.ok(conteoService.aprobar(id));
    }

    @PreAuthorize("hasAnyRole('BODEGA','GERENCIA','SOPORTE_IT')")
    @PatchMapping("/{id}/rechazar")
    public ResponseEntity<ConteoResponse> rechazar(@PathVariable Long id) {
        return ResponseEntity.ok(conteoService.rechazar(id));
    }

    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        conteoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
