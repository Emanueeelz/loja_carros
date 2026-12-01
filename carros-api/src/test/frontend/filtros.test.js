// @vitest-environment jsdom

import { expect, test, vi } from "vitest";
import { carregarPagina, executarScript, respostaJson } from "./suporte.js";

test("envia os filtros e apresenta somente os veiculos encontrados", async () => {
    carregarPagina("index.html");

    const buscar = vi.fn()
        .mockResolvedValueOnce(respostaJson([]))
        .mockResolvedValueOnce(respostaJson([{
            id: 4,
            marca: "Honda",
            modelo: "Civic",
            anoModelo: 2023,
            quilometragem: 15000,
            preco: 105000,
            fotoPrincipal: null
        }]));

    vi.stubGlobal("fetch", buscar);
    executarScript("catalogo.js");

    await vi.waitFor(() => {
        expect(document.querySelector(".mensagem-catalogo")?.textContent)
            .toContain("Nenhum veículo disponível");
    });

    document.getElementById("marca").value = "Honda";
    document.getElementById("modelo").value = "Civic";
    document.getElementById("precoMax").value = "120000";

    document.getElementById("filtros").dispatchEvent(
        new Event("submit", { bubbles: true, cancelable: true })
    );

    await vi.waitFor(() => {
        expect(document.querySelectorAll(".card-carro")).toHaveLength(1);
    });

    expect(buscar).toHaveBeenNthCalledWith(
        2,
        "/carros?marca=Honda&modelo=Civic&precoMax=120000"
    );

    expect(document.querySelector(".card-carro h3").textContent)
        .toBe("Honda Civic");
});
