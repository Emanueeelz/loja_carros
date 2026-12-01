function obterDataLocal() {
    const hoje = new Date();

    const ano = hoje.getFullYear();
    const mes = String(hoje.getMonth() + 1).padStart(2, "0");
    const dia = String(hoje.getDate()).padStart(2, "0");

    return `${ano}-${mes}-${dia}`;
}

// configurar agendamento

function configurarTestDrive(carro) {
    const secao = document.getElementById("secao-agendamento");
    const abrir = document.getElementById("abrir-test-drive");
    const fechar = document.getElementById("fechar-test-drive");
    const modal = document.getElementById("modal-test-drive");
    const resumo = document.getElementById("resumo-veiculo-test-drive");

    const form = document.getElementById("form-test-drive");
    const data = document.getElementById("data-test-drive");
    const horarios = document.getElementById("horarios-test-drive");
    const horarioSelecionado = document.getElementById("horario-test-drive");
    const mensagem = document.getElementById("mensagem-test-drive");
    const confirmar = document.getElementById("confirmar-test-drive");

    let consultaAtual = 0;
    let agendamentoConcluido = false;

    // mensagens

    function mostrarMensagem(texto, tipo = "") {
        mensagem.textContent = texto;
        mensagem.className = tipo;
    }

    // limpar horarios

    function limparHorarios(texto = "") {
        horarioSelecionado.value = "";
        confirmar.disabled = true;
        horarios.replaceChildren();

        if (texto) {
            horarios.textContent = texto;
        }
    }

    // consultar disponibilidade

    async function consultarHorarios() {
        const numeroConsulta = ++consultaAtual;

        limparHorarios();

        if (!data.value) {
            limparHorarios("Selecione uma data para consultar os horários.");
            return;
        }

        mostrarMensagem("");
        horarios.textContent = "Carregando horários...";

        try {
            const parametros = new URLSearchParams({
                carroId: String(carro.id),
                data: data.value
            });

            const resposta = await fetch(
                `/test-drives/disponibilidade?${parametros}`
            );

            if (numeroConsulta !== consultaAtual) {
                return;
            }

            if (!resposta.ok) {
                throw new Error("Erro ao consultar horários.");
            }

            const disponiveis = await resposta.json();

            if (numeroConsulta !== consultaAtual) {
                return;
            }

            limparHorarios();

            if (!Array.isArray(disponiveis) || disponiveis.length === 0) {
                horarios.textContent =
                    "Não há horários disponíveis para esta data.";
                return;
            }

            // criar botoes de horario

            disponiveis.forEach(horario => {
                const botao = document.createElement("button");

                botao.type = "button";
                botao.className = "horario-botao";
                botao.textContent = horario;
                botao.setAttribute("aria-pressed", "false");

                botao.addEventListener("click", () => {
                    horarios.querySelectorAll(".horario-botao")
                        .forEach(item => {
                            item.classList.remove("selecionado");
                            item.setAttribute("aria-pressed", "false");
                        });

                    botao.classList.add("selecionado");
                    botao.setAttribute("aria-pressed", "true");

                    horarioSelecionado.value = horario;
                    confirmar.disabled = false;

                    mostrarMensagem("");
                });

                horarios.appendChild(botao);
            });

        } catch (erro) {
            if (numeroConsulta !== consultaAtual) {
                return;
            }

            limparHorarios(
                "Não foi possível consultar os horários disponíveis."
            );

            console.error(erro);
        }
    }

    // abrir janela

    abrir.addEventListener("click", () => {
        form.reset();

        agendamentoConcluido = false;
        data.min = obterDataLocal();

        resumo.textContent = `${carro.marca} ${carro.modelo} — ${
            carro.anoFabricacao
        }/${carro.anoModelo}`;

        mostrarMensagem("");
        limparHorarios("Selecione uma data para consultar os horários.");

        modal.showModal();
    });

    // fechar janela

    fechar.addEventListener("click", () => {
        modal.close();
    });

    // fechar pelo fundo

    modal.addEventListener("click", evento => {
        if (evento.target === modal) {
            modal.close();
        }
    });

    modal.addEventListener("close", () => {
        consultaAtual++;
    });

    // alterar data

    data.addEventListener("change", () => {
        if (!agendamentoConcluido) {
            consultarHorarios();
        }
    });

    // confirmar agendamento

    form.addEventListener("submit", async evento => {
        evento.preventDefault();

        if (agendamentoConcluido) {
            return;
        }

        const dia = data.value;
        const hora = horarioSelecionado.value;

        if (!dia || !hora) {
            mostrarMensagem(
                "Selecione uma data e um horário.",
                "erro"
            );
            return;
        }

        // verificar autenticacao

        const token = sessionStorage.getItem("garagem_token");

        const dados = typeof obterDadosToken === "function"
            ? obterDadosToken(token)
            : null;

        if (!dados) {
            mostrarMensagem(
                "Entre com sua conta de cliente para confirmar o agendamento.",
                "erro"
            );

            const link = document.createElement("a");
            link.href = "/login.html";
            link.textContent = " Fazer login";
            link.style.color = "#d6aa65";

            mensagem.appendChild(link);
            return;
        }

        if (dados.perfil !== "CLIENTE") {
            mostrarMensagem(
                "Somente clientes podem agendar test-drives.",
                "erro"
            );
            return;
        }

        confirmar.disabled = true;
        mostrarMensagem("Confirmando agendamento...");

        try {
            const resposta = await fetch("/test-drives", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "Authorization": `Bearer ${token}`
                },
                body: JSON.stringify({
                    carroId: carro.id,
                    dataHora: `${dia}T${hora}:00`
                })
            });

            if (resposta.status === 201) {
                agendamentoConcluido = true;

                mostrarMensagem(
                    `Test-drive agendado com sucesso para ${dia}, às ${hora}!`,
                    "sucesso"
                );

                return;
            }

            if (resposta.status === 409) {
                await consultarHorarios();

                mostrarMensagem(
                    "Este horário acabou de ser reservado. Escolha outro.",
                    "erro"
                );

                return;
            }

            if (resposta.status === 400) {
                mostrarMensagem(
                    "Data ou horário inválido. Confira sua escolha.",
                    "erro"
                );

                return;
            }

            if (resposta.status === 401) {
                sessionStorage.removeItem("garagem_token");

                mostrarMensagem(
                    "Sua sessão expirou. Faça login novamente.",
                    "erro"
                );

                return;
            }

            if (resposta.status === 403) {
                mostrarMensagem(
                    "Você não tem permissão para realizar este agendamento.",
                    "erro"
                );

                return;
            }

            throw new Error("Erro ao confirmar agendamento.");

        } catch (erro) {
            mostrarMensagem(
                "Não foi possível confirmar o agendamento. Tente novamente.",
                "erro"
            );

            console.error(erro);

        } finally {
            if (agendamentoConcluido) {
                confirmar.disabled = true;
            } else {
                confirmar.disabled = !horarioSelecionado.value;
            }
        }
    });

    secao.hidden = false;
}

