
package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.TestDriveRequest;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.SituacaoCarro;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.TestDriveRepository;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TestDriveServiceTest {

    @Mock
    private TestDriveRepository repository;

    @Mock
    private CarroRepository carros;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private ApplicationEventPublisher publisher;

    @InjectMocks
    private TestDriveService service;

    // RETORNA UMA DATA FUTURA EM UMA SEGUNDA-FEIRA

    private LocalDateTime proximaSegunda(int hora, int minuto) {
        return LocalDate.now()
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                .atTime(hora, minuto);
    }

    // CONFIGURA UM VEICULO DISPONIVEL

    private void configurarCarroDisponivel(Long carroId) {

        Carro carro = mock(Carro.class);

        when(carros.buscarParaAgendamento(carroId))
                .thenReturn(Optional.of(carro));

        when(carro.getSituacao())
                .thenReturn(SituacaoCarro.DISPONIVEL);
    }

    // TESTE 1 - NAO PERMITIR DATAS PASSADAS

    @Test
    void naoDeveAgendarNoPassado() {

        TestDriveRequest request = new TestDriveRequest(
                1L,
                LocalDateTime.now().minusDays(1)
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());

        verify(repository, never()).save(any());
    }

    // TESTE 2 - NAO PERMITIR AGENDAMENTOS AOS DOMINGOS

    @Test
    void naoDeveAgendarNoDomingo() {

        LocalDateTime domingo = LocalDate.now()
                .with(TemporalAdjusters.next(DayOfWeek.SUNDAY))
                .atTime(10, 0);

        TestDriveRequest request = new TestDriveRequest(
                1L,
                domingo
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());

        verify(repository, never()).save(any());
    }

    // TESTE 3 - NAO PERMITIR HORARIO DE ALMOCO

    @Test
    void naoDeveAgendarDuranteAlmoco() {

        TestDriveRequest request = new TestDriveRequest(
                1L,
                proximaSegunda(12, 0)
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());

        verify(repository, never()).save(any());
    }

    // TESTE 4 - VALIDAR INTERVALOS DE 30 MINUTOS

    @Test
    void naoDevePermitirHorarioForaDoIntervalo() {

        TestDriveRequest request = new TestDriveRequest(
                1L,
                proximaSegunda(14, 15)
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());

        verify(repository, never()).save(any());
    }

    // TESTE 5 - NAO AGENDAR VEICULO VENDIDO

    @Test
    void naoDeveAgendarVeiculoVendido() {

        Carro carro = mock(Carro.class);

        when(carros.buscarParaAgendamento(1L))
                .thenReturn(Optional.of(carro));

        when(carro.getSituacao())
                .thenReturn(SituacaoCarro.VENDIDO);

        TestDriveRequest request = new TestDriveRequest(
                1L,
                proximaSegunda(14, 0)
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());

        verify(repository, never()).save(any());
    }

    // TESTE 6 - IMPEDIR HORARIOS CONFLITANTES

    @Test
    void naoDevePermitirHorarioOcupado() {

        configurarCarroDisponivel(1L);

        when(repository.existeConflito(
                eq(1L),
                eq(StatusTestDrive.CONFIRMADO),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(-1L)
        )).thenReturn(true);

        TestDriveRequest request = new TestDriveRequest(
                1L,
                proximaSegunda(14, 0)
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request, 2L)
        );

        assertEquals(HttpStatus.CONFLICT, erro.getStatusCode());

        verify(repository, never()).save(any());
    }

    // TESTE 7 - CRIAR AGENDAMENTO VALIDO

    @Test
    void deveCriarAgendamentoValido() {

        configurarCarroDisponivel(1L);

        when(usuarios.existsById(2L)).thenReturn(true);

        when(repository.save(any(TestDrive.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        TestDriveRequest request = new TestDriveRequest(
                1L,
                proximaSegunda(14, 0)
        );

        TestDrive resultado = service.criar(request, 2L);

        assertNotNull(resultado);
        assertEquals(1L, resultado.getCarroId());
        assertEquals(2L, resultado.getUsuarioId());
        assertEquals(StatusTestDrive.CONFIRMADO,
                resultado.getStatus());

        verify(repository).save(any(TestDrive.class));

        verify(publisher).publishEvent(any(ModuloEvento.class));
    }

    // TESTE 8 - CANCELAR SEM APAGAR O HISTORICO

    @Test
    void deveCancelarAgendamentoSemExcluir() {

        TestDrive agendamento = new TestDrive(
                1L,
                2L,
                proximaSegunda(14, 0)
        );

        when(repository.findById(5L))
                .thenReturn(Optional.of(agendamento));

        service.cancelar(5L, 2L);

        assertEquals(
                StatusTestDrive.CANCELADO,
                agendamento.getStatus()
        );

        verify(repository, never()).delete(any(TestDrive.class));

        verify(publisher).publishEvent(any(ModuloEvento.class));
    }
}