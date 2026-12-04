package web.rt;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Thin JavaScript interop used by the shim. Kept as raw JS snippets so the shim does not depend on JSO wrapper APIs. */
public final class Js {
    private Js() {
    }

    @JSFunctor
    public interface Callback extends JSObject {
        void call();
    }

    @JSFunctor
    public interface EventCallback extends JSObject {
        void handle(JSObject event);
    }

    // ---- DOM ----

    @JSBody(params = "tag", script = "return document.createElement(tag);")
    public static native JSObject create(String tag);

    @JSBody(params = { "el", "cls" }, script = "el.className = cls;")
    public static native void setClass(JSObject el, String cls);

    @JSBody(params = { "el", "cls", "on" }, script = "el.classList.toggle(cls, on);")
    public static native void toggleClass(JSObject el, String cls, boolean on);

    @JSBody(params = { "parent", "child" }, script = "parent.appendChild(child);")
    public static native void append(JSObject parent, JSObject child);


    @JSBody(params = "el", script = "if (el.parentNode) el.parentNode.removeChild(el);")
    public static native void remove(JSObject el);

    @JSBody(params = { "el", "x", "y", "w", "h" }, script =
            "var _s = el.style; _s.left = x + 'px'; _s.top = y + 'px'; _s.width = w + 'px'; _s.height = h + 'px';")
    public static native void setBounds(JSObject el, int x, int y, int w, int h);

    @JSBody(params = { "el", "name", "value" }, script = "el.style.setProperty(name, value);")
    public static native void style(JSObject el, String name, String value);

    @JSBody(params = { "el", "name" }, script = "el.style.removeProperty(name);")
    public static native void unstyle(JSObject el, String name);

    @JSBody(params = { "el", "text" }, script = "el.textContent = text;")
    public static native void setText(JSObject el, String text);

    /** Swing renders label text that starts with html as HTML. One span keeps it a single item in the flex label. */
    @JSBody(params = { "el", "html" }, script = "el.innerHTML = '<span>' + html + '</span>';")
    public static native void setHtml(JSObject el, String html);

    @JSBody(params = { "el", "name", "value" }, script = "el.setAttribute(name, value);")
    public static native void setAttr(JSObject el, String name, String value);

    @JSBody(params = { "el", "name" }, script = "el.removeAttribute(name);")
    public static native void removeAttr(JSObject el, String name);

    /** A painted panel that takes Tab: in the page's Tab order, as an application (keys go to the app, not a screen reader's browse mode). */
    @JSBody(params = { "el", "on" }, script = "if (on) { el.setAttribute('tabindex', '0'); if (!el.hasAttribute('role')) el.setAttribute('role', 'application'); }"
            + " else if (el.getAttribute('role') === 'application') { el.removeAttribute('role'); el.removeAttribute('tabindex'); }")
    public static native void setTabStop(JSObject el, boolean on);

    /** ARIA ignores a name on a plain div, so a named painted panel (StockChecker's desk) becomes a group. */
    @JSBody(params = { "el" }, script = "if (el.tagName === 'DIV' && !el.hasAttribute('role')) el.setAttribute('role', 'group');")
    public static native void giveNamedRole(JSObject el);

    @JSBody(params = { "el", "on" }, script = "el.disabled = on;")
    public static native void setDisabled(JSObject el, boolean on);

    @JSBody(params = "el", script = "return el.value;")
    public static native String getValue(JSObject el);

    @JSBody(params = { "el", "v" }, script = "el.value = v;")
    public static native void setValue(JSObject el, String v);

    @JSBody(params = "el", script = "return el.selectedIndex;")
    public static native int getSelectedIndex(JSObject el);

    @JSBody(params = { "el", "i" }, script = "el.selectedIndex = i;")
    public static native void setSelectedIndex(JSObject el, int i);

    @JSBody(params = { "el", "text" }, script =
            "var _o = document.createElement('option'); _o.textContent = text; el.appendChild(_o);")
    public static native void addOption(JSObject el, String text);

