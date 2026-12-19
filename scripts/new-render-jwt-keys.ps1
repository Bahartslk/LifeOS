<#
.SYNOPSIS
    Generates a NEW RS256 key pair for the Render deployment and hands it over
    through the clipboard only.

.DESCRIPTION
    - The keys are generated in memory (Node.js crypto, RSA 2048, PKCS#8 / SPKI
      PEM) and checked by signing and verifying a test message.
    - Each key is copied as ONE line with its line breaks written as \n, so
      Render's single-line value field cannot break it; the backend turns the
      \n escapes back into line breaks when it reads the key.
    - Nothing is printed and nothing is written to disk: the private key is put
      on the clipboard, you paste it into Render, press Enter, then the public
      key follows. The clipboard is cleared at the end.
    - Clipboard entries are marked to stay out of Windows clipboard history
      (Win+V) and cloud clipboard sync.
    - backend/.env is never read or changed: the local keys stay as they are.

    Paste the values into the Render service's Environment page:
      1. JWT_ACCESS_TOKEN_PRIVATE_KEY
      2. JWT_ACCESS_TOKEN_PUBLIC_KEY

    See docs/17-deployment-guide.md#jwt-keys-for-render.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\new-render-jwt-keys.ps1
#>

$ErrorActionPreference = 'Stop'

if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    throw 'Node.js was not found on PATH. Install it (the backend needs it anyway) and run again.'
}

# Read from stdin so no quoting is lost on the way to node. It writes one JSON
# line to stdout, which is captured into a variable below and never shown.
$generator = @'
const crypto = require('crypto');
const { privateKey, publicKey } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
  publicKeyEncoding: { type: 'spki', format: 'pem' },
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
});
const message = Buffer.from('lifeos-render-key-check');
const signature = crypto.sign('sha256', message, privateKey);
if (!crypto.verify('sha256', message, publicKey, signature)) {
  console.error('The generated key pair failed its sign/verify check.');
  process.exit(1);
}
// One line per key, line breaks written as \n: a single-line dashboard field
// cannot mangle it, and the backend turns the escapes back into line breaks
// (parsePemKey in backend/src/config/configuration.ts).
const oneLine = (pem) => pem.trim().replace(/\n/g, '\\n');
process.stdout.write(JSON.stringify({ privateKey: oneLine(privateKey), publicKey: oneLine(publicKey) }));
'@

$output = $generator | node -
if ($LASTEXITCODE -ne 0 -or -not $output) {
    throw 'Key generation failed.'
}
$keys = ($output -join "`n") | ConvertFrom-Json
$output = $null

$canUseFormsClipboard = [Threading.Thread]::CurrentThread.GetApartmentState() -eq 'STA'
if ($canUseFormsClipboard) {
    Add-Type -AssemblyName System.Windows.Forms
}

function Set-SecretClipboard([string] $text) {
    if (-not $canUseFormsClipboard) {
        Set-Clipboard -Value $text
        return
    }
    $zero = [byte[]](0, 0, 0, 0)
    $data = New-Object System.Windows.Forms.DataObject
    $data.SetData([System.Windows.Forms.DataFormats]::UnicodeText, $text)
    $data.SetData('ExcludeClipboardContentFromMonitorProcessing', (New-Object IO.MemoryStream (, $zero)))
    $data.SetData('CanIncludeInClipboardHistory', (New-Object IO.MemoryStream (, $zero)))
    $data.SetData('CanUploadToCloudClipboard', (New-Object IO.MemoryStream (, $zero)))
    [System.Windows.Forms.Clipboard]::SetDataObject($data, $true)
}

function Clear-SecretClipboard {
    if ($canUseFormsClipboard) {
        [System.Windows.Forms.Clipboard]::Clear()
    } else {
        Set-Clipboard -Value ' '
    }
}

try {
    if (-not $canUseFormsClipboard) {
        Write-Warning 'This shell cannot hide clipboard entries from Windows clipboard history. If Win+V history is on, delete the two entries afterwards.'
    }

    Write-Host 'A new RS256 key pair was generated and checked (sign/verify OK).'
    Write-Host ''

    Set-SecretClipboard $keys.privateKey
    Write-Host '1/2  The PRIVATE key is on the clipboard.'
    Write-Host '     Paste it in Render as JWT_ACCESS_TOKEN_PRIVATE_KEY.'
    Read-Host '     Press Enter when done' | Out-Null

    Set-SecretClipboard $keys.publicKey
    Write-Host '2/2  The PUBLIC key is on the clipboard.'
    Write-Host '     Paste it in Render as JWT_ACCESS_TOKEN_PUBLIC_KEY.'
    Read-Host '     Press Enter when done' | Out-Null
}
finally {
    Clear-SecretClipboard
    $keys = $null
    [GC]::Collect()
    Write-Host 'Clipboard cleared. The keys exist only in Render now.'
}
