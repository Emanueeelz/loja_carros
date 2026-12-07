package br.org.edu.ifrn.logs;

import br.org.edu.ifrn.logs.messaging.LogConsumer;
import br.org.edu.ifrn.logs.model.LogOperacao;
import br.org.edu.ifrn.logs.repository.LogOperacaoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;

import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogsApiApplicationTests {

    @Mock
    private LogOperacaoRepository repository;

    private LogConsumer consumer;

    @BeforeEach
    void configurar() {
        consumer = new LogConsumer(new ObjectMapper(), repository);
    }

    private Message mensagem(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8));
    }

    private String eventoModulo() {
        return """
                {
                    "eventoId": "evento-1",
                    "modulo": "TEST_DRIVE",
                    "acao": "TEST_DRIVE_AGENDADO",
                    "entidadeId": 12,
                    "descricao": "TestDrive 12",
                    "ocorridoEm": "2026-12-07T12:00:00Z",
                    "usuarioId": 3
                }
                """;
    }

    @Test
    void deveRegistrarEventoDeModulo() throws Exception {
        consumer.receber(mensagem(eventoModulo()));

        ArgumentCaptor<LogOperacao> captor =
                ArgumentCaptor.forClass(LogOperacao.class);

        verify(repository).saveAndFlush(captor.capture());

        LogOperacao log = captor.getValue();

        assertEquals("evento-1", log.getEventoId());
        assertEquals("TEST_DRIVE", log.getModulo());
        assertEquals("TEST_DRIVE_AGENDADO", log.getAcao());
        assertEquals("TestDrive 12", log.getDescricao());
        assertEquals(12L, log.getEntidadeId());
        assertEquals(3L, log.getUsuarioId());
        assertEquals(LocalDateTime.of(2026, 12, 7, 9, 0),
                log.getOcorridoEm());
        assertNotNull(log.getRecebidoEm());
    }

    @Test
    void deveRegistrarEventoDeCarro() throws Exception {
        consumer.receber(mensagem("""
                {
                    "eventoId": "evento-2",
                    "acao": "CARRO_CRIADO",
                    "carroId": 8,
                    "modelo": "Civic",
                    "ano": 2023,
                    "preco": 95000.00,
                    "ocorridoEm": "2026-12-07T12:00:00Z",
                    "usuarioId": 1
                }
                """));

        ArgumentCaptor<LogOperacao> captor =
                ArgumentCaptor.forClass(LogOperacao.class);

        verify(repository).saveAndFlush(captor.capture());

        LogOperacao log = captor.getValue();

        assertEquals("CARROS", log.getModulo());
        assertEquals("CARRO_CRIADO", log.getAcao());
        assertEquals(8L, log.getCarroId());
        assertEquals("Civic", log.getModelo());
        assertEquals(2023, log.getAno());
        assertEquals(0, new BigDecimal("95000.00")
                .compareTo(log.getPreco()));
        assertEquals(1L, log.getUsuarioId());
    }

    @Test
    void naoDeveRegistrarEventoDuplicado() throws Exception {
        when(repository.existsById("evento-1")).thenReturn(true);

        consumer.receber(mensagem(eventoModulo()));

        verify(repository).existsById("evento-1");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deveRejeitarEventoSemIdentificador() {
        String json = eventoModulo().replace(
                "\"evento-1\"", "null");

        assertThrows(IllegalArgumentException.class,
                () -> consumer.receber(mensagem(json)));

        verifyNoInteractions(repository);
    }

    @Test
    void deveAceitarEventoAntigoSemUsuario() throws Exception {
        String json = eventoModulo().replace(
                "\"usuarioId\": 3", "\"usuarioId\": null");

        consumer.receber(mensagem(json));

        ArgumentCaptor<LogOperacao> captor =
                ArgumentCaptor.forClass(LogOperacao.class);

        verify(repository).saveAndFlush(captor.capture());

        assertNull(captor.getValue().getUsuarioId());
        assertEquals("evento-1", captor.getValue().getEventoId());
    }
}