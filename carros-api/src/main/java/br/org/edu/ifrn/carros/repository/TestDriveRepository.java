package br.org.edu.ifrn.carros.repository;

import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TestDriveRepository extends JpaRepository<TestDrive, Long> {

    // verifica conflitos entre agendamentos
    @Query("""
            SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END
            FROM TestDrive t
            WHERE t.carroId = :carroId
              AND t.status = :status
              AND t.dataHora < :fim
              AND t.dataHora > :inicioLimite
              AND t.id <> :ignorarId
            """)
    boolean existeConflito(
            @Param("carroId") Long carroId,
            @Param("status") StatusTestDrive status,
            @Param("inicioLimite") LocalDateTime inicioLimite,
            @Param("fim") LocalDateTime fim,
            @Param("ignorarId") Long ignorarId
    );

    // lista agendamentos de um cliente
    List<TestDrive> findByUsuarioIdOrderByDataHoraDesc(Long usuarioId);

    // consulta horarios reservados de um veiculo em determinada data
    @Query("""
            SELECT t FROM TestDrive t
            WHERE t.carroId = :carroId
              AND t.status = :status
              AND t.dataHora >= :inicio
              AND t.dataHora < :fim
            ORDER BY t.dataHora ASC
            """)
    List<TestDrive> listarReservasDoDia(
            @Param("carroId") Long carroId,
            @Param("status") StatusTestDrive status,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim
    );
}
