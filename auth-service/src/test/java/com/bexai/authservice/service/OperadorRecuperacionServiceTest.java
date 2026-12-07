package com.bexai.authservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.authservice.dto.OperadorCreateRequest;
import com.bexai.authservice.dto.OperadorResponse;
import com.bexai.authservice.dto.PerfilUpdateRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionRequest;
import com.bexai.authservice.dto.SolicitudRecuperacionResponse;
import com.bexai.authservice.enums.Rol;
import com.bexai.authservice.enums.Turno;
import com.bexai.authservice.exception.RecursoDuplicadoException;
import com.bexai.authservice.model.Operador;
import com.bexai.authservice.model.SolicitudRecuperacion;
import com.bexai.authservice.repository.OperadorRepository;
import com.bexai.authservice.repository.SolicitudRecuperacionRepository;
import com.bexai.authservice.security.FlexiblePasswordEncoder;
import com.bexai.authservice.security.JwtService;

@ExtendWith(MockitoExtension.class)
class OperadorRecuperacionServiceTest {

    @Mock private OperadorRepository operadorRepository;
    @Mock private SolicitudRecuperacionRepository recuperacionRepository;
    @Mock private FlexiblePasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;

    @InjectMocks private AuthService authService;

    @Test
    void crearOperador_SoporteIt_CodificaPinYSeparaNombre() {
        OperadorCreateRequest req = OperadorCreateRequest.builder()
                .codigo("op-2001")
                .nombre("Admin Soporte TI")
                .pin("123456")
                .rol(Rol.SOPORTE_IT)
                .sucursalId(1L)
                .turno(Turno.MANANA)
                .build();

        when(operadorRepository.existsByCodigoIgnoreCase("OP-2001")).thenReturn(false);
        when(passwordEncoder.encode("123456")).thenReturn("$2a$hash");
        when(operadorRepository.save(any(Operador.class))).thenAnswer(i -> i.getArgument(0));

        OperadorResponse resp = authService.crearOperador(req);

        assertEquals("OP-2001", resp.getCodigo());
        assertEquals(Rol.SOPORTE_IT, resp.getRol());
        assertEquals("Admin", resp.getPNombre());
        assertEquals("Soporte", resp.getApPaterno());
        assertEquals("TI", resp.getApMaterno());
    }

    @Test
    void crearOperador_Duplicado_Lanza409() {
        OperadorCreateRequest req = OperadorCreateRequest.builder()
                .codigo("OP-1001").nombre("Rin").pin("123456")
                .rol(Rol.TERRENO).sucursalId(1L).turno(Turno.TARDE).build();
        when(operadorRepository.existsByCodigoIgnoreCase("OP-1001")).thenReturn(true);

        assertThrows(RecursoDuplicadoException.class, () -> authService.crearOperador(req));
    }

    @Test
    void actualizarPerfil_ActualizaNombreYPin() {
        Operador op = new Operador();
        op.setCodigo("OP-1001");
        op.setNombre("Rin");
        op.setPin("old");
        op.setRol(Rol.TERRENO);
        op.setSucursalId(1L);
        op.setTurno(Turno.TARDE);

        when(operadorRepository.findByCodigoIgnoreCase("OP-1001")).thenReturn(Optional.of(op));
        when(passwordEncoder.encode("654321")).thenReturn("$2a$newHash");
        when(operadorRepository.save(any(Operador.class))).thenAnswer(i -> i.getArgument(0));

        OperadorResponse r = authService.actualizarPerfil("OP-1001", new PerfilUpdateRequest("Rin Tohsaka", "654321"));

        assertEquals("Rin Tohsaka", r.getNombre());
        assertEquals("$2a$newHash", op.getPin());
    }

    @Test
    void recuperacion_CrearYResolver_ActualizaPinDelOperador() {
        RecuperacionService recService = new RecuperacionService(recuperacionRepository, operadorRepository, passwordEncoder);

        when(recuperacionRepository.save(any(SolicitudRecuperacion.class))).thenAnswer(i -> {
            SolicitudRecuperacion s = i.getArgument(0);
            if (s.getId() == null) s.setId(10L);
            return s;
        });

        SolicitudRecuperacionResponse creada = recService.crear(
                new SolicitudRecuperacionRequest("op-1001", "Rin Tohsaka", ""));
        assertEquals("OP-1001", creada.getOperadorCodigo());
        assertEquals("Olvidó PIN de acceso", creada.getMensaje());

        Operador op = new Operador();
        op.setCodigo("OP-1001");
        op.setPin("old");

        SolicitudRecuperacion guardada = new SolicitudRecuperacion();
        guardada.setId(10L);
        guardada.setOperadorCodigo("OP-1001");
        guardada.setNombreOperador("Rin Tohsaka");
        guardada.setAtendida(false);

        when(recuperacionRepository.findById(10L)).thenReturn(Optional.of(guardada));
        when(operadorRepository.findByCodigoIgnoreCase("OP-1001")).thenReturn(Optional.of(op));
        when(passwordEncoder.encode("123456")).thenReturn("$2a$reset");

        SolicitudRecuperacionResponse resuelta = recService.resolver(10L, null);

        assertTrue(resuelta.getAtendida());
        assertEquals("123456", resuelta.getNuevoPinGenerado());
        ArgumentCaptor<Operador> opCaptor = ArgumentCaptor.forClass(Operador.class);
        verify(operadorRepository).save(opCaptor.capture());
        assertEquals("$2a$reset", opCaptor.getValue().getPin());

        when(recuperacionRepository.findByAtendidaOrderByFechaHoraDesc(false)).thenReturn(List.of());
        assertTrue(recService.listar(false).isEmpty());
    }
}
