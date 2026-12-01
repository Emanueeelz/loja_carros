package br.org.edu.ifrn.carros.controllers;

import br.org.edu.ifrn.carros.dto.TestDriveRequest;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.SituacaoCarro;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.TestDriveRepository;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
@AutoConfigureMockMvc
class TestDriveIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TestDriveRepository testDriveRepository;

    // impede conexoes reais com RabbitMQ durante os testes.
    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private Carro carro;
    private Usuario cliente1;
    private Usuario cliente2;

    // prepara banco de testes

    @BeforeEach
    void prepararDados() {

        testDriveRepository.deleteAll();
        carroRepository.deleteAll();
        usuarioRepository.deleteAll();

        carro = carroRepository.save(
                new Carro(
                        "Honda",
                        "Civic",
                        2022,
                        2023,
                        "Preto",
                        15000,
                        "Flex",
                        "Automatico",
                        new BigDecimal("105000.00"),
                        "Veiculo utilizado nos testes",
                        SituacaoCarro.DISPONIVEL
                )
        );

        cliente1 = usuarioRepository.save(
                new Usuario(
                        "Cliente Um",
                        "cliente.um@teste.local",
                        "hash-de-teste"
                )
        );

        cliente2 = usuarioRepository.save(
                new Usuario(
                        "Cliente Dois",
                        "cliente.dois@teste.local",
                        "hash-de-teste"
                )
        );
    }

    // gerar data futura valida

    private LocalDateTime proximaSegunda() {

        return LocalDate.now()
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                .atTime(14, 0);
    }

    // gerar jwt assinado

    private String gerarToken(Long usuarioId, String perfil) {

        Instant agora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("carros-api")
                .subject(usuarioId.toString())
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(3600))
                .claim("perfil", perfil)
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    // teste 1 - cliente autenticado consegue agendar

    @Test
    void clienteAutenticadoConsegueAgendar() throws Exception {

        String token = gerarToken(cliente1.getId(), "CLIENTE");

        TestDriveRequest request = new TestDriveRequest(
                carro.getId(),
                proximaSegunda()
        );

        mockMvc.perform(
                        post("/test-drives")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        objectMapper.writeValueAsString(request)
                                )
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMADO"))
                .andExpect(jsonPath("$.carroId")
                        .value(carro.getId().intValue()))
                .andExpect(jsonPath("$.usuarioId")
                        .value(cliente1.getId().intValue()));

        assertEquals(1, testDriveRepository.count());
    }

    // teste 2 - impedir agendamento no mesmo horario

    @Test
    void naoDevePermitirDoisAgendamentosNoMesmoHorario()
            throws Exception {

        String token1 = gerarToken(cliente1.getId(), "CLIENTE");
        String token2 = gerarToken(cliente2.getId(), "CLIENTE");

        TestDriveRequest request = new TestDriveRequest(
                carro.getId(),
                proximaSegunda()
        );

        String json = objectMapper.writeValueAsString(request);

        // primeiro cliente reserva o horario.
        mockMvc.perform(
                        post("/test-drives")
                                .header("Authorization", "Bearer " + token1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isCreated());

        // segundo cliente tenta reservar o mesmo horario.
        mockMvc.perform(
                        post("/test-drives")
                                .header("Authorization", "Bearer " + token2)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isConflict());

        assertEquals(1, testDriveRepository.count());
    }

    // teste 3 - cliente lista apenas seus agendamentos

    @Test
    void clienteConsultaSomenteSeusAgendamentos()
            throws Exception {

        testDriveRepository.save(
                new TestDrive(
                        carro.getId(),
                        cliente1.getId(),
                        proximaSegunda()
                )
        );

        testDriveRepository.save(
                new TestDrive(
                        carro.getId(),
                        cliente2.getId(),
                        proximaSegunda().plusMinutes(30)
                )
        );

        String token = gerarToken(cliente1.getId(), "CLIENTE");

        mockMvc.perform(
                        get("/test-drives/me")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].usuarioId")
                        .value(cliente1.getId().intValue()));
    }

    // teste 4 - cliente nao cancelar agendamento alheio

    @Test
    void clienteNaoPodeCancelarAgendamentoDeOutroUsuario()
            throws Exception {

        TestDrive agendamento = testDriveRepository.save(
                new TestDrive(
                        carro.getId(),
                        cliente1.getId(),
                        proximaSegunda()
                )
        );

        String token = gerarToken(cliente2.getId(), "CLIENTE");

        mockMvc.perform(
                        patch("/test-drives/{id}/cancelar", agendamento.getId())
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isForbidden());

        TestDrive salvo = testDriveRepository
                .findById(agendamento.getId())
                .orElseThrow();

        assertEquals(StatusTestDrive.CONFIRMADO,
                salvo.getStatus());
    }

    // teste 5 - admin conclui agendamento finalizado

    @Test
    void administradorPodeMarcarTestDriveComoRealizado()
            throws Exception {

        // inserimos um agendamento antigo diretamente no banco
        // para simular um test-drive que ja terminou.
        TestDrive agendamento = testDriveRepository.save(
                new TestDrive(
                        carro.getId(),
                        cliente1.getId(),
                        LocalDateTime.now().minusDays(2)
                )
        );

        String tokenAdmin = gerarToken(999L, "ADMIN");

        mockMvc.perform(
                        patch("/test-drives/{id}/realizar", agendamento.getId())
                                .header("Authorization", "Bearer " + tokenAdmin)
                )
                .andExpect(status().isNoContent());

        TestDrive salvo = testDriveRepository
                .findById(agendamento.getId())
                .orElseThrow();

        assertEquals(StatusTestDrive.REALIZADO,
                salvo.getStatus());

        assertTrue(
                testDriveRepository.existsById(agendamento.getId())
        );
    }

    // teste 6 - cancelamento libera horario

    @Test
    void cancelamentoDeveLiberarHorario() throws Exception {

        LocalDateTime horario = proximaSegunda();

        TestDrive agendamento = testDriveRepository.save(
                new TestDrive(
                        carro.getId(),
                        cliente1.getId(),
                        horario
                )
        );

        String token = gerarToken(cliente1.getId(), "CLIENTE");

        // horario inicialmente ocupado

        String antes = mockMvc.perform(
                        get("/test-drives/disponibilidade")
                                .param("carroId", carro.getId().toString())
                                .param("data", horario.toLocalDate().toString())
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(antes.contains("\"14:00\""));

        // cancelar agendamento

        mockMvc.perform(
                        patch("/test-drives/{id}/cancelar", agendamento.getId())
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isNoContent());

        // verificar status no banco

        TestDrive salvo = testDriveRepository
                .findById(agendamento.getId())
                .orElseThrow();

        assertEquals(StatusTestDrive.CANCELADO, salvo.getStatus());

        // horario deve estar disponivel novamente

        String depois = mockMvc.perform(
                        get("/test-drives/disponibilidade")
                                .param("carroId", carro.getId().toString())
                                .param("data", horario.toLocalDate().toString())
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertTrue(depois.contains("\"14:00\""));
    }

}