    /** Puts text on the clipboard: navigator.clipboard, or a hidden text area and the copy command where that is refused. */
    @JSBody(params = "text", script =
            "function _f() { var _a = document.createElement('textarea'); _a.value = text; _a.setAttribute('readonly', '');"
            + " _a.style.position = 'fixed'; _a.style.opacity = '0'; var _o = document.activeElement; document.body.appendChild(_a);"
            + " _a.select(); try { document.execCommand('copy'); } catch (e) { } _a.remove(); if (_o && _o.focus) _o.focus({preventScroll: true}); }"
            + " if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).catch(_f); else _f();")
    public static native void copyText(String text);

    @JSBody(params = "el", script = "el.focus({preventScroll: true});")
    public static native void focus(JSObject el);

    /**
     * Focuses a component drawn as a button, field or list; for any other, drops keyboard focus from the app's widgets.
     * The focus ring shows only when the last input was a key: a button the app focuses after a click (Swing focuses
     * a clicked button) gets no ring, a tile the arrow keys move to does.
     */
    @JSBody(params = "el", script = "if (!window.__shimKeyed) { window.__shimKeyed = { on: false };"
            + " addEventListener('keydown', function () { window.__shimKeyed.on = true; }, true);"
            + " addEventListener('pointerdown', function () { window.__shimKeyed.on = false; }, true); }"
            + " var _k = el.ownerDocument.activeElement;" // the phone Keyboard's box (phone-keys.tsx) keeps the focus, or the phone's keyboard drops
            + " if (_k && _k.classList.contains('shim-keys-box') && !el.matches('input, textarea')) return;"
            + " if (el.matches('button, input, select, textarea, [role=application]')) {"
            // a frame without the keyboard (the home page's player, a docked app) never takes it: el.focus() would pull it in
            + " if (el.ownerDocument.activeElement !== el && el.isConnected && (el.ownerDocument.hasFocus() || !el.ownerDocument.defaultView.frameElement))"
            + " el.focus({preventScroll: true, focusVisible: window.__shimKeyed.on}); return; }"
            + " var _a = el.ownerDocument.activeElement;"
            + " if (_a && _a !== el && _a.closest && _a.closest('.window') && !el.contains(_a) && _a !== el.closest('.window')) _a.blur();")
    public static native void focusComponent(JSObject el);

    /** True when the page has the keyboard and its focus is on el or inside it. */
    @JSBody(params = "el", script = "var _d = el.ownerDocument; return _d.hasFocus() && el.contains(_d.activeElement);")
    public static native boolean focusWithin(JSObject el);

    /** Gives a window itself the page's keyboard focus (no ring), so a screen reader names it and keys are plainly the app's. */
    @JSBody(params = "el", script = "el.setAttribute('tabindex', '-1'); el.focus({preventScroll: true, focusVisible: false});")
    public static native void focusWindow(JSObject el);

    /**
     * True when the page's keyboard focus is free for the app to take: the element's page is focused, nothing on it
     * but the app has the focus (it is on the body, or in an app window), and the screen is not touch-first (a focused field there raises the phone's
     * keyboard). The home page's player is not focused, so it never grabs the keyboard.
     */
    @JSBody(params = "el", script = "var _d = el.ownerDocument; return _d.hasFocus() && (!_d.activeElement || _d.activeElement === _d.body || !!_d.activeElement.closest('.window'))"
            + " && !(window.matchMedia && matchMedia('(pointer: coarse)').matches);")
    public static native boolean pageFocusFree(JSObject el);

    /** Says the text to a screen reader through a polite live region (unseen on the page). */
    @JSBody(params = "text", script = "var _D = window.__shimDoc || document, _r = _D.getElementById('shim-live');"
            + " if (!_r) { _r = document.createElement('div'); _r.id = 'shim-live'; _r.className = 'shim-live';"
            + " _r.setAttribute('aria-live', 'polite'); _r.setAttribute('role', 'status'); _D.body.appendChild(_r); }"
            + " _r.textContent = text;")
    public static native void announce(String text);

