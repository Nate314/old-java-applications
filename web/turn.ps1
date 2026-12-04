# Checks, in headless Chrome over the DevTools protocol (web/cdp.ps1), what an installed app (?embed&full as the page
# itself) does when its phone is turned (followFrame in src/runtime/screen-floor.ts): an app nobody has touched
# starts again in its other layout by itself; a touched one goes on and asks with a toast that stays until answered (start-again.tsx), the toast goes when the
# phone is turned back, a newer build found meanwhile joins the same toast, and its Start again button restarts the app. A press on the
# installed app's Menu tab is no touch, and the app is drawn clear of the question while it is up. Prints one PASS or FAIL line per step and exits 1
# when any fails. Sound is off (--mute-audio, new AudioContexts suspended) and Chrome's profile is a throwaway folder
# under -ProfileRoot. Build first, then run from the repo root:
#   ./web/turn.ps1 -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch   (no defaults for these three)
# Both ways up the app must be drawn the same size with the question up as with it closed, and on its side the
# question must be beside the app (round 91, screen-floor.ts). WindowsE (data-shell) fails "on its side, the app is
# drawn clear of the question", as it did before round 91.
# -App picks the app (NumberGuess by default). Windows could not be checked before round 92 (the step's press in the
# middle of the screen landed on its Windows key, which opens NathaNOS); with its dock it runs, and fails the last
# step, "and every window is still on the screen": a data-shell page's screen is not kept (screenFloor), so the dock
# stays where the other way up put it, off the screen, until Start again is pressed.
# CircleSpawner places its own windows: since round 90 the screen it placed them on is kept while it runs
# (keepScreenFloor), so they are all still on a screen turned on its side (the last step, question closed).
param(
    [string]$App = 'NumberGuess',
    [int]$Port = $(throw '-Port is required (no default: two runs must never share a port)'),
    [int]$DebugPort = $(throw '-DebugPort is required (no default: two runs must never share a port)'),
    [string]$Chrome = "$env:ProgramFiles\Google\Chrome\Application\chrome.exe",
    [string]$Site = (Join-Path $PSScriptRoot 'target/site'),
    [string]$ProfileRoot = $(throw '-ProfileRoot is required (no default: keep Chrome profiles in your own scratch folder)'),
    [string]$Shots   # a folder: saves a picture of the toast upright and on its side there
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'cdp.ps1')
New-Item -ItemType Directory -Force $ProfileRoot | Out-Null
$ProfileRoot = (New-Object -ComObject Scripting.FileSystemObject).GetFolder($ProfileRoot).ShortPath   # see smoke.ps1

# Runs in every page before its own scripts: no sound, and a count of the times the page has loaded in this tab.
$Guard = @'
(function () {
  ['AudioContext', 'webkitAudioContext'].forEach(function (n) {
    var A = window[n]; if (!A) return;
    window[n] = function (o) { var c = new A(o); c.suspend(); c.resume = function () { return Promise.resolve(); }; return c; };
    window[n].prototype = A.prototype;
  });
  if (location.protocol === 'http:') sessionStorage.setItem('turn.loads', String(+(sessionStorage.getItem('turn.loads') || 0) + 1));
})();
'@
$Loads = "+sessionStorage.getItem('turn.loads')"
$Up = "!!document.querySelector('#desktop > *')"
$Toast = "!!document.querySelector('.shim-toast:not(.gone) button.shim-toast-go')"
# The question is up and nothing the app shows meets it (the app is drawn in the room above it, or beside it: screen-floor.ts).
$Clear = "(function () { var t = document.querySelector('.shim-toast.stay'), a = document.getElementById('desktop').children; if (!t) return false;" +
    " var q = t.getBoundingClientRect(), one = document.documentElement.hasAttribute('data-full-one'), n = 0;" +   # a lone window shows only its content (stage.ts fullBox)
    " for (var i = 0; i < a.length; i++) { var w = one && [].find.call(a[i].children, function (c) { return !c.classList.contains('titlebar') && c.offsetWidth > 0; }) || a[i]," +
    " r = w.getBoundingClientRect(); if (!r.width) continue; n++; if (r.bottom > q.top + 0.5 && r.right > q.left + 0.5 && r.left < q.right - 0.5 && r.top < q.bottom - 0.5) return false; } return n > 0; })()"
