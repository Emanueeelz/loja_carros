const elemento = id => document.getElementById(id);

const formatarPreco = preco => Number(preco).toLocaleString("pt-BR", {
    style: "currency", currency: "BRL"
});

function obterDataLocal(data = new Date()) {
    const ano = data.getFullYear();
    const mes = String(data.getMonth() + 1).padStart(2, "0");
    const dia = String(data.getDate()).padStart(2, "0");
    return `${ano}-${mes}-${dia}`;
}

function lerData(valor) {
    const [ano, mes, dia] = valor.split("-").map(Number);
    return new Date(ano, mes - 1, dia);
}

function dataExtenso(valor) {
    const texto = lerData(valor).toLocaleDateString("pt-BR", {
        weekday: "long", day: "numeric", month: "long", year: "numeric"
    });
    return texto.charAt(0).toUpperCase() + texto.slice(1);
}

function dataValida(valor) {
    return /^\d{4}-\d{2}-\d{2}$/.test(valor)
        && obterDataLocal(lerData(valor)) === valor
        && valor >= obterDataLocal()
        && lerData(valor).getDay() !== 0;
}

function horaFim(hora) {
    const [h, m] = hora.split(":").map(Number);
    const minutos = (h * 60 + m + 30) % 1440;
    return `${String(Math.floor(minutos / 60)).padStart(2, "0")}:` +
        String(minutos % 60).padStart(2, "0");
}

function carregador(texto) {
    return window.criarVelocimetro(texto, "td-carregando");
}

// Galeria

function criarGaleria(carro, area, miniaturas, modal = false) {
    const quantidade = Math.min(5,
        Number(carro.quantidadeFotos) || (carro.fotoPrincipal ? 1 : 0)
    );
    const nome = `${carro.marca} ${carro.modelo}`;
    const url = indice => `/carros/${carro.id}/fotos/${indice}`;

    function semFoto() {
        area.textContent = "Imagem indisponível";
        area.classList.add("imagem-indisponivel");
        area.removeAttribute("aria-busy");
    }

    function mostrarFoto(indice) {
        const imagem = document.createElement("img");
        imagem.alt = `${nome} — fotografia ${indice + 1}`;

        area.classList.remove("imagem-indisponivel");
        area.replaceChildren(imagem);

        if (modal) {
            imagem.hidden = true;
            area.prepend(carregador("Carregando fotografia..."));
            area.setAttribute("aria-busy", "true");
        }

        imagem.onload = () => {
            if (!area.contains(imagem)) return;
            area.querySelector(".td-carregando")?.remove();
            imagem.hidden = false;
            area.removeAttribute("aria-busy");
        };

        imagem.onerror = () => {
            if (area.contains(imagem)) semFoto();
        };

        imagem.src = url(indice);
        if (imagem.complete && imagem.naturalWidth > 0) imagem.onload();

        miniaturas.querySelectorAll("button").forEach((botao, i) => {
            botao.classList.toggle("ativa", i === indice);
            botao.setAttribute("aria-pressed", String(i === indice));
        });
    }

    miniaturas.replaceChildren();
    miniaturas.hidden = quantidade < 2;

    if (quantidade <= 0) {
        semFoto();
        return;
    }

    if (quantidade > 1) {
        for (let i = 0; i < quantidade; i++) {
            const botao = document.createElement("button");
            botao.type = "button";
            botao.className = modal ? "td-miniatura" : "miniatura-botao";
            botao.setAttribute("aria-label", `Ver fotografia ${i + 1}`);

            const imagem = document.createElement("img");
            imagem.src = url(i);
            imagem.alt = `Fotografia ${i + 1} do veículo`;
            imagem.loading = "lazy";

            botao.append(imagem);
            botao.onclick = () => mostrarFoto(i);
            miniaturas.append(botao);
        }
    }

    mostrarFoto(0);
}

// Agendamento

