package com.bexai.inventoryservice.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bexai.inventoryservice.dto.EstadoRequest;
import com.bexai.inventoryservice.dto.PageResponse;
import com.bexai.inventoryservice.dto.ProductoRequest;
import com.bexai.inventoryservice.dto.ProductoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.dto.ProductoUpdateRequest;
import com.bexai.inventoryservice.security.JwtAuthenticationFilter;
import com.bexai.inventoryservice.service.ProductoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/api/productos", "/productos"})
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoService productoService;

    // listar productos (sucursalId opcional: si no viene en query, usa el del JWT si existe)
    @GetMapping
    public ResponseEntity<PageResponse<ProductoResponse>> listar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long sucursalId) {
        Long sucursalEfectiva = sucursalId != null ? sucursalId : JwtAuthenticationFilter.currentSucursalId();
        return ResponseEntity.ok(sucursalEfectiva == null
                ? productoService.listar(q, page, size)
                : productoService.listar(q, page, size, sucursalEfectiva));
    }

    // busca un producto por sku
    @GetMapping("/{sku}")
    public ResponseEntity<ProductoResponse> obtenerPorSku(
            @PathVariable String sku,
            @RequestParam(required = false) Long sucursalId) {
        Long sucursalEfectiva = sucursalId != null ? sucursalId : JwtAuthenticationFilter.currentSucursalId();
        return ResponseEntity.ok(sucursalEfectiva == null
                ? productoService.obtenerPorSku(sku)
                : productoService.obtenerPorSku(sku, sucursalEfectiva));
    }

    // buscar un producto por sku o ean13
    @GetMapping("/codigo/{codigo}")
    public ResponseEntity<ProductoResponse> obtenerPorCodigo(
            @PathVariable String codigo,
            @RequestParam(required = false) Long sucursalId) {
        Long sucursalEfectiva = sucursalId != null ? sucursalId : JwtAuthenticationFilter.currentSucursalId();
        return ResponseEntity.ok(sucursalEfectiva == null
                ? productoService.obtenerPorCodigo(codigo)
                : productoService.obtenerPorCodigo(codigo, sucursalEfectiva));
    }

    // crea un nuevo producto (y su fila de stock si viene sucursalId o está en el JWT)
    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PostMapping
    public ResponseEntity<ProductoResponse> crear(@Valid @RequestBody ProductoRequest request) {
        if (request.getSucursalId() == null) {
            request.setSucursalId(JwtAuthenticationFilter.currentSucursalId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(productoService.crear(request));
    }

    // actualizar datos de un producto
    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PutMapping("/{sku}")
    public ResponseEntity<ProductoResponse> actualizar(
            @PathVariable String sku,
            @Valid @RequestBody ProductoUpdateRequest request) {
        return ResponseEntity.ok(productoService.actualizar(sku, request));
    }

    // fijar el stock de un producto en una sucursal
    @PreAuthorize("hasAnyRole('TERRENO','BODEGA','GERENCIA','SOPORTE_IT')")
    @PatchMapping("/{sku}/stock")
    public ResponseEntity<ProductoResponse> actualizarStock(
            @PathVariable String sku,
            @Valid @RequestBody ProductoStockRequest request,
            Principal principal) {
        return ResponseEntity.ok(principal == null
                ? productoService.actualizarStock(sku, request)
                : productoService.actualizarStock(sku, request, principal.getName()));
    }

    // cambiar el estado de un producto
    @PreAuthorize("hasRole('GERENCIA')")
    @PatchMapping("/{sku}/estado")
    public ResponseEntity<ProductoResponse> cambiarEstado(
            @PathVariable String sku,
            @Valid @RequestBody EstadoRequest request) {
        return ResponseEntity.ok(productoService.cambiarEstado(sku, request));
    }

    // baja lógica (activo = false)
    @PreAuthorize("hasAnyRole('BODEGA','GERENCIA','SOPORTE_IT')")
    @DeleteMapping("/{sku}")
    public ResponseEntity<Void> eliminar(@PathVariable String sku) {
        productoService.eliminar(sku);
        return ResponseEntity.noContent().build();
    }
}
