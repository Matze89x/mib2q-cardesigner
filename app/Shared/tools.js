// The Tools page (web/tools.html) behind the apps' own controls, as native.js is for the customizer: the page keeps talking to the MMI, the app hears of every change as one
// JSON text and calls window.native. It is put into the page when its document is there.
(async () => {
  const $ = (id) => document.getElementById(id), de = window.nativeLang === 'de', L = (d, e) => (de ? d : e), page = await import(new URL('js/tools.js', location.href).href);
  const tell = (s) => (window.webkit?.messageHandlers?.look ? webkit.messageHandlers.look.postMessage(s) : window.nativeApp?.look(s));

  // ---- the page's words in German; what is not here stays as it is
  const CARS = [['A4 sedan', 'A4 Limousine'], ['A3 sedan', 'A3 Limousine'], ['A3 3-door', 'A3 Dreitürer']], PARTS = [['MEKKA_COMPASS', 'Navigation'], ['CARMENU', 'Car-Menü'], ['MAINWIZARD', 'Hauptmenü'], ['OPS', 'Einparkhilfe'], ['ARA', 'Anhängerassistent'], ['menu_background.mod.png', 'Hintergrund'], ['boot.canim', 'Startanimation'], ['own_menus.pack', 'eigene Menüs']];
  const WORDS = { 'Main menu': 'Hauptmenü', 'Car menu and drive select': 'Car-Menü und Drive Select', 'Navigation compass': 'Navigation', 'Parking aid': 'Einparkhilfe', 'Trailer assist': 'Anhängerassistent', 'Boot animation': 'Startanimation', 'Background of the menus': 'Hintergrund der Menüs',
    Installer: 'Installation', 'Wi-Fi test': 'WLAN-Test', Screenshots: 'Bildschirmfotos', Lights: 'Lichter' };
  const SAYS = [[/Some files are neither Audi's nor from this project\. The installer does not touch them\./, 'Einige Dateien sind weder von Audi noch von hier. Sie werden nicht angefasst.'], [/Audi's originals are in place\./, 'Audis Originale sind installiert.'],
    [/Your look is installed: (.+?)\.(?= |$)/g, 'Dein Look ist installiert: $1.'], [/Your look is only partly installed \((.+?)\): install it again, or put Audi's originals back\./g, 'Dein Look ist nur zum Teil installiert ($1). Installiere ihn noch einmal oder hol Audis Originale zurück.'],
    [/^This file is too large to be the Wi-Fi card\./, 'Diese Datei ist zu groß für die WLAN-Karte.'], [/^This file is too large to be a look\./, 'Diese Datei ist zu groß für einen Look.'], [/^This is (\S+), the version that is on the card already\./, 'Das ist $1. Diese Version ist schon auf der Karte.'],
    [/^This is (\S+), the card has (\S+?)\.(?= |$)/, 'Das ist $1, auf der Karte ist $2.'], [/ That is a step back to an older version\./, ' Das wäre ein Schritt zurück auf eine ältere Version.'], [/^Sending (\d+) of (\d+) to the MMI/, 'Datei $1 von $2 wird ans MMI geschickt'],
    [/^(\S+) is on its way to the card\. The MMI then shows a new PIN, and this page asks for it\./, '$1 ist unterwegs zur Karte. Danach zeigt das MMI eine neue PIN, und die App fragt danach.'], [/^No update: /, 'Kein Update: '],
    [/^This is not a whole zip file\. Download it again\./, 'Die Zip-Datei ist nicht vollständig. Lade sie noch einmal herunter.'], [/^This is not the Wi-Fi card\. The right file is called (.+)\.$/, 'Das ist nicht die WLAN-Karte. Die richtige Datei heißt $1.'], [/^(\S+) is missing in this file\. Download it again\./, 'In dieser Datei fehlt $1. Lade sie noch einmal herunter.'],
    [/^A look for the (.+): (.+)\.$/, 'Ein Look für den $1: $2.'], [/^Sending to the MMI: /, 'Wird ans MMI geschickt: '], [/^Your look is on its way\. The MMI installs it and restarts by itself\./, 'Dein Look ist unterwegs. Das MMI installiert ihn und startet von selbst neu.'], [/^Not installed: /, 'Nicht installiert: '],
    [/This file is not a zip that the customizer made\./, 'Dieses Zip ist nicht vom Customizer.'], [/This zip has no finished look in it\. Take the one from "Build package" on the customizer's page\./, 'In diesem Zip ist kein fertiger Look. Nimm das Paket, das der Customizer gebaut hat.'], [/This zip is missing the car menu or the main menu\./, 'In diesem Zip fehlt das Car-Menü oder das Hauptmenü.'],
    [/^Fetching the log (\S+) …/, 'Protokoll $1 wird geholt …'], [/^Fetching picture (\d+) of (\d+) …/, 'Bild $1 von $2 wird geholt …'], [/^No report: /, 'Kein Bericht: '], [/^The MMI restarts now\. Its screen goes dark for a moment\./, 'Das MMI startet jetzt neu. Seine Anzeige wird kurz dunkel.'],
    [/^Asking the MMI …/, 'Das MMI wird gefragt …'], [/^No answer from the MMI\. Is the phone still in the car's Wi-Fi, and the script still running\?/, 'Das MMI antwortet nicht. Ist das Handy noch im WLAN des Autos, und läuft das Skript noch?'], [/^This MMI cannot take screenshots: its display tool was not found\./, 'Dieses MMI kann keine Bildschirmfotos machen.'],
    [/^The MMI gave no picture\. The Screenshots log below says more\./, 'Das MMI hat kein Bild geliefert. Mehr steht im Protokoll „Bildschirmfotos“.'], [/did not arrive \((.*)\)\. The card is unchanged\./, 'kam nicht an ($1). Die Karte ist unverändert.'], [/did not arrive \((.*)\)\. Nothing was installed\./, 'kam nicht an ($1). Es wurde nichts installiert.'], [/the MMI says: /, 'das MMI meldet: '], [/no connection/, 'keine Verbindung'], [/too slow/, 'zu langsam']];
  const tr = (s) => { s = (s || '').trim(); if (!de || !s) return s; if (WORDS[s]) return WORDS[s]; for (const [a, b] of SAYS) s = s.replace(a, b); for (const [a, b] of [...CARS, ...(/^Ein Look/.test(s) ? PARTS : [])]) s = s.replaceAll(a, b); return s; };

  // ---- what there is to see
  const busy = (id) => $(id).disabled, task = (state, put, pick) => ({ says: tr($(state).textContent), ready: !$(put).hidden && !busy(put), busy: busy(pick), done: /on its way/.test($(state).textContent), bad: /^(Not installed|No update|This (file|zip) |This is not )|is missing in this file/.test($(state).textContent) });
  let reading = { name: '', text: '' }, said = '', soonId = 0;
  const now = () => page.now;
  function look() {
    soonId = 0; const n = now();
    const s = JSON.stringify({
      ready: !!n, away: !$('away').hidden, version: n?.version || '', state: tr($('state').textContent), ours: !!n && n.files.some(([, x]) => x === 'modified'), odd: !!n && n.files.some(([, x]) => x === 'unknown'),
      parts: [...$('files').rows].map((r) => ({ name: tr(r.cells[0].textContent), mine: r.cells[1].className === 'ours', state: { "Audi's": L('Audi', 'Audi'), original: L('Audi', 'Audi'), yours: L('dein Look', 'your look'), unknown: L('unbekannt', 'unknown'), none: '–' }[r.cells[1].textContent] || r.cells[1].textContent })),
      shots: n ? n.shots.map((x) => x.name).reverse() : [], taking: n?.state === 'running', taken: n?.done || 0, wanted: n?.count || 0, able: !!n && n.state !== 'none', asking: busy('one') && n?.state !== 'running' && n?.state !== 'none',
      shotSays: n && /^(\d+ on the card|None yet|Taking pictures)/.test($('shotState').textContent) ? '' : tr($('shotState').textContent),
      logs: (n?.logs || []).map(({ name, size }) => ({ name, label: tr($('logs').querySelector(`[data-name="${name}"] summary`)?.textContent.replace(/ \(.*/, '') || name), size: `${Math.max(1, Math.round(size / 1024))} KB` })), reading,
      update: task('putState', 'put', 'pick'), look: task('lookState', 'lookPut', 'lookPick'), report: { says: /MB\. On an iPhone/.test($('reportState').textContent) ? '' : tr($('reportState').textContent), ready: true, busy: busy('report'), done: false, bad: false },
      restart: tr($('restartState').textContent), restarting: busy('restart'),
    });
    if (s !== said) { said = s; tell(s); }
  }
  const soon = () => { soonId ||= setTimeout(look, 60); };

  const file = async (input, name, at) => { const all = new DataTransfer(); all.items.add(new File([await (await fetch(at)).arrayBuffer()], name)); $(input).files = all.files; $(input).dispatchEvent(new Event('change')); };
  const save = (href, name) => { const a = Object.assign(document.createElement('a'), { href, download: name }); document.body.append(a); a.click(); a.remove(); };
  window.native = {
    again() { said = ''; look(); },
    shoot(many) { $(many ? 'many' : 'one').click(); soon(); }, stop() { $('stop').click(); },
    saveShot(name) { save('/tools/shot/' + name, 'mmi-' + name); },
    async removeShot(name) { try { await fetch('/tools/shot/' + name, { method: 'DELETE' }); } finally { await page.refresh().catch(() => {}); soon(); } },
    async read(name) { reading = { name, text: '' }; soon(); const r = await fetch('/tools/log/' + name, { cache: 'no-store' }).catch(() => null); if (reading.name === name) reading = { name, text: r?.ok ? await r.text() || '–' : L('Das MMI antwortet nicht.', 'No answer from the MMI.') }; soon(); },
    saveLog(name) { save('/tools/log/' + name, 'a4mmi-' + name); },
    /** a zip chosen in the app, read from an address that the app serves; what: card or look */
    async file(what, name, at) { await file(what === 'card' ? 'zip' : 'lookzip', name, at); soon(); },
    /** the app has asked already */
    put(what) { $(what === 'card' ? 'put' : 'lookPut').click(); soon(); },
    report(shots) { $('withShots').checked = shots; $('report').click(); soon(); },
    restart() { if ($('no').hidden) $('restart').click(); $('restart').click(); soon(); },
  };
  // the app fetches the pictures itself, one at a time: the page must not ask the MMI for the same ones
  const css = document.createElement('style'); css.textContent = 'html,body{background:#000!important}#shots,#view{display:none!important}'; document.head.append(css);
  new MutationObserver(soon).observe(document.body, { subtree: true, childList: true, characterData: true, attributes: true, attributeFilter: ['hidden', 'disabled'] });
  look();
})();
