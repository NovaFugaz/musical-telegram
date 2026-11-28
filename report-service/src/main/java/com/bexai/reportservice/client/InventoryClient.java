package com.bexai.reportservice.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "inventory-service", contextId = "inventoryClient")
public interface InventoryClient {

    @GetMapping("api/stock")
    List<InventoryStockDto> listarStock(@RequestParam("sucursalId") Long sucursalId);

    @GetMapping("/api/alertas")
    List<InventoryAlertaDto> listarAlertas();

    @GetMapping("/api/conteos")
    List<InventoryConteoDto> listarConteos(@RequestParam("sucursalId") Long sucursalId);

    @GetMapping("/api/solicitudes")
    List<InventorySolicitudDto> listarSolicitudes(@RequestParam("sucursalId") Long sucursalId);
}
