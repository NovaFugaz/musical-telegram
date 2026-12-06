package com.bexai.inventoryservice.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bexai.inventoryservice.dto.MetricasJornadaResponse;
import com.bexai.inventoryservice.exception.GlobalExceptionHandler;
import com.bexai.inventoryservice.service.MetricasJornadaService;

@ExtendWith(MockitoExtension.class)
class MetricasControllerTest {

    @Mock private MetricasJornadaService metricasService;
    @InjectMocks private MetricasController metricasController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(metricasController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private MetricasJornadaResponse metricas() {
        return MetricasJornadaResponse.builder()
                .contados(2)
                .revision(2)
                .incongruencia(2)
                .pasillosOk(0)
                .pasillosTotal(2)
                .build();
    }

    @Test
    void porOperador_Retorna200ConLas5Metricas() throws Exception {
        when(metricasService.obtener("OP-1001")).thenReturn(metricas());

        mockMvc.perform(get("/api/metricas/jornada/OP-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contados").value(2))
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.incongruencia").value(2))
                .andExpect(jsonPath("$.pasillosOk").value(0))
                .andExpect(jsonPath("$.pasillosTotal").value(2));
    }

    @Test
    void porOperador_RutaSinPrefijoApi_TambienFunciona_ComoLlegaDesdeElGateway() throws Exception {
        when(metricasService.obtener("OP-1001")).thenReturn(metricas());

        mockMvc.perform(get("/metricas/jornada/OP-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contados").value(2));
    }

    @Test
    void porOperador_OperadorSinActividad_Retorna200ConCeros() throws Exception {
        when(metricasService.obtener("OP-1007")).thenReturn(
                MetricasJornadaResponse.builder()
                        .contados(0).revision(0).incongruencia(0).pasillosOk(0).pasillosTotal(0)
                        .build());

        mockMvc.perform(get("/api/metricas/jornada/OP-1007"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contados").value(0))
                .andExpect(jsonPath("$.pasillosTotal").value(0));
    }

    @Test
    void propias_UsaElOperadorAutenticado() throws Exception {
        when(metricasService.obtener("OP-1004")).thenReturn(metricas());

        mockMvc.perform(get("/api/metricas/jornada").principal(() -> "OP-1004"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasillosTotal").value(2));

        verify(metricasService).obtener("OP-1004");
    }
}