package com.bexai.reportservice.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "inventory-service", contextId = "catalogClient")
public interface CatalogClient {

    @GetMapping("/api/sucursales")
    List<CatalogSucursalDto> listarSucursales();

    @GetMapping("/api/productos")
    CatalogPageDto<CatalogProductoDto> listarProductos(
            @RequestParam("q") String q,
            @RequestParam("page") int page,
            @RequestParam("size") int size);
}