function configurarTestDrive(carro) {
    const modal = elemento("modal-test-drive");
    const form = elemento("form-test-drive");
    const abrir = elemento("abrir-test-drive");
    const fechar = elemento("fechar-test-drive");
    const confirmar = elemento("confirmar-test-drive");
    const data = elemento("data-test-drive");
    const hora = elemento("horario-test-drive");
    const horarios = elemento("horarios-test-drive");
    const mensagem = elemento("mensagem-test-drive");
    const dias = elemento("td-dias");
    const anterior = elemento("td-mes-anterior");
    const proximo = elemento("td-mes-proximo");

    let mes = new Date();
    let consulta = 0, enviando = false, concluido = false;

    function informar(texto = "", tipo = "") {
        mensagem.textContent = texto;
        mensagem.className = tipo;
    }

    function atualizarResumo() {
        const dia = data.value ? dataExtenso(data.value) : "";

        elemento("td-data-extenso").hidden = !dia;
        elemento("td-data-extenso").textContent = dia;
        elemento("td-reserva-data").textContent =
            dia || "Selecione uma data e um horário";

        elemento("td-reserva-hora").textContent = hora.value
            ? `${hora.value} às ${horaFim(hora.value)} · 30 minutos`
            : "Duração: 30 minutos";
    }

    function estadoHorarios(titulo, subtitulo = "") {
        const caixa = document.createElement("div");
        caixa.className = "td-estado";
        caixa.innerHTML = `
            <svg viewBox="0 0 24 24" aria-hidden="true">
                <rect x="3" y="5" width="18" height="16" rx="2"/>
                <path d="M16 3v4M8 3v4M3 10h18"/>
                <circle cx="12" cy="15" r="3"/>
                <path d="M12 13v2l1 1"/>
            </svg>
            <strong></strong><p></p>
        `;
        caixa.querySelector("strong").textContent = titulo;
        caixa.querySelector("p").textContent = subtitulo;
        horarios.replaceChildren(caixa);
    }

    function renderCalendario() {
        const ano = mes.getFullYear();
        const m = mes.getMonth();
        const primeiro = new Date(ano, m, 1);

        const titulo = primeiro.toLocaleDateString("pt-BR", {
            month: "long", year: "numeric"
        });

        elemento("td-mes").textContent =
            titulo.charAt(0).toUpperCase() + titulo.slice(1);

        anterior.disabled = enviando ||
            obterDataLocal(primeiro).slice(0, 7) <= obterDataLocal().slice(0, 7);

        proximo.disabled = enviando;
        dias.replaceChildren();

        for (let i = 0; i < primeiro.getDay(); i++) {
            dias.append(document.createElement("span"));
        }

        const total = new Date(ano, m + 1, 0).getDate();

        for (let i = 1; i <= total; i++) {
            const valor = obterDataLocal(new Date(ano, m, i));
            const botao = document.createElement("button");

            botao.type = "button";
            botao.className = "td-dia";
            botao.textContent = i;
            botao.dataset.data = valor;
            botao.disabled = enviando || !dataValida(valor);
            botao.setAttribute("aria-label", dataExtenso(valor));
            botao.setAttribute("aria-pressed", String(data.value === valor));

            if (valor === obterDataLocal()) {
                botao.setAttribute("aria-current", "date");
            }

            botao.onclick = () => {
                if (enviando || concluido) return;
                data.value = valor;
                data.dispatchEvent(new Event("change", { bubbles: true }));
                dias.querySelector(`[data-data="${valor}"]`)?.focus();
            };

            dias.append(botao);
        }
    }

    function navegarMes(delta) {
        if (enviando || concluido) return;

        const novo = new Date(mes.getFullYear(), mes.getMonth() + delta, 1);
        if (obterDataLocal(novo).slice(0, 7) < obterDataLocal().slice(0, 7)) return;

        mes = novo;
        data.value = "";
        informar();
        renderCalendario();
        consultarHorarios();
    }

    anterior.onclick = () => navegarMes(-1);
    proximo.onclick = () => navegarMes(1);

    function montarHorarios(lista) {
        const periodos = {
            "Manhã": lista.filter(h => Number(h.slice(0, 2)) < 12),
            "Tarde": lista.filter(h => Number(h.slice(0, 2)) >= 12)
        };

        for (const [nome, valores] of Object.entries(periodos)) {
            if (!valores.length) continue;

            const grupo = document.createElement("div");
            grupo.className = "td-periodo";

            const titulo = document.createElement("h4");
            titulo.innerHTML = nome === "Manhã"
                ? '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 18h18M7 18a5 5 0 0 1 10 0M12 2v5M4 8l3 3M20 8l-3 3"/></svg>'
                : '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l2 2M17 17l2 2M5 19l2-2M17 7l2-2"/></svg>';

            titulo.append(document.createTextNode(nome));

            const grade = document.createElement("div");
            grade.className = "td-grade-horarios";

            for (const valor of valores) {
                const botao = document.createElement("button");
                botao.type = "button";
                botao.className = "horario-botao";
                botao.textContent = valor;
                botao.disabled = enviando;
                botao.setAttribute("aria-pressed", "false");

                botao.onclick = () => {
                    if (enviando || concluido) return;

                    horarios.querySelectorAll(".horario-botao").forEach(b => {
                        b.classList.toggle("selecionado", b === botao);
                        b.setAttribute("aria-pressed", String(b === botao));
                    });

                    hora.value = valor;
                    confirmar.disabled = false;
                    atualizarResumo();
                    informar();
                };

                grade.append(botao);
            }

            grupo.append(titulo, grade);
            horarios.append(grupo);
        }
    }

    async function consultarHorarios() {
        const atual = ++consulta;
        hora.value = "";
        confirmar.disabled = true;
        atualizarResumo();

        if (!data.value) {
            horarios.removeAttribute("aria-busy");
            estadoHorarios("Selecione uma data",
                "Os horários disponíveis serão exibidos aqui.");
            return;
        }

        horarios.setAttribute("aria-busy", "true");
        horarios.replaceChildren(carregador("Carregando horários..."));

        try {
            const parametros = new URLSearchParams({
                carroId: String(carro.id), data: data.value
            });

            const resposta = await fetch(`/test-drives/disponibilidade?${parametros}`);
            if (!resposta.ok) throw new Error("Erro ao consultar horários.");

            const lista = await resposta.json();
            if (atual !== consulta) return;
            if (!Array.isArray(lista)) throw new Error("Resposta inválida.");

            horarios.replaceChildren();

            if (lista.length) {
                montarHorarios(lista);
            } else {
                estadoHorarios("Não há horários disponíveis para esta data.",
                    "Escolha outro dia.");
            }
        } catch (erro) {
            if (atual !== consulta) return;

            estadoHorarios("Não foi possível consultar os horários disponíveis.",
                "Selecione novamente uma data para tentar outra vez.");
            console.error(erro);
        } finally {
            if (atual === consulta) horarios.removeAttribute("aria-busy");
        }
    }

    data.onchange = () => {
        if (enviando || concluido) return;
        if (!dataValida(data.value)) data.value = "";
        if (data.value) mes = lerData(data.value);

        informar();
        renderCalendario();
        consultarHorarios();
    };

    function bloquear(estado) {
        enviando = estado;
        fechar.disabled = estado;
        renderCalendario();

        horarios.querySelectorAll(".horario-botao").forEach(b => {
            b.disabled = estado;
        });

        confirmar.disabled = estado || concluido || !hora.value;
        confirmar.setAttribute("aria-busy", String(estado));
        confirmar.replaceChildren(estado
            ? carregador("Confirmando agendamento...")
            : document.createTextNode("Confirmar agendamento"));
    }

    abrir.onclick = () => {
        if (modal.open || enviando) return;

        form.reset();
        data.value = hora.value = "";
        concluido = false;
        mes = new Date();

        elemento("td-escolha").hidden = false;
        elemento("td-sucesso").hidden = true;
        elemento("td-acoes").hidden = false;

        elemento("resumo-veiculo-test-drive").textContent =
            `${carro.marca} ${carro.modelo}`;

        elemento("td-ano").textContent = `${carro.anoFabricacao} / ${carro.anoModelo}`;
        elemento("td-preco").textContent = formatarPreco(carro.preco);

        informar();
        bloquear(false);
        consultarHorarios();

        modal.showModal();
        modal.scrollTop = 0;
        criarGaleria(carro, elemento("td-foto"), elemento("td-miniaturas"), true);
    };

    function fecharModal() {
        if (enviando || !modal.open) return;
        consulta++;
        modal.close();
    }

    fechar.onclick = elemento("td-voltar").onclick = fecharModal;

    modal.onclick = evento => {
        if (evento.target === modal) fecharModal();
    };

    modal.oncancel = evento => {
        evento.preventDefault();
        fecharModal();
    };

    modal.onclose = () => {
        if (!modal.open) {
            consulta++;
            abrir.focus();
        }
    };

    function pedirLogin(texto) {
        informar(texto, "erro");
        const link = document.createElement("a");
        link.href = "/login.html";
        link.textContent = " Fazer login";
        mensagem.append(link);
    }

    form.onsubmit = async evento => {
        evento.preventDefault();
        if (enviando || concluido) return;

        const dia = data.value;
        const horario = hora.value;

        if (!dataValida(dia) || !horario) {
            return informar("Selecione uma data e um horário válidos.", "erro");
        }

        const token = sessionStorage.getItem("garagem_token");
        const dados = typeof obterDadosToken === "function"
            ? obterDadosToken(token) : null;

        if (!dados) return pedirLogin("Entre com sua conta de cliente.");
        if (dados.perfil !== "CLIENTE") {
            return informar("Somente clientes podem agendar test-drives.", "erro");
        }

        bloquear(true);
        informar("Confirmando agendamento...");

        try {
            const resposta = await fetch("/test-drives", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "Authorization": `Bearer ${token}`
                },
                body: JSON.stringify({
                    carroId: carro.id,
                    dataHora: `${dia}T${horario}:00`
                })
            });

            switch (resposta.status) {
                case 201:
                    concluido = true;
                    elemento("td-escolha").hidden = true;
                    elemento("td-acoes").hidden = true;
                    elemento("td-sucesso").hidden = false;
                    elemento("td-sucesso-data").textContent =
                        `${dataExtenso(dia)} · ${horario} às ${horaFim(horario)}`;

                    informar("Test-drive agendado com sucesso!", "sucesso");
                    modal.scrollTop = 0;
                    elemento("td-voltar").focus();
                    break;

                case 409:
                    await consultarHorarios();
                    informar("Este horário acabou de ser reservado. Escolha outro.", "erro");
                    break;

                case 400:
                    informar("Data ou horário inválido. Confira sua escolha.", "erro");
                    break;

                case 401:
                    sessionStorage.removeItem("garagem_token");
                    pedirLogin("Sua sessão expirou.");
                    break;

                case 403:
                    informar("Você não tem permissão para realizar este agendamento.", "erro");
                    break;

                default:
                    throw new Error("Erro ao confirmar agendamento.");
            }
        } catch (erro) {
            informar("Não foi possível confirmar o agendamento. Tente novamente.", "erro");
            console.error(erro);
        } finally {
            bloquear(false);
        }
    };

    elemento("secao-agendamento").hidden = false;
}

