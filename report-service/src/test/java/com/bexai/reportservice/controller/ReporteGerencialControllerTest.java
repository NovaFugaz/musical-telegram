package com.bexai.reportservice.controller;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.bexai.reportservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.reportservice.security.JwtService;
import com.bexai.reportservice.security.SecurityConfig;
import com.bexai.reportservice.service.ReporteExportService;
import com.bexai.reportservice.service.ReporteGerencialService;

import java.util.List;

import com.bexai.reportservice.dto.CapacidadCentroResponse;
import com.bexai.reportservice.enums.NivelOcupacion;
import com.bexai.reportservice.dto.ReporteItemTiendaResponse;
import com.bexai.reportservice.dto.ArchivoReporte;
import com.bexai.reportservice.dto.BalanceAnioVsMesResponse;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import org.springframework.http.HttpHeaders;

import com.bexai.reportservice.exception.ReglaNegocioException;

@WebMvcTest(ReporteGerencialController.class)
@Import(SecurityConfig.class)
class ReporteGerencialControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReporteGerencialService reporteService;

    @MockitoBean
    private ReporteExportService exportService;

    @MockitoBean
    private JwtService jwtService;

    // gerencia puede hacer el resumen
    @Test
    @WithMockUser(username = "GER-001", roles = "GERENCIA")
    void summary_ConRolGerencia_Retorna200ConResumen() throws Exception {
        ReporteGerencialSummaryResponse resumen = ReporteGerencialSummaryResponse.builder()
                .totalSucursales(3)
                .totalProductosActivos(120)
                .unidadesTotales(1250L)
                .valorInventarioTotal(1500000.5)
                .skusEnQuiebre(4)
                .skusBajoMinimo(7)
                .alertasActivas(5)
                .alertasCriticas(2)
                .solicitudesPendientes(6)
                .solicitudesUrgentes(1)
                .mermaValorizadaMes(35000.0)
                .build();
        when(reporteService.summary()).thenReturn(resumen);
        mockMvc.perform(get("/api/reportes/gerencial/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSucursales").value(3))
                .andExpect(jsonPath("$.totalProductosActivos").value(120))
                .andExpect(jsonPath("$.unidadesTotales").value(1250))
                .andExpect(jsonPath("$.valorInventarioTotal").value(1500000.5))
                .andExpect(jsonPath("$.skusEnQuiebre").value(4))
                .andExpect(jsonPath("$.alertasCriticas").value(2))
                .andExpect(jsonPath("$.solicitudesUrgentes").value(1));
        verify(reporteService, times(1)).summary();
    }

    // gerencia recibe la lista
    @Test
    @WithMockUser(username = "GER-001", roles = "GERENCIA")
    void capacidadCentros_ConRolGerencia_Retorna200ConLista() throws Exception {
        CapacidadCentroResponse centroCritico = CapacidadCentroResponse.builder()
                .sucursalId(1L)
                .nombreSucursal("Bodega Central")
                .ciudad("Santiago")
                .region("Metropolitana")
                .skusDistintos(40)
                .unidadesAlmacenadas(190L)
                .ubicacionesOcupadas(12L)
                .capacidadMaximaUnidades(200L)
                .porcentajeOcupacion(95.0)
                .nivel(NivelOcupacion.CRITICA)
                .build();

        CapacidadCentroResponse centroNormal = CapacidadCentroResponse.builder()
                .sucursalId(2L)
                .nombreSucursal("Sucursal Valparaíso")
                .ciudad("Valparaíso")
                .region("Valparaíso")
                .skusDistintos(15)
                .unidadesAlmacenadas(60L)
                .ubicacionesOcupadas(5L)
                .capacidadMaximaUnidades(200L)
                .porcentajeOcupacion(30.0)
                .nivel(NivelOcupacion.NORMAL)
                .build();

        when(reporteService.capacidadCentros()).thenReturn(List.of(centroCritico, centroNormal));
        mockMvc.perform(get("/api/reportes/gerencial/capacidad-centros"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombreSucursal").value("Bodega Central"))
                .andExpect(jsonPath("$[0].porcentajeOcupacion").value(95.0))
                .andExpect(jsonPath("$[0].nivel").value("CRITICA"))
                .andExpect(jsonPath("$[1].nombreSucursal").value("Sucursal Valparaíso"))
                .andExpect(jsonPath("$[1].nivel").value("NORMAL"));
        verify(reporteService, times(1)).capacidadCentros();
    }

    // Gerencia recibe resumen por tienda
    @Test
    @WithMockUser(username = "GER-001", roles = "GERENCIA")
    void tiendas_ConRolGerencia_Retorna200ConResumenPorTienda() throws Exception {
        ReporteItemTiendaResponse tiendaMayor = ReporteItemTiendaResponse.builder()
                .sucursalId(1L)
                .nombreSucursal("Bodega Central")
                .ciudad("Santiago")
                .region("Metropolitana")
                .skusRegistrados(40)
                .unidadesTotales(190L)
                .valorInventario(2500000.0)
                .skusEnQuiebre(3)
                .skusBajoMinimo(5)
                .solicitudesPendientes(4)
                .mermaValorizadaMes(12000.5)
                .build();

        ReporteItemTiendaResponse tiendaMenor = ReporteItemTiendaResponse.builder()
                .sucursalId(2L)
                .nombreSucursal("Sucursal Valparaíso")
                .ciudad("Valparaíso")
                .region("Valparaíso")
                .skusRegistrados(15)
                .unidadesTotales(60L)
                .valorInventario(800000.0)
                .skusEnQuiebre(1)
                .skusBajoMinimo(2)
                .solicitudesPendientes(0)
                .mermaValorizadaMes(0.0)
                .build();

        when(reporteService.tiendas()).thenReturn(List.of(tiendaMayor, tiendaMenor));
        mockMvc.perform(get("/api/reportes/gerencial/tiendas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].sucursalId").value(1))
                .andExpect(jsonPath("$[0].nombreSucursal").value("Bodega Central"))
                .andExpect(jsonPath("$[0].valorInventario").value(2500000.0))
                .andExpect(jsonPath("$[0].skusEnQuiebre").value(3))
                .andExpect(jsonPath("$[0].solicitudesPendientes").value(4))
                .andExpect(jsonPath("$[0].mermaValorizadaMes").value(12000.5))
                .andExpect(jsonPath("$[1].nombreSucursal").value("Sucursal Valparaíso"))
                .andExpect(jsonPath("$[1].valorInventario").value(800000.0));
        verify(reporteService, times(1)).tiendas();
    }

    // Gerencia obtiene el balance
    @Test
    @WithMockUser(username = "GER-001", roles = "GERENCIA")
    void balance_ConRolGerencia_Retorna200ConBalanceAnioVsMes() throws Exception {
        BalanceAnioVsMesResponse balance = BalanceAnioVsMesResponse.builder()
                .anio(2026)
                .mes(11)
                .nombreMes("noviembre")
                .conteosAnio(48)
                .conteosMes(6)
                .mermaUnidadesAnio(120L)
                .mermaUnidadesMes(15L)
                .mermaValorizadaAnio(480000.0)
                .mermaValorizadaMes(60000.0)
                .alertasAnio(75)
                .alertasMes(9)
                .solicitudesAnio(40)
                .solicitudesMes(5)
                .porcentajeMermaMesSobreAnio(12.5)
                .build();

        when(reporteService.balance()).thenReturn(balance);
        mockMvc.perform(get("/api/reportes/gerencial/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anio").value(2026))
                .andExpect(jsonPath("$.mes").value(11))
                .andExpect(jsonPath("$.nombreMes").value("noviembre"))
                .andExpect(jsonPath("$.conteosAnio").value(48))
                .andExpect(jsonPath("$.conteosMes").value(6))
                .andExpect(jsonPath("$.mermaUnidadesAnio").value(120))
                .andExpect(jsonPath("$.mermaUnidadesMes").value(15))
                .andExpect(jsonPath("$.mermaValorizadaAnio").value(480000.0))
                .andExpect(jsonPath("$.mermaValorizadaMes").value(60000.0))
                .andExpect(jsonPath("$.alertasAnio").value(75))
                .andExpect(jsonPath("$.alertasMes").value(9))
                .andExpect(jsonPath("$.solicitudesAnio").value(40))
                .andExpect(jsonPath("$.solicitudesMes").value(5))
                .andExpect(jsonPath("$.porcentajeMermaMesSobreAnio").value(12.5));
        verify(reporteService, times(1)).balance();
    }

    // reporte xlsx
    @Test
    @WithMockUser(username = "GER-001", roles = "GERENCIA")
    void exportar_SinParametroFormato_UsaXlsxYRetornaArchivoDescargable() throws Exception {
        String tipoExcel = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        byte[] contenido = new byte[] { 1, 2, 3, 4, 5 };

        ArchivoReporte archivo = ArchivoReporte.builder()
                .nombre("reporte-gerencial-20261128.xlsx")
                .contentType(tipoExcel)
                .contenido(contenido)
                .build();

        when(exportService.exportar("xlsx")).thenReturn(archivo);
        mockMvc.perform(get("/api/reportes/gerencial/exportar"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(tipoExcel))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("reporte-gerencial-20261128.xlsx")))
                .andExpect(content().bytes(contenido));
        verify(exportService, times(1)).exportar("xlsx");
    }

    // formato no permitido en reporte
    @Test
    @WithMockUser(username = "GER-001", roles = "GERENCIA")
    void exportar_ConFormatoInvalido_Retorna400ConMensajeDeError() throws Exception {
        when(exportService.exportar("pdf"))
                .thenThrow(new ReglaNegocioException("Formato inválido (solo se admite xlsx)"));

        mockMvc.perform(get("/api/reportes/gerencial/exportar").param("formato", "pdf"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Formato inválido (solo se admite xlsx)"))
                .andExpect(jsonPath("$.path").value("/api/reportes/gerencial/exportar"));
        verify(exportService, times(1)).exportar("pdf");
    }

    // usuario sin autenticar no puede ver el resumen gerencial
    @Test
    void summary_SinAutenticacion_Retorna401() throws Exception {
        mockMvc.perform(get("/api/reportes/gerencial/summary"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(reporteService);
    }

    // usuario sin rol de gerencia no puede ver el resumen
    @Test
    @WithMockUser(username = "OP-1001", roles = "TERRENO")
    void summary_ConRolNoAutorizado_Retorna403() throws Exception {
        mockMvc.perform(get("/api/reportes/gerencial/summary"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("No tienes permisos para realizar esta acción"))
                .andExpect(jsonPath("$.path").value("/api/reportes/gerencial/summary"));
        verifyNoInteractions(reporteService);
    }
}