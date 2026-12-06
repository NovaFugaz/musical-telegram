package com.bexai.inventoryservice.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bexai.inventoryservice.dto.MetricasJornadaResponse;
import com.bexai.inventoryservice.enums.TipoTarea;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.Tarea;
import com.bexai.inventoryservice.repository.ConteoFisicoRepository;
import com.bexai.inventoryservice.repository.TareaRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MetricasJornadaService {

    private final ConteoFisicoRepository conteoRepository;
    private final TareaRepository tareaRepository;

    @Transactional(readOnly = true)
    public MetricasJornadaResponse obtener(String operadorCodigo) {
        String codigo = operadorCodigo.trim();

        List<ConteoFisico> conteos = conteoRepository.findByOperadorCodigo(codigo);
        int contados = conteos.size();
        int revision = (int) conteos.stream()
                .filter(c -> "Pendiente".equals(c.getEstado()))
                .count();
        int incongruencia = (int) conteos.stream()
                .filter(c -> c.getDiferencia() != null && c.getDiferencia() != 0)
                .count();

        Map<String, List<Tarea>> porPasillo = tareaRepository.findByOperadorCodigoOrderByIdAsc(codigo).stream()
                .filter(t -> t.getTipo() != TipoTarea.RECEPCION)
                .filter(t -> t.getPasillo() != null && !t.getPasillo().isBlank())
                .collect(Collectors.groupingBy(Tarea::getPasillo));

        int pasillosTotal = porPasillo.size();
        int pasillosOk = (int) porPasillo.values().stream()
                .filter(lista -> lista.stream().allMatch(Tarea::isCompletada))
                .count();

        return MetricasJornadaResponse.builder()
                .contados(contados)
                .revision(revision)
                .incongruencia(incongruencia)
                .pasillosOk(pasillosOk)
                .pasillosTotal(pasillosTotal)
                .build();
    }
}