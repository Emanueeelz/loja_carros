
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

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class TestDriveService {

    private static final int DURACAO_MINUTOS = 30;

    private final TestDriveRepository repository;
    private final ApplicationEventPublisher publisher;
    private final CarroRepository carros;
    private final UsuarioRepository usuarios;

    public TestDriveService(
            TestDriveRepository repository,
            ApplicationEventPublisher publisher,
            CarroRepository carros,
            UsuarioRepository usuarios) {

        this.repository = repository;
        this.publisher = publisher;
        this.carros = carros;
        this.usuarios = usuarios;
    }

    // admin - listar

    @Transactional(readOnly = true)
    public List<TestDrive> listar() {
        return repository.findAll();
    }

    // cliente - listar

    @Transactional(readOnly = true)
    public List<TestDrive> listarDoUsuario(Long usuarioId) {
        return repository.findByUsuarioIdOrderByDataHoraDesc(usuarioId);
    }

    // consultar horarios disponiveis

    @Transactional(readOnly = true)
    public List<String> consultarDisponibilidade(
            Long carroId,
            LocalDate data) {

        if (data == null || data.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Informe uma data valida, de hoje em diante."
            );
        }

        Carro carro = carros.findById(carroId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Carro nao encontrado."
                        )
                );

        validarCarroDisponivel(carro);

        DayOfWeek dia = data.getDayOfWeek();

        if (dia == DayOfWeek.SUNDAY) {
            return List.of();
        }

        // consultar reservas confirmadas

        List<TestDrive> reservas = repository.listarReservasDoDia(
                carroId,
                StatusTestDrive.CONFIRMADO,
                data.atStartOfDay(),
                data.plusDays(1).atStartOfDay()
        );

        List<String> horariosDisponiveis = new ArrayList<>();
        LocalDateTime agora = LocalDateTime.now();

        // verificar horarios do expediente

        for (LocalTime horario = LocalTime.of(8, 0);
             horario.isBefore(LocalTime.of(18, 0));
             horario = horario.plusMinutes(DURACAO_MINUTOS)) {

            LocalTime fim = horario.plusMinutes(DURACAO_MINUTOS);

            boolean manha = dentroDoHorario(
                    horario,
                    fim,
                    LocalTime.of(8, 0),
                    LocalTime.of(12, 0)
            );

            boolean tarde = dia != DayOfWeek.SATURDAY
                    && dentroDoHorario(
                    horario,
                    fim,
                    LocalTime.of(13, 0),
                    LocalTime.of(18, 0)
            );

            if (!manha && !tarde) {
                continue;
            }

            LocalDateTime inicio = data.atTime(horario);

            if (!inicio.isAfter(agora)) {
                continue;
            }

            LocalDateTime fimAgendamento =
                    inicio.plusMinutes(DURACAO_MINUTOS);

            // verificar conflitos

            boolean ocupado = reservas.stream().anyMatch(reserva -> {

                LocalDateTime inicioReserva = reserva.getDataHora();

                LocalDateTime fimReserva =
                        inicioReserva.plusMinutes(DURACAO_MINUTOS);

                return inicio.isBefore(fimReserva)
                        && fimAgendamento.isAfter(inicioReserva);
            });

            if (!ocupado) {
                horariosDisponiveis.add(horario.toString());
            }
        }

        return horariosDisponiveis;
    }

    // buscar

    @Transactional(readOnly = true)
    public TestDrive buscar(
            Long id,
            Long usuarioId,
            boolean administrador) {

        TestDrive entidade = buscarRegistro(id);

        if (!administrador) {
            validarProprietario(entidade, usuarioId);
        }

        return entidade;
    }

    // criar

    @Transactional
    public TestDrive criar(
            TestDriveRequest request,
            Long usuarioId) {

        validarAgendamento(request.dataHora());

        // bloquear carro para evitar conflitos

        Carro carro = buscarCarroComBloqueio(request.carroId());
        validarCarroDisponivel(carro);

        validarDisponibilidade(
                request.carroId(),
                request.dataHora(),
                -1L
        );

        if (!usuarios.existsById(usuarioId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Usuario autenticado nao encontrado."
            );
        }

        TestDrive entidade = repository.save(
                new TestDrive(
                        request.carroId(),
                        usuarioId,
                        request.dataHora()
                )
        );

        emitir("TEST_DRIVE_AGENDADO", entidade);

        return entidade;
    }

    // atualizar horario

    @Transactional
    public TestDrive atualizar(
            Long id,
            TestDriveRequest request,
            Long usuarioId) {

        validarAgendamento(request.dataHora());

        Carro carro = buscarCarroComBloqueio(request.carroId());
        validarCarroDisponivel(carro);

        TestDrive entidade = buscarRegistro(id);
        validarProprietario(entidade, usuarioId);

        if (entidade.getStatus() != StatusTestDrive.CONFIRMADO) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Somente agendamentos confirmados podem ser atualizados."
            );
        }

        if (!entidade.getCarroId().equals(request.carroId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nao e permitido alterar o carro do agendamento."
            );
        }

        validarDisponibilidade(
                entidade.getCarroId(),
                request.dataHora(),
                entidade.getId()
        );

        entidade.atualizar(
                entidade.getCarroId(),
                entidade.getUsuarioId(),
                request.dataHora()
        );

        emitir("TEST_DRIVE_ATUALIZADO", entidade);

        return entidade;
    }

    // cliente - cancelar

    @Transactional
    public void cancelar(Long id, Long usuarioId) {
        cancelarInterno(id, usuarioId, false);
    }

    // admin - cancelar

    @Transactional
    public void cancelarComoAdmin(Long id) {
        cancelarInterno(id, null, true);
    }

    // cancelar agendamento

    private void cancelarInterno(
            Long id,
            Long usuarioId,
            boolean administrador) {

        TestDrive entidade = buscarRegistro(id);

        if (!administrador) {
            validarProprietario(entidade, usuarioId);
        }

        if (entidade.getStatus() != StatusTestDrive.CONFIRMADO) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Somente agendamentos confirmados podem ser cancelados."
            );
        }

        if (!entidade.getDataHora().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Nao e possivel cancelar um test-drive que ja comecou."
            );
        }

        entidade.cancelar();

        emitir("TEST_DRIVE_CANCELADO", entidade);
    }

    // admin - marcar realizado

    @Transactional
    public void realizar(Long id) {

        TestDrive entidade = buscarRegistro(id);

        if (entidade.getStatus() != StatusTestDrive.CONFIRMADO) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Somente agendamentos confirmados podem ser realizados."
            );
        }

        LocalDateTime fimTestDrive =
                entidade.getDataHora().plusMinutes(DURACAO_MINUTOS);

        if (fimTestDrive.isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O test-drive ainda nao terminou."
            );
        }

        entidade.realizar();

        emitir("TEST_DRIVE_REALIZADO", entidade);
    }

    // buscar registro interno

    private TestDrive buscarRegistro(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Test-drive nao encontrado."
                )
        );
    }

    // impedir acesso

    private void validarProprietario(
            TestDrive entidade,
            Long usuarioId) {

        if (!entidade.getUsuarioId().equals(usuarioId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Voce nao tem permissao para acessar este agendamento."
            );
        }
    }

    // bloqueio

    private Carro buscarCarroComBloqueio(Long carroId) {
        return carros.buscarParaAgendamento(carroId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Carro nao encontrado."
                        )
                );
    }

    // validar carro

    private void validarCarroDisponivel(Carro carro) {
        if (carro.getSituacao() != SituacaoCarro.DISPONIVEL) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Este veiculo nao esta disponivel para test-drive."
            );
        }
    }

    // validar horario conflito

    private void validarDisponibilidade(
            Long carroId,
            LocalDateTime inicio,
            Long ignorarId) {

        LocalDateTime fim = inicio.plusMinutes(DURACAO_MINUTOS);
        LocalDateTime inicioLimite =
                inicio.minusMinutes(DURACAO_MINUTOS);

        boolean conflito = repository.existeConflito(
                carroId,
                StatusTestDrive.CONFIRMADO,
                inicioLimite,
                fim,
                ignorarId
        );

        if (conflito) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este veiculo ja possui um test-drive nesse horario."
            );
        }
    }

    // validar data e hora

    private void validarAgendamento(LocalDateTime dataHora) {

        if (dataHora == null || !dataHora.isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O agendamento deve ser realizado para uma data futura."
            );
        }

        DayOfWeek dia = dataHora.getDayOfWeek();

        if (dia == DayOfWeek.SUNDAY) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nao realizamos test-drives aos domingos."
            );
        }

        if (dataHora.getMinute() % DURACAO_MINUTOS != 0
                || dataHora.getSecond() != 0
                || dataHora.getNano() != 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Os agendamentos devem iniciar em intervalos de 30 minutos."
            );
        }

        LocalTime inicio = dataHora.toLocalTime();
        LocalTime fim = inicio.plusMinutes(DURACAO_MINUTOS);

        // segunda a sexta: 08:00 - 12:00

        boolean manha = dentroDoHorario(
                inicio,
                fim,
                LocalTime.of(8, 0),
                LocalTime.of(12, 0)
        );

        // segunda a sexta: 13:00 - 18:00

        boolean tarde = dentroDoHorario(
                inicio,
                fim,
                LocalTime.of(13, 0),
                LocalTime.of(18, 0)
        );

        // sabado funciona somente pela manha

        boolean horarioValido = dia == DayOfWeek.SATURDAY
                ? manha
                : manha || tarde;

        if (!horarioValido) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Horario fora do funcionamento da GARAGEM."
            );
        }
    }

    // verificar horario expediente

    private boolean dentroDoHorario(
            LocalTime inicio,
            LocalTime fim,
            LocalTime abertura,
            LocalTime fechamento) {

        return !inicio.isBefore(abertura)
                && !fim.isAfter(fechamento);
    }

    // publicar auditoria

    private void emitir(String acao, TestDrive entidade) {

        publisher.publishEvent(new ModuloEvento(
                UUID.randomUUID().toString(),
                "TEST_DRIVE",
                acao,
                entidade.getId(),
                "TestDrive " + entidade.getId(),
                Instant.now().toString()
        ));
    }
}