    /** True when the event's target is the page itself or inside one of the app's windows, not the page's own controls. */
    @JSBody(params = "e", script = "var _t = e.target; if (!_t) return true; var _d = _t.ownerDocument || document; return _t === _d.body || _t === _d.documentElement"
            + " || !!(_t.closest && _t.closest('.window'));")
    public static native boolean targetIsAppOrPage(JSObject e);

    /** The element remembers its component itself, so a disposed window's components go when its elements do. */
    @JSBody(params = { "el", "c" }, script = "el.__c = c;")
    public static native void setComponent(JSObject el, Object c);

    /** Walks up from a DOM node to the nearest element that belongs to a Java component. */
    @JSBody(params = "node", script =
            "for (var _e = node; _e; _e = _e.parentNode) { if (_e.__c) return _e.__c; } return null;")
    public static native Object componentOf(JSObject node);

    @JSBody(params = { "el", "type", "cb" }, script = "el.addEventListener(type, cb);")
    public static native void listen(JSObject el, String type, EventCallback cb);

    /** Whether doc is where the app's desktop is now (the page's, or Pop out's window's while popped out). */
    @JSBody(params = "doc", script = "return (window.__shimDoc || document) === doc;")
    public static native boolean isShimDoc(JSObject doc);

    @JSBody(params = "doc", script = "return !doc.hidden && doc.hasFocus();")
    public static native boolean shownAndFocused(JSObject doc);

    /** The window a document belongs to: the page's own, or Pop out's Picture-in-Picture window. */
    @JSBody(params = "doc", script = "return doc.defaultView;")
    public static native JSObject viewOf(JSObject doc);

    /**
     * Pop out (boot.js) moves the page desktop into a Picture-in-Picture window and back. While it is there,
     * window.__shimDoc is that window's document, where the desktop, points and the focus are looked up, and boot.js
     * passes the document to window.__shimListen so the app hears its mouse, keys and touches.
     */
    @JSBody(params = "cb", script = "window.__shimListen = cb;")
    public static native void exportListen(EventCallback cb);

    @JSBody(script = "return (window.__shimDoc || document).getElementById('desktop');")
    public static native JSObject desktopElement();

    @JSBody(script = "return document.body;")
    public static native JSObject body();

    @JSBody(script = "return document;")
    public static native JSObject document();


    /** The page desktop's size: on an app page, the stage between the toolbar and the controller. */
    @JSBody(script = "var _D = window.__shimDoc || document, _d = _D.getElementById('desktop');"
            + " return _d && _d.clientWidth ? _d.clientWidth : _D.defaultView.innerWidth;")
    public static native int viewportWidth();

    @JSBody(script = "var _D = window.__shimDoc || document, _d = _D.getElementById('desktop');"
            + " return _d && _d.clientHeight ? _d.clientHeight : _D.defaultView.innerHeight;")
    public static native int viewportHeight();

    /** How far boot.js has scaled the page desktop down to fit the windows on the stage (1 = not scaled). */
    @JSBody(script = "return window.__shimScale || 1;")
    public static native double desktopScale();

    /**
     * Canvas pixels per CSS pixel: devicePixelRatio, or more while boot.js zooms the page desktop up to fit the
     * stage (window.__shimRender), so the paint canvases stay sharp when they are shown bigger.
     */
    @JSBody(script = "return window.__shimRender || window.devicePixelRatio || 1;")
    public static native double pixelRatio();

    @JSBody(params = "el", script = "var _r = el.getBoundingClientRect(); return _r.left;")
    public static native double clientLeft(JSObject el);

    @JSBody(params = "el", script = "var _r = el.getBoundingClientRect(); return _r.top;")
    public static native double clientTop(JSObject el);

    // ---- events ----

    @JSBody(params = "e", script = "return e.target;")
    public static native JSObject target(JSObject e);

    @JSBody(params = "e", script = "return e.clientX;")
    public static native double clientX(JSObject e);

    @JSBody(params = "e", script = "return e.clientY;")
    public static native double clientY(JSObject e);

