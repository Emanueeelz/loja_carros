package br.org.edu.ifrn.carros.selenium.tests;

import br.org.edu.ifrn.carros.selenium.config.BaseTest;
import br.org.edu.ifrn.carros.selenium.pages.AuthPage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.Timestamp;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AdminTestDriveIT extends BaseTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    private Long usuarioId;
    private Long agendamentoId;
    private Long carroId;

    private String nomeCliente;
    private String nomeCarro;
    private String token;

    private LocalDateTime dataHora;

    @BeforeEach
    void preparar() {

        wait = new WebDriverWait(
                driver, Duration.ofSeconds(30)
        );

        nomeCliente = "Cliente Selenium " + UUID.randomUUID();
    }

    // teste 18 - listar e filtrar agendamentos

    @Test
    void deveListarEFiltrarAgendamentos() throws Exception {

        prepararAgendamento(false);

        entrarComoAdmin();

        assertEquals("Confirmado", obterStatus());

        assertTrue(obterCartao().getText().contains(nomeCarro));

        String dataFormatada = dataHora.format(
                DateTimeFormatter.ofPattern("dd/MM/yyyy")
        );

        assertTrue(obterCartao().getText().contains(dataFormatada));

        // filtrar por veiculo

        alterarFiltro(
                "filtro-carro-test-drive",
                carroId.toString()
        );

        assertTrue(obterCartao().isDisplayed());

        for (WebElement cartao : driver.findElements(
                By.cssSelector(
                        "#lista-test-drives-admin .card-agendamento"
                )
        )) {

            assertEquals(
                    nomeCarro,
                    cartao.findElement(By.tagName("h2")).getText()
            );
        }

        // filtrar por data

        alterarFiltro(
                "filtro-data-test-drive",
                dataHora.toLocalDate().toString()
        );

        assertTrue(obterCartao().isDisplayed());

        for (WebElement cartao : driver.findElements(
                By.cssSelector(
                        "#lista-test-drives-admin .card-agendamento"
                )
        )) {

            assertTrue(cartao.getText().contains(dataFormatada));
        }

        // pesquisar outra data

        alterarFiltro(
                "filtro-data-test-drive",
                dataHora.toLocalDate().plusDays(1).toString()
        );

        wait.until(
                ExpectedConditions.invisibilityOfElementLocated(
                        seletorCartao()
                )
        );

        // limpar filtros

        WebElement limpar = driver.findElement(
                By.cssSelector(
                        "#filtros-test-drives-admin button[type='reset']"
                )
        );

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript("arguments[0].click();", limpar);

        wait.until(d ->
                d.findElement(By.id("filtro-data-test-drive"))
                        .getDomProperty("value").isEmpty()

                && d.findElement(By.id("filtro-carro-test-drive"))
                        .getDomProperty("value").isEmpty()
        );

        assertTrue(obterCartao().isDisplayed());

        System.out.println(
                "[SELENIUM] Listagem e filtros validados."
        );
    }

    // teste 19 - cancelar agendamento como admin

    @Test
    void deveCancelarTestDriveComoAdmin() throws Exception {

        prepararAgendamento(false);

        entrarComoAdmin();

        assertEquals("Confirmado", obterStatus());

        confirmarAcao(
                "Cancelar agendamento",
                "Deseja cancelar este agendamento?"
        );

        aguardarMensagem(
                "Agendamento cancelado com sucesso!"
        );

        aguardarStatus("Cancelado");

        assertEquals(
                "CANCELADO",
                consultarAgendamento().get("status").asText()
        );

        assertTrue(obterCartao().findElements(
                By.xpath(
                        ".//button[normalize-space()='Cancelar agendamento']"
                )
        ).isEmpty());

        System.out.println(
                "[SELENIUM] Cancelamento administrativo validado."
        );
    }

    // teste 20 - marcar agendamento como realizado

    @Test
    void deveMarcarTestDriveComoRealizado() throws Exception {

        prepararAgendamento(true);

        entrarComoAdmin();

        assertEquals("Confirmado", obterStatus());

        confirmarAcao(
                "Marcar como realizado",
                "Confirmar que este test-drive foi realizado?"
        );

        aguardarMensagem(
                "Test-drive marcado como realizado!"
        );

        aguardarStatus("Realizado");

        assertEquals(
                "REALIZADO",
                consultarAgendamento().get("status").asText()
        );

        assertTrue(obterCartao().findElements(
                By.xpath(
                        ".//button[normalize-space()='Marcar como realizado']"
                )
        ).isEmpty());

        System.out.println(
                "[SELENIUM] Conclusao do test-drive validada."
        );
    }

    // autenticacao administrativa

    private void entrarComoAdmin() {

        String email = System.getenv("SELENIUM_ADMIN_EMAIL");
        String senha = System.getenv("SELENIUM_ADMIN_PASSWORD");

        assertNotNull(email, "Informe o e-mail do administrador.");
        assertNotNull(senha, "Informe a senha do administrador.");

        AuthPage auth = new AuthPage(driver, wait);

        driver.get(urlBase + "/login.html");

        auth.entrar(email, senha);
        auth.aguardarLogin();

        token = auth.obterToken();

        assertNotNull(token);

        driver.get(urlBase + "/admin.html");

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id("painel-admin")
                )
        );

        obterCartao();

        System.out.println(
                "[SELENIUM] Agendamento encontrado no painel."
        );
    }

    // localizar agendamento exclusivo do teste

    private By seletorCartao() {

        return By.xpath(
                "//div[@id='lista-test-drives-admin']//article"
                        + "[.//p[normalize-space()='Cliente: "
                        + nomeCliente + "']]"
        );
    }

    private WebElement obterCartao() {

        return wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        seletorCartao()
                )
        );
    }

    private String obterStatus() {

        return obterCartao()
                .findElement(By.cssSelector(".status-agendamento"))
                .getText();
    }

    private void aguardarStatus(String status) {

        wait.until(d -> status.equals(obterStatus()));
    }

    private void aguardarMensagem(String mensagem) {

        wait.until(
                ExpectedConditions.textToBePresentInElementLocated(
                        By.id("mensagem-test-drives-admin"),
                        mensagem
                )
        );
    }

    // alterar filtros da interface

    private void alterarFiltro(String id, String valor) {

        WebElement campo = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id(id)
                )
        );

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "arguments[0].value = arguments[1];" +
                "arguments[0].dispatchEvent(new Event('change', {bubbles: true}));",
                campo,
                valor
        );

        assertEquals(valor, campo.getDomProperty("value"));

        System.out.println(
                "[SELENIUM] Filtro aplicado: " + id + " = " + valor
        );
    }

    // confirmar acao administrativa

    private void confirmarAcao(String textoBotao, String mensagemEsperada) {

        WebElement botao = obterCartao().findElement(
                By.xpath(
                        ".//button[normalize-space()='"
                                + textoBotao + "']"
                )
        );

        assertTrue(botao.isDisplayed());
        assertTrue(botao.isEnabled());

        JavascriptExecutor js = (JavascriptExecutor) driver;

        String mensagem = (String) js.executeScript("""
                const botao = arguments[0];
                const esperada = arguments[1];
                const original = window.confirm;

                let mensagem = null;

                try {
                    window.confirm = texto => {
                        mensagem = texto;
                        return texto === esperada;
                    };

                    botao.click();

                    return mensagem;

                } finally {
                    window.confirm = original;
                }
                """, botao, mensagemEsperada);

        assertEquals(mensagemEsperada, mensagem);

        System.out.println(
                "[SELENIUM] Acao confirmada: " + textoBotao
        );
    }

    // consultar api

    private JsonNode consultar(String caminho, String autenticacao)
            throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + caminho))
                .timeout(Duration.ofSeconds(30))
                .GET();

        if (autenticacao != null) {

            builder.header(
                    "Authorization",
                    "Bearer " + autenticacao
            );
        }

        HttpResponse<String> resposta = http.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, resposta.statusCode());

        return mapper.readTree(resposta.body());
    }

    private JsonNode consultarAgendamento() throws Exception {

        return consultar(
                "/test-drives/" + agendamentoId,
                token
        );
    }

    // selecionar veiculo e horario

    private void prepararAgendamento(boolean passado)
            throws Exception {

        JsonNode carros = consultar("/carros", null);

        assertFalse(
                carros.isEmpty(),
                "Cadastre pelo menos um veiculo disponivel."
        );

        JsonNode carro = carros.get(0);

        carroId = carro.get("id").asLong();

        nomeCarro = carro.get("marca").asText()
                + " " + carro.get("modelo").asText();

        if (passado) {

            LocalDate data = LocalDate.now().minusDays(2);

            while (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
                data = data.minusDays(1);
            }

            dataHora = data.atTime(8, 0);

        } else {

            dataHora = buscarHorarioDisponivel();
        }

        criarDadosNoBanco();

        System.out.println(
                "[SELENIUM] Agendamento de teste criado: "
                        + agendamentoId
                        + " | " + dataHora
        );
    }

    private LocalDateTime buscarHorarioDisponivel()
            throws Exception {

        for (int i = 1; i <= 14; i++) {

            LocalDate data = LocalDate.now().plusDays(i);

            if (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            JsonNode horarios = consultar(
                    "/test-drives/disponibilidade?carroId="
                            + carroId + "&data=" + data,
                    null
            );

            if (!horarios.isEmpty()) {

                return data.atTime(
                        LocalTime.parse(horarios.get(0).asText())
                );
            }
        }

        throw new IllegalStateException(
                "Nenhum horario disponivel para o teste."
        );
    }

    // acesso ao mysql local

    private Connection conectar() throws Exception {

        String senha = System.getenv("SELENIUM_DB_PASSWORD");

        assertNotNull(
                senha,
                "Configure a senha do MySQL no PowerShell."
        );

        return DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/loja_carros",
                "root",
                senha
        );
    }

    // preparar dados exclusivos dos testes

    private void criarDadosNoBanco() throws Exception {

        String email = "selenium-admin-"
                + UUID.randomUUID() + "@exemplo.com";

        String senhaHash = new BCryptPasswordEncoder()
                .encode(UUID.randomUUID().toString());

        try (Connection conexao = conectar()) {

            String sqlUsuario = """
                    INSERT INTO usuario
                    (nome, email, senha_hash, perfil)
                    VALUES (?, ?, ?, 'CLIENTE')
                    """;

            try (PreparedStatement stmt = conexao.prepareStatement(
                    sqlUsuario,
                    Statement.RETURN_GENERATED_KEYS
            )) {

                stmt.setString(1, nomeCliente);
                stmt.setString(2, email);
                stmt.setString(3, senhaHash);

                assertEquals(1, stmt.executeUpdate());

                try (ResultSet resultado = stmt.getGeneratedKeys()) {

                    assertTrue(resultado.next());

                    usuarioId = resultado.getLong(1);
                }
            }

            String sqlAgendamento = """
                    INSERT INTO test_drive
                    (carro_id, usuario_id, data_hora, status)
                    VALUES (?, ?, ?, 'CONFIRMADO')
                    """;

            try (PreparedStatement stmt = conexao.prepareStatement(
                    sqlAgendamento,
                    Statement.RETURN_GENERATED_KEYS
            )) {

                stmt.setLong(1, carroId);
                stmt.setLong(2, usuarioId);
                stmt.setTimestamp(3, Timestamp.valueOf(dataHora));

                assertEquals(1, stmt.executeUpdate());

                try (ResultSet resultado = stmt.getGeneratedKeys()) {

                    assertTrue(resultado.next());

                    agendamentoId = resultado.getLong(1);
                }
            }
        }
    }

    // remover somente os dados criados pelo teste

    @AfterEach
    void limparDados() throws Exception {

        if (usuarioId == null) {
            return;
        }

        try (Connection conexao = conectar()) {

            if (agendamentoId != null) {

                try (PreparedStatement stmt = conexao.prepareStatement(
                        "DELETE FROM test_drive WHERE id = ? AND usuario_id = ?"
                )) {

                    stmt.setLong(1, agendamentoId);
                    stmt.setLong(2, usuarioId);

                    stmt.executeUpdate();
                }
            }

            try (PreparedStatement stmt = conexao.prepareStatement(
                    "DELETE FROM usuario WHERE id = ? AND nome = ?"
            )) {

                stmt.setLong(1, usuarioId);
                stmt.setString(2, nomeCliente);

                stmt.executeUpdate();
            }
        }

        System.out.println(
                "[SELENIUM] Dados temporarios removidos."
        );
    }
}