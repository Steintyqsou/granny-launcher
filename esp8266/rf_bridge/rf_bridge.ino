/*
 * Granny Launcher RF híd, v2  (Wemos D1 mini / ESP8266 + 433 MHz RF VEVŐ)
 *
 * Mit csinál:
 *  - A vett 433 MHz-es kódot JSON-ban UDP-n küldi a telefonnak (port 5005).
 *  - Gyárilag saját Wi-Fi hozzáférési pont: SSID "RF-Bridge", jelszó "rfbridge123".
 *    A neve átírható; vagy a híd egy meglévő hálózathoz (routerhez) csatlakozhat.
 *  - Beállító weboldal (mint egy routeré): http://192.168.4.1/ vagy http://<név>.local/
 *    Belépés: felhasználó "admin", jelszó = a híd jelszava. Itt állítható az új
 *    admin jelszó, a meglévő Wi-Fi hálózat, a saját hálózat neve és a híd neve. Egyik sem
 *    kötelező. A launcher ezt az oldalt nyitja meg. Otthoni hálózaton mDNS-néven érhető el:
 *    <név>.local, szolgáltatás: _rfbridge._udp.
 *  - Amíg a hídon semmit nem állítottak be (gyári állapot), minden életjelben
 *    "defaults":1 áll, és a pong "msg":"default settings!" üzenetet hoz: a launcher
 *    kezdőképernyőjén ilyenkor figyelmeztetés látszik. Bármelyik beállítás
 *    megváltoztatása (jelszó, hálózat, név) megszünteti.
 *  - Nyugtázás: a vett kódot a telefon {"type":"ack","seq":N}-nel nyugtázza;
 *    addig a híd 300 ms-onként újraküldi (legfeljebb 5-ször).
 *  - Gyári visszaállítás: a D5-re kötött gombot 5 másodpercig nyomva tartva
 *    (közben a kék LED világít, elengedés nélkül utána villog), vagy a weboldalon.
 *
 * Bekötés (Wemos D1 mini):
 *   RF vevő  DATA -> D2 (GPIO4)   VCC -> 5V   GND -> G
 *   Gyári visszaállító gomb: D5 (GPIO14) és G közé (belső felhúzás, ellenállás nem kell)
 *
 * Könyvtár: rc-switch (Suat Özgür)   Board: "LOLIN(WEMOS) D1 R2 & mini"
 * ESP8266 Arduino core 3.x (ESP8266WebServer és ESP8266mDNS a core része).
 *
 * UDP protokoll (egy csomag = egy JSON sor):
 *   telefon -> híd:
 *     PING                                    jelentkezés + állapotkérés
 *     {"type":"ack","seq":12}                 kód nyugtázása
 *   híd -> telefon:
 *     {"type":"rf","seq":12,"code":1234567,"bits":24,"protocol":1,"pulse":320,"uptime":98765}
 *     {"type":"hb","seq":13,"uptime":100000,"rx":12,"defaults":0}
 *     {"type":"pong","fw":2,"uptime":..,"rx":..,"defaults":0,"mode":"sta","ssid":"..",
 *      "rssi":-61,"name":"..","host":"..","apssid":"..","port":5005[,"msg":"default settings!"]}
 */

#include <ESP8266WiFi.h>
#include <ESP8266mDNS.h>
#include <WiFiUdp.h>
#include <EEPROM.h>
#include <RCSwitch.h>
#include <ESP8266WebServer.h>