// Detalhes do veículo

async function carregarDetalhes() {
    const id = new URLSearchParams(window.location.search).get("id");
    const mensagem = elemento("mensagem-detalhes");

    if (!id || !/^\d+$/.test(id)) {
        mensagem.textContent = "Veículo inválido.";
        return;
    }

    try {
        const resposta = await fetch(`/carros/${id}`);
        if (!resposta.ok) throw new Error("Veículo não encontrado.");

        const carro = await resposta.json();
        const nome = `${carro.marca} ${carro.modelo}`;

        document.title = `${nome} | GARAGEM`;

        const campos = {
            "carro-nome": nome,
            "carro-preco": formatarPreco(carro.preco),
            "carro-ano-fabricacao": carro.anoFabricacao,
            "carro-ano-modelo": carro.anoModelo,
            "carro-cor": carro.cor,
            "carro-combustivel": carro.combustivel,
            "carro-transmissao": carro.transmissao,
            "carro-quilometragem": `${Number(carro.quilometragem).toLocaleString("pt-BR")} km`,
            "carro-descricao": carro.descricao || "Descrição não disponível."
        };

        Object.entries(campos).forEach(([id, valor]) => {
            elemento(id).textContent = valor ?? "Não informado";
        });

        criarGaleria(carro, elemento("imagem-detalhes"), elemento("galeria-miniaturas"));
        configurarTestDrive(carro);

        mensagem.hidden = true;
        elemento("conteudo-detalhes").hidden = false;

    } catch (erro) {
        mensagem.textContent = "Não foi possível carregar os detalhes deste veículo.";
        console.error(erro);
    }
}

carregarDetalhes();
