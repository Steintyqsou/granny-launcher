/*
 * A híd beállító weboldala (port 80), mint egy routeré: szándékosan egyszerű.
 *
 *   GET  /        állapot + beállító űrlap (?scan=1: Wi-Fi hálózatok újrakeresése)
 *   POST /save    mentés, utána újraindulás
 *   POST /reset   gyári visszaállítás
 *
 * Belépés: HTTP Basic, felhasználó "admin", jelszó = a híd jelszava.
 * Nyelv: ?lang=en vagy a böngésző nyelve (Accept-Language), különben magyar.
 *
 * A launcher saját megjelenítőben nyitja meg, és ha megtalálja a
 * `window.Granny` hidat, szól neki az új jelszóról és névről — így a telefon
 * mentés után is tudja, hol és milyen jelszóval éri el a hidat.
 */

ESP8266WebServer web(80);
uint32_t restartAt = 0;

static bool english() {
  if (web.hasArg("lang")) return web.arg("lang") == "en";
  return web.header("Accept-Language").startsWith("en");
}

#define T(hu, en) (en_ ? (en) : (hu))

static String esc(const String& s) {
  String o;
  o.reserve(s.length() + 8);
  for (char c : s) {
    if (c == '<') o += "&lt;";
    else if (c == '>') o += "&gt;";
    else if (c == '&') o += "&amp;";
    else if (c == '"') o += "&quot;";
    else if (c == '\'') o += "&#39;";
    else o += c;
  }
  return o;
}

static bool login() {
  if (web.authenticate("admin", cfg.pass)) return true;
  bool en_ = english();
  web.requestAuthentication(BASIC_AUTH, "RF-Bridge",
      T("Rossz jelszo. Felhasznalo: admin, jelszo: a hid jelszava.",
        "Wrong password. User: admin, password: the bridge password."));
  return false;
}