// ---------------- állandók ----------------
static const uint8_t  FW_VERSION      = 2;
static const char*    AP_SSID         = "RF-Bridge";
static const char*    DEFAULT_PASS    = "rfbridge123";   // WPA2: 8..63 karakter
static const uint16_t UDP_PORT        = 5005;
static const uint8_t  RX_PIN          = D2;              // GPIO4 - megszakításképes
static const uint32_t HEARTBEAT_MS    = 10000;
static const uint32_t DEDUP_MS        = 250;             // a távirányító ismétlése
static const uint32_t LED_MS          = 80;
static const uint32_t CLIENT_TTL_MS   = 30UL * 60UL * 1000UL;  // 30 perc
static const uint32_t RESEND_MS       = 300;
static const uint8_t  MAX_SENDS       = 5;
static const uint32_t STA_TIMEOUT_MS  = 20000;           // ennyi után jön vissza a saját AP
static const uint8_t  RESET_PIN       = D5;              // GPIO14 - gomb a G felé
static const uint32_t RESET_HOLD_MS   = 5000;            // ennyi nyomva tartás = gyári
// -----------------------------------------

struct Config {
  uint32_t magic;
  char pass[64];
  char ssid[33];
  char wpass[64];
  char name[25];
  char apSsid[33];   // a saját hálózat neve; üres = "RF-Bridge"
  uint8_t configured; // 1, ha bármit beállítottak; 0 = gyári állapot
  uint32_t crc;
};
static const uint32_t CONFIG_MAGIC = 0x52464234;  // "RFB4"
Config cfg;

RCSwitch   rc;
WiFiUDP    udp;

/*
 * A bejelentkezett kliens (a telefon). Alvó kijelzőnél az Android a szórt
 * (broadcast) csomagokat eldobja, a címzetteket nem: ezért minden kódot
 * közvetlenül neki is elküldünk, mindig a UDP_PORT-ra.
 */
IPAddress  clientIp;
uint32_t   clientSeenAt = 0;
bool       clientKnown  = false;

uint32_t   seq        = 0;
uint32_t   rxCount    = 0;
uint32_t   lastHb     = 0;
uint32_t   ledOffAt   = 0;
unsigned long lastCode   = 0;
uint32_t      lastCodeAt = 0;
char       host[33];
bool       staWanted  = false;
bool       apOn       = false;
uint32_t   staLostAt  = 0;
uint32_t   buttonDownAt = 0;   // a gyári gomb lenyomásának ideje (0 = nincs lenyomva)

// Nyugtára váró kódok (kis gyűrű).
struct Pending { uint32_t seq; uint32_t lastSent; uint8_t sends; bool used; char text[160]; };
static Pending pending[4];

static char outBuf[400];
static char inBuf[512];

// ------------------------------------------------------------ segédek

static uint32_t crc32(const uint8_t* d, size_t n) {
  uint32_t c = 0xFFFFFFFF;
  for (size_t i = 0; i < n; i++) {
    c ^= d[i];
    for (int k = 0; k < 8; k++) c = (c >> 1) ^ (0xEDB88320 & (-(int32_t)(c & 1)));
  }
  return ~c;
}

// Gyári állapot: még semmit nem állítottak be a hídon.
static bool isDefaults() { return !cfg.configured; }

static const char* apName() { return cfg.apSsid[0] ? cfg.apSsid : AP_SSID; }

static void factoryConfig() {
  memset(&cfg, 0, sizeof cfg);
  cfg.magic = CONFIG_MAGIC;
  strncpy(cfg.pass, DEFAULT_PASS, sizeof cfg.pass - 1);
}

static void saveConfig() {
  cfg.magic = CONFIG_MAGIC;
  cfg.crc = crc32((const uint8_t*)&cfg, offsetof(Config, crc));
  EEPROM.put(0, cfg);
  EEPROM.commit();
}

static void loadConfig() {
  EEPROM.get(0, cfg);
  bool ok = cfg.magic == CONFIG_MAGIC &&
            cfg.crc == crc32((const uint8_t*)&cfg, offsetof(Config, crc)) &&
            strlen(cfg.pass) >= 8;
  if (!ok) factoryConfig();
  cfg.pass[sizeof cfg.pass - 1] = 0;
  cfg.ssid[sizeof cfg.ssid - 1] = 0;
  cfg.wpass[sizeof cfg.wpass - 1] = 0;
  cfg.name[sizeof cfg.name - 1] = 0;
  cfg.apSsid[sizeof cfg.apSsid - 1] = 0;
}

