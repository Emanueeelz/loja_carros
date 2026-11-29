package br.org.edu.ifrn.carros.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record TestDriveRequest(

        @NotNull
        @Positive
        Long carroId,

        @NotNull
        LocalDateTime dataHora

) {
}