package br.org.edu.ifrn.carros.selenium.tests;

import br.org.edu.ifrn.carros.selenium.config.BaseTest;
import br.org.edu.ifrn.carros.selenium.pages.AuthPage;
import br.org.edu.ifrn.carros.selenium.pages.CatalogoPage;
import br.org.edu.ifrn.carros.selenium.pages.DetalhesPage;
import br.org.edu.ifrn.carros.selenium.pages.TestDrivePage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.UUID;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioIT extends BaseTest {

    private final String senha = "Selenium123!";

    @BeforeEach
    void preparar() {
        wait = new WebDriverWait(driver, Duration.ofSeconds(30));
    }

    @Test
    void deveCadastrarUsuario() {

        AuthPage pagina = new AuthPage(driver, wait);

        driver.get(urlBase + "/cadastro.html");

        pagina.cadastrar("Cliente Selenium", gerarEmail(), senha);

        wait.until(ExpectedConditions.urlContains(
                "/login.html?cadastrado=1"
        ));

        pagina.aguardarMensagem("Conta criada com sucesso!");

        assertNull(pagina.obterToken());
    }

    @Test
    void deveRecusarLoginInvalido() {

        AuthPage pagina = new AuthPage(driver, wait);

        driver.get(urlBase + "/login.html");

        pagina.entrar(gerarEmail(), "senha-incorreta");

        pagina.aguardarMensagem("E-mail ou senha inválidos.");

        assertTrue(driver.getCurrentUrl().endsWith("/login.html"));
        assertNull(pagina.obterToken());
    }

    @Test
    void deveEntrarESairDaConta() {

        AuthPage pagina = cadastrarEEntrar();

        assertNotNull(pagina.obterToken());

        assertTrue(driver.findElement(
                By.id("link-agendamentos")
        ).isDisplayed());

        assertFalse(driver.findElement(
                By.id("link-entrar")
        ).isDisplayed());

        pagina.sair();

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("link-entrar")
        ));

        assertNull(pagina.obterToken());

        assertFalse(driver.findElement(
                By.id("botao-sair")
        ).isDisplayed());
    }

    @Test
    void deveAgendarECancelarTestDrive() {

        cadastrarEEntrar();

        CatalogoPage catalogo = new CatalogoPage(driver, wait);

        catalogo.abrir(urlBase);
        catalogo.aguardarCarregamento();

        assertTrue(catalogo.quantidadeCarros() > 0);

        catalogo.abrirPrimeiroCarro();

        DetalhesPage detalhes = new DetalhesPage(driver, wait);
        detalhes.aguardarCarregamento();

        TestDrivePage testDrive = new TestDrivePage(driver, wait);

        testDrive.abrirAgendamento();
        testDrive.escolherHorarioDisponivel();
        testDrive.confirmarAgendamento();

        driver.get(urlBase + "/agendamentos.html");

        assertEquals("Confirmado", testDrive.obterStatus());

        testDrive.cancelarAgendamento();

        assertEquals("Cancelado", testDrive.obterStatus());

        assertTrue(driver.findElements(
                By.cssSelector(".botao-cancelar-agendamento")
        ).isEmpty());
    }

    @Test
    void deveBloquearAcessoAdministrativoParaCliente() throws Exception {

        AuthPage pagina = cadastrarEEntrar();

        assertFalse(driver.findElement(
                By.id("link-admin")
        ).isDisplayed());

        String token = pagina.obterToken();

        assertNotNull(token);

        driver.get(urlBase + "/admin.html");

        String aviso = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id("aviso-acesso")
                )
        ).getText();

        assertTrue(aviso.contains("Acesso restrito"));

        assertFalse(driver.findElement(
                By.id("painel-admin")
        ).isDisplayed());

        // verificar bloqueio na api

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + "/adm/carros"))
                .header("Authorization", "Bearer " + token)
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        HttpResponse<String> resposta = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(403, resposta.statusCode());
    }

    // criar cliente exclusivo para cada teste

    private AuthPage cadastrarEEntrar() {

        String email = gerarEmail();

        AuthPage pagina = new AuthPage(driver, wait);

        driver.get(urlBase + "/cadastro.html");

        pagina.cadastrar("Cliente Selenium", email, senha);

        wait.until(ExpectedConditions.urlContains(
                "/login.html?cadastrado=1"
        ));

        pagina.entrar(email, senha);
        pagina.aguardarLogin();

        assertNotNull(pagina.obterToken());

        return pagina;
    }

    private String gerarEmail() {
        return "selenium-" + UUID.randomUUID() + "@exemplo.com";
    }
}