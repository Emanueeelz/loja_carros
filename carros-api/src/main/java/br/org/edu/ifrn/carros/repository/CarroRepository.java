package br.org.edu.ifrn.carros.repository;

import br.org.edu.ifrn.carros.model.Carro;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CarroRepository extends JpaRepository<Carro, Long> {

    // pesquisa publica de veiculos disponiveis.
    @Query("""
            SELECT c FROM Carro c
            WHERE c.situacao = 'DISPONIVEL'
            AND (:marca IS NULL OR LOWER(c.marca) LIKE LOWER(CONCAT('%', :marca, '%')))
            AND (:modelo IS NULL OR LOWER(c.modelo) LIKE LOWER(CONCAT('%', :modelo, '%')))
            AND (:precoMin IS NULL OR c.preco >= :precoMin)
            AND (:precoMax IS NULL OR c.preco <= :precoMax)
            AND (:ano IS NULL OR c.anoFabricacao = :ano)
            ORDER BY c.id DESC
            """)
    List<Carro> pesquisar(
            @Param("marca") String marca,
            @Param("modelo") String modelo,
            @Param("precoMin") BigDecimal precoMin,
            @Param("precoMax") BigDecimal precoMax,
            @Param("ano") Integer ano
    );

    // bloqueia o carro durante a confirmacao do agendamento.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Carro c WHERE c.id = :id")
    Optional<Carro> buscarParaAgendamento(@Param("id") Long id);
}
