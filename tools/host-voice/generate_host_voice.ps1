<#
.SYNOPSIS
  Maakt een stem voor de regels die de KMC-host heeft uitgesproken, als geluiden voor de resourcepack.

.DESCRIPTION
  1. Zet host.voice.record: true in config.yml (staat standaard aan) en laat de host praten: /kmcauto start, of de demo's
     /kmchost lore, /kmchost opening, /kmchost intro <game> ... Elke VASTE regel (zonder naam of getal uit de game) komt in
     plugins/KMCCore/host-voice/lines.txt als:   <id> <TAB> <taal> <TAB> <tekst>
  2. Draai dit script. Voor elke regel zonder geluid maakt het (met de spraak van Windows) plugins/KMCCore/pack/sounds/host_<id>.ogg
  3. In het spel: /kmcmusic pack build, zet host.voice.enabled: true en /kmchost reload. De host speelt nu het geluid van elke regel die hij heeft.
  Regels met een spelersnaam, score of ander wisselend stuk blijven tekst: die kun je niet vooraf opnemen.

.PARAMETER PluginFolder
  De map plugins\KMCCore van de server (met host-voice\lines.txt en pack\sounds).

.PARAMETER Force
  Maak de geluiden opnieuw, ook als ze al bestaan.

.PARAMETER VoiceName
  Naam van een geïnstalleerde Windows-stem (zie -ListVoices). Standaard: de eerste stem van de taal van de regel (nl of en).

.PARAMETER ListVoices
  Toon de geïnstalleerde stemmen en stop.

.NOTES
  Nodig: ffmpeg in het pad (zet .wav om naar .ogg). Installeren: winget install Gyan.FFmpeg
  Een Nederlandse stem komt met het Nederlandse taalpakket van Windows (Instellingen > Tijd en taal > Taal en regio > Nederlands > Spraak).

.EXAMPLE
  .\generate_host_voice.ps1 -PluginFolder C:\server\plugins\KMCCore
#>
param(
    [Parameter(Mandatory = $true)][string]$PluginFolder,
    [switch]$Force,
    [string]$VoiceName = "",
    [switch]$ListVoices
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Speech
$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer

if ($ListVoices) {
    $synth.GetInstalledVoices() | ForEach-Object { "{0}  ({1})" -f $_.VoiceInfo.Name, $_.VoiceInfo.Culture.Name }
    exit 0
}

if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue)) {
    Write-Error "ffmpeg is niet gevonden in het pad. Installeer het met: winget install Gyan.FFmpeg (en open daarna een nieuw venster)."
}

$linesFile = Join-Path $PluginFolder "host-voice\lines.txt"
if (-not (Test-Path $linesFile)) { Write-Error "Geen $linesFile - laat de host eerst praten met host.voice.record: true." }
$sounds = Join-Path $PluginFolder "pack\sounds"
New-Item -ItemType Directory -Force -Path $sounds | Out-Null

# lines.txt: <id> TAB <taal> TAB <tekst>, zonder dubbele ids
$seen = @{}
$lines = New-Object System.Collections.ArrayList
foreach ($raw in [System.IO.File]::ReadAllLines($linesFile, [System.Text.Encoding]::UTF8)) {
    $parts = $raw -split "`t", 3
    if ($parts.Count -eq 3 -and $parts[0] -and -not $seen.ContainsKey($parts[0])) {
        $seen[$parts[0]] = $true
        [void]$lines.Add([pscustomobject]@{ Id = $parts[0]; Lang = $parts[1]; Text = $parts[2] })
    }
}

$todo = @($lines | Where-Object { $Force -or -not (Test-Path (Join-Path $sounds ("host_" + $_.Id + ".ogg"))) })
Write-Host ("{0} regels, {1} te maken" -f $lines.Count, $todo.Count)

$made = 0; $failed = 0; $n = 0; $warned = @{}
$tmp = Join-Path ([System.IO.Path]::GetTempPath()) ("kmc-voice-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Force -Path $tmp | Out-Null
try {
    foreach ($line in $todo) {
        $n++
        $dst = Join-Path $sounds ("host_" + $line.Id + ".ogg")
        $wav = Join-Path $tmp ($line.Id + ".wav")
        try {
            if ($VoiceName) {
                $synth.SelectVoice($VoiceName)
            } else {
                $voice = $synth.GetInstalledVoices() | Where-Object { $_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq $line.Lang } | Select-Object -First 1
                if ($voice) { $synth.SelectVoice($voice.VoiceInfo.Name) }
                elseif (-not $warned.ContainsKey($line.Lang)) {
                    $warned[$line.Lang] = $true
                    Write-Warning ("Geen Windows-stem voor taal '" + $line.Lang + "': de standaardstem leest de tekst voor, dat klinkt vreemd. Installeer een stem of geef -VoiceName.")
                }
            }
            $synth.SetOutputToWaveFile($wav)
            $synth.Speak($line.Text)
            $synth.SetOutputToNull()
            & ffmpeg -y -loglevel error -i $wav -ac 1 -ar 44100 -c:a libvorbis -q:a 4 $dst
            if ($LASTEXITCODE -ne 0) { throw "ffmpeg gaf code $LASTEXITCODE" }
            $made++
            $short = if ($line.Text.Length -gt 60) { $line.Text.Substring(0, 60) } else { $line.Text }
            Write-Host ("[{0}/{1}] {2}  {3}" -f $n, $todo.Count, $line.Id, $short)
        } catch {
            $failed++
            Write-Warning ("[{0}/{1}] MISLUKT {2}: {3}" -f $n, $todo.Count, $line.Id, $_.Exception.Message)
        }
    }
} finally {
    $synth.Dispose()
    Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
}
Write-Host ("klaar: {0} gemaakt, {1} mislukt. Nu in het spel: /kmcmusic pack build" -f $made, $failed)
