# Checks, in headless Chrome over the DevTools protocol (web/cdp.ps1), when an app holds the screen awake
# (src/runtime/awake.ts): Clock, made to be watched, holds a screen wake lock while it draws, however long it is left
# alone, lets go while its page is hidden and asks again when it is back; Minesweeper lets go once its board is still; a
# toy that moves (Sprite Floaty Stars) holds one until nobody has pressed anything for ten minutes, and a press brings
# it back; an app in a frame asks for none. The page's wake lock is a stand-in that counts (no real one is held), its
# clock can be told to skip ahead, and "hidden" is the page's own document.hidden made to say so. Prints one PASS or
# FAIL line per step and exits 1 when any fails. Sound is off (--mute-audio, new AudioContexts suspended) and Chrome's
# profile is a throwaway folder under -ProfileRoot. Build first, then run from the repo root:
#   ./web/awake.ps1 -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch   (no defaults for these three)
param(
    [int]$Port = $(throw '-Port is required (no default: two runs must never share a port)'),
    [int]$DebugPort = $(throw '-DebugPort is required (no default: two runs must never share a port)'),
    [string]$Chrome = "$env:ProgramFiles\Google\Chrome\Application\chrome.exe",
    [string]$Site = (Join-Path $PSScriptRoot 'target/site'),
    [string]$ProfileRoot = $(throw '-ProfileRoot is required (no default: keep Chrome profiles in your own scratch folder)')
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'cdp.ps1')
New-Item -ItemType Directory -Force $ProfileRoot | Out-Null
$ProfileRoot = (New-Object -ComObject Scripting.FileSystemObject).GetFolder($ProfileRoot).ShortPath   # see smoke.ps1

# Runs in every page and frame before its own scripts: no sound, a wake lock that only counts (__wake), a clock that
# skips ahead by __skip ms, and a document.hidden that says yes while __hidden is set.
$Guard = @'
(function () {
  ['AudioContext', 'webkitAudioContext'].forEach(function (n) {
    var A = window[n]; if (!A) return;
    window[n] = function (o) { var c = new A(o); c.suspend(); c.resume = function () { return Promise.resolve(); }; return c; };
    window[n].prototype = A.prototype;
  });
  var w = window.__wake = { asks: 0, held: 0, kind: '' };
  Object.defineProperty(navigator, 'wakeLock', { configurable: true, value: { request: function (kind) {
    var lock = new EventTarget(), out = false;
    lock.release = function () { if (!out) { out = true; w.held--; lock.dispatchEvent(new Event('release')); } return Promise.resolve(); };
    w.asks++; w.held++; w.kind = kind;
    return Promise.resolve(lock);
  } } });
  var now = performance.now.bind(performance);
  window.__skip = 0;
  performance.now = function () { return now() + window.__skip; };
  var hidden = Object.getOwnPropertyDescriptor(Document.prototype, 'hidden').get;
  Object.defineProperty(document, 'hidden', { configurable: true, get: function () { return !!window.__hidden || hidden.call(document); } });
})();
'@
$Up = "!!document.querySelector('#desktop > *')"
$Held = '__wake.held === 1'
$Free = '__wake.held === 0'

function Wait-For([string]$expr, [int]$ms = 15000) {
    for ($i = 0; $i -lt $ms / 200; $i++) { Start-Sleep -Milliseconds 200; try { if (Invoke-Js $expr) { return $true } } catch { } }
    $false
}
$script:failed = $false
function Check([string]$name, [bool]$ok) {
    Write-Host ("{0}  {1}" -f $(if ($ok) { 'PASS' } else { 'FAIL' }), $name)
    if (-not $ok) { $script:failed = $true }
}
function App([string]$id) { "http://127.0.0.1:$Port/$id/index.html?embed&full" }
$Later = '__skip += 11 * 60000'   # eleven minutes on, with nobody there

$session = Start-Headless $Site $Port $DebugPort $Chrome 'awake' -Width 390 -Height 800 -ProfileRoot $ProfileRoot
try {
    Invoke-Cdp 'Page.enable' | Out-Null
    Invoke-Cdp 'Page.addScriptToEvaluateOnNewDocument' @{ source = $Guard } | Out-Null

    Check 'Clock starts' (Open-App (App 'Clock') $Up)
    Check 'Clock, drawing: it holds the screen awake' (Wait-For "$Held && __wake.kind === 'screen'")
    Invoke-Js $Later | Out-Null
    Start-Sleep -Seconds 7
    Check 'Clock, left alone for 11 minutes: it still does' ([bool](Invoke-Js $Held))
    Invoke-Js '__hidden = true' | Out-Null
    Check 'Clock, its page hidden: it lets go' (Wait-For $Free)
    Invoke-Js '__hidden = false' | Out-Null
    Check 'Clock, back in view: it holds again' (Wait-For $Held)

    Check 'Minesweeper starts' (Open-App (App 'Minesweeper') $Up)
    Check 'Minesweeper, drawing its board: it holds the screen awake' (Wait-For $Held)
    Invoke-Js '__skip += 35000' | Out-Null
    Check 'Minesweeper, a still board 35 seconds on: it lets go' (Wait-For $Free)
    Start-Sleep -Seconds 7
    Check 'and does not ask again' ((Invoke-Js '__wake.asks') -eq 1)

    Check 'Sprite Floaty Stars starts' (Open-App (App 'SpriteFloatyStars') $Up)
    Check 'Sprite Floaty Stars, moving: it holds the screen awake' (Wait-For $Held)
    Invoke-Js $Later | Out-Null
    Check 'left alone for 11 minutes: it lets go' (Wait-For $Free)
    Invoke-Js 'document.body.dispatchEvent(new KeyboardEvent("keydown", { key: "a", bubbles: true }))' | Out-Null   # as the on-screen keys send one
    Check 'a key says someone is there: it holds again' (Wait-For $Held)

    Check 'the home page opens' (Open-App "http://127.0.0.1:$Port/index.html" 'document.readyState === "complete"')
    Invoke-Js 'var f = document.createElement("iframe"); f.id = "awake-frame"; f.src = "Clock/index.html?embed"; document.body.appendChild(f)' | Out-Null
    $inFrame = 'document.getElementById("awake-frame").contentWindow'
    Check 'Clock starts in a frame' (Wait-For "!!$inFrame.document.querySelector('#desktop > *')")
    Start-Sleep -Seconds 12
    Check 'in a frame: neither it nor the page around it asks' ((Invoke-Js "$inFrame.__wake.asks + __wake.asks") -eq 0)
} finally {
    Stop-Headless $session
}
exit [int]$script:failed   # always set: taskkill in Stop-Headless leaves its own exit code behind
