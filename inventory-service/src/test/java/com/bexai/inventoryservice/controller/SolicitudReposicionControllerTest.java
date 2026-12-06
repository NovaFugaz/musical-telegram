package com.bexai.inventoryservice.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bexai.inventoryservice.dto.SolicitudResponse;
import com.bexai.inventoryservice.exception.EstadoInvalidoException;
import com.bexai.inventoryservice.exception.GlobalExceptionHandler;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.service.SolicitudReposicionService;

@ExtendWith(MockitoExtension.class)
class SolicitudReposicionControllerTest {

    @Mock private SolicitudReposicionService service;
    @InjectMocks private SolicitudReposicionController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private static final String BODY_OK = """
            {"cantidad":20,"destino":"Bodega Central","prioridad":"Urgente","observacion":"x"}""";

    private SolicitudResponse resp(String estado) {
        return SolicitudResponse.builder().id(3L).sku("SKU-1").cantidad(20).estado(estado).build();
    }

    @Test
    void put_Valido_Retorna200() throws Exception {
        when(service.actualizar(eq(3L), any())).thenReturn(resp("Pendiente"));
        mockMvc.perform(put("/solicitudes/3").contentType(MediaType.APPLICATION_JSON).content(BODY_OK))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cantidad").value(20));
    }

    @Test
    void put_CantidadCero_Retorna400() throws Exception {
        mockMvc.perform(put("/solicitudes/3").contentType(MediaType.APPLICATION_JSON).content("""
                {"cantidad":0,"destino":"Bodega Central","prioridad":"Normal"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void put_NoPendiente_Retorna409() throws Exception {
        when(service.actualizar(eq(3L), any())).thenThrow(new EstadoInvalidoException("no Pendiente"));
        mockMvc.perform(put("/solicitudes/3").contentType(MediaType.APPLICATION_JSON).content(BODY_OK))
                .andExpect(status().isConflict());
    }

    @Test
    void patchEstado_Valido_Retorna200() throws Exception {
        when(service.actualizarEstado(eq(3L), any())).thenReturn(resp("Aprobada"));
        mockMvc.perform(patch("/solicitudes/3/estado").contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"Aprobada\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("Aprobada"));
    }

    @Test
    void patchEstado_Invalido_Retorna400() throws Exception {
        mockMvc.perform(patch("/solicitudes/3/estado").contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"Cualquiera\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchEstado_TransicionInvalida_Retorna409() throws Exception {
        when(service.actualizarEstado(eq(3L), any())).thenThrow(new EstadoInvalidoException("Transición no permitida"));
        mockMvc.perform(patch("/solicitudes/3/estado").contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"En Tránsito\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void delete_Retorna204_404_409() throws Exception {
        mockMvc.perform(delete("/solicitudes/3")).andExpect(status().isNoContent());

        doThrow(new RecursoNoEncontradoException("no existe")).when(service).eliminar(9L);
        mockMvc.perform(delete("/solicitudes/9")).andExpect(status().isNotFound());

        doThrow(new EstadoInvalidoException("no Pendiente")).when(service).eliminar(4L);
        mockMvc.perform(delete("/solicitudes/4")).andExpect(status().isConflict());
    }
}