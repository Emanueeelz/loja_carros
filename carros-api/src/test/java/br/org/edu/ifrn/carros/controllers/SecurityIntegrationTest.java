
package br.org.edu.ifrn.carros.controllers;

import br.org.edu.ifrn.carros.model.PerfilUsuario;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // gerar jwt assinado com perfil de cliente

    private String gerarTokenCliente() {
        Instant agora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("carros-api")
                .subject("1")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(3600))
                .claim("perfil", "CLIENTE")
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    // teste 1 - impedir acesso sem autenticacao

    @Test
    void visitanteNaoPodeListarUsuarios() throws Exception {

        mockMvc.perform(
                        get("/usuarios")
                )
                .andExpect(status().isUnauthorized());
    }

    // teste 2 - cliente nao pode acessar gerenciamento de veiculos

    @Test
    void clienteNaoPodeAcessarPainelAdministrativo()
            throws Exception {

        mockMvc.perform(
                        get("/adm/carros")
                                .header("Authorization",
                                        "Bearer " + gerarTokenCliente())
                )
                .andExpect(status().isForbidden());
    }

    // teste 3 - cliente nao pode consultar todos os agendamentos

    @Test
    void clienteNaoPodeListarTodosAgendamentos()
            throws Exception {

        mockMvc.perform(
                        get("/test-drives")
                                .header("Authorization",
                                        "Bearer " + gerarTokenCliente())
                )
                .andExpect(status().isForbidden());
    }

    // teste 4 - cadastro publico nao permite criar administrador

    @Test
    @Transactional
    void cadastroPublicoNaoPermiteCriarAdministrador()
            throws Exception {

        String email = "seguranca." + UUID.randomUUID()
                + "@teste.local";

        // simula tentativa de cadastro com perfil de administrador

        String dados = """
                {
                    "nome": "Cliente Teste",
                    "email": "%s",
                    "senha": "SenhaTeste123",
                    "perfil": "ADMIN"
                }
                """.formatted(email);

        // verifica se a conta foi criada com perfil de cliente

        mockMvc.perform(
                        post("/usuarios")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dados)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("CLIENTE"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        // confirma que o perfil salvo no banco continua sendo cliente

        assertEquals(
                PerfilUsuario.CLIENTE,
                usuarioRepository.findByEmailIgnoreCase(email)
                        .orElseThrow()
                        .getPerfil()
        );
    }

    // teste 5 - senha deve ser armazenada com hash seguro

    @Test
    @Transactional
    void cadastroDeveArmazenarSenhaProtegida()
            throws Exception {

        String email = "senha." + UUID.randomUUID()
                + "@teste.local";

        String senha = "SenhaForte123";

        String dados = """
                {
                    "nome": "Cliente Teste",
                    "email": "%s",
                    "senha": "%s"
                }
                """.formatted(email, senha);

        // cadastra usuario e verifica se o hash nao aparece na resposta

        mockMvc.perform(
                        post("/usuarios")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dados)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        // consulta usuario salvo no banco de testes

        Usuario usuario = usuarioRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow();

        // verifica se a senha nao foi armazenada em texto puro

        assertNotEquals(
                senha,
                usuario.getSenhaHash()
        );

        // confirma que o hash corresponde a senha cadastrada

        assertTrue(
                passwordEncoder.matches(
                        senha,
                        usuario.getSenhaHash()
                )
        );
    }
}
