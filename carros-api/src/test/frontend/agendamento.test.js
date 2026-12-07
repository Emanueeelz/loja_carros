// @vitest-environment jsdom

import { expect, test, vi } from "vitest";
import { carregarPagina, executarScript, respostaJson } from "./suporte.js";

test("atualiza horarios quando uma reserva recebe conflito 409", async () => {
    carregarPagina("detalhes.html");
    window.history.replaceState({}, "", "/detalhes.html?id=4");

    sessionStorage.clear();
    executarScript("auth.js");

    sessionStorage.setItem("garagem_token", "token-cliente");
    vi.stubGlobal("obterDadosToken", () => ({ perfil: "CLIENTE" }));

    const el = id => document.getElementById(id);
    const modal = el("modal-test-drive");

    modal.showModal = vi.fn(() => modal.setAttribute("open", ""));

    let consultas = 0;

    const buscar = vi.fn(async (url, opcoes = {}) => {
        if (url === "/carros/4") {
            return respostaJson({
                id: 4,
                marca: "Honda",
                modelo: "Civic",
                anoFabricacao: 2022,
                anoModelo: 2023,
                quilometragem: 15000,
                preco: 105000,
                quantidadeFotos: 0
            });
        }

        if (url.startsWith("/test-drives/disponibilidade?")) {
            consultas++;

            return respostaJson(
                consultas === 1 ? ["14:00", "14:30"] : ["14:30"]
            );
        }

        if (url === "/test-drives" && opcoes.method === "POST") {
            return { ok: false, status: 409 };
        }

        throw new Error(`Requisicao inesperada: ${url}`);
    });

    vi.stubGlobal("fetch", buscar);
    executarScript("detalhes.js");

    await vi.waitFor(() => {
        expect(el("secao-agendamento").hidden).toBe(false);
    });

    el("abrir-test-drive").click();
    expect(modal.open).toBe(true);

    const dia = "2099-05-04";
    const campoData = el("data-test-drive");

    campoData.value = dia;
    campoData.dispatchEvent(new Event("change", { bubbles: true }));

    expect(el("horarios-test-drive").querySelector(".velocimetro"))
        .not.toBeNull();

    await vi.waitFor(() => {
        expect(document.querySelectorAll(".horario-botao")).toHaveLength(2);
    });

    expect(el("horarios-test-drive").querySelector(".velocimetro")).toBeNull();

    const botao14 = [...document.querySelectorAll(".horario-botao")]
        .find(botao => botao.textContent === "14:00");

    botao14.click();

    el("form-test-drive").dispatchEvent(
        new Event("submit", { bubbles: true, cancelable: true })
    );

    expect(el("confirmar-test-drive").disabled).toBe(true);
    expect(el("confirmar-test-drive").querySelector(".velocimetro"))
        .not.toBeNull();

    await vi.waitFor(() => {
        expect(el("mensagem-test-drive").textContent).toContain("Escolha outro");
    });

    const envio = buscar.mock.calls.find(
        ([url, opcoes]) =>
            url === "/test-drives" && opcoes?.method === "POST"
    );

    expect(JSON.parse(envio[1].body)).toEqual({
        carroId: 4,
        dataHora: `${dia}T14:00:00`
    });

    expect([...document.querySelectorAll(".horario-botao")]
        .map(botao => botao.textContent)).toEqual(["14:30"]);

    expect(el("confirmar-test-drive").disabled).toBe(true);
    expect(el("confirmar-test-drive").querySelector(".velocimetro")).toBeNull();
    expect(consultas).toBe(2);
});
