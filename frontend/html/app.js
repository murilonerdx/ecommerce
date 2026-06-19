// ============================================================================
//  app.js — SPA do painel da saga (JavaScript puro, sem framework/build).
//  Fala com o backend via /api/* (proxy reverso do nginx → mesma origem).
// ============================================================================

const SKUS = [
    { sku: "SKU-CAFE",   name: "☕ Café",   price: 2500 },
    { sku: "SKU-CANECA", name: "🍵 Caneca", price: 4000 },
    { sku: "SKU-LIVRO",  name: "📖 Livro",  price: 6000 },
];

// Passos do caminho feliz da saga (na ordem da máquina de estados).
const HAPPY = [
    { state: "STARTED",           label: "Pedido criado",     desc: "saga iniciada · reservando estoque" },
    { state: "STOCK_RESERVED",    label: "Estoque reservado", desc: "solicitando pagamento" },
    { state: "PAYMENT_APPROVED",  label: "Pagamento aprovado", desc: "agendando envio" },
    { state: "SHIPPING_SCHEDULED",label: "Envio agendado",    desc: "confirmando pedido" },
    { state: "COMPLETED",         label: "Concluído",         desc: "pedido confirmado ✓" },
];

let maxStep = -1;     // maior passo do caminho feliz já visto (para compensação)
let pollTimer = null;

const $ = (id) => document.getElementById(id);
const brl = (cents) => (cents / 100).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });

// --------------------------- montagem do formulário -------------------------

function renderItemRows() {
    $("items").innerHTML = SKUS.map((s) => `
        <div class="item-row">
            <div>
                <div class="name">${s.name}</div>
                <div class="price">${brl(s.price)} · ${s.sku}</div>
            </div>
            <input type="number" min="0" value="0" data-sku="${s.sku}" data-price="${s.price}"
                   oninput="recalcTotal()"/>
        </div>`).join("");
}

function currentItems() {
    return [...document.querySelectorAll(".item-row input")]
        .map((el) => ({
            sku: el.dataset.sku,
            quantity: parseInt(el.value || "0", 10),
            unitPriceCents: parseInt(el.dataset.price, 10),
        }))
        .filter((i) => i.quantity > 0);
}

function recalcTotal() {
    const total = currentItems().reduce((acc, i) => acc + i.quantity * i.unitPriceCents, 0);
    $("total").textContent = brl(total);
}

function setQty(sku, qty) {
    const el = document.querySelector(`.item-row input[data-sku="${sku}"]`);
    if (el) el.value = qty;
}

// presets para disparar cada cenário
document.addEventListener("click", (e) => {
    const preset = e.target.dataset?.preset;
    if (!preset) return;
    if (preset === "happy") {
        $("customerId").value = "cust-42";
        setQty("SKU-CAFE", 2); setQty("SKU-CANECA", 1); setQty("SKU-LIVRO", 0);
    } else if (preset === "decline") {
        $("customerId").value = "decline-1";
        setQty("SKU-CAFE", 3); setQty("SKU-CANECA", 0); setQty("SKU-LIVRO", 0);
    } else if (preset === "nostock") {
        $("customerId").value = "cust-42";
        setQty("SKU-CAFE", 0); setQty("SKU-CANECA", 0); setQty("SKU-LIVRO", 11); // só há 10!
    }
    recalcTotal();
});

// --------------------------------- checkout ---------------------------------

$("checkout").addEventListener("click", checkout);

async function checkout() {
    const customerId = $("customerId").value.trim();
    const items = currentItems();
    if (!customerId || items.length === 0) {
        alert("Informe um cliente e ao menos 1 item.");
        return;
    }

    $("checkout").disabled = true;
    maxStep = -1;
    if (pollTimer) clearInterval(pollTimer);
    resetPanels();

    try {
        const res = await fetch("/api/orders", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ customerId, items }),
        });
        if (!res.ok) throw new Error("HTTP " + res.status);
        const { orderId } = await res.json();
        $("orderIdLine").innerHTML = `pedido <code>${orderId}</code>`;

        let polls = 0;
        pollTimer = setInterval(() => track(orderId, ++polls), 900);
        track(orderId, 0); // primeira leitura imediata
    } catch (err) {
        $("orderIdLine").textContent = "Falha ao criar pedido: " + err.message;
        $("checkout").disabled = false;
    }
}