/*
 * Gyári visszaállító gomb (D5 és G között). 5 mp nyomva tartás: minden
 * beállítás törlődik, és a híd újraindul. Nyomás közben a LED világít, hogy
 * látszódjon: számol. Bekötetlen lábnál a belső felhúzás miatt nem történik semmi.
 */
static void checkResetButton() {
  bool down = digitalRead(RESET_PIN) == LOW;
  uint32_t now = millis();
  if (!down) {
    if (buttonDownAt) { buttonDownAt = 0; digitalWrite(LED_BUILTIN, HIGH); }
    return;
  }
  if (!buttonDownAt) { buttonDownAt = now | 1; digitalWrite(LED_BUILTIN, LOW); return; }
  if (now - buttonDownAt < RESET_HOLD_MS) return;
  Serial.println("\nGyári visszaállítás (gomb)");
  factoryConfig();
  saveConfig();
  for (int i = 0; i < 10; i++) { digitalWrite(LED_BUILTIN, i % 2); delay(120); }
  ESP.restart();
}

static bool jsonLong(const char* s, const char* key, long& out) {
  char pat[24];
  snprintf(pat, sizeof pat, "\"%s\"", key);
  const char* p = strstr(s, pat);
  if (!p) return false;
  p = strchr(p + strlen(pat), ':');
  if (!p) return false;
  out = strtol(p + 1, nullptr, 10);
  return true;
}

// JSON-szöveg kiírása idézőjelek közé, escape-pel.
static void jsonEscape(const char* in, char* out, size_t cap) {
  size_t n = 0;
  for (; *in && n + 2 < cap; in++) {
    char c = *in;
    if (c == '"' || c == '\\') { out[n++] = '\\'; out[n++] = c; }
    else if ((uint8_t)c >= 0x20) out[n++] = c;
  }
  out[n] = 0;
}

static bool validName(const char* s) {
  size_t n = strlen(s);
  if (n == 0 || n > 24) return false;
  for (size_t i = 0; i < n; i++) {
    char c = s[i];
    if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-')) return false;
  }
  return s[0] != '-' && s[n - 1] != '-';
}

static bool validPass(const char* s) {
  size_t n = strlen(s);
  if (n < 8 || n > 63) return false;
  for (size_t i = 0; i < n; i++) if ((uint8_t)s[i] < 0x20 || (uint8_t)s[i] > 0x7E) return false;
  return true;
}

// ------------------------------------------------------------ hálózat

static IPAddress broadcastIp() {
  if (WiFi.status() == WL_CONNECTED) {
    IPAddress ip = WiFi.localIP(), mask = WiFi.subnetMask();
    return IPAddress(ip[0] | ~mask[0], ip[1] | ~mask[1], ip[2] | ~mask[2], ip[3] | ~mask[3]);
  }
  IPAddress ap = WiFi.softAPIP();
  return IPAddress(ap[0], ap[1], ap[2], 255);
}

static void sendTo(IPAddress ip, uint16_t port, const char* payload) {
  udp.beginPacket(ip, port);
  udp.write((const uint8_t*)payload, strlen(payload));
  udp.endPacket();
}

static bool clientFresh() {
  return clientKnown && (millis() - clientSeenAt) < CLIENT_TTL_MS;
}

static void broadcast(const char* payload) {
  sendTo(broadcastIp(), UDP_PORT, payload);
  if (clientFresh()) sendTo(clientIp, UDP_PORT, payload);
  Serial.println(payload);
}

static void startAp() {
  if (apOn) return;
  WiFi.mode(staWanted ? WIFI_AP_STA : WIFI_AP);
  WiFi.softAP(apName(), cfg.pass);
  apOn = true;
  Serial.printf("AP be: %s  IP: %s\n", apName(), WiFi.softAPIP().toString().c_str());
}

static void stopAp() {
  if (!apOn) return;
  WiFi.softAPdisconnect(true);
  WiFi.mode(WIFI_STA);
  apOn = false;
  Serial.println("AP ki (otthoni hálózaton vagyunk)");
}

