// @vitest-environment jsdom

import { expect, test, vi } from "vitest";
import { carregarPagina, executarScript, respostaJson } from "./suporte.js";

test("cancela agendamento e atualiza o status exibido", async () => {
    carregarPagina("agendamentos.html");

    sessionStorage.clear();
    executarScript("auth.js");

    sessionStorage.setItem("garagem_token", "token-cliente");
    vi.stubGlobal("obterDadosToken", token =>
        token ? { perfil: "CLIENTE" } : null
    );

    const el = id => document.getElementById(id);
    const modal = el("modal-cancelamento");

    modal.showModal = vi.fn(() => modal.setAttribute("open", ""));
    modal.close = vi.fn(() => modal.removeAttribute("open"));

    let cancelado = false;

    const buscar = vi.fn(async (url, opcoes = {}) => {
        if (url === "/test-drives/me") {
            return respostaJson([{
                id: 12,
                carroId: 4,
                usuarioId: 2,
                dataHora: "2099-05-04T14:00:00",
                status: cancelado ? "CANCELADO" : "CONFIRMADO"
            }]);
        }

        if (url === "/carros/4") {
            return respostaJson({
                marca: "Honda",
                modelo: "Civic"
            });
        }

        if (url === "/test-drives/12/cancelar" && opcoes.method === "PATCH") {
            cancelado = true;
            return { ok: true, status: 204 };
        }

        throw new Error(`Requisicao inesperada: ${url}`);
    });

    vi.stubGlobal("fetch", buscar);
    executarScript("agendamentos.js");

    expect(el("mensagem-agendamentos").querySelector(".velocimetro"))
        .not.toBeNull();

    await vi.waitFor(() => {
        expect(document.querySelector(".botao-cancelar-agendamento"))
            .not.toBeNull();
    });

    document.querySelector(".botao-cancelar-agendamento").click();

    expect(modal.open).toBe(true);
    expect(el("cancelamento-confirmacao").hidden).toBe(false);
    expect(el("cancelar-veiculo").textContent).toBe("Honda Civic");
    expect(cancelado).toBe(false);

    el("confirmar-cancelamento").click();

    expect(el("cancelamento-carregando").hidden).toBe(false);
    expect(el("cancelamento-carregando").querySelector(".velocimetro"))
        .not.toBeNull();

    await vi.waitFor(() => {
        expect(document.querySelector(".status-agendamento")?.textContent)
            .toBe("Cancelado");

        expect(el("cancelamento-sucesso").hidden).toBe(false);
    });

    expect(buscar).toHaveBeenCalledWith(
        "/test-drives/12/cancelar",
        expect.objectContaining({
            method: "PATCH",
            headers: { Authorization: "Bearer token-cliente" }
        })
    );

    expect(document.querySelector(".botao-cancelar-agendamento")).toBeNull();
    expect(el("cancelamento-carregando").hidden).toBe(true);
    expect(el("total-cancelados").textContent).toBe("1");
    expect(el("total-confirmados").textContent).toBe("0");

    expect(el("mensagem-agendamentos").textContent)
        .toContain("Agendamento cancelado com sucesso");

    el("concluir-cancelamento").click();
    expect(modal.open).toBe(false);
});
