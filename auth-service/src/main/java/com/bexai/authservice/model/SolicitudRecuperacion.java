package com.bexai.authservice.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "solicitudes_recuperacion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudRecuperacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El código de operador es obligatorio")
    @Size(max = 20)
    @Column(nullable = false, length = 20)
    private String operadorCodigo;

    @NotBlank(message = "El nombre del operador es obligatorio")
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String nombreOperador;

    @Size(max = 300)
    @Column(length = 300)
    private String mensaje;

    @NotNull
    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @NotNull
    @Column(nullable = false)
    private Boolean atendida = false;

    @Size(max = 20)
    @Column(length = 20)
    private String nuevoPinGenerado;
}