static const char STYLE[] PROGMEM = R"CSS(
body{font-family:sans-serif;font-size:20px;margin:0;padding:16px;background:#f4f4f4;color:#111;max-width:640px}
h1{font-size:26px;margin:4px 0 12px}
.box{background:#fff;border-radius:12px;padding:14px 16px;margin:0 0 14px;box-shadow:0 1px 3px #0002}
.note{background:#fff8e1;border:2px solid #f9a825}
h2{font-size:22px;margin:0 0 4px}
.opt{font-weight:normal;color:#666;font-size:17px}
.ok{background:#2e7d32;color:#fff}
.err{background:#fff3e0;border:2px solid #e65100}
label{display:block;font-weight:bold;margin:14px 0 4px}
small{display:block;color:#555;font-size:16px;margin-top:4px}
input[type=text],input[type=password]{width:100%;box-sizing:border-box;font-size:22px;padding:12px;border:2px solid #888;border-radius:8px}
button,.btn{display:block;width:100%;font-size:22px;padding:16px;margin-top:18px;border:0;border-radius:10px;background:#1565c0;color:#fff;text-align:center;text-decoration:none}
.net{display:block;width:100%;text-align:left;background:#eef3fb;color:#111;margin-top:8px;padding:12px;font-size:20px}
.gray{background:#666}.red{background:#c62828}
td{padding:3px 10px 3px 0;vertical-align:top}
)CSS";

static void head(String& h, bool en_, const char* title) {
  h += F("<!DOCTYPE html><html><head><meta charset='utf-8'>"
         "<meta name='viewport' content='width=device-width,initial-scale=1'><title>");
  h += title;
  h += F("</title><style>");
  h += FPSTR(STYLE);
  h += F("</style></head><body>");
}

static String uptimeText(bool en_) {
  uint32_t m = millis() / 60000;
  char b[40];
  if (m < 60) snprintf(b, sizeof b, en_ ? "%lu min" : "%lu perc", (unsigned long)m);
  else snprintf(b, sizeof b, en_ ? "%lu h %lu min" : "%lu óra %lu perc", (unsigned long)(m / 60), (unsigned long)(m % 60));
  return b;
}

static int scanned = -1;

// Egy szakasz fejléce: „Cím (nem kötelező)”.
static void section(String& h, bool en_, const char* title) {
  h += "<h2>"; h += title; h += " <span class='opt'>";
  h += T("(nem kötelező)", "(optional)");
  h += "</span></h2>";
}

static void page(const String& error) {
  bool en_ = english();
  if (scanned < 0 || web.hasArg("scan")) scanned = WiFi.scanNetworks(false, false);
  bool sta = WiFi.status() == WL_CONNECTED;
  String lang = en_ ? "en" : "hu";

  String h;
  h.reserve(8000);
  head(h, en_, T("Híd beállításai", "Bridge settings"));
  h += "<h1>"; h += T("Rádiós híd beállításai", "Radio bridge settings"); h += "</h1>";
  if (error.length()) { h += "<div class='box err'>"; h += error; h += "</div>"; }

  // Állapot
  h += "<div class='box'><table>";
  h += "<tr><td>"; h += T("Hálózat", "Network"); h += "</td><td><b>";
  if (sta) { h += esc(cfg.ssid); h += "</b> ("; h += WiFi.RSSI(); h += " dBm)"; }
  else { h += T("saját: ", "own: "); h += esc(apName()); h += "</b>"; }
  h += "</td></tr><tr><td>"; h += T("Cím", "Address"); h += "</td><td>";
  h += host; h += ".local<br>";
  h += sta ? WiFi.localIP().toString() : WiFi.softAPIP().toString();
  h += "</td></tr><tr><td>"; h += T("Működik", "Running"); h += "</td><td>"; h += uptimeText(en_);
  h += "</td></tr><tr><td>"; h += T("Vett kódok", "Codes received"); h += "</td><td>"; h += rxCount;
  h += "</td></tr><tr><td>Firmware</td><td>v"; h += FW_VERSION; h += "</td></tr></table></div>";

  h += "<form method='POST' action='/save?lang=" + lang + "' onsubmit='return check()'>";

  // 1. Meglévő hálózat (router)
  h += "<div class='box'>";
  section(h, en_, T("Csatlakozás meglévő Wi-Fi hálózathoz", "Join an existing Wi-Fi network"));
  h += "<small>"; h += T("Pl. az otthoni router. Üresen hagyva a híd a saját hálózatát használja.",
                          "E.g. the home router. Leave empty and the bridge uses its own network."); h += "</small>";
  h += "<label>"; h += T("Hálózat neve", "Network name"); h += "</label>";
  h += "<input type='text' name='ssid' id='ssid' value='" + esc(cfg.ssid) + "' autocapitalize='off'>";
  h += "<small>"; h += T("Koppints egy hálózatra lent, vagy írd be.", "Tap a network below or type it."); h += "</small>";
  for (int i = 0; i < scanned && i < 12; i++) {
    String s = WiFi.SSID(i);
    if (!s.length()) continue;
    h += "<button type='button' class='net' onclick=\"pick(this)\" data-s='" + esc(s) + "'>" + esc(s) +
         " <small style='display:inline'>(" + String(WiFi.RSSI(i)) + " dBm)</small></button>";
  }
  h += "<a class='btn gray' href='/?scan=1&lang=" + lang + "'>"; h += T("Hálózatok újrakeresése", "Search networks again"); h += "</a>";
  h += "<label>"; h += T("A hálózat jelszava", "Network password"); h += "</label>";
  h += "<input type='password' name='wpass' id='wpass' autocomplete='off'>";
  h += "<small>"; h += cfg.wpass[0] ? T("Üresen hagyva a mostani marad.", "Leave empty to keep the current one.")
                                    : T("Nyílt hálózatnál maradjon üres.", "Leave empty for an open network."); h += "</small>";
  h += "</div>";

  // 2. A saját hálózat neve
  h += "<div class='box'>";
  section(h, en_, T("A híd saját hálózatának neve", "Name of the bridge's own network"));
  h += "<input type='text' name='apssid' value='" + esc(cfg.apSsid) + "' placeholder='" + String(AP_SSID) + "'>";
  h += "<small>"; h += T("Ezt a Wi-Fi nevet látja a telefon, ha a híd nincs routerre kötve. Üresen: RF-Bridge.",
                          "The Wi-Fi name the phone sees when the bridge is not on a router. Empty: RF-Bridge."); h += "</small>";
  h += "</div>";

  // 3. A híd neve (mDNS)
  h += "<div class='box'>";
  section(h, en_, T("A híd neve", "Bridge name"));
  h += "<input type='text' name='name' id='name' value='" + esc(cfg.name) + "' autocapitalize='off' placeholder='" + String(host) + "'>";
  h += "<small>"; h += T("Kisbetű, szám, kötőjel. Ezen a néven érhető el: név.local",
                          "Lowercase letters, digits, hyphen. Reachable as name.local"); h += "</small>";
  h += "</div>";

  // 4. Admin jelszó - a végén
  h += "<div class='box'>";
  section(h, en_, T("Admin jelszó", "Admin password"));
  if (strcmp(cfg.pass, DEFAULT_PASS) == 0) {
    h += "<div class='box note'>";
    h += T("Most a gyári jelszó van beállítva (rfbridge123). Ajánlott megváltoztatni, de nem kötelező.",
           "The factory password is set now (rfbridge123). Changing it is recommended, not required.");
    h += "</div>";
  }
  h += "<small>"; h += T("Ezzel lehet belépni erre az oldalra, és ez a híd saját hálózatának Wi-Fi jelszava is. Üresen hagyva nem változik. 8–63 karakter, ékezet nélkül.",
                          "Used to log in to this page; also the Wi-Fi password of the bridge's own network. Leave empty to keep it. 8–63 characters, no accents."); h += "</small>";
  h += "<label>"; h += T("Új jelszó", "New password"); h += "</label>";
  h += "<input type='password' name='pass' id='pass' autocomplete='new-password'>";
  h += "<label>"; h += T("Új jelszó még egyszer", "New password again"); h += "</label>";
  h += "<input type='password' name='pass2' id='pass2' autocomplete='new-password'>";
  h += "<label style='font-weight:normal'><input type='checkbox' onclick='show(this.checked)'> ";
  h += T("Jelszavak mutatása", "Show passwords"); h += "</label>";
  h += "</div>";

  h += "<button>"; h += T("Mentés és újraindítás", "Save and restart"); h += "</button></form>";

  h += "<form class='box' style='margin-top:24px' method='POST' action='/reset?lang=" + lang + "' onsubmit=\"return confirm('";
  h += T("Biztosan visszaállítod a gyári beállítást?", "Really restore factory settings?");
  h += "')\"><b>"; h += T("Gyári visszaállítás", "Factory reset"); h += "</b><small>";
  h += T("Minden beállítás törlődik: hálózat RF-Bridge, jelszó rfbridge123. Ugyanez: a híd D5-ös gombját 5 másodpercig nyomva tartani.",
         "Everything is cleared: network RF-Bridge, password rfbridge123. Same as holding the bridge's D5 button for 5 seconds.");
  h += "</small><button class='red'>"; h += T("Visszaállítás", "Reset"); h += "</button></form>";

  h += "<script>"
       "function show(v){['pass','pass2','wpass'].forEach(function(i){document.getElementById(i).type=v?'text':'password'})}"
       "function pick(b){document.getElementById('ssid').value=b.getAttribute('data-s');document.getElementById('wpass').focus()}"
       "function check(){var p=document.getElementById('pass').value;"
       "if(p!=document.getElementById('pass2').value){alert('";
  h += T("A két jelszó nem egyezik.", "The two passwords do not match.");
  h += "');return false}"
       "var g=function(i){return document.getElementById(i).value};"
       "if(window.Granny)Granny.pending(p,g('name'),g('ssid'));return true}"
       "</script></body></html>";
  web.send(200, "text/html; charset=utf-8", h);
}

static void donePage(const String& message) {
  bool en_ = english();
  String h;
  head(h, en_, T("Mentve", "Saved"));
  h += "<div class='box ok'>"; h += message; h += "</div>";
  h += "<script>if(window.Granny)Granny.saved()</script></body></html>";
  web.send(200, "text/html; charset=utf-8", h);
  restartAt = millis() + 1500;
}

static void handleRoot() {
  if (!login()) return;
  page("");
}

static void copyField(char* dst, size_t cap, const String& s) {
  memset(dst, 0, cap);
  strncpy(dst, s.c_str(), cap - 1);
}

static bool printable(const String& s) {
  for (char c : s) if ((uint8_t)c < 0x20) return false;
  return true;
}

// Minden mező nem kötelező: ami üres, az az alapérték (vagy a jelszavaknál: marad).
static void handleSave() {
  if (!login()) return;
  bool en_ = english();
  String pass = web.arg("pass"), pass2 = web.arg("pass2");
  String ssid = web.arg("ssid"), wpass = web.arg("wpass"), name = web.arg("name"), ap = web.arg("apssid");
  ssid.trim(); name.trim(); name.toLowerCase(); ap.trim();

  if (pass != pass2) return page(T("A két jelszó nem egyezik.", "The two passwords do not match."));
  if (pass.length() && !validPass(pass.c_str()))
    return page(T("Az admin jelszó 8–63 karakter legyen, ékezet nélkül.", "The admin password must be 8–63 plain characters."));
  if (ssid.length() > 32 || !printable(ssid)) return page(T("A hálózat neve túl hosszú.", "The network name is too long."));
  if (ap.length() > 32 || !printable(ap)) return page(T("A saját hálózat neve legfeljebb 32 karakter.", "The own network name is at most 32 characters."));
  // Üres Wi-Fi jelszó ugyanannál a hálózatnál = marad a régi.
  if (wpass.length() == 0 && ssid == cfg.ssid) wpass = cfg.wpass;
  if (wpass.length() && !validPass(wpass.c_str()))
    return page(T("A hálózat jelszava 8–63 karakter, vagy üres (nyílt hálózat).", "The network password is 8–63 characters, or empty (open network)."));
  if (name.length() && !validName(name.c_str()))
    return page(T("A név csak kisbetű, szám és kötőjel lehet (legfeljebb 24).", "The name may only have lowercase letters, digits and hyphens (max 24)."));

  // Barmilyen valtozas (jelszo, halozat, nev) kivezeti a hidat a gyari allapotbol.
  bool changed = (pass.length() && pass != cfg.pass) || ssid != cfg.ssid || wpass != cfg.wpass ||
                 name != cfg.name || ap != cfg.apSsid;
  if (!changed) return page(T("Nem változott semmi, nincs mit menteni.", "Nothing changed, nothing to save."));
  cfg.configured = 1;
  if (pass.length()) copyField(cfg.pass, sizeof cfg.pass, pass);
  copyField(cfg.ssid, sizeof cfg.ssid, ssid);
  copyField(cfg.wpass, sizeof cfg.wpass, wpass);
  copyField(cfg.name, sizeof cfg.name, name);
  copyField(cfg.apSsid, sizeof cfg.apSsid, ap);
  saveConfig();

  String hostNow = name.length() ? name : String(host);
  String msg = T("Mentve. A híd újraindul.", "Saved. The bridge restarts.");
  msg += "<br><br>";
  if (ssid.length()) {
    msg += T("Csatlakozik ehhez: <b>", "Joining <b>") + esc(ssid) + "</b>.<br>";
    msg += T("A telefon is legyen ezen a hálózaton. A híd címe: <b>", "Put the phone on that network too. Bridge address: <b>");
    msg += hostNow + ".local</b>";
  } else {
    msg += T("A híd hálózata: <b>", "Bridge network: <b>") + esc(apName()) + "</b><br>";
    msg += T("Ha a nevét vagy a jelszavát megváltoztattad, a telefont csatlakoztasd újra.",
             "If you changed its name or password, reconnect the phone.");
  }
  donePage(msg);
}

static void handleReset() {
  if (!login()) return;
  bool en_ = english();
  factoryConfig();
  saveConfig();
  donePage(T("Gyári beállítás visszaállítva. Hálózat: <b>RF-Bridge</b>, jelszó: <b>rfbridge123</b>.",
             "Factory settings restored. Network: <b>RF-Bridge</b>, password: <b>rfbridge123</b>."));
}

void startWeb() {
  web.collectHeaders("Accept-Language");
  web.on("/", HTTP_GET, handleRoot);
  web.on("/save", HTTP_POST, handleSave);
  web.on("/reset", HTTP_POST, handleReset);
  web.onNotFound([]() { web.sendHeader("Location", "/"); web.send(302, "text/plain", ""); });
  web.begin();
  MDNS.addService("http", "tcp", 80);
}

void loopWeb() {
  web.handleClient();
  if (restartAt && (int32_t)(millis() - restartAt) >= 0) {
    Serial.println("Új beállítás, újraindulás...");
    ESP.restart();
  }
}