    @JSBody(params = "e", script = "return e.button;")
    public static native int button(JSObject e);

    // ---- touch (pointer events from fingers and pens; the mouse keeps its mouse events) ----

    @JSBody(params = "e", script = "return !!e.pointerType && e.pointerType !== 'mouse';")
    public static native boolean isTouch(JSObject e);

    @JSBody(params = "e", script = "return e.pointerId;")
    public static native int pointerId(JSObject e);

    /** The element under a pointer event's point (a touch's own target stays the element it went down on). */
    @JSBody(params = "e", script = "return (window.__shimDoc || document).elementFromPoint(e.clientX, e.clientY);")
    public static native JSObject elementAt(JSObject e);

    /** Every element under an event's point, the one drawn on top first. */
    @JSBody(params = "e", script = "return (window.__shimDoc || document).elementsFromPoint(e.clientX, e.clientY);")
    public static native JSObject elementsAt(JSObject e);

    @JSBody(params = { "list", "i" }, script = "return list[i];")
    public static native JSObject at(JSObject list, int i);

    /** A click made here, for a button or a box that listens for the browser's own click. */
    @JSBody(params = "el", script = "el.click();")
    public static native void click(JSObject el);

    @JSBody(script = "return performance.now();")
    public static native double now();

    /** True while the visitor's system asks for less motion (prefers-reduced-motion), read live so it follows a change. */
    @JSBody(script = "var _m = window.__shimCalm || (window.matchMedia && (window.__shimCalm = matchMedia('(prefers-reduced-motion: reduce)')));"
            + " return !!(_m && _m.matches);")
    public static native boolean reducedMotion();

    @JSBody(params = { "el", "type", "cb" }, script = "el.addEventListener(type, cb, true);")
    public static native void listenCapture(JSObject el, String type, EventCallback cb);

    @JSBody(params = "e", script = "e.preventDefault(); e.stopPropagation();")
    public static native void swallow(JSObject e);

    /** The ring that closes in on a finger held on something long-press opens like a right click. */
    @JSBody(params = "e", script = "var _r = document.createElement('div'); _r.className = 'shim-press';"
            + "_r.style.left = e.clientX + 'px'; _r.style.top = e.clientY + 'px'; (window.__shimDoc || document).body.appendChild(_r); return _r;")
    public static native JSObject pressRing(JSObject e);

    @JSBody(params = "ring", script = "ring.classList.add('done'); setTimeout(function () { ring.remove(); }, 400);"
            + "try { if (navigator.vibrate) navigator.vibrate(12); } catch (x) { }")
    public static native void pressRingDone(JSObject ring);

    @JSBody(params = "e", script = "return e.buttons;")
    public static native int buttons(JSObject e);

    @JSBody(params = "e", script = "return e.detail || 1;")
    public static native int detail(JSObject e);

    @JSBody(params = "e", script = "return e.keyCode;")
    public static native int keyCode(JSObject e);

    @JSBody(params = "e", script = "return e.key || '';")
    public static native String key(JSObject e);


    @JSBody(params = "e", script = "return (e.shiftKey ? 1 : 0) | (e.ctrlKey ? 2 : 0) | (e.metaKey ? 4 : 0) | (e.altKey ? 8 : 0);")
    public static native int modifiers(JSObject e);

    @JSBody(params = "e", script = "e.preventDefault();")
    public static native void preventDefault(JSObject e);

    /**
     * A press whose default is prevented (so the focus stays where AWT has it) leaves the browser's focus where it was,
     * which may be another frame: Side by side's docked app, or the page around an embedded one. The press brings it
     * back to this page (out of a frame on it, or into this frame), so the keys follow the click.
     */
    @JSBody(params = "e", script = "var _d = (e.target && e.target.ownerDocument) || document, _w = _d.defaultView, _a = _d.activeElement;"
            + " if (_a && _a.tagName === 'IFRAME') _a.blur(); if (_w && !_d.hasFocus()) _w.focus();")
    public static native void takeKeys(JSObject e);


