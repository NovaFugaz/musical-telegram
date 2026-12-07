package com.bexai.inventoryservice.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bexai.inventoryservice.dto.ConteoResponse;
import com.bexai.inventoryservice.exception.EstadoInvalidoException;
import com.bexai.inventoryservice.exception.GlobalExceptionHandler;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.service.ConteoFisicoService;

@ExtendWith(MockitoExtension.class)
class ConteoFisicoControllerTest {

    @Mock private ConteoFisicoService conteoService;
    @InjectMocks private ConteoFisicoController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private ConteoResponse resp(String estado) {
        return ConteoResponse.builder().id(7L).sku("SKU-7704219").stockTeorico(24)
                .conteoFisico(21).diferencia(-3).pasillo("B-04").estado(estado).sucursalId(1L).build();
    }

    @Test
    void listar_Retorna200ConPasillo() throws Exception {
        when(conteoService.listar(1L, null, null)).thenReturn(List.of(resp("Pendiente")));
        mockMvc.perform(get("/conteos").param("sucursalId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pasillo").value("B-04"))
                .andExpect(jsonPath("$[0].estado").value("Pendiente"));
    }

    @Test
    void post_Valido_Retorna201ConId() throws Exception {
        when(conteoService.registrar(any(), any())).thenReturn(resp("Pendiente"));
        mockMvc.perform(post("/conteos").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"SKU-7704219","stockTeorico":24,"conteoFisico":21,
                 "motivo":"Merma / Daño","fechaIso":"2026-12-04","sucursalId":1}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.estado").value("Pendiente"))
                .andExpect(jsonPath("$.diferencia").value(-3));
    }

    @Test
    void post_ConteoNegativo_Retorna400() throws Exception {
        mockMvc.perform(post("/conteos").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"SKU-7704219","stockTeorico":24,"conteoFisico":-1,"sucursalId":1}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void post_SkuInexistente_Retorna404() throws Exception {
        when(conteoService.registrar(any(), any())).thenThrow(new RecursoNoEncontradoException("Producto no encontrado: X"));
        mockMvc.perform(post("/conteos").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"X","stockTeorico":1,"conteoFisico":1,"sucursalId":1}"""))
                .andExpect(status().isNotFound());
    }

    @Test
    void aprobar_Retorna200() throws Exception {
        when(conteoService.aprobar(7L)).thenReturn(resp("Aprobado"));
        mockMvc.perform(patch("/conteos/7/aprobar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("Aprobado"));
    }

    @Test
    void aprobar_YaProcesado_Retorna409() throws Exception {
        when(conteoService.aprobar(7L)).thenThrow(new EstadoInvalidoException("ya no está Pendiente"));
        mockMvc.perform(patch("/conteos/7/aprobar")).andExpect(status().isConflict());
    }

    @Test
    void rechazar_NoExiste_Retorna404() throws Exception {
        when(conteoService.rechazar(9L)).thenThrow(new RecursoNoEncontradoException("Conteo no encontrado: 9"));
        mockMvc.perform(patch("/conteos/9/rechazar")).andExpect(status().isNotFound());
    }

    @Test
    void delete_Retorna204() throws Exception {
        mockMvc.perform(delete("/conteos/7")).andExpect(status().isNoContent());
    }
}
