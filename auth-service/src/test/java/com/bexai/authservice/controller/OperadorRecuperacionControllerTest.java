package com.bexai.authservice.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.bexai.authservice.dto.OperadorCreateRequest;
import com.bexai.authservice.dto.OperadorResponse;
import com.bexai.authservice.dto.PerfilUpdateRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionResponse;
import com.bexai.authservice.enums.Rol;
import com.bexai.authservice.enums.Turno;
import com.bexai.authservice.service.AuthService;
import com.bexai.authservice.service.RecuperacionService;

@SpringBootTest
class OperadorRecuperacionControllerTest {

    @Autowired private WebApplicationContext context;
    @MockitoBean private AuthService authService;
    @MockitoBean private RecuperacionService recuperacionService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void postRecuperacion_SinToken_EsPublicoYRetorna201() throws Exception {
        SolicitudRecuperacionResponse resp = SolicitudRecuperacionResponse.builder()
                .id(1L).operadorCodigo("OP-1001").nombreOperador("Rin Tohsaka")
                .mensaje("Olvidé mi PIN").atendida(false).build();
        when(recuperacionService.crear(any(SolicitudRecuperacionRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/recuperaciones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"operadorCodigo":"OP-1001","nombreOperador":"Rin Tohsaka","mensaje":"Olvidé mi PIN"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.operadorCodigo").value("OP-1001"))
                .andExpect(jsonPath("$.atendida").value(false));
    }

    @Test
    void getRecuperaciones_SinToken_Retorna401() throws Exception {
        mockMvc.perform(get("/recuperaciones"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "OP-1009", roles = "SOPORTE_IT")
    void resolverRecuperacion_ConRolSoporteIt_Retorna200() throws Exception {
        SolicitudRecuperacionResponse resp = SolicitudRecuperacionResponse.builder()
                .id(1L).operadorCodigo("OP-1001").atendida(true).nuevoPinGenerado("123456").build();
        when(recuperacionService.resolver(1L, "123456")).thenReturn(resp);

        mockMvc.perform(patch("/recuperaciones/1/resolver")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nuevoPin\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atendida").value(true))
                .andExpect(jsonPath("$.nuevoPinGenerado").value("123456"));
    }

    @Test
    @WithMockUser(username = "OP-1001", roles = "TERRENO")
    void crearOperador_ConRolTerreno_Retorna403() throws Exception {
        mockMvc.perform(post("/operadores")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"OP-2001","nombre":"Nuevo Op","pin":"123456",
                                 "rol":"TERRENO","sucursalId":1,"turno":"MANANA"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "OP-1009", roles = "SOPORTE_IT")
    void crearOperador_ConRolSoporteIt_Retorna201() throws Exception {
        OperadorResponse resp = OperadorResponse.builder()
                .codigo("OP-2001").nombre("Nuevo Op").rol(Rol.TERRENO).sucursalId(1L).turno(Turno.MANANA).activo(true).build();
        when(authService.crearOperador(any(OperadorCreateRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/operadores")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"OP-2001","nombre":"Nuevo Op","pin":"123456",
                                 "rol":"TERRENO","sucursalId":1,"turno":"MANANA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("OP-2001"));
    }

    @Test
    @WithMockUser(username = "OP-1001", roles = "TERRENO")
    void actualizarMiPerfil_Autenticado_Retorna200() throws Exception {
        OperadorResponse resp = OperadorResponse.builder()
                .codigo("OP-1001").nombre("Rin Editada").rol(Rol.TERRENO).build();
        when(authService.actualizarPerfil(eq("OP-1001"), any(PerfilUpdateRequest.class))).thenReturn(resp);

        mockMvc.perform(put("/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Rin Editada\",\"pin\":\"654321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Rin Editada"));
    }

    @Test
    @WithMockUser(username = "OP-1009", roles = "SOPORTE_IT")
    void listarOperadores_RetornaLista() throws Exception {
        OperadorResponse resp = OperadorResponse.builder().codigo("OP-1009").rol(Rol.SOPORTE_IT).build();
        when(authService.listarOperadores(null, null)).thenReturn(List.of(resp));

        mockMvc.perform(get("/operadores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rol").value("SOPORTE_IT"));
    }
}