    @JSBody(params = "e", script = "var _t = e.target; return !!(_t && _t.closest && _t.closest('input, select, textarea'));")
    public static native boolean targetIsTextInput(JSObject e);

    @JSBody(params = "e", script = "var _t = e.target; return !!(_t && _t.closest && _t.closest('button'));")
    public static native boolean targetIsButton(JSObject e);

    @JSBody(params = { "titlebar", "node" }, script = "return !!titlebar && titlebar.contains(node);")
    public static native boolean contains(JSObject titlebar, JSObject node);

    @JSBody(params = "e", script = "var _t = e.target; return !!(_t && _t.closest && _t.closest('.titlebar button'));")
    public static native boolean targetIsWindowControl(JSObject e);

    // ---- timers ----

    @JSBody(params = { "cb", "ms" }, script = "return setTimeout(cb, ms);")
    public static native int setTimeout(Callback cb, int ms);

    @JSBody(params = "id", script = "clearTimeout(id);")
    public static native void clearTimeout(int id);

    @JSBody(params = "cb", script = "requestAnimationFrame(cb);")
    public static native void requestAnimationFrame(Callback cb);

    // ---- canvas ----

    /**
     * Notes that something drew on a canvas, for the page's instant replay (boot.js), which redraws the app into
     * its video only after the app changed, so a still app costs it nothing but a frame a second. It is told which
     * canvas (the context's), so it draws again only the part of the app that changed.
     */
    @JSBody(params = "ctx", script = "window.__shimPainted = ctx.canvas || true;")
    public static native void painted(JSObject ctx);

    @JSBody(params = "canvas", script = "return canvas.getContext('2d');")
    public static native JSObject context2d(JSObject canvas);

    /** Sets the canvas backing store to CSS size times pixelRatio(). Returns true if it changed (which clears it). */
    @JSBody(params = { "canvas", "w", "h" }, script =
            "var _r = window.__shimRender || window.devicePixelRatio || 1; var _bw = Math.max(1, Math.round(w * _r)), _bh = Math.max(1, Math.round(h * _r));"
            + "canvas.style.width = w + 'px'; canvas.style.height = h + 'px';"
            + "if (canvas.width === _bw && canvas.height === _bh) return false;"
            + "canvas.width = _bw; canvas.height = _bh; window.__shimPainted = canvas; return true;")
    public static native boolean sizeCanvas(JSObject canvas, int w, int h);

    @JSBody(params = "canvas", script =
            "var _g = canvas.getContext('2d'); _g.save(); _g.setTransform(1, 0, 0, 1, 0, 0); _g.clearRect(0, 0, canvas.width, canvas.height); _g.restore();"
            + " window.__shimPainted = canvas;")
    public static native void clearCanvas(JSObject canvas);

    @JSBody(params = { "canvas", "color" }, script =
            "var _g = canvas.getContext('2d'); _g.save(); _g.setTransform(1, 0, 0, 1, 0, 0); _g.fillStyle = color;"
            + " _g.fillRect(0, 0, canvas.width, canvas.height); _g.restore(); window.__shimPainted = canvas;")
    public static native void fillCanvas(JSObject canvas, String color);

    @JSBody(params = { "canvas", "w", "h" }, script = "canvas.width = w; canvas.height = h;")
    public static native void sizeCanvasExact(JSObject canvas, int w, int h);

    @JSBody(params = { "canvas", "img", "w", "h" }, script =
            "var _g = canvas.getContext('2d'); var _r = window.__shimRender || window.devicePixelRatio || 1; _g.setTransform(_r, 0, 0, _r, 0, 0);"
            + "_g.imageSmoothingQuality = 'high'; _g.drawImage(img, 0, 0, w, h);"
            + " window.__shimPainted = canvas;")
    public static native void drawImageScaled(JSObject canvas, JSObject img, int w, int h);

    @JSBody(params = "canvas", script = "return canvas.toDataURL();")
    public static native String toDataUrl(JSObject canvas);

