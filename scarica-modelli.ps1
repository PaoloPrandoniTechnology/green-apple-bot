# Scarica i modelli gratuiti che servono al bot (circa 80 MB) e li mette al posto giusto.
# Da questa cartella: powershell -ExecutionPolicy Bypass -File scarica-modelli.ps1
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'          # con la barra Windows PowerShell scarica molto piu' piano
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$assets = Join-Path $PSScriptRoot 'app\src\main\assets'

function Get-Vosk($nome, $cartella, $versione) {
    $dest = Join-Path $assets $cartella
    if (Test-Path (Join-Path $dest 'uuid')) { Write-Host "$cartella c'e' gia'"; return }
    if (Test-Path $dest) { throw "La cartella $dest esiste ma e' incompleta: cancellala e rilancia." }
    Write-Host "Scarico $nome..."
    $tmp = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid())
    New-Item -ItemType Directory $tmp | Out-Null
    try {
        Invoke-WebRequest "https://alphacephei.com/vosk/models/$nome.zip" -OutFile "$tmp\m.zip" -UseBasicParsing
        Expand-Archive "$tmp\m.zip" "$tmp\m"
        Move-Item "$tmp\m\$nome" $dest
        [IO.File]::WriteAllText((Join-Path $dest 'uuid'), $versione)     # per ultimo: dice all'app che il modello e' completo
    } finally { Remove-Item $tmp -Recurse -Force }
}

function Get-Viso($percorso, $nome) {
    $dest = Join-Path $assets "volti\$nome"
    if (Test-Path $dest) { Write-Host "volti\$nome c'e' gia'"; return }
    Write-Host "Scarico $nome..."
    New-Item -ItemType Directory -Force (Split-Path $dest) | Out-Null
    Invoke-WebRequest "https://github.com/opencv/opencv_zoo/raw/main/models/$percorso" -OutFile "$dest.tmp" -UseBasicParsing
    Move-Item "$dest.tmp" $dest -Force
}

Get-Vosk 'vosk-model-small-it-0.22' 'modello-it' '0.22'
Get-Vosk 'vosk-model-spk-0.4' 'modello-voci' '0.4'
Get-Viso 'face_detection_yunet/face_detection_yunet_2023mar.onnx' 'trova.onnx'
Get-Viso 'face_recognition_sface/face_recognition_sface_2021dec_int8.onnx' 'riconosce.onnx'
Get-Viso 'object_detection_nanodet/object_detection_nanodet_2022nov.onnx' 'oggetti.onnx'

# I rumori della guardia: YAMNet di Google va convertito. Serve Python con numpy e onnx (python -m pip install numpy onnx); senza, il bot funziona ma non riconosce i rumori.
$suoni = Join-Path $assets 'volti\suoni.onnx'
if (Test-Path $suoni) { Write-Host "volti\suoni.onnx c'e' gia'" } else {
    $tfl = Join-Path ([IO.Path]::GetTempPath()) "yamnet-$([guid]::NewGuid()).tflite"
    try {
        Invoke-WebRequest 'https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite' -OutFile $tfl -UseBasicParsing
        if ((Get-FileHash $tfl -Algorithm SHA256).Hash -ne '4D8B4A53282DC83EF04E3E7DBC4FBC98082E34E44ED798E16C3A0CDD4C584FAF') { throw 'YAMNet scaricato non e'' quello atteso.' }
        & python (Join-Path $PSScriptRoot 'strumenti\converti-suoni.py') $tfl $suoni
        if ($LASTEXITCODE -ne 0) { throw 'conversione non riuscita: installa numpy e onnx.' }
    } catch { Write-Warning "Rumori non disponibili: $_" } finally { Remove-Item $tfl -Force -ErrorAction SilentlyContinue }
}
Write-Host 'Fatto: i modelli sono al loro posto.'
