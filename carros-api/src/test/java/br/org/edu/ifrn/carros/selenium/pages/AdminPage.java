
package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

public class AdminPage {

    private final WebDriver driver;
    private final WebDriverWait wait;
    private final JavascriptExecutor js;

    private final By painel = By.id("painel-admin");
    private final By modal = By.id("modal-carro");
    private final By salvar = By.id("salvar-carro");
    private final By mensagem = By.id("mensagem-admin");
    private final By confirmacao = By.id("modal-confirmacao-admin");

    public AdminPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
        this.js = (JavascriptExecutor) driver;
    }

    // Navegação

    public void abrirPainel() {
        clicar(By.id("link-admin"));
        aguardarVisivel(painel);
        aguardarVisivel(By.cssSelector(".admin-veiculo"));

        wait.until(ExpectedConditions.elementToBeClickable(
                By.id("novo-carro")
        ));

        desativarRolagemAnimada();

        System.out.println("[SELENIUM] Painel administrativo carregado.");
    }

    public boolean painelVisivel() {
        return driver.findElement(painel).isDisplayed();
    }

    public int quantidadeVeiculos() {
        return driver.findElements(By.cssSelector(".admin-veiculo")).size();
    }

    public void abrirVeiculos() {
        abrirComClique(
                By.id("aba-veiculos"),
                By.id("secao-veiculos-admin")
        );

        wait.until(ExpectedConditions.invisibilityOfElementLocated(
                By.id("secao-test-drives-admin")
        ));
    }

    public void abrirTestDrives() {
        abrirComClique(
                By.id("aba-test-drives"),
                By.id("secao-test-drives-admin")
        );

        wait.until(ExpectedConditions.invisibilityOfElementLocated(
                By.id("secao-veiculos-admin")
        ));
    }

    // Cadastro e edição

    public void abrirCadastro() {
        abrirComClique(By.id("novo-carro"), modal);
        desativarRolagemAnimada();

        wait.until(ExpectedConditions.elementToBeClickable(salvar));

        System.out.println("[SELENIUM] Formulario de cadastro aberto.");
    }

    public void abrirEdicao(String modelo) {
        abrirComClique(
                By.xpath(seletorVeiculo(modelo)
                        + "//button[normalize-space()='Ver / Editar']"),
                modal
        );

        desativarRolagemAnimada();

        wait.until(ExpectedConditions.elementToBeClickable(salvar));

        System.out.println("[SELENIUM] Formulario de edicao aberto.");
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

    public void preencher(String nome, String valor) {
        WebElement campo = wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.cssSelector("#form-carro [name='" + nome + "']")
                )
        );

        js.executeScript("""
                arguments[0].value = arguments[1];
                arguments[0].dispatchEvent(new Event('input', {bubbles: true}));
                arguments[0].dispatchEvent(new Event('change', {bubbles: true}));
                """, campo, valor);

        String atual = campo.getDomProperty("value");

        if (!valor.equals(atual)) {
            throw new IllegalStateException(
                    "Falha ao preencher " + nome
                            + ". Esperado: " + valor
                            + ". Recebido: " + atual
            );
        }
    }

    public void adicionarFotos(List<Path> fotos, int quantidadeEsperada) {
        String arquivos = fotos.stream()
                .map(Path::toAbsolutePath)
                .map(Path::toString)
                .collect(Collectors.joining("\n"));

        WebElement campo = driver.findElement(
                By.cssSelector("#form-carro input[name='fotos']")
        );

        campo.sendKeys(arquivos);

        wait.until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector(".admin-miniatura"), quantidadeEsperada
        ));

        System.out.println("[SELENIUM] Fotografias adicionadas: "
                + quantidadeEsperada);
    }

    private void enviarFormulario() {
        wait.until(ExpectedConditions.elementToBeClickable(salvar));

        String invalidos = (String) js.executeScript("""
                return Array.from(document.querySelectorAll('#form-carro :invalid'))
                    .map(campo => campo.name).join(', ');
                """);

        if (invalidos != null && !invalidos.isBlank()) {
            throw new IllegalStateException("Campos invalidos: " + invalidos);
        }

        Boolean enviado = (Boolean) js.executeScript("""
                const form = document.getElementById('form-carro');
                const botao = document.getElementById('salvar-carro');

                let disparado = false;
                const verificar = () => disparado = true;

                form.addEventListener('submit', verificar, {
                    capture: true, once: true
                });

                form.requestSubmit(botao);
                form.removeEventListener('submit', verificar, true);

                return disparado;
                """);

        if (!Boolean.TRUE.equals(enviado)) {
            throw new IllegalStateException("O evento submit nao foi disparado.");
        }

        System.out.println("[SELENIUM] Formulario enviado.");
    }

    public void salvarCadastro() {
        enviarFormulario();
        aguardarFechamentoFormulario();
        aguardarMensagem("Veículo cadastrado com sucesso!");

        System.out.println("[SELENIUM] Veiculo cadastrado.");
    }

    public void salvarEdicao() {
        enviarFormulario();
        aguardarFechamentoFormulario();
        aguardarMensagem("Veículo atualizado com sucesso!");

        System.out.println("[SELENIUM] Veiculo atualizado.");
    }

    public String obterDadosVeiculo(String modelo) {
        return aguardarVisivel(By.xpath(seletorVeiculo(modelo))).getText();
    }

    // Confirmações administrativas

    public void confirmarAcao(String titulo, String descricao, String alvo) {
        aguardarVisivel(confirmacao);

        verificarTexto("titulo-confirmacao-admin", titulo);
        verificarTexto("texto-confirmacao-admin", descricao);
        verificarTexto("alvo-confirmacao-admin", alvo);

        clicar(By.id("confirmar-acao-admin"));

        wait.until(d -> {
            if (!d.findElement(confirmacao).isDisplayed()) return true;

            String erro = d.findElement(
                    By.id("erro-confirmacao-admin")
            ).getText();

            if (!erro.isBlank()) {
                throw new IllegalStateException("Erro na confirmacao: " + erro);
            }

            return false;
        });
    }

    public void desativar(String modelo) {
        abrirComClique(
                By.xpath(seletorVeiculo(modelo)
                        + "//button[normalize-space()='Desativar']"),
                confirmacao
        );

        confirmarAcao(
                "Desativar veículo?",
                "O veículo deixará de aparecer no catálogo.",
                "Selenium " + modelo
        );

        aguardarMensagem("Veículo desativado com sucesso!");

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.xpath(seletorVeiculo(modelo)), "INATIVO"
        ));

        System.out.println("[SELENIUM] Veiculo desativado.");
    }

    // Funções auxiliares

    private void verificarTexto(String id, String esperado) {
        String atual = aguardarVisivel(By.id(id)).getText();

        if (!esperado.equals(atual)) {
            throw new IllegalStateException(
                    "Texto inesperado em " + id
                            + ". Esperado: " + esperado
                            + ". Recebido: " + atual
            );
        }
    }

    private void aguardarFechamentoFormulario() {
        try {
            wait.until(d -> {
                if (!d.findElement(modal).isDisplayed()) return true;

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
            throw new IllegalStateException(
                    "Tempo limite ao salvar veiculo. Mensagem: "
                            + driver.findElement(By.id("mensagem-form")).getText(),
                    e
            );
        }
    }

    private String seletorVeiculo(String modelo) {
        return "//article[@aria-label='Editar Selenium " + modelo + "']";
    }

    private void aguardarMensagem(String texto) {
        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                mensagem, texto
        ));
    }

    private WebElement aguardarVisivel(By seletor) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(seletor));
    }

    private void desativarRolagemAnimada() {
        js.executeScript("""
                document.documentElement.style.scrollBehavior = 'auto';
                document.getElementById('modal-carro').style.scrollBehavior = 'auto';
                """);
    }

    private void abrirComClique(By botao, By destino) {
        clicar(botao);
        aguardarVisivel(destino);

        System.out.println("[SELENIUM] Interface aberta: " + destino);
    }

    public void clicar(By seletor) {
        WebElement elemento = wait.until(
                ExpectedConditions.elementToBeClickable(seletor)
        );

        js.executeScript("""
                arguments[0].scrollIntoView({
                    behavior: 'instant',
                    block: 'center'
                });

                arguments[0].click();
                """, elemento);
    }
}
