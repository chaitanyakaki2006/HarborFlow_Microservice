# HarborFlow - 20 Request Load Balancing Test

$token = Read-Host "Paste your JWT token"
$url = "http://localhost:8080/api/yard/slots"

$headers = @{
    Authorization = "Bearer $token"
}

$results = @()

Write-Host "`nStarting 20 requests..." -ForegroundColor Cyan

for ($i = 1; $i -le 20; $i++) {
    try {
        $response = Invoke-WebRequest `
            -Uri $url `
            -Method GET `
            -Headers $headers `
            -UseBasicParsing

        $instance = $response.Headers["X-Yard-Instance"]

        if ([string]::IsNullOrWhiteSpace($instance)) {
            $instance = "Header not found"
        }

        $results += [PSCustomObject]@{
            Request  = $i
            Status   = $response.StatusCode
            Instance = $instance
        }

        Write-Host "Request $i : $($response.StatusCode) -> $instance" -ForegroundColor Green
    }
    catch {
        Write-Host "Request $i failed: $($_.Exception.Message)" -ForegroundColor Red
    }
}

Write-Host "`nLOAD BALANCING RESULTS" -ForegroundColor Cyan

$results | Format-Table -AutoSize

Write-Host "`nRequests handled by each instance:"
$results | Group-Object Instance |
    Select-Object Name, Count |
    Format-Table -AutoSize