function resetPanels() {
    $("timeline").innerHTML = "";
    $("sagaState").innerHTML = '<span class="badge run">aguardando saga…</span>';
    $("orderView").innerHTML = '<span class="muted">projetando read model…</span>';
    $("history").innerHTML = "<li class='muted'>—</li>";
}

// a cada tick: lê saga + read model + histórico e re-renderiza
async function track(orderId, poll) {
    const [saga, order, history] = await Promise.all([
        getJson(`/api/sagas/${orderId}`),
        getJson(`/api/orders/${orderId}`),
        getJson(`/api/orders/${orderId}/history`),
    ]);

    if (saga) renderTimeline(saga.state);
    if (order) renderOrder(order);
    if (Array.isArray(history)) renderHistory(history);

    const terminal = saga && (saga.state === "COMPLETED" || saga.state === "CANCELLED");
    if (terminal || poll > 40) {
        clearInterval(pollTimer);
        pollTimer = null;
        $("checkout").disabled = false;
        refreshStock();
    }
}

async function getJson(url) {
    try {
        const res = await fetch(url);
        if (!res.ok) return null;          // 404 = ainda não disponível (eventual consistency)
        return await res.json();
    } catch { return null; }
}

// --------------------------- renderização dos painéis -----------------------

function renderTimeline(state) {
    const idx = HAPPY.findIndex((s) => s.state === state);
    if (idx > maxStep) maxStep = idx;
    const failed = state === "COMPENSATING" || state === "CANCELLED";
    const completed = state === "COMPLETED";

    $("timeline").innerHTML = HAPPY.map((step, i) => {
        let cls = "";
        if (failed) {
            cls = i <= maxStep ? "done" : "";
        } else if (completed) {
            cls = "done";
        } else if (i < idx) {
            cls = "done";
        } else if (i === idx) {
            cls = "current";
        }
        return `<li class="${cls}">${step.label}<span class="desc">${step.desc}</span></li>`;
    }).join("") + (failed
        ? `<li class="failed">${state === "COMPENSATING" ? "Compensando…" : "Cancelado"}
             <span class="desc">desfazendo passos (libera estoque, cancela pedido)</span></li>`
        : "");

    if (completed) {
        $("sagaState").innerHTML = '<span class="badge ok">SAGA COMPLETED ✓</span>';
    } else if (failed) {
        $("sagaState").innerHTML = `<span class="badge fail">SAGA ${state}</span>`;
    } else {
        $("sagaState").innerHTML = `<span class="badge run">${state}…</span>`;
    }
}

function renderOrder(o) {
    const items = (o.items || []).map((i) =>
        `<div class="row"><span>${i.quantity}× ${i.sku}</span><span>${brl(i.subtotalCents)}</span></div>`).join("");
    $("orderView").innerHTML = `
        <div class="row"><span>Status</span>
            <span class="status-pill status-${o.status}">${o.status}</span></div>
        <div class="row"><span>Cliente</span><span>${o.customerId}</span></div>
        ${items}
        <div class="row"><span><strong>Total</strong></span><span><strong>${brl(o.totalCents)}</strong></span></div>
        <div class="row muted"><span>versão da projeção</span><span>v${o.version}</span></div>`;
}

function renderHistory(events) {
    if (!events.length) { $("history").innerHTML = "<li class='muted'>sem eventos ainda…</li>"; return; }
    $("history").innerHTML = events.map((e) =>
        `<li><span class="seq">#${e.sequenceNo}</span> <span class="ev">${e.eventType}</span>
         <span class="muted">· ${new Date(e.occurredAt).toLocaleTimeString("pt-BR")}</span></li>`).join("");
}

async function refreshStock() {
    const chips = await Promise.all(SKUS.map(async (s) => {
        const data = await getJson(`/api/stock/${s.sku}`);
        const qty = data ? data.available : "?";
        return `<div class="chip flash">${s.name}<b>${qty}</b></div>`;
    }));
    $("stock").innerHTML = chips.join("");
}

// --------------------------------- bootstrap --------------------------------

renderItemRows();
setQty("SKU-CAFE", 2); setQty("SKU-CANECA", 1);
recalcTotal();
refreshStock();
