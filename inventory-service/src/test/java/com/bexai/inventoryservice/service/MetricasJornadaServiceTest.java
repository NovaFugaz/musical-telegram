package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.MetricasJornadaResponse;
import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.enums.TipoTarea;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.Tarea;
import com.bexai.inventoryservice.repository.ConteoFisicoRepository;
import com.bexai.inventoryservice.repository.TareaRepository;

@ExtendWith(MockitoExtension.class)
class MetricasJornadaServiceTest {

    private static final String OP = "OP-1001";

    @Mock private ConteoFisicoRepository conteoRepository;
    @Mock private TareaRepository tareaRepository;
    @InjectMocks private MetricasJornadaService metricasService;

    private ConteoFisico conteo(String estado, Integer diferencia) {
        ConteoFisico c = new ConteoFisico();
        c.setSku("SKU-7704219");
        c.setStockTeorico(24);
        c.setConteoFisico(24);
        c.setDiferencia(diferencia);
        c.setOperadorCodigo(OP);
        c.setSucursalId(1L);
        c.setFechaHora(LocalDateTime.now());
        c.setEstado(estado);
        return c;
    }

    private Tarea tarea(TipoTarea tipo, String pasillo, boolean completada) {
        Tarea t = new Tarea();
        t.setOperadorCodigo(OP);
        t.setTitulo("Tarea");
        t.setAccion(AccionTarea.INICIAR);
        t.setTipo(tipo);
        t.setSucursalId(1L);
        t.setPasillo(pasillo);
        t.setCompletada(completada);
        return t;
    }

    @Test
    void obtener_SinConteosNiTareas_TodoEnCero() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of());
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of());

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(0, r.getContados());
        assertEquals(0, r.getRevision());
        assertEquals(0, r.getIncongruencia());
        assertEquals(0, r.getPasillosOk());
        assertEquals(0, r.getPasillosTotal());
    }

    @Test
    void obtener_CuentaContadosRevisionEIncongruencia() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of(
                conteo("Pendiente", -3), 
                conteo("Pendiente", -5),  
                conteo("Aprobado", 0),     
                conteo("Rechazado", 2),   
                conteo("Aprobado", null))); 
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of());

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(5, r.getContados());
        assertEquals(2, r.getRevision());
        assertEquals(3, r.getIncongruencia());
    }

    @Test
    void obtener_ConteoPendienteSinDiferencia_CuentaRevisionPeroNoIncongruencia() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of(conteo("Pendiente", 0)));
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of());

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(1, r.getRevision());
        assertEquals(0, r.getIncongruencia());
    }

    @Test
    void obtener_Pasillos_OkSoloSiTodasSusTareasEstanCompletadas() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of());
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of(
                tarea(TipoTarea.CONTEO, "B-04", true),    
                tarea(TipoTarea.RECONTEO, "B-04", true),
                tarea(TipoTarea.CONTEO, "B-02", false),     
                tarea(TipoTarea.RECONTEO, "A-12", true)));  

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(3, r.getPasillosTotal());
        assertEquals(2, r.getPasillosOk());
    }

    @Test
    void obtener_PasilloConTareasMixtas_NoEsOk() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of());
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of(
                tarea(TipoTarea.CONTEO, "B-04", true),
                tarea(TipoTarea.RECONTEO, "B-04", false)));

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(1, r.getPasillosTotal());
        assertEquals(0, r.getPasillosOk());
    }

    @Test
    void obtener_IgnoraRecepciones_TareasSinPasillo_YPasilloEnBlanco() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of());
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of(
                tarea(TipoTarea.RECEPCION, "C-01", true),  
                tarea(TipoTarea.CONTEO, null, true),  
                tarea(TipoTarea.CONTEO, "  ", true),    
                tarea(TipoTarea.CONTEO, "B-04", true)));

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(1, r.getPasillosTotal());
        assertEquals(1, r.getPasillosOk());
    }

    @Test
    void obtener_TrimeaElCodigoDelOperador() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of());
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of());

        metricasService.obtener("  OP-1001  ");

        verify(conteoRepository).findByOperadorCodigo(OP);
        verify(tareaRepository).findByOperadorCodigoOrderByIdAsc(OP);
    }

    @Test
    void obtener_EscenarioSeedDeOP1001_NoDaCeros() {
        when(conteoRepository.findByOperadorCodigo(OP)).thenReturn(List.of(
                conteo("Pendiente", -3),
                conteo("Pendiente", -5)));
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc(OP)).thenReturn(List.of(
                tarea(TipoTarea.CONTEO, "B-04", false),
                tarea(TipoTarea.RECONTEO, "B-02", false),
                tarea(TipoTarea.RECEPCION, null, false)));

        MetricasJornadaResponse r = metricasService.obtener(OP);

        assertEquals(2, r.getContados());
        assertEquals(2, r.getRevision());
        assertEquals(2, r.getIncongruencia());
        assertEquals(0, r.getPasillosOk());
        assertEquals(2, r.getPasillosTotal());
    }
}