// carregar detalhes

async function carregarDetalhes() {
    const parametros = new URLSearchParams(window.location.search);
    const id = parametros.get("id");

    const mensagem = document.getElementById("mensagem-detalhes");
    const conteudo = document.getElementById("conteudo-detalhes");

    if (!id || !/^\d+$/.test(id)) {
        mensagem.textContent = "Veículo inválido.";
        return;
    }

    try {
        const resposta = await fetch(`/carros/${id}`);

        if (!resposta.ok) {
            throw new Error("Veículo não encontrado.");
        }

        const carro = await resposta.json();

        function preencher(campo, valor) {
            document.getElementById(campo).textContent =
                valor ?? "Não informado";
        }

        preencher("carro-nome", `${carro.marca} ${carro.modelo}`);
        document.title = `${carro.marca} ${carro.modelo} | GARAGEM`;

        preencher(
            "carro-preco",
            Number(carro.preco).toLocaleString("pt-BR", {
                style: "currency",
                currency: "BRL"
            })
        );

        preencher("carro-ano-fabricacao", carro.anoFabricacao);
        preencher("carro-ano-modelo", carro.anoModelo);
        preencher("carro-cor", carro.cor);
        preencher("carro-combustivel", carro.combustivel);
        preencher("carro-transmissao", carro.transmissao);

        const quilometragem = Number(carro.quilometragem)
            .toLocaleString("pt-BR");

        preencher("carro-quilometragem", `${quilometragem} km`);

        preencher(
            "carro-descricao",
            carro.descricao || "Descrição não disponível."
        );

        // imagem principal

        const areaImagem = document.getElementById("imagem-detalhes");
        const miniaturas = document.getElementById("galeria-miniaturas");

        const quantidade = Number(carro.quantidadeFotos) ||
            (carro.fotoPrincipal ? 1 : 0);

        areaImagem.replaceChildren();
        areaImagem.classList.remove("imagem-indisponivel");

        miniaturas.replaceChildren();
        miniaturas.hidden = true;

        function mostrarSemFoto() {
            areaImagem.textContent = "Imagem indisponível";
            areaImagem.classList.add("imagem-indisponivel");
        }

        function mostrarFoto(indice) {
            const imagem = document.createElement("img");

            imagem.src = `/carros/${carro.id}/fotos/${indice}`;
            imagem.alt =
                `${carro.marca} ${carro.modelo} — fotografia ${indice + 1}`;

            imagem.onerror = mostrarSemFoto;

            areaImagem.classList.remove("imagem-indisponivel");
            areaImagem.replaceChildren(imagem);

            miniaturas.querySelectorAll("button")
                .forEach((botao, posicao) => {
                    const ativa = posicao === indice;

                    botao.classList.toggle("ativa", ativa);
                    botao.setAttribute("aria-pressed", String(ativa));
                });
        }

        // galeria de fotos

        if (quantidade > 0) {
            if (quantidade > 1) {
                for (let indice = 0;
                     indice < Math.min(quantidade, 5);
                     indice++) {

                    const botao = document.createElement("button");

                    botao.type = "button";
                    botao.className = "miniatura-botao";
                    botao.setAttribute(
                        "aria-label",
                        `Ver fotografia ${indice + 1}`
                    );
                    botao.setAttribute("aria-pressed", "false");

                    const miniatura = document.createElement("img");

                    miniatura.src =
                        `/carros/${carro.id}/fotos/${indice}`;

                    miniatura.alt =
                        `Fotografia ${indice + 1} do veículo`;

                    miniatura.loading = "lazy";

                    botao.appendChild(miniatura);

                    botao.addEventListener(
                        "click",
                        () => mostrarFoto(indice)
                    );

                    miniaturas.appendChild(botao);
                }

                miniaturas.hidden = false;
            }

            mostrarFoto(0);

        } else {
            mostrarSemFoto();
        }

        // preparar test-drive

        configurarTestDrive(carro);

        mensagem.hidden = true;
        conteudo.hidden = false;

    } catch (erro) {
        mensagem.textContent =
            "Não foi possível carregar os detalhes deste veículo.";

        console.error(erro);
    }
}

carregarDetalhes();