# Every window the app shows is wholly on the screen.
$Inside = "(function () { var a = document.getElementById('desktop').children, n = 0; for (var i = 0; i < a.length; i++) { var r = a[i].getBoundingClientRect(); if (!r.width) continue; n++;" +
    " if (r.left < -0.5 || r.top < -0.5 || r.right > innerWidth + 0.5 || r.bottom > innerHeight + 0.5) return false; } return n > 0; })()"
# The size of the box around what the app shows, in whole pixels ('' when nothing shows).
$Drawn = "(function () { var a = document.getElementById('desktop').children, one = document.documentElement.hasAttribute('data-full-one'), x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;" +
    " for (var i = 0; i < a.length; i++) { var w = one && [].find.call(a[i].children, function (c) { return !c.classList.contains('titlebar') && c.offsetWidth > 0; }) || a[i]," +
    " r = w.getBoundingClientRect(); if (!r.width) continue; x0 = Math.min(x0, r.left); y0 = Math.min(y0, r.top); x1 = Math.max(x1, r.right); y1 = Math.max(y1, r.bottom); }" +
    " return x1 < x0 ? '' : Math.round(x1 - x0) + 'x' + Math.round(y1 - y0); })()"
$Room = "getComputedStyle(document.documentElement).getPropertyValue('--ask-h')"

function Wait-For([string]$expr, [int]$ms = 8000) {
    for ($i = 0; $i -lt $ms / 200; $i++) { Start-Sleep -Milliseconds 200; try { if (Invoke-Js $expr) { return $true } } catch { } }
    $false
}
function Turn([bool]$upright) {
    $w, $h = if ($upright) { 390, 800 } else { 800, 390 }
    Invoke-Cdp 'Emulation.setDeviceMetricsOverride' @{ width = $w; height = $h; deviceScaleFactor = 1; mobile = $true } | Out-Null
}
function Save-Shot([string]$name) {
    if (-not $Shots) { return }
    New-Item -ItemType Directory -Force $Shots | Out-Null
    [IO.File]::WriteAllBytes((Join-Path $Shots "$name.png"), [Convert]::FromBase64String((Invoke-Cdp 'Page.captureScreenshot' @{ format = 'png' }).data))
}
$script:failed = $false
function Check([string]$name, [bool]$ok) {
    Write-Host ("{0}  {1}" -f $(if ($ok) { 'PASS' } else { 'FAIL' }), $name)
    if (-not $ok) { $script:failed = $true }
}