    /** Returns the pixel at viewport point (x, y) as 0xRRGGBB from the paint canvases and widget backgrounds there, or -1. */
    @JSBody(params = { "x", "y" }, script =
            "var _px = function (_c, _px0, _py0) { var _r = _c.getBoundingClientRect(); if (_px0 < _r.left || _py0 < _r.top || _px0 >= _r.right || _py0 >= _r.bottom || !_c.width) return -1;"
            + "  var _d = _c.getContext('2d').getImageData(Math.floor((_px0 - _r.left) * _c.width / _r.width), Math.floor((_py0 - _r.top) * _c.height / _r.height), 1, 1).data;"
            + "  return _d[3] === 0 ? -1 : (_d[0] << 16) | (_d[1] << 8) | _d[2]; };"
            + "var _els = (window.__shimDoc || document).elementsFromPoint(x, y);"
            + "for (var _i = 0; _i < _els.length; _i++) { var _e = _els[_i], _v;"
            + "  var _top = _e.querySelector(':scope > canvas.paint.top'); if (_top && (_v = _px(_top, x, y)) >= 0) return _v; }"
            + "for (var _i = 0; _i < _els.length; _i++) { var _e = _els[_i], _v;"
            + "  var _own = _e.querySelector(':scope > canvas.paint:not(.top)'); if (_own && (_v = _px(_own, x, y)) >= 0) return _v;"
            + "  var _bg = getComputedStyle(_e).backgroundColor; var _m = /rgba?\\((\\d+), (\\d+), (\\d+)(, ([\\d.]+))?\\)/.exec(_bg);"
            + "  if (_m && (_m[5] === undefined || +_m[5] > 0)) return (+_m[1] << 16) | (+_m[2] << 8) | +_m[3]; }"
            + "return -1;")
    public static native int pixelAt(int x, int y);

    // ---- text measuring ----

    @JSBody(params = { "cssFont", "str" }, script =
            "var _c = window.__measureCtx || (window.__measureCtx = document.createElement('canvas').getContext('2d'));"
            + "_c.font = cssFont; return _c.measureText(str).width;")
    public static native double measure(String font, String text);

    /** Width (vertical false) or height of HTML text in a hidden element styled like a label. */
    @JSBody(params = { "cssFont", "html", "vertical" }, script =
            "var _d = window.__measureDiv; if (!_d) { _d = window.__measureDiv = document.createElement('div');"
            + " _d.style.cssText = 'position:absolute;left:-10000px;top:0;visibility:hidden;white-space:pre';"
            + " document.body.appendChild(_d); }"
            + "_d.style.font = cssFont; _d.innerHTML = html; var _r = _d.getBoundingClientRect();"
            + "return vertical ? _r.height : _r.width;")
    public static native double measureHtml(String font, String html, boolean vertical);

    // ---- preloaded files (filled by boot.js before main runs) ----

    @JSBody(script = "return Object.keys(window.__shimFiles || {});")
    public static native String[] preloadedNames();

    @JSBody(params = "name", script = "return window.__shimFiles[name];")
    public static native JSObject preloadedBytes(String name);

    @JSBody(params = "bytes", script = "return bytes.length;")
    public static native int length(JSObject bytes);

    @JSBody(params = { "bytes", "i" }, script = "return bytes[i];")
    public static native int byteAt(JSObject bytes, int i);

    /** Finds a preloaded image by path. Falls back to a case-insensitive match, like the Windows file system these apps were written on. */
    @JSBody(params = "name", script =
            "var _m = window.__shimImages || {}; if (_m[name]) return _m[name];"
            + "var _l = name.toLowerCase(); for (var _k in _m) { if (_k.toLowerCase() === _l) return _m[_k]; } return null;")
    public static native JSObject preloadedImage(String name);

    @JSBody(params = "img", script = "return img.naturalWidth;")
    public static native int naturalWidth(JSObject img);

    @JSBody(params = "img", script = "return img.naturalHeight;")
    public static native int naturalHeight(JSObject img);

    @JSBody(params = "img", script = "return img.src;")
    public static native String src(JSObject img);


    // ---- saved files (see Saves) ----

