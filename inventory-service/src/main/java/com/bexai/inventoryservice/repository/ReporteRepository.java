package com.bexai.inventoryservice.repository;

import java.util.List;

import org.springframework.stereotype.Repository;

import com.bexai.inventoryservice.dto.DatosReporte;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Repository
@RequiredArgsConstructor
@Slf4j
public class ReporteRepository {

    private final SucursalRepository sucursalRepository;
    private final ProductoRepository productoRepository;
    private final InventarioSucursalRepository inventarioSucursalRepository;
    private final AlertaRepository alertaRepository;
    private final ConteoFisicoRepository conteoFisicoRepository;
    private final SolicitudReposicionRepository solicitudReposicionRepository;

    public DatosReporte cargarDatos() {
        DatosReporte datos = DatosReporte.builder()
                .sucursales(vacioSiNulo(sucursalRepository.findAll()))
                .productos(vacioSiNulo(productoRepository.findByActivoTrue()))
                .stock(vacioSiNulo(inventarioSucursalRepository.findAll()))
                .alertas(vacioSiNulo(alertaRepository.findAll()))
                .conteos(vacioSiNulo(conteoFisicoRepository.findAll()))
                .solicitudes(vacioSiNulo(solicitudReposicionRepository.findAll()))
                .build();

        log.debug("Datos de reporte cargados: {} sucursales, {} productos, {} filas de stock",
                datos.getSucursales().size(), datos.getProductos().size(), datos.getStock().size());
        return datos;
    }

    private <T> List<T> vacioSiNulo(List<T> lista) {
        return (lista == null) ? List.of() : lista;
    }
}