static void startNetwork() {
  WiFi.persistent(false);
  WiFi.setAutoReconnect(true);
  staWanted = cfg.ssid[0] != 0;
  if (cfg.name[0]) strncpy(host, cfg.name, sizeof host - 1);
  else snprintf(host, sizeof host, "rfbridge-%06x", ESP.getChipId());
  WiFi.hostname(host);

  // Az AP mindig elindul: otthoni hálózat nélkül, vagy amíg az nem kapcsolódik,
  // ezen át állítható be a híd.
  startAp();
  if (staWanted) {
    WiFi.begin(cfg.ssid, cfg.wpass);
    staLostAt = millis();
  }
  if (MDNS.begin(host)) {
    MDNS.addService("rfbridge", "udp", UDP_PORT);
    MDNS.addServiceTxt("rfbridge", "udp", "fw", String(FW_VERSION));
  }
}

static void watchNetwork() {
  if (!staWanted) return;
  if (WiFi.status() == WL_CONNECTED) {
    staLostAt = 0;
    // Csatlakoztunk: a saját AP-t lekapcsoljuk (kevesebb zavar, kisebb fogyasztás).
    if (apOn && millis() > 30000) stopAp();
  } else {
    if (staLostAt == 0) staLostAt = millis();
    // Ha az otthoni hálózat tartósan nincs meg, visszajön a saját AP: így a
    // híd mindig elérhető marad, és át lehet állítani.
    if (!apOn && millis() - staLostAt > STA_TIMEOUT_MS) startAp();
  }
}

// ------------------------------------------------------------ csomagok

static void ledOn() {
  digitalWrite(LED_BUILTIN, LOW);   // Wemos: aktív alacsony
  ledOffAt = millis() + LED_MS;
}

static void sendHeartbeat() {
  snprintf(outBuf, sizeof outBuf,
           "{\"type\":\"hb\",\"seq\":%lu,\"uptime\":%lu,\"rx\":%lu,\"defaults\":%d}",
           (unsigned long)++seq, (unsigned long)millis(), (unsigned long)rxCount, isDefaults() ? 1 : 0);
  broadcast(outBuf);
}

static void sendPong(IPAddress to, uint16_t port) {
  char ssidEsc[70], nameEsc[52], apEsc[70];
  bool sta = WiFi.status() == WL_CONNECTED;
  jsonEscape(sta ? cfg.ssid : "", ssidEsc, sizeof ssidEsc);
  jsonEscape(cfg.name, nameEsc, sizeof nameEsc);
  jsonEscape(apName(), apEsc, sizeof apEsc);
  int n = snprintf(outBuf, sizeof outBuf,
           "{\"type\":\"pong\",\"fw\":%u,\"uptime\":%lu,\"rx\":%lu,\"defaults\":%d,"
           "\"mode\":\"%s\",\"ssid\":\"%s\",\"rssi\":%d,\"name\":\"%s\",\"host\":\"%s\","
           "\"apssid\":\"%s\",\"port\":%u",
           FW_VERSION, (unsigned long)millis(), (unsigned long)rxCount, isDefaults() ? 1 : 0,
           sta ? "sta" : "ap", ssidEsc, sta ? WiFi.RSSI() : 0, nameEsc, host, apEsc, UDP_PORT);
  if (isDefaults() && n > 0 && n < (int)sizeof outBuf - 32) {
    strcat(outBuf, ",\"msg\":\"default settings!\"");
  }
  strcat(outBuf, "}");
  sendTo(to, port, outBuf);
}

static void queueForAck(uint32_t s, const char* text) {
  if (!clientFresh()) return;
  int slot = 0;
  for (int i = 0; i < 4; i++) {
    if (!pending[i].used) { slot = i; break; }
    if (pending[i].seq < pending[slot].seq) slot = i;   // a legrégebbit írjuk felül
  }
  pending[slot].used = true;
  pending[slot].seq = s;
  pending[slot].sends = 1;
  pending[slot].lastSent = millis();
  strncpy(pending[slot].text, text, sizeof pending[slot].text - 1);
  pending[slot].text[sizeof pending[slot].text - 1] = 0;
}

