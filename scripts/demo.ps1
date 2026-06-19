<#
  demo.ps1 — roteiro de demonstração do checkout (Windows PowerShell).

  Pré-requisito: a stack rodando via docker-compose (veja README).
    docker compose -f infra/docker-compose.yml up -d --build

  Uso:
    ./scripts/demo.ps1
#>

$ordersUrl    = "http://localhost:8081"
$sagaUrl      = "http://localhost:8082"
$inventoryUrl = "http://localhost:8084"

function New-Order($customerId, $items) {
    $body = @{ customerId = $customerId; items = $items } | ConvertTo-Json -Depth 5
    return Invoke-RestMethod -Method Post -Uri "$ordersUrl/orders" -ContentType "application/json" -Body $body
}

function Wait-SagaState($orderId, $timeoutSec = 20) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $saga = Invoke-RestMethod -Method Get -Uri "$sagaUrl/sagas/$orderId"
            Write-Host ("   saga state = {0}" -f $saga.state)
            if ($saga.state -eq "COMPLETED" -or $saga.state -eq "CANCELLED") { return $saga.state }
        } catch { Write-Host "   (aguardando a saga iniciar...)" }
        Start-Sleep -Milliseconds 800
    }
    return "TIMEOUT"
}

Write-Host "`n=== 1) CAMINHO FELIZ ===" -ForegroundColor Cyan
$happy = New-Order "cust-42" @(
    @{ sku = "SKU-CAFE";   quantity = 2; unitPriceCents = 2500 },
    @{ sku = "SKU-CANECA"; quantity = 1; unitPriceCents = 4000 }
)
Write-Host ("Pedido criado: {0}" -f $happy.orderId)
$state = Wait-SagaState $happy.orderId
Write-Host ("Resultado da saga: {0}" -f $state) -ForegroundColor Green
Write-Host "Read model (query side):"
Invoke-RestMethod -Method Get -Uri "$ordersUrl/orders/$($happy.orderId)" | ConvertTo-Json -Depth 5
Write-Host "Histórico de eventos (event sourcing):"
Invoke-RestMethod -Method Get -Uri "$ordersUrl/orders/$($happy.orderId)/history" | ConvertTo-Json -Depth 5

Write-Host "`n=== 2) COMPENSAÇÃO (pagamento recusado) ===" -ForegroundColor Cyan
Write-Host "Estoque de SKU-CAFE ANTES:"
Invoke-RestMethod -Method Get -Uri "$inventoryUrl/stock/SKU-CAFE" | ConvertTo-Json
$comp = New-Order "decline-1" @(
    @{ sku = "SKU-CAFE"; quantity = 3; unitPriceCents = 2500 }
)
Write-Host ("Pedido criado: {0} (cliente 'decline-1' força recusa de pagamento)" -f $comp.orderId)
$state = Wait-SagaState $comp.orderId
Write-Host ("Resultado da saga: {0} (esperado: CANCELLED)" -f $state) -ForegroundColor Yellow
Write-Host "Estoque de SKU-CAFE DEPOIS (deve voltar ao valor original — compensação):"
Invoke-RestMethod -Method Get -Uri "$inventoryUrl/stock/SKU-CAFE" | ConvertTo-Json
Write-Host "Pedido (deve estar CANCELLED):"
Invoke-RestMethod -Method Get -Uri "$ordersUrl/orders/$($comp.orderId)" | ConvertTo-Json -Depth 5

Write-Host "`nAbra o Jaeger em http://localhost:16686 para ver os traces distribuídos." -ForegroundColor Cyan
