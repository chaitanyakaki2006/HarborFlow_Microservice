param(
    [string]$ProjectRoot = "C:\Users\Asus\OneDrive\Desktop\HarborFlow_Microservices_Code_PostgreSQL\port-project"
)

$ErrorActionPreference = "Continue"
$gateway = "http://localhost:8080"
$eureka = "http://localhost:8761"
$username = if ($env:HARBORFLOW_USERNAME) { $env:HARBORFLOW_USERNAME } else { "gatewaydebug1" }
$password = if ($env:HARBORFLOW_PASSWORD) { $env:HARBORFLOW_PASSWORD } else { "Pass@123" }
$results = [ordered]@{}

function Test-Port {
    param([int]$Port)
    try {
        $c = Test-NetConnection -ComputerName localhost -Port $Port -WarningAction SilentlyContinue
        return [bool]$c.TcpTestSucceeded
    } catch {
        return $false
    }
}

function Get-HttpStatus {
    param([scriptblock]$Request)
    try {
        $response = & $Request
        return [int]$response.StatusCode
    } catch {
        if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
            return [int]$_.Exception.Response.StatusCode.value__
        }
        return 0
    }
}

function Get-InstanceHeader {
    param($Response)
    if ($null -eq $Response) { return $null }
    foreach ($key in $Response.Headers.Keys) {
        if ($key -ieq "X-Yard-Instance") {
            return [string]$Response.Headers[$key]
        }
    }
    return $null
}

function Record-Test {
    param([string]$Category, [string]$Name, [bool]$Passed, [string]$Detail = "")
    $key = "$Category|$Name"
    $results[$key] = [pscustomobject]@{ Category=$Category; Name=$Name; Passed=$Passed; Detail=$Detail }
    $status = if ($Passed) { "PASS" } else { "FAIL" }
    Write-Host ("{0,-10} {1,-42} {2}" -f $status, "$Category/$Name", $Detail)
}

Write-Host "HARBORFLOW END-TO-END VERIFICATION"

foreach ($port in @(8761,8080,8081,8082,8083,8084,8085,8086)) {
    Record-Test "SERVICE" "Port_$port" (Test-Port $port) ("TCP port $port listening")
}

try {
    $eurekaResponse = Invoke-WebRequest -UseBasicParsing -Uri "$eureka/eureka/apps/YARD-SERVICE" -Headers @{Accept="application/json"} -TimeoutSec 15
    $eurekaJson = $eurekaResponse.Content | ConvertFrom-Json
    $instances = @($eurekaJson.application.instance)
    $upPorts = @($instances | Where-Object { $_.status -eq "UP" } | ForEach-Object { [int]$_.port.'$' })
    Record-Test "EUREKA" "8083_UP" ($upPorts -contains 8083) "Instance yard-service:8083"
    Record-Test "EUREKA" "8086_UP" ($upPorts -contains 8086) "Instance yard-service:8086"
} catch {
    Record-Test "EUREKA" "8083_UP" $false "Unable to query Eureka"
    Record-Test "EUREKA" "8086_UP" $false "Unable to query Eureka"
}

$token = $null
try {
    $loginBody = @{ username=$username; password=$password } | ConvertTo-Json
    $login = Invoke-RestMethod -Uri "$gateway/api/auth/login" -Method Post -ContentType "application/json" -Body $loginBody -TimeoutSec 15
    $token = [string]$login.token
} catch {
    try {
        $registerBody = @{ username=$username; password=$password; role="GATE_STAFF" } | ConvertTo-Json
        $registered = Invoke-RestMethod -Uri "$gateway/api/auth/register" -Method Post -ContentType "application/json" -Body $registerBody -TimeoutSec 15
        $token = [string]$registered.token
    } catch {}
}
Record-Test "AUTH" "Obtained_JWT" (-not [string]::IsNullOrWhiteSpace($token)) "Authentication response contained a token"

if ([string]::IsNullOrWhiteSpace($token)) {
    Write-Host "Cannot continue authenticated tests without a JWT."
    $failed = @($results.Values | Where-Object { -not $_.Passed })
    Write-Host ("FINAL_SUMMARY PASS={0} FAIL={1}" -f (($results.Count)-$failed.Count), $failed.Count)
    exit 2
}

$authHeaders = @{ Authorization="Bearer $token" }

$counts = [ordered]@{ "yard-service:8083"=0; "yard-service:8086"=0 }
$distributionIds = New-Object System.Collections.Generic.List[string]
for ($i=1; $i -le 20; $i++) {
    try {
        $response = Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots" -Headers $authHeaders -TimeoutSec 15
        $instance = Get-InstanceHeader $response
        if ($counts.Contains($instance)) { $counts[$instance]++ }
        if (-not [string]::IsNullOrWhiteSpace($instance)) { $distributionIds.Add($instance) }
    } catch {
        $distributionIds.Add("ERROR")
    }
}
$received8083 = [int]$counts["yard-service:8083"]
$received8086 = [int]$counts["yard-service:8086"]
Record-Test "LOAD_BALANCING" "20_requests" (($received8083 + $received8086) -eq 20) "8083=$received8083 8086=$received8086 Total=$($received8083+$received8086)"
Record-Test "LOAD_BALANCING" "Both_instances" (($received8083 -gt 0) -and ($received8086 -gt 0)) "8083=$received8083 8086=$received8086"

