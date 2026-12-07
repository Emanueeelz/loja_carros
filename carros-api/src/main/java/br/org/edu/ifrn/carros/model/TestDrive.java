package br.org.edu.ifrn.carros.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "test_drive")
public class TestDrive {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "carro_id", nullable = false)
    private Long carroId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "carro_id",
            insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_test_drive_carro"))
    private Carro carro;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id",
            insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_test_drive_usuario"))
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusTestDrive status = StatusTestDrive.CONFIRMADO;

    protected TestDrive() {
    }

    public TestDrive(Long carroId, Long usuarioId, LocalDateTime dataHora) {
        atualizar(carroId, usuarioId, dataHora);
    }

    public void atualizar(Long carroId, Long usuarioId, LocalDateTime dataHora) {
        this.carroId = carroId;
        this.usuarioId = usuarioId;
        this.dataHora = dataHora;
    }

    public void cancelar() {
        if (status != StatusTestDrive.CONFIRMADO) {
            throw new IllegalStateException(
                    "Somente agendamentos confirmados podem ser cancelados.");
        }
        this.status = StatusTestDrive.CANCELADO;
    }

    public void realizar() {
        if (status != StatusTestDrive.CONFIRMADO) {
            throw new IllegalStateException(
                    "Somente agendamentos confirmados podem ser realizados.");
        }
        this.status = StatusTestDrive.REALIZADO;
    }

    public Long getId() { return id; }
    public Long getCarroId() { return carroId; }
    public Long getUsuarioId() { return usuarioId; }
    public LocalDateTime getDataHora() { return dataHora; }
    public StatusTestDrive getStatus() { return status; }
}