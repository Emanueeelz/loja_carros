package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

public class AdminPage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    private final By painel = By.id("painel-admin");
    private final By modal = By.id("modal-carro");
    private final By salvar = By.id("salvar-carro");
    private final By mensagem = By.id("mensagem-admin");

    public AdminPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    // acessar painel

    public void abrirPainel() {

        clicar(By.id("link-admin"));

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(painel)
        );

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".admin-veiculo")
        ));

        desativarRolagemAnimada();

        System.out.println("[SELENIUM] Painel administrativo carregado.");
    }

    public boolean painelVisivel() {
        return driver.findElement(painel).isDisplayed();
    }

    public int quantidadeVeiculos() {

        return driver.findElements(
                By.cssSelector(".admin-veiculo")
        ).size();
    }

    // cadastro de veiculo

    public void abrirCadastro() {

        clicar(By.id("novo-carro"));

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(modal)
        );

        desativarRolagemAnimada();

        System.out.println("[SELENIUM] Formulario de cadastro aberto.");
    }

    public void preencherVeiculo(String modelo) {

        preencher("marca", "Selenium");
        preencher("modelo", modelo);
        preencher("anoFabricacao", "2022");
        preencher("anoModelo", "2023");
        preencher("cor", "Preto");
        preencher("quilometragem", "25000");
        preencher("combustivel", "Flex");
        preencher("transmissao", "Manual");
        preencher("preco", "65000");
        preencher("descricao", "Veiculo criado para testes Selenium.");
        preencher("situacao", "DISPONIVEL");
    }

    // preencher campos

    public void preencher(String nome, String valor) {

        By seletor = By.cssSelector(
                "#form-carro [name='" + nome + "']"
        );

        WebElement campo = wait.until(
                ExpectedConditions.visibilityOfElementLocated(seletor)
        );

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "arguments[0].value = arguments[1];" +
                "arguments[0].dispatchEvent(new Event('input', {bubbles: true}));" +
                "arguments[0].dispatchEvent(new Event('change', {bubbles: true}));",
                campo,
                valor
        );

        String valorAtual = campo.getDomProperty("value");

        if (!valor.equals(valorAtual)) {

            throw new IllegalStateException(
                    "Falha ao preencher " + nome
                            + ". Esperado: " + valor
                            + ". Recebido: " + valorAtual
            );
        }

        System.out.println("[SELENIUM] " + nome + ": " + valorAtual);
    }

    // fotografias

    public void adicionarFotos(List<Path> fotos, int quantidadeEsperada) {

        String arquivos = fotos.stream()
                .map(Path::toAbsolutePath)
                .map(Path::toString)
                .collect(Collectors.joining("\n"));

        WebElement campoFotos = driver.findElement(
                By.cssSelector("#form-carro input[name='fotos']")
        );

        campoFotos.sendKeys(arquivos);

        wait.until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector(".admin-miniatura"),
                quantidadeEsperada
        ));

        System.out.println(
                "[SELENIUM] Fotografias adicionadas: "
                        + quantidadeEsperada
        );
    }

    // validar formulario

    private void validarFormulario() {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        Object invalidos = js.executeScript(
                "return Array.from(document.querySelectorAll('#form-carro :invalid'))"
                        + ".map(campo => campo.name).join(', ');"
        );

        if (invalidos != null && !invalidos.toString().isBlank()) {

            throw new IllegalStateException(
                    "Campos invalidos: " + invalidos
            );
        }

        System.out.println("[SELENIUM] Formulario valido.");
    }

    // enviar formulario

    private void enviarFormulario() {

        validarFormulario();

        wait.until(
                ExpectedConditions.elementToBeClickable(salvar)
        );

        JavascriptExecutor js = (JavascriptExecutor) driver;

        Boolean enviado = (Boolean) js.executeScript("""
                const form = document.getElementById('form-carro');
                const botao = document.getElementById('salvar-carro');

                let disparado = false;

                const verificar = () => {
                    disparado = true;
                };

                form.addEventListener('submit', verificar, {
                    capture: true,
                    once: true
                });

                form.requestSubmit(botao);

                form.removeEventListener('submit', verificar, true);

                return disparado;
                """);

        if (!Boolean.TRUE.equals(enviado)) {

            throw new IllegalStateException(
                    "O evento submit nao foi disparado."
            );
        }

        System.out.println("[SELENIUM] Evento submit disparado.");
        System.out.println("[SELENIUM] Aguardando resposta da aplicacao...");
    }

    // salvar cadastro

    public void salvarCadastro() {

        System.out.println("[SELENIUM] Salvando veiculo...");

        enviarFormulario();

        aguardarFechamentoFormulario();

        aguardarMensagem("Veículo cadastrado com sucesso!");

        System.out.println("[SELENIUM] Veiculo cadastrado.");
    }

    // editar veiculo

    public void abrirEdicao(String modelo) {

        clicarViaJavascript(By.xpath(
                seletorVeiculo(modelo)
                        + "//button[normalize-space()='Ver / Editar']"
        ), false);

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(modal)
        );

        desativarRolagemAnimada();

        wait.until(
                ExpectedConditions.elementToBeClickable(salvar)
        );

        System.out.println("[SELENIUM] Formulario de edicao aberto.");
    }

    public void salvarEdicao() {

        System.out.println("[SELENIUM] Salvando alteracoes...");

        enviarFormulario();

        aguardarFechamentoFormulario();

        aguardarMensagem("Veículo atualizado com sucesso!");

        System.out.println("[SELENIUM] Veiculo atualizado.");
    }

    public String obterDadosVeiculo(String modelo) {

        return wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.xpath(seletorVeiculo(modelo))
                )
        ).getText();
    }

    // desativar veiculo

    public void desativar(String modelo) {

        System.out.println("[SELENIUM] Desativando veiculo: " + modelo);

        By seletor = By.xpath(
                seletorVeiculo(modelo)
                        + "//button[normalize-space()='Desativar']"
        );

        WebElement botao = wait.until(
                ExpectedConditions.elementToBeClickable(seletor)
        );

        centralizar(botao);

        JavascriptExecutor js = (JavascriptExecutor) driver;

        String confirmacao = (String) js.executeScript("""
                const botao = arguments[0];
                const confirmOriginal = window.confirm;

                let mensagem = null;

                try {
                    window.confirm = function(texto) {
                        mensagem = texto;
                        return texto === arguments[0];
                    };

                    window.confirm = function(texto) {
                        mensagem = texto;
                        return texto === "Deseja desativar Selenium " + argumentsModelo + "?";
                    };

                    botao.click();

                    return mensagem;

                } finally {
                    window.confirm = confirmOriginal;
                }
                """.replace(
                    "const botao = arguments[0];",
                    "const botao = arguments[0]; const argumentsModelo = arguments[1];"
                ), botao, modelo);

        String esperada = "Deseja desativar Selenium " + modelo + "?";

        if (!esperada.equals(confirmacao)) {
            throw new IllegalStateException(
                    "Confirmacao inesperada: " + confirmacao
            );
        }

        System.out.println("[SELENIUM] Desativacao confirmada.");

        aguardarMensagem("Veículo desativado com sucesso!");

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.xpath(seletorVeiculo(modelo)),
                "INATIVO"
        ));

        System.out.println("[SELENIUM] Veiculo desativado.");
    }

    // aguardar resposta do formulario

    private void aguardarFechamentoFormulario() {

        try {

            wait.until(d -> {

                if (!d.findElement(modal).isDisplayed()) {
                    return true;
                }

                String erro = d.findElement(
                        By.id("mensagem-form")
                ).getText();

                if (!erro.isBlank()) {

                    throw new IllegalStateException(
                            "Erro ao salvar veiculo: " + erro
                    );
                }

                return false;
            });

        } catch (TimeoutException e) {

            boolean botaoHabilitado =
                    driver.findElement(salvar).isEnabled();

            String mensagemFormulario = driver.findElement(
                    By.id("mensagem-form")
            ).getText();

            throw new IllegalStateException(
                    "Tempo limite ao salvar veiculo."
                            + " Botao habilitado: " + botaoHabilitado
                            + ". Mensagem: " + mensagemFormulario,
                    e
            );
        }
    }

    // localizar veiculo

    private String seletorVeiculo(String modelo) {

        return "//article[@aria-label='Editar Selenium "
                + modelo + "']";
    }

    private void aguardarMensagem(String texto) {

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                mensagem, texto
        ));
    }

    // desativar rolagem animada

    private void desativarRolagemAnimada() {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "document.documentElement.style.scrollBehavior = 'auto';" +
                "document.getElementById('modal-carro').style.scrollBehavior = 'auto';"
        );
    }

    // clicar via javascript

    private void clicarViaJavascript(By seletor, boolean confirmacao) {

        WebElement elemento = wait.until(
                ExpectedConditions.elementToBeClickable(seletor)
        );

        centralizar(elemento);

        JavascriptExecutor js = (JavascriptExecutor) driver;

        if (confirmacao) {

            js.executeScript("""
                    const botao = arguments[0];

                    setTimeout(() => botao.click(), 100);
                    """, elemento);

        } else {

            js.executeScript(
                    "arguments[0].click();",
                    elemento
            );
        }

        System.out.println("[SELENIUM] Clique enviado: " + seletor);
    }

    // centralizar elemento

    private void centralizar(WebElement elemento) {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "arguments[0].scrollIntoView({behavior: 'instant', block: 'center'});",
                elemento
        );
    }

    // clicar elemento

    private void clicar(By seletor) {

        wait.until(d -> {

            try {

                WebElement elemento = d.findElement(seletor);

                if (!elemento.isDisplayed() || !elemento.isEnabled()) {
                    return false;
                }

                centralizar(elemento);

                elemento.click();

                return true;

            } catch (ElementClickInterceptedException |
                     StaleElementReferenceException e) {

                return false;
            }
        });
    }
}