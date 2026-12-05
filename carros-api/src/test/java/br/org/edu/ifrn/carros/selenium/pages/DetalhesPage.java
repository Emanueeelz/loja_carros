package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class DetalhesPage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    private final By conteudo = By.id("conteudo-detalhes");
    private final By nome = By.id("carro-nome");
    private final By preco = By.id("carro-preco");
    private final By anoModelo = By.id("carro-ano-modelo");
    private final By quilometragem = By.id("carro-quilometragem");
    private final By descricao = By.id("carro-descricao");
    private final By agendar = By.id("abrir-test-drive");

    public DetalhesPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    public void aguardarCarregamento() {
        wait.until(
                ExpectedConditions.visibilityOfElementLocated(conteudo)
        );
    }

    public String obterNome() {
        return driver.findElement(nome).getText();
    }

    public String obterPreco() {
        return driver.findElement(preco).getText();
    }

    public String obterAnoModelo() {
        return driver.findElement(anoModelo).getText();
    }

    public String obterQuilometragem() {
        return driver.findElement(quilometragem).getText();
    }

    public String obterDescricao() {
        return driver.findElement(descricao).getText();
    }

    public boolean botaoAgendarVisivel() {
        return driver.findElement(agendar).isDisplayed();
    }
}
