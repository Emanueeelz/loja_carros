package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.LocalDate;
import java.time.DayOfWeek;

public class TestDrivePage {

    private final WebDriver driver;
    private final WebDriverWait wait;
    private final By horarios = By.cssSelector(".horario-botao");

    public TestDrivePage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    public void abrirAgendamento() {
        clicar(By.id("abrir-test-drive"));

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("modal-test-drive")
        ));
    }

    public void escolherHorarioDisponivel() {
        LocalDate data = LocalDate.now().plusDays(1);

        for (int i = 0; i < 10; i++, data = data.plusDays(1)) {
            if (data.getDayOfWeek() == DayOfWeek.SUNDAY) continue;

            selecionarData(data);

            wait.until(d -> {
                WebElement area = d.findElement(By.id("horarios-test-drive"));

                return !"true".equals(area.getDomAttribute("aria-busy"))
                        && (!d.findElements(horarios).isEmpty()
                        || area.getText().contains("Não há horários disponíveis"));
            });

            if (!driver.findElements(horarios).isEmpty()) {
                clicar(horarios);
                return;
            }
        }

        throw new IllegalStateException("Nenhum horário disponível.");
    }

    private void selecionarData(LocalDate data) {
        By dia = By.cssSelector("#td-dias button[data-data='" + data + "']");

        if (driver.findElements(dia).isEmpty()) {
            clicar(By.id("td-mes-proximo"));
        }

        clicar(dia);

        wait.until(d -> data.toString().equals(
                d.findElement(By.id("data-test-drive")).getDomProperty("value")
        ));
    }

    public void confirmarAgendamento() {
        clicar(By.id("confirmar-test-drive"));

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.id("mensagem-test-drive"),
                "Test-drive agendado com sucesso"
        ));

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("td-sucesso")
        ));
    }

    public String obterStatus() {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".status-agendamento")
        )).getText();
    }

    public void cancelarAgendamento() {
        clicar(By.cssSelector(".botao-cancelar-agendamento"));

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("modal-cancelamento")
        ));

        clicar(By.id("confirmar-cancelamento"));

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("cancelamento-sucesso")
        ));

        clicar(By.id("concluir-cancelamento"));

        wait.until(ExpectedConditions.invisibilityOfElementLocated(
                By.id("modal-cancelamento")
        ));

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.id("mensagem-agendamentos"),
                "Agendamento cancelado com sucesso!"
        ));

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.cssSelector(".status-agendamento"),
                "Cancelado"
        ));
    }

    private void clicar(By seletor) {
        wait.until(d -> {
            try {
                WebElement elemento = d.findElement(seletor);

                if (!elemento.isDisplayed() || !elemento.isEnabled()) {
                    return false;
                }

                ((JavascriptExecutor) d).executeScript(
                        "arguments[0].scrollIntoView({behavior:'instant', block:'center'});",
                        elemento
                );

                elemento.click();
                return true;

            } catch (ElementClickInterceptedException
                     | StaleElementReferenceException e) {
                return false;
            }
        });
    }
}
