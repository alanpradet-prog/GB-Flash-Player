# GB Flash Player - envoie les cles de signature dans les secrets GitHub, SANS rien taper.
# Utilise GitHub CLI (gh) : installe-le s'il manque, connexion GitHub une fois dans le navigateur.
# (Continue : gh écrit ses messages normaux sur la sortie d'erreur ; avec Stop, Windows PowerShell s'arrêtait)
$ErrorActionPreference = 'Continue'
$repo = 'alanpradet-prog/GB-Flash-Player'
$d = Join-Path $env:USERPROFILE 'GBFP_cles'
$note = Join-Path $d 'MOTS DE PASSE - A GARDER PRECIEUSEMENT.txt'
foreach ($f in @('gbfp-release.jks', 'gbfp-lineage.bin', 'MOTS DE PASSE - A GARDER PRECIEUSEMENT.txt')) {
    if (-not (Test-Path (Join-Path $d $f))) { Write-Host "[!] Fichier manquant : $d\$f"; exit 1 }
}
$debugKs = Join-Path $env:USERPROFILE '.android\debug.keystore'
if (-not (Test-Path $debugKs)) { Write-Host "[!] Cle de debug manquante : $debugKs"; exit 1 }

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    Write-Host "Installation de GitHub CLI (outil officiel de GitHub)..."
    winget install --id GitHub.cli -e --accept-source-agreements --accept-package-agreements
    $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
    if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { Write-Host "[!] GitHub CLI installe : relance ce script."; exit 1 }
}
& gh auth status *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Connexion a GitHub : une page va s'ouvrir, valide avec ton compte GitHub."
    gh auth login --hostname github.com --git-protocol https --web
    if ($LASTEXITCODE -ne 0) { Write-Host "[!] Connexion a GitHub annulee."; exit 1 }
}

function Envoyer($nom, $valeur) {
    gh secret set $nom --repo $repo --body $valeur
    if ($LASTEXITCODE -ne 0) { Write-Host "[!] Echec : $nom"; exit 1 }
    Write-Host "  OK  $nom"
}
$b64 = { param($p) [Convert]::ToBase64String([IO.File]::ReadAllBytes($p)) }
Envoyer 'RELEASE_KEYSTORE_BASE64' (& $b64 (Join-Path $d 'gbfp-release.jks'))
Envoyer 'SIGNING_LINEAGE_BASE64' (& $b64 (Join-Path $d 'gbfp-lineage.bin'))
Envoyer 'DEBUG_KEYSTORE_BASE64' (& $b64 $debugKs)
$ligne = Get-Content $note | Where-Object { $_ -like 'Mot de passe*' } | Select-Object -First 1
$pw = ($ligne -replace '^.*? : ', '').TrimEnd()
if (-not $pw) { Write-Host "[!] Mot de passe introuvable dans le fichier MOTS DE PASSE."; exit 1 }
Envoyer 'RELEASE_KEYSTORE_PASSWORD' $pw
Write-Host ""
Write-Host "Secrets presents sur GitHub :"
gh secret list --repo $repo
