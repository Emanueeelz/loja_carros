const listaAgendamentos = document.getElementById("lista-agendamentos");
const mensagemAgendamentos = document.getElementById("mensagem-agendamentos");

// mensagens

function mostrarMensagemAgendamentos(texto, tipo = "") {
    mensagemAgendamentos.textContent = texto;
    mensagemAgendamentos.className = tipo;
}

// verificar autenticacao

function obterSessaoCliente() {
    const token = sessionStorage.getItem("garagem_token");
    const dados = obterDadosToken(token);

    if (!dados) {
        sessionStorage.removeItem("garagem_token");

        mostrarMensagemAgendamentos(
            "Entre com sua conta para consultar seus agendamentos. "
        );

        const link = document.createElement("a");
        link.href = "/login.html";
        link.textContent = "Fazer login";

        mensagemAgendamentos.appendChild(link);
        return null;
    }

    if (dados.perfil !== "CLIENTE") {
        mostrarMensagemAgendamentos(
            "Esta página está disponível apenas para clientes.",
            "erro"
        );

        return null;
    }

    return token;
}

// formatar data

function formatarDataAgendamento(dataHora) {
    const data = dataHora.split("T")[0];
    const [ano, mes, dia] = data.split("-");

    return `${dia}/${mes}/${ano}`;
}

// formatar horario

function formatarHorarioAgendamento(dataHora) {
    const inicio = new Date(dataHora);
    const fim = new Date(inicio.getTime() + 30 * 60 * 1000);

    function formatar(horario) {
        const horas = String(horario.getHours()).padStart(2, "0");
        const minutos = String(horario.getMinutes()).padStart(2, "0");

        return `${horas}h${minutos}`;
    }

    return `${formatar(inicio)} – ${formatar(fim)}`;
}

// consultar veiculo

async function buscarNomeVeiculo(carroId) {
    try {
        const resposta = await fetch(`/carros/${carroId}`);

        if (!resposta.ok) {
            return `Veículo #${carroId}`;
        }

        const carro = await resposta.json();

        return `${carro.marca} ${carro.modelo}`;

    } catch (erro) {
        console.error(erro);
        return `Veículo #${carroId}`;
    }
}

// criar cartao

function criarCartaoAgendamento(agendamento, nomeVeiculo) {
    const cartao = document.createElement("article");
    cartao.className = "card-agendamento";

    const cabecalho = document.createElement("div");
    cabecalho.className = "agendamento-cabecalho";

    const nome = document.createElement("h2");
    nome.textContent = nomeVeiculo;

    const status = document.createElement("span");
    status.className =
        `status-agendamento ${agendamento.status.toLowerCase()}`;

    const nomesStatus = {
        CONFIRMADO: "Confirmado",
        CANCELADO: "Cancelado",
        REALIZADO: "Realizado"
    };

    status.textContent =
        nomesStatus[agendamento.status] || agendamento.status;

    cabecalho.append(nome, status);

    // informacoes

    const informacoes = document.createElement("div");
    informacoes.className = "agendamento-informacoes";

    const data = document.createElement("p");
    data.textContent =
        `Data: ${formatarDataAgendamento(agendamento.dataHora)}`;

    const horario = document.createElement("p");
    horario.textContent =
        `Horário: ${formatarHorarioAgendamento(agendamento.dataHora)}`;

    informacoes.append(data, horario);

    cartao.append(cabecalho, informacoes);

    // cancelar agendamento futuro

    const podeCancelar =
        agendamento.status === "CONFIRMADO" &&
        new Date(agendamento.dataHora) > new Date();

    if (podeCancelar) {
        const botao = document.createElement("button");

        botao.type = "button";
        botao.className = "botao-cancelar-agendamento";
        botao.textContent = "Cancelar agendamento";

        botao.addEventListener("click", () => {
            cancelarAgendamento(agendamento.id, botao);
        });

        cartao.appendChild(botao);
    }

    return cartao;
}

// listar agendamentos

async function carregarAgendamentos() {
    listaAgendamentos.replaceChildren();

    const token = obterSessaoCliente();

    if (!token) {
        return;
    }

    mostrarMensagemAgendamentos("Carregando agendamentos...");

    try {
        const resposta = await fetch("/test-drives/me", {
            headers: {
                "Authorization": `Bearer ${token}`
            }
        });

        if (resposta.status === 401) {
            sessionStorage.removeItem("garagem_token");

            listaAgendamentos.replaceChildren();
            obterSessaoCliente();
            return;
        }

        if (!resposta.ok) {
            throw new Error("Erro ao consultar agendamentos.");
        }

        const agendamentos = await resposta.json();

        if (agendamentos.length === 0) {
            mostrarMensagemAgendamentos(
                "Você ainda não possui agendamentos."
            );
            return;
        }

        // carregar dados dos veiculos

        const cartoes = await Promise.all(
            agendamentos.map(async agendamento => {
                const nomeVeiculo = await buscarNomeVeiculo(
                    agendamento.carroId
                );

                return criarCartaoAgendamento(
                    agendamento,
                    nomeVeiculo
                );
            })
        );

        listaAgendamentos.replaceChildren(...cartoes);
        mostrarMensagemAgendamentos("");

    } catch (erro) {
        mostrarMensagemAgendamentos(
            "Não foi possível carregar os agendamentos.",
            "erro"
        );

        console.error(erro);
    }
}

// cancelar agendamento

async function cancelarAgendamento(id, botao) {
    const confirmar = window.confirm(
        "Deseja realmente cancelar este test-drive?"
    );

    if (!confirmar) {
        return;
    }

    const token = obterSessaoCliente();

    if (!token) {
        return;
    }

    botao.disabled = true;
    mostrarMensagemAgendamentos("Cancelando agendamento...");

    try {
        const resposta = await fetch(
            `/test-drives/${id}/cancelar`,
            {
                method: "PATCH",
                headers: {
                    "Authorization": `Bearer ${token}`
                }
            }
        );

        if (resposta.status === 204) {
            await carregarAgendamentos();

            mostrarMensagemAgendamentos(
                "Agendamento cancelado com sucesso!",
                "sucesso"
            );

            return;
        }

        if (resposta.status === 401) {
            sessionStorage.removeItem("garagem_token");
            listaAgendamentos.replaceChildren();
            obterSessaoCliente();
            return;
        }

        if (resposta.status === 403) {
            mostrarMensagemAgendamentos(
                "Você não tem permissão para cancelar este agendamento.",
                "erro"
            );
            return;
        }

        if (resposta.status === 409) {
            mostrarMensagemAgendamentos(
                "Este agendamento não pode mais ser cancelado.",
                "erro"
            );

            await carregarAgendamentos();
            return;
        }

        throw new Error("Erro ao cancelar agendamento.");

    } catch (erro) {
        mostrarMensagemAgendamentos(
            "Não foi possível cancelar o agendamento.",
            "erro"
        );

        console.error(erro);

    } finally {
        botao.disabled = false;
    }
}

// iniciar pagina

carregarAgendamentos();