$validStatus = Get-HttpStatus { Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots" -Headers $authHeaders -TimeoutSec 15 }
Record-Test "SECURITY" "Valid_JWT" ($validStatus -eq 200) "HTTP $validStatus"

$missingStatus = Get-HttpStatus { Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots" -TimeoutSec 15 }
Record-Test "SECURITY" "Missing_JWT" ($missingStatus -eq 401) "HTTP $missingStatus"

$invalidHeaders = @{ Authorization="Bearer invalid.jwt.token" }
$invalidStatus = Get-HttpStatus { Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots" -Headers $invalidHeaders -TimeoutSec 15 }
Record-Test "SECURITY" "Invalid_JWT" ($invalidStatus -eq 401) "HTTP $invalidStatus"

$stamp = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$slotCode = "LB-VERIFY-$stamp"
$createInstance = $null
$createdId = $null

try {
    $createBody = @{ slotCode=$slotCode; block="VERIFY" } | ConvertTo-Json
    $createResponse = Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots" -Method Post -Headers $authHeaders -ContentType "application/json" -Body $createBody -TimeoutSec 15
    $created = $createResponse.Content | ConvertFrom-Json
    $createdId = [long]$created.id
    $createInstance = Get-InstanceHeader $createResponse
    Record-Test "CRUD" "CREATE" (($createResponse.StatusCode -eq 200) -and ($createdId -gt 0)) "Instance=$createInstance SlotCode=$slotCode"
} catch {
    Record-Test "CRUD" "CREATE" $false "HTTP request failed"
}

if ($createdId -gt 0) {
    try {
        $readResponse = Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots/$createdId" -Headers $authHeaders -TimeoutSec 15
        $readSlot = $readResponse.Content | ConvertFrom-Json
        Record-Test "CRUD" "READ" (($readResponse.StatusCode -eq 200) -and ($readSlot.slotCode -eq $slotCode)) "HTTP $($readResponse.StatusCode)"
    } catch {
        Record-Test "CRUD" "READ" $false "HTTP request failed"
    }

    try {
        $updatedCode = "$slotCode-UPDATED"
        $updateBody = @{ slotCode=$updatedCode; block="UPDATED"; status="EMPTY" } | ConvertTo-Json
        $updateResponse = Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots/$createdId" -Method Put -Headers $authHeaders -ContentType "application/json" -Body $updateBody -TimeoutSec 15
        $updated = $updateResponse.Content | ConvertFrom-Json
        Record-Test "CRUD" "UPDATE" (($updateResponse.StatusCode -eq 200) -and ($updated.slotCode -eq $updatedCode) -and ($updated.block -eq "UPDATED")) "HTTP $($updateResponse.StatusCode)"

        $readAgainResponse = Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots/$createdId" -Headers $authHeaders -TimeoutSec 15
        $readAgain = $readAgainResponse.Content | ConvertFrom-Json
        Record-Test "CRUD" "READ_AFTER_UPDATE" (($readAgainResponse.StatusCode -eq 200) -and ($readAgain.slotCode -eq $updatedCode)) "Updated value persisted"
    } catch {
        Record-Test "CRUD" "UPDATE" $false "HTTP request failed"
        Record-Test "CRUD" "READ_AFTER_UPDATE" $false "HTTP request failed"
    }

    $sharedDbPassed = $false
    $createPort = if ($createInstance -eq "yard-service:8083") { 8083 } elseif ($createInstance -eq "yard-service:8086") { 8086 } else { 0 }
    $otherPort = if ($createPort -eq 8083) { 8086 } elseif ($createPort -eq 8086) { 8083 } else { 0 }
    if ($otherPort -ne 0) {
        try {
            $directResponse = Invoke-WebRequest -UseBasicParsing -Uri "http://localhost:$otherPort/api/yard/slots/$createdId" -TimeoutSec 15
            $directSlot = $directResponse.Content | ConvertFrom-Json
            $sharedDbPassed = ($directResponse.StatusCode -eq 200) -and (-not [string]::IsNullOrWhiteSpace([string]$directSlot.slotCode))
            Record-Test "DATABASE" "Cross_instance_READ" $sharedDbPassed "Created on $createPort, read directly on $otherPort"
        } catch {
            Record-Test "DATABASE" "Cross_instance_READ" $false "Created on $createPort, direct read on $otherPort failed"
        }
    } else {
        Record-Test "DATABASE" "Cross_instance_READ" $false "CREATE did not report a recognized instance header"
    }

    try {
        $deleteResponse = Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots/$createdId" -Method Delete -Headers $authHeaders -TimeoutSec 15
        $deleteStatus = [int]$deleteResponse.StatusCode
        $missingStatusAfterDelete = Get-HttpStatus { Invoke-WebRequest -UseBasicParsing -Uri "$gateway/api/yard/slots/$createdId" -Headers $authHeaders -TimeoutSec 15 }
        Record-Test "CRUD" "DELETE" (($deleteStatus -eq 204) -and ($missingStatusAfterDelete -eq 404)) "HTTP $deleteStatus; follow-up HTTP $missingStatusAfterDelete"
    } catch {
        $deleteStatus = 0
        if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
            $deleteStatus = [int]$_.Exception.Response.StatusCode.value__
        }
        Record-Test "CRUD" "DELETE" ($deleteStatus -eq 204) "HTTP $deleteStatus"
    }
}

Write-Host ""
Write-Host "DISTRIBUTION REPORT"
Write-Host "Total requests: 20"
Write-Host "Requests handled by 8083: $received8083"
Write-Host "Requests handled by 8086: $received8086"

$failed = @($results.Values | Where-Object { -not $_.Passed })
Write-Host ""
Write-Host ("FINAL_SUMMARY PASS={0} FAIL={1}" -f ($results.Count-$failed.Count), $failed.Count)
if ($failed.Count -gt 0) {
    Write-Host "FAILED TESTS:" 
    foreach ($failure in $failed) { Write-Host ("- {0}/{1}: {2}" -f $failure.Category,$failure.Name,$failure.Detail) }
    exit 1
}
exit 0
