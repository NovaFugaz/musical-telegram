package com.bexai.reportservice.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data 
@Builder 
@NoArgsConstructor 
@AllArgsConstructor 
public class SeccionReporte {

    private String titulo;
    private String[] encabezados;
    private List<Object[]> filas;
}
