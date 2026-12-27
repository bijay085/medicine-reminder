# One-time setup: creates this app's own signing key and stores it in the repository's Actions secrets.
# Nothing secret is printed. Keep the folder it creates: without it, updates cannot be signed.
$ErrorActionPreference = 'Stop'
$repo = 'bijay085/medicine-reminder'
$folder = 'E:\MedicineReminder Keys'
$keystore = Join-Path $folder 'medicinereminder.jks'
$alias = 'medicinereminder'
$keytool = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'

if (Test-Path $keystore) { throw "$keystore already exists. Not overwriting a signing key." }
gh auth status | Out-Null
if ($LASTEXITCODE) { throw 'Sign in with "gh auth login" first.' }
New-Item -ItemType Directory -Force $folder | Out-Null

$password = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
$env:KS_PASS = $password
try {
    & $keytool -genkeypair -keystore $keystore -storetype PKCS12 -alias $alias -keyalg RSA -keysize 4096 `
        -validity 10000 -dname 'CN=Medicine Reminder' -storepass:env KS_PASS -keypass:env KS_PASS
    if ($LASTEXITCODE) { throw 'keytool failed.' }
} finally { Remove-Item Env:KS_PASS }
Set-Content (Join-Path $folder 'pass.txt') "alias: $alias`npassword: $password"

$secrets = @{
    MEDREMINDER_KEYSTORE_BASE64   = [Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore))
    MEDREMINDER_KEYSTORE_PASSWORD = $password
    MEDREMINDER_KEY_ALIAS         = $alias
    MEDREMINDER_KEY_PASSWORD      = $password
}
foreach ($name in $secrets.Keys) {
    $secrets[$name] | gh secret set $name --repo $repo
    if ($LASTEXITCODE) { throw "Could not set $name." }
}
Write-Host "Done. Back up the folder '$folder' somewhere safe."