$session = Start-Headless $Site $Port $DebugPort $Chrome 'turn' -Width 390 -Height 800 -ProfileRoot $ProfileRoot
try {
    Invoke-Cdp 'Page.enable' | Out-Null
    Invoke-Cdp 'Page.addScriptToEvaluateOnNewDocument' @{ source = $Guard } | Out-Null
    Turn $true
    Check "$App starts upright" (Open-App "http://127.0.0.1:$Port/$App/index.html?embed&full" $Up)
    $wide = 'document.getElementById("desktop").clientWidth >= 600'
    Check 'upright is the phone layout' (-not (Invoke-Js $wide))

    Send-Click 195 12   # the installed app's Menu tab (own-menu.tsx), in its strip above the app: no press on the app
    Check 'a press on the Menu tab opens the menu' (Wait-For "!!document.querySelector('.shim-appmenu')" 3000)
    Send-Key 'Escape'
    Check 'Escape closes it' (Wait-For "!document.querySelector('.shim-appmenu')" 3000)

    Turn $false
    Check 'untouched (the menu is no touch): turned on its side, it starts again by itself' (Wait-For "$Loads === 2 && $Up")
    Check 'on its side is the desktop layout' ([bool](Invoke-Js $wide))

    Send-Click 400 195   # a press on the app: from here a restart could lose something
    Turn $true
    Check 'touched: turned upright, it asks with a toast' (Wait-For $Toast)
    Check 'touched: it did not start again' ((Invoke-Js $Loads) -eq 2)
    Check 'upright, the app is drawn clear of the question' (Wait-For $Clear 3000)
    Start-Sleep -Milliseconds 600; $asked = Invoke-Js $Drawn
    Save-Shot 'toast-upright'
    Start-Sleep -Seconds 10   # a toast that is no question fades after 9
    Check 'ten seconds on, it is still asking' ([bool](Invoke-Js $Toast))

    Turn $false
    Check 'turned back: the toast goes' (Wait-For "!document.querySelector('.shim-toast')")
    Check 'turned back: it did not start again' ((Invoke-Js $Loads) -eq 2)
    Check 'turned back: the app has the whole screen again' (Wait-For "$Room === '0px'" 3000)

    Turn $true
    Check 'turned again: it asks again' (Wait-For $Toast)
    Invoke-Js "document.querySelector('.shim-toast.stay button:not(.shim-toast-go)').click()" | Out-Null   # its x
    Check 'closed, the question gives its room back' (Wait-For "$Room === '0px'" 3000)
    Start-Sleep -Milliseconds 600   # the windows are fitted again within 250 ms
    $free = Invoke-Js $Drawn
    Check "upright, the question cost the app no size (asked $asked, closed $free)" ($asked -and $asked -eq $free)
    Turn $false
    Start-Sleep -Seconds 1
    Turn $true
    Check 'turned there and back: it asks again' (Wait-For $Toast)
    Invoke-Js "document.querySelector('.shim-toast button.shim-toast-go').click()" | Out-Null
    Check 'Start again restarts it' (Wait-For "$Loads === 3 && $Up")
    Check 'and it is in the phone layout' (-not (Invoke-Js $wide))

    Invoke-Js 'document.body.dispatchEvent(new KeyboardEvent("keydown", { key: "a", bubbles: true }))' | Out-Null   # as the on-screen keys send one
    Turn $false
    Check 'a key counts as a touch' (Wait-For $Toast)
    Check 'on its side, the app is drawn clear of the question' (Wait-For $Clear 3000)
    if (-not (Invoke-Js "document.body.hasAttribute('data-shell')")) {   # a pretend Windows page is not fitted round the question (WindowsE fails the step above)
        Check 'on its side, the question is beside the app' ([bool](Invoke-Js "document.documentElement.hasAttribute('data-ask-side')"))
    }
    Save-Shot 'toast-on-its-side'

    # The worker's word of a newer build (launch-newer.tsx), sent here by hand, with the screen's question still up.
    if (Invoke-Js '!!navigator.serviceWorker.controller') {
        $Title = "[].map.call(document.querySelectorAll('.shim-toast:not(.gone) strong'), function (s) { return s.textContent; }).join('|')"
        Invoke-Js 'navigator.serviceWorker.dispatchEvent(new MessageEvent("message", { data: { oldjavaNewer: true } }))' | Out-Null
        Check 'a newer build joins the same question' ((Invoke-Js $Title) -eq 'A newer version is ready')
        Save-Shot 'toast-both'
        Turn $true
        Start-Sleep -Seconds 1
        Check 'turned back: the newer build is still offered' ((Invoke-Js $Title) -eq 'A newer version is ready')
        Check 'and nothing started again' ((Invoke-Js $Loads) -eq 3)
    } else { Check 'the page has its service worker (for the newer build step)' $false }

    # Closed with its x, the question is gone and the app goes on in the layout it has: all of it must still show.
    Turn $false
    Check 'on its side again, it asks about the screen' (Wait-For "/fits/.test((document.querySelector('.shim-toast.stay:not(.gone) .shim-toast-text') || {}).textContent)")
    Wait-For $Clear 3000 | Out-Null
    Start-Sleep -Milliseconds 600; $asked = Invoke-Js $Drawn
    Invoke-Js "document.querySelector('.shim-toast.stay button:not(.shim-toast-go)').click()" | Out-Null
    Check 'closed, the question gives its room back' (Wait-For "$Room === '0px'" 3000)
    Start-Sleep -Milliseconds 600
    $free = Invoke-Js $Drawn
    Check "on its side, the question cost the app no size (asked $asked, closed $free)" ($asked -and $asked -eq $free)
    if (-not (Invoke-Js "document.documentElement.hasAttribute('data-full-one')")) {   # a lone window is fitted by its content (stage.ts fullBox)
        Check 'and every window is still on the screen' (Wait-For $Inside 3000)
    }
} finally {
    Stop-Headless $session
}
exit [int]$script:failed   # always set: taskkill in Stop-Headless leaves its own exit code behind
