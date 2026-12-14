param(
    [Parameter(Mandatory=$true)][string]$BaseUrl,
    [string]$CredentialsPath = (Join-Path (Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))) '.env.render.local')
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$settings = @{}
Get-Content -LiteralPath $CredentialsPath -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^([^#=]+)=(.*)$') { $settings[$matches[1]] = $matches[2] }
}
$http = New-Object System.Net.Http.HttpClient
$http.Timeout = [TimeSpan]::FromSeconds(45)
function Call-Api([string]$Method, [string]$Path, $Body, [string]$Token = '') {
    $request = New-Object System.Net.Http.HttpRequestMessage
    $request.Method = New-Object System.Net.Http.HttpMethod($Method)
    $request.RequestUri = $BaseUrl.TrimEnd('/') + $Path
    $request.Headers.Add('X-Correlation-Id', 'defense-check-' + [guid]::NewGuid().ToString('N'))
    if ($Token) { $request.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $Token) }
    if ($null -ne $Body) { $request.Content = New-Object System.Net.Http.StringContent(($Body | ConvertTo-Json -Compress), [Text.Encoding]::UTF8, 'application/json') }
    try {
        $response = $http.SendAsync($request).GetAwaiter().GetResult()
        try {
            $content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            $json = $null
            if ($content -and $response.Content.Headers.ContentType.MediaType -match '(?:/|\+)json$') { $json = $content | ConvertFrom-Json }
            [pscustomobject]@{Status=[int]$response.StatusCode; Json=$json; Text=$content}
        } finally { $response.Dispose() }
    } finally { $request.Dispose() }
}
function Require-Status($Response, [int]$Expected, [string]$Action) {
    if ($Response.Status -ne $Expected) { throw "$Action expected $Expected, got $($Response.Status)" }
    Write-Output "$Action : $Expected"
}
try {
    $health = Call-Api GET '/actuator/health' $null
    Require-Status $health 200 'Health'
    if ($health.Json.status -ne 'UP') { throw 'Health is not UP' }
    $info = Call-Api GET '/actuator/info' $null
    Require-Status $info 200 'Info'
    if ($info.Json.app.environment -ne 'prod') { throw 'Expected prod profile' }
    if ($info.Json.app.'registration-enabled' -ne $true) { throw 'Public registration is not enabled' }
    Require-Status (Call-Api GET '/' $null) 200 'Frontend'
    $tokens = @{}
    foreach ($role in @('CLIENT','STAFF','ADMIN')) {
        $login = Call-Api POST '/api/v1/auth/login' @{username=$settings["QORGAU_${role}_USERNAME"];password=$settings["QORGAU_${role}_PASSWORD"]}
        Require-Status $login 200 "$role login"
        if ($login.Json.expiresIn -ne 900) { throw 'Unexpected token lifetime' }
        $tokens[$role] = $login.Json.accessToken
        Require-Status (Call-Api GET '/api/me' $null $tokens[$role]) 200 "$role identity"
    }
    Require-Status (Call-Api POST '/api/v1/auth/login' @{username=$settings.QORGAU_CLIENT_USERNAME;password=$settings.QORGAU_CLIENT_PASSWORD}) 200 'Repeated CLIENT login'
    foreach ($endpoint in @('env','beans','heapdump','shutdown','metrics')) {
        Require-Status (Call-Api GET "/actuator/$endpoint" $null) 404 "Anonymous actuator/$endpoint"
        Require-Status (Call-Api GET "/actuator/$endpoint" $null $tokens.CLIENT) 404 "Authenticated actuator/$endpoint"
    }
    Require-Status (Call-Api POST '/api/v1/auth/login' @{username='client';password='client-dev'}) 401 'Classroom login disabled'
    $catalog = Call-Api GET '/api/v1/catalog' $null
    Require-Status $catalog 200 'Public catalog'
    $key = 'DEFENSE-' + [guid]::NewGuid().ToString('N').Substring(0,12)
    $created = Call-Api POST '/api/v1/appointments' @{businessKey=$key;title='Defense verification consultation'} $tokens.CLIENT
    Require-Status $created 201 'Create consultation'
    $path = '/api/v1/appointments/' + $created.Json.id
    foreach ($role in @('CLIENT','ADMIN')) { Require-Status (Call-Api POST "$path/confirm" $null $tokens[$role]) 403 "$role confirmation denied" }
    $unchanged = Call-Api GET $path $null $tokens.CLIENT
    if ($unchanged.Json.status -ne 'REQUESTED') { throw 'Forbidden action changed the row' }
    $confirmed = Call-Api POST "$path/confirm" $null $tokens.STAFF
    Require-Status $confirmed 200 'STAFF confirms'
    if ($confirmed.Json.status -ne 'CONFIRMED') { throw 'Unexpected confirmed status' }
    Require-Status (Call-Api GET '/api/v1/admin/overview' $null $tokens.ADMIN) 200 'Admin overview'
    Require-Status (Call-Api GET '/api/v1/admin/overview' $null $tokens.CLIENT) 403 'Client admin access denied'
    Write-Output "Production check passed. Demo consultation: $key"
    Write-Output "Deployed revision: $($info.Json.app.revision)"
} finally { $http.Dispose() }