    /** The page's store name: its data-app, plus ".then" on an app's then.html (the app as recovered keeps its own saves). */
    @JSBody(script = "var b = document.body, a = b && b.getAttribute('data-app');"
            + " return a ? a + (b.hasAttribute('data-then') ? '.then' : '') : null;")
    public static native String saveStore();

    @JSBody(script = "try { return !!window.localStorage; } catch (e) { return false; }")
    public static native boolean storageAvailable();

    @JSBody(params = "key", script =
            "try { var _s = JSON.parse(localStorage.getItem(key) || '{}'); window.__shimSaves = _s; return Object.keys(_s); }"
            + " catch (e) { window.__shimSaves = {}; return []; }")
    public static native String[] savedPaths(String key);

    @JSBody(params = { "key", "path" }, script = "var _v = (window.__shimSaves || {})[path]; return typeof _v === 'string' ? _v : null;")
    public static native String savedData(String key, String path);

    /** Offers a file to the user as a browser download; data holds one byte per char. */
    @JSBody(params = { "name", "data" }, script =
            "var _b = new Uint8Array(data.length); for (var _i = 0; _i < data.length; _i++) _b[_i] = data.charCodeAt(_i);"
            + "var _t = name.toLowerCase().endsWith('.html') ? 'text/html' : 'application/octet-stream';"
            + "var _u = URL.createObjectURL(new Blob([_b], { type: _t }));"
            + "var _a = document.createElement('a'); _a.href = _u; _a.download = name; document.body.appendChild(_a); _a.click();"
            + "_a.remove(); setTimeout(function () { URL.revokeObjectURL(_u); }, 10000);")
    public static native void download(String name, String data);

    /**
     * Writes the files this page changed (and drops the ones it deleted) into the app's store, keeping every other
     * file in it, since other pages of the site share it. A full localStorage logs an error and keeps the previous copy.
     */
    @JSBody(params = { "key", "paths", "data", "drops" }, script =
            "var _s; try { _s = JSON.parse(localStorage.getItem(key) || '{}'); } catch (e) { _s = null; }"
            + "if (!_s || typeof _s !== 'object' || Array.isArray(_s)) _s = {};"
            + "for (var _i = 0; _i < paths.length; _i++) _s[paths[_i]] = data[_i];"
            + "for (var _j = 0; _j < drops.length; _j++) delete _s[drops[_j]];"
            + "try { if (Object.keys(_s).length) localStorage.setItem(key, JSON.stringify(_s)); else localStorage.removeItem(key); }"
            + " catch (e) { console.error('Could not keep the saved files: ' + e); }")
    public static native void storeSaves(String key, String[] paths, String[] data, String[] drops);

    /** Calls back when another page changes (or clears) the store; savedPaths and savedData then read the new copy. */
    @JSBody(params = { "key", "cb" }, script =
            "window.addEventListener('storage', function (e) {"
            + " if ((e.key === key || e.key === null) && e.storageArea === localStorage) cb(); });")
    public static native void onSavesChanged(String key, Callback cb);

    @JSBody(params = { "ms", "cb" }, script = "setInterval(cb, ms);")
    public static native void every(int ms, Callback cb);

    @JSBody(params = "cb", script =
            "window.addEventListener('pagehide', function () { cb(); });"
            + "document.addEventListener('visibilitychange', function () { if (document.visibilityState === 'hidden') cb(); });")
    public static native void onPageHide(Callback cb);

    @JSBody(params = "o", script = "return o == null;")
    public static native boolean isNull(JSObject o);

    @JSBody(params = "msg", script = "console.error(msg);")
    public static native void consoleError(String msg);

    @JSBody(params = "msg", script = "if (window.__shimExited) window.__shimExited(msg);")
    public static native void notifyExited(String msg);

    /** A Windows key shortcut the Robot pressed: the page's pretend Windows (boot.js, &lt;body data-shell&gt;) takes it. */
    @JSBody(params = "keycode", script = "if (window.__shimShell) window.__shimShell(keycode);")
    public static native void shellShortcut(int keycode);
}