static void resendPending() {
  uint32_t now = millis();
  for (int i = 0; i < 4; i++) {
    Pending& p = pending[i];
    if (!p.used) continue;
    if (p.sends >= MAX_SENDS || !clientFresh()) { p.used = false; continue; }
    if (now - p.lastSent >= RESEND_MS) {
      sendTo(clientIp, UDP_PORT, p.text);
      p.sends++;
      p.lastSent = now;
    }
  }
}

static void handleRf() {
  unsigned long code  = rc.getReceivedValue();
  unsigned int  bits  = rc.getReceivedBitlength();
  unsigned int  proto = rc.getReceivedProtocol();
  unsigned int  pulse = rc.getReceivedDelay();
  rc.resetAvailable();

  if (code == 0) return;                       // ismeretlen kódolás / zaj
  uint32_t now = millis();
  if (code == lastCode && (now - lastCodeAt) < DEDUP_MS) {
    lastCodeAt = now;                          // a távirányító ismétli; nyeljük
    return;
  }
  lastCode = code; lastCodeAt = now;
  rxCount++;
  ledOn();

  uint32_t s = ++seq;
  snprintf(outBuf, sizeof outBuf,
           "{\"type\":\"rf\",\"seq\":%lu,\"code\":%lu,\"bits\":%u,\"protocol\":%u,\"pulse\":%u,\"uptime\":%lu}",
           (unsigned long)s, code, bits, proto, pulse, (unsigned long)now);
  broadcast(outBuf);
  queueForAck(s, outBuf);
}

static void handleIncoming() {
  int len = udp.parsePacket();
  if (len <= 0) return;
  int n = udp.read(inBuf, sizeof inBuf - 1);
  if (n < 0) n = 0;
  inBuf[n] = 0;
  IPAddress from = udp.remoteIP();
  uint16_t  port = udp.remotePort();

  if (strncmp(inBuf, "PING", 4) == 0) {
    // A jelentkezés egyben címregisztráció is.
    clientIp     = from;
    clientSeenAt = millis();
    clientKnown  = true;
    sendPong(from, port);
    return;
  }
  if (strstr(inBuf, "\"ack\"")) {
    long s = 0;
    if (jsonLong(inBuf, "seq", s)) {
      for (int i = 0; i < 4; i++) if (pending[i].used && pending[i].seq == (uint32_t)s) pending[i].used = false;
    }
    return;
  }
}

// ------------------------------------------------------------ fő

void setup() {
  Serial.begin(115200);
  pinMode(LED_BUILTIN, OUTPUT);
  digitalWrite(LED_BUILTIN, HIGH);

  pinMode(RESET_PIN, INPUT_PULLUP);

  EEPROM.begin(sizeof(Config));
  loadConfig();
  startNetwork();
  udp.begin(UDP_PORT);
  startWeb();
  rc.enableReceive(digitalPinToInterrupt(RX_PIN));

  Serial.printf("\nGranny Launcher RF híd fw %u  host: %s.local  UDP: %u  %s\n",
                FW_VERSION, host, UDP_PORT, isDefaults() ? "GYÁRI BEÁLLÍTÁS!" : "");
  lastHb = millis();
  sendHeartbeat();
}

void loop() {
  if (rc.available()) handleRf();
  handleIncoming();
  resendPending();
  watchNetwork();
  MDNS.update();
  loopWeb();
  checkResetButton();

  uint32_t now = millis();
  if (now - lastHb >= HEARTBEAT_MS) { lastHb = now; sendHeartbeat(); }
  if (ledOffAt && (int32_t)(now - ledOffAt) >= 0) { digitalWrite(LED_BUILTIN, HIGH); ledOffAt = 0; }
  yield();
}
