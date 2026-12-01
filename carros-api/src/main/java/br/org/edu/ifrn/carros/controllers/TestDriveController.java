
package br.org.edu.ifrn.carros.controllers;

import br.org.edu.ifrn.carros.dto.TestDriveRequest;
import br.org.edu.ifrn.carros.model.TestDrive;
import br.org.edu.ifrn.carros.services.TestDriveService;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/test-drives")
public class TestDriveController {

    private final TestDriveService service;

    public TestDriveController(TestDriveService service) {
        this.service = service;
    }

    // consultar horarios disponiveis

    @GetMapping("/disponibilidade")
    public List<String> consultarDisponibilidade(
            @RequestParam Long carroId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate data) {

        return service.consultarDisponibilidade(carroId, data);
    }

    // admin - listar

    @GetMapping
    public List<TestDrive> listar() {
        return service.listar();
    }

    // cliente - listar

    @GetMapping("/me")
    public List<TestDrive> meusAgendamentos(
            @AuthenticationPrincipal Jwt jwt) {

        return service.listarDoUsuario(obterUsuarioId(jwt));
    }

    // buscar

    @GetMapping("/{id}")
    public TestDrive buscar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        boolean administrador =
                "ADMIN".equals(jwt.getClaimAsString("perfil"));

        return service.buscar(
                id,
                obterUsuarioId(jwt),
                administrador
        );
    }

    // criar

    @PostMapping
    public ResponseEntity<TestDrive> criar(
            @Valid @RequestBody TestDriveRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        TestDrive salvo = service.criar(
                request,
                obterUsuarioId(jwt)
        );

        return ResponseEntity
                .created(URI.create("/test-drives/" + salvo.getId()))
                .body(salvo);
    }

    // atualizar

    @PutMapping("/{id}")
    public TestDrive atualizar(
            @PathVariable Long id,
            @Valid @RequestBody TestDriveRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return service.atualizar(
                id,
                request,
                obterUsuarioId(jwt)
        );
    }

    // cliente e admin - cancelar

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        boolean administrador =
                "ADMIN".equals(jwt.getClaimAsString("perfil"));

        if (administrador) {
            service.cancelarComoAdmin(id);
        } else {
            service.cancelar(id, obterUsuarioId(jwt));
        }

        return ResponseEntity.noContent().build();
    }

    // admin - marcar realizado

    @PatchMapping("/{id}/realizar")
    public ResponseEntity<Void> realizar(@PathVariable Long id) {

        service.realizar(id);

        return ResponseEntity.noContent().build();
    }

    // identificar usuario jwt

    private Long obterUsuarioId(Jwt jwt) {

        if (jwt == null || jwt.getSubject() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Usuario nao autenticado."
            );
        }

        try {
            return Long.parseLong(jwt.getSubject());

        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Token com identificador de usuario invalido."
            );
        }
    }
}
