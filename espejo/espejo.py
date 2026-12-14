#!/usr/bin/env python3
"""Espejo del i'm Watch: muestra en el navegador la pantalla del reloj REAL o del emulador y le manda toques y teclas.

Perfil "reloj" (por defecto, serial 10.0.0.168:5555):
- Pantalla: lee /dev/graphics/fb0 por el servicio "sync" de adb (240x240, RGB888, stride 720).
- Toques: sendevent en /dev/input/event1 (tactil "foca", ABS_X/ABS_Y 0..240, ABS_PRESSURE 0..1, BTN_TOUCH).
- Teclas: sendevent en /dev/input/event0 ("Power button": KEY_HOME 102, KEY_BACK 158, KEY_END 107).
Perfil "emulador" (automatico con un serial emulator-NNNN; emulador clasico goldfish, API 4):
- Pantalla: /dev/graphics/fb0 en RGB565, 240x239, stride 480, dos paginas; la visible sale de
  /sys/class/graphics/fb0/pan.
- Toques y teclas: /dev/input/event0 ("qwerty2": ABS_X 0..239, ABS_Y 0..238, BTN_TOUCH; HOME, BACK, END y MENU 229).
Panel "Peticiones de la nube" (los dos perfiles): lee, sin escribirlo nunca, el registro JSONL de la nube falsa
(imwatch/complementarias/nube/registros/peticiones.jsonl, una peticion por linea) y lo muestra junto a la pantalla.
Solo biblioteca estandar. Habla con el servidor adb local (127.0.0.1:5037); no escribe archivos en el dispositivo.

Uso:  python3 -I imwatch/espejo/espejo.py [--port 8765] [--serial 10.0.0.168:5555] [--perfil auto|reloj|emulador]
                                          [--nube-registro RUTA] [--nube-sonda HOST:PUERTO] [--sin-nube]
Luego abre http://127.0.0.1:8765
"""
import argparse
import array
import datetime
import http.server
import json
import os
import re
import secrets
import socket
import struct
import threading
import time
import urllib.parse
import zlib

FB = "/dev/graphics/fb0"
PERFILES = {
    # reloj real: mxsfb 240x240 RGB888 (pan siempre 0,0); tactil "foca" con presion
    "reloj": {"w": 240, "h": 240, "bpp": 24, "stride": 720, "pan": False,
              "touch": "/dev/input/event1", "presion": True, "keydev": "/dev/input/event0",
              "keys": {"back": 158, "home": 102, "end": 107}, "nombre": "reloj real",
              "aviso": "Es el reloj real: cada toque llega al reloj."},
    # emulador clasico (goldfish): RGB565 con doble pagina; tactil y teclas en "qwerty2"
    "emulador": {"w": 240, "h": 239, "bpp": 16, "stride": 480, "pan": True,
                 "touch": "/dev/input/event0", "presion": False, "keydev": "/dev/input/event0",
                 "keys": {"back": 158, "home": 102, "end": 107, "menu": 229}, "nombre": "emulador",
                 "aviso": "Es el emulador (sistema del reloj en goldfish): no toca el reloj real."},
}
ETIQUETAS = {"back": "Atrás", "home": "Inicio", "end": "Pantalla on/off", "menu": "Menú"}
AQUI = os.path.dirname(os.path.abspath(__file__))
CAPTURAS = os.path.join(AQUI, "capturas")

# Panel de la nube falsa (imwatch/complementarias/nube/nube.py escribe; el espejo solo lee)
NUBE_REGISTRO = os.path.join(os.path.dirname(AQUI), "complementarias", "nube", "registros", "peticiones.jsonl")
NUBE_ESTADO = "nube_estado.json"   # latido que nube.py deja junto al registro: {"pid", "inicio", "latido", "escucha"}
NUBE_MAX = 500                     # peticiones que el espejo guarda en memoria
NUBE_COLA = 8 << 20                # registro grande: al abrirlo solo se leen los ultimos 8 MB
NUBE_LINEA_MAX = 1 << 20           # en lineas mas largas los cuerpos no van al navegador
NUBE_LATIDO = 30                   # s sin latido: nube colgada
# claves cuyo valor no sale nunca hacia el navegador (minusculas, sin "_" ni "-")
OCULTAR = {"password", "newpassword", "devicepassword", "pass", "passwd", "pwd", "contrasena", "contraseña", "clave",
           "token", "authtoken", "accesstoken", "secret", "authorization", "cookie", "setcookie", "xtoken"}
# valores de UpdateDeviceError (imagent) y de ErrorCodeWeather (app del clima)
ERRORES_IMAGENT = {"SUCCESS", "DEVICE", "TIME", "PASSWORD", "FIRMWARE_OLD", "FIRMWARE_MISSING_OR_INCORRECT",
                   "WAITING_CONFIRMATION", "NEW_TERMS", "NEW_NON_BLOCKING_FIRMWARE", "GENERAL"}
ERRORES_CLIMA = {"SUCCESS", "GENERAL_ERROR", "NOT_CONFIGURED", "WRONG_LOCATION", "WRONG_LOCATION_HOME"}
CLIMA = "it.kynetics.imwatch.weather"
TEMPERATURA = re.compile(r"-?\d{1,3} °C")


class AdbError(RuntimeError):
    pass


class Adb:
    """Cliente minimo del protocolo del servidor adb (host:transport, shell:, sync: RECV)."""

    def __init__(self, serial):
        self.serial = serial.encode()

    @staticmethod
    def _recvall(s, n):
        buf = bytearray()
        while len(buf) < n:
            c = s.recv(n - len(buf))
            if not c:
                raise AdbError(f"conexion cerrada tras {len(buf)}/{n} bytes")
            buf += c
        return bytes(buf)

    def _req(self, s, msg):
        s.sendall(b"%04x" % len(msg) + msg)
        st = self._recvall(s, 4)
        if st != b"OKAY":
            try:
                ln = int(self._recvall(s, 4), 16)
                txt = self._recvall(s, ln).decode(errors="replace")
            except Exception:
                txt = st.decode(errors="replace")
            raise AdbError(txt)

    def _abrir(self, servicio, timeout=15):
        s = socket.create_connection(("127.0.0.1", 5037), timeout=timeout)
        try:
            self._req(s, b"host:transport:" + self.serial)
        except AdbError:
            s.close()
            if b":" not in self.serial:   # emulator-NNNN: no hay a quien reconectar
                raise
            self.reconectar()
            s = socket.create_connection(("127.0.0.1", 5037), timeout=timeout)
            self._req(s, b"host:transport:" + self.serial)
        self._req(s, servicio)
        return s

    def reconectar(self):
        s = socket.create_connection(("127.0.0.1", 5037), timeout=15)
        try:
            self._req(s, b"host:connect:" + self.serial)
            ln = int(self._recvall(s, 4), 16)
            return self._recvall(s, ln).decode(errors="replace")
        finally:
            s.close()

    def shell(self, cmd):
        s = self._abrir(b"shell:" + cmd.encode())
        out = bytearray()
        try:
            while True:
                c = s.recv(65536)
                if not c:
                    break
                out += c
        finally:
            s.close()
        return bytes(out).replace(b"\r\n", b"\n")

    def pull(self, path):
        s = self._abrir(b"sync:")
        try:
            p = path.encode()
            s.sendall(b"RECV" + struct.pack("<I", len(p)) + p)
            out = bytearray()
            while True:
                tag = self._recvall(s, 4)
                ln = struct.unpack("<I", self._recvall(s, 4))[0]
                if tag == b"DATA":
                    out += self._recvall(s, ln)
                elif tag == b"DONE":
                    return bytes(out)
                elif tag == b"FAIL":
                    raise AdbError(self._recvall(s, ln).decode(errors="replace"))
                else:
                    raise AdbError(f"respuesta sync inesperada {tag!r}")
        finally:
            s.close()


_T565 = None


def rgb565_a_rgb(datos):
    """RGB565 little-endian -> RGB888, con una tabla de 65536 entradas (se arma una vez)."""
    global _T565
    if _T565 is None:
        t = []
        for v in range(65536):
            r, g, b = (v >> 11) & 0x1F, (v >> 5) & 0x3F, v & 0x1F
            t.append(bytes(((r << 3) | (r >> 2), (g << 2) | (g >> 4), (b << 3) | (b >> 2))))
        _T565 = t
    a = array.array("H")
    a.frombytes(datos)
    return b"".join(map(_T565.__getitem__, a))


def a_png(rgb, w, h, nivel=1):
    fila = w * 3
    crudo = b"".join(b"\x00" + rgb[y * fila:(y + 1) * fila] for y in range(h))

    def trozo(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    return (b"\x89PNG\r\n\x1a\n" + trozo(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
            + trozo(b"IDAT", zlib.compress(crudo, nivel)) + trozo(b"IEND", b""))


class Reloj:
    """Captura bajo demanda: un hilo lee el framebuffer solo mientras alguien mira (ultimos 3 s),
    a lo sumo `fps` veces por segundo, y solo publica un cuadro nuevo si la imagen cambio."""

    def __init__(self, adb, perfil="reloj", fps=5.0):
        self.adb = adb
        self.perfil = perfil
        self.p = PERFILES[perfil]
        self.W, self.H = self.p["w"], self.p["h"]
        self.keys = self.p["keys"]
        self.periodo = 1.0 / max(0.5, fps)
        self.cond = threading.Condition()
        self.seq = 0
        self.png = None
        self.crudo = None
        self.error = ""
        self.demanda = 0.0
        threading.Thread(target=self._capturar, daemon=True).start()

    def _leer(self):
        p = self.p
        fila = self.W * p["bpp"] // 8
        y0 = 0
        if p["pan"]:   # doble pagina: la visible la dice el yoffset
            y0 = int(self.adb.shell("cat /sys/class/graphics/fb0/pan").decode().strip().split(",")[1])
        datos = self.adb.pull(FB)
        ini, fin = y0 * p["stride"], (y0 + self.H) * p["stride"]
        if len(datos) < fin:
            raise AdbError(f"framebuffer corto: {len(datos)} bytes")
        bloque = datos[ini:fin]
        if p["stride"] != fila:
            bloque = b"".join(bloque[y * p["stride"]:y * p["stride"] + fila] for y in range(self.H))
        return rgb565_a_rgb(bloque) if p["bpp"] == 16 else bloque

    def _capturar(self):
        while True:
            if time.time() - self.demanda > 3:
                time.sleep(0.1)
                continue
            t = time.time()
            try:
                crudo = self._leer()
                with self.cond:
                    self.error = ""
                    if crudo != self.crudo:
                        self.crudo, self.png = crudo, a_png(crudo, self.W, self.H)
                        self.seq += 1
                    self.cond.notify_all()
            except Exception as e:
                with self.cond:
                    self.error = str(e)
                    self.cond.notify_all()
                time.sleep(1.0)
            time.sleep(max(0.0, self.periodo - (time.time() - t)))

    def esperar(self, desde, tope=2.0):
        """Devuelve (seq, png) con seq > desde, o el ultimo cuadro si no cambia nada en `tope` s."""
        self.demanda = time.time()
        fin = time.time() + tope
        with self.cond:
            while (self.png is None or self.seq <= desde) and time.time() < fin:
                if self.error and self.png is None:
                    raise AdbError(self.error)
                self.cond.wait(timeout=0.25)
                self.demanda = time.time()
            if self.png is None:
                raise AdbError(self.error or "sin cuadro todavia")
            return self.seq, self.png

    def cuadro(self):
        return self.esperar(-1, tope=0)[1] if self.png is not None else self.esperar(-1, tope=5)[1]

    @staticmethod
    def _ev(dev, t, c, v):
        return f"sendevent {dev} {t} {c} {v}"

    def _bajar(self, x, y):
        t = self.p["touch"]
        return [self._ev(t, 3, 0, x), self._ev(t, 3, 1, y)] + \
            ([self._ev(t, 3, 24, 1)] if self.p["presion"] else []) + [self._ev(t, 1, 330, 1), self._ev(t, 0, 0, 0)]

    def _subir(self):
        t = self.p["touch"]
        return ([self._ev(t, 3, 24, 0)] if self.p["presion"] else []) + [self._ev(t, 1, 330, 0), self._ev(t, 0, 0, 0)]

    def toque(self, x, y, ms=0):
        x, y = max(0, min(self.W - 1, int(x))), max(0, min(self.H - 1, int(y)))
        pasos = self._bajar(x, y)
        if ms >= 500:
            pasos.append(f"sleep {max(1, round(ms / 1000))}")
        self.adb.shell("; ".join(pasos + self._subir()))

    def deslizar(self, x1, y1, x2, y2, n=6):
        clamp = lambda v, m: max(0, min(m - 1, int(v)))
        x1, y1, x2, y2 = clamp(x1, self.W), clamp(y1, self.H), clamp(x2, self.W), clamp(y2, self.H)
        t = self.p["touch"]
        pasos = self._bajar(x1, y1)
        for i in range(1, n + 1):
            xi = x1 + (x2 - x1) * i // n
            yi = y1 + (y2 - y1) * i // n
            pasos += [self._ev(t, 3, 0, xi), self._ev(t, 3, 1, yi), self._ev(t, 0, 0, 0)]
        self.adb.shell("; ".join(pasos + self._subir()))

    def tecla(self, nombre):
        c, k = self.keys[nombre], self.p["keydev"]
        self.adb.shell("; ".join([self._ev(k, 1, c, 1), self._ev(k, 0, 0, 0),
                                  self._ev(k, 1, c, 0), self._ev(k, 0, 0, 0)]))

    def captura(self):
        png = a_png(self._leer(), self.W, self.H)   # lectura directa: la captura siempre es del momento
        os.makedirs(CAPTURAS, exist_ok=True)
        prefijo = "reloj" if self.perfil == "reloj" else "emulador"
        ruta = os.path.join(CAPTURAS, datetime.datetime.now().strftime(prefijo + "_%Y%m%d_%H%M%S.png"))
        with open(ruta, "wb") as f:
            f.write(png)
        return ruta


def _secreta(clave):
    return isinstance(clave, str) and clave.lower().replace("_", "").replace("-", "") in OCULTAR


def ocultar(x):
    """Copia de x con los valores secretos (contrasenas, tokens) cambiados por "<oculto>". Entra tambien en textos
    que son JSON (appData del Email lleva password). null y "" se dejan: un newPassword null hay que verlo."""
    if isinstance(x, dict):
        return {k: "<oculto>" if _secreta(k) and isinstance(v, str) and v else ocultar(v) for k, v in x.items()}
    if isinstance(x, list):
        return [ocultar(v) for v in x]
    if isinstance(x, str) and x.lstrip()[:1] in ("{", "[") and len(x) < NUBE_LINEA_MAX:
        try:
            dentro = json.loads(x)
        except ValueError:
            return x
        limpio = ocultar(dentro)
        return x if limpio == dentro else json.dumps(limpio, ensure_ascii=False, separators=(",", ":"))
    return x


def _ocultar_texto(s):
    """Para lineas que no son JSON: tapa "...pass...": "valor" y parecidos."""
    return re.sub(r'(?i)("[^"]*(?:pass|token|secret|clave|contrase|authorization|cookie)[^"]*"\s*:\s*")(?:[^"\\]|\\.)*"',
                  r'\1<oculto>"', s)


def _revisar_clima(d, a):
    """Reglas del clima (plan, paso 2.4): lo que tumba la esfera del launcher o deja la app sin datos."""
    locs = d.get("locations") if isinstance(d, dict) else None
    if isinstance(d, dict) and d.get("errorCode") not in ERRORES_CLIMA:
        a("aviso", f"clima: errorCode {d.get('errorCode')!r} no es de ErrorCodeWeather")
    if not isinstance(locs, list) or not locs:
        return a("aviso", "clima: no hay locations")
    casas = [x for x in locs if isinstance(x, dict) and x.get("isHomeLocation") is True]
    if len(casas) != 1:
        a("aviso", f"clima: {len(casas)} ubicaciones con isHomeLocation=true (debe haber 1; con 0 la esfera queda vacia)")
    for loc in locs:
        if not isinstance(loc, dict):
            a("grave", "clima: una ubicacion no es un objeto")
            continue
        casa = loc.get("isHomeLocation") is True
        nivel = "grave" if casa else "aviso"
        lugar = loc.get("location")
        if not isinstance(lugar, str) or "," not in lugar:
            a(nivel, f"clima: location {lugar!r} sin coma: la esfera hace substring(0, indexOf(',')) y se cae")
        conds = loc.get("conditions")
        if not isinstance(conds, list):
            a(nivel, f"clima: conditions de {lugar!r} no es una lista")
            continue
        if len(conds) != 4:
            a("aviso", f"clima: {len(conds)} condiciones en {lugar!r} (deben ser 4: la actual y 3 dias)")
        actuales = []
        for c in conds:
            if not isinstance(c, dict):
                a(nivel, "clima: una condicion no es un objeto")
                continue
            w = c.get("weatherId")
            if not isinstance(w, int) or isinstance(w, bool):
                a(nivel, f"clima: weatherId {w!r} no es entero (WeatherCondition.weatherId es int)")
            elif not 0 <= w <= 14:
                a("aviso", f"clima: weatherId {w} fuera de 0-14: se ve como SUNNY")
            for campo in ("tempCurrent", "tempMax", "tempMin"):
                if campo in c and not (isinstance(c[campo], str) and TEMPERATURA.fullmatch(c[campo])):
                    grave = casa and campo == "tempCurrent"
                    a("grave" if grave else "aviso", f"clima: {campo} {c[campo]!r} no es 'NN °C'"
                      + (": la esfera recorta bytes en getTemp y se cae" if grave else ""))
            if not (isinstance(c.get("date"), str) and c["date"].isdigit()):
                a(nivel, f"clima: date {c.get('date')!r} no es texto con milisegundos (la columna es TEXT NOT NULL)")
            elif "tempCurrent" in c:
                actuales.append(c)
        if casa and actuales:
            orden = sorted((x for x in conds if isinstance(x, dict) and isinstance(x.get("date"), str)),
                           key=lambda x: x["date"])   # la esfera ordena por date como TEXTO
            if len(actuales) > 1 or orden.index(actuales[0]) > 1:
                a("aviso", "clima: la condicion actual (tempCurrent) debe ser unica y quedar 1.a o 2.a por date: "
                           "la esfera solo salta una fila")
        elif casa:
            a("aviso", "clima: la ubicacion de casa no tiene condicion con tempCurrent: la esfera queda sin temperatura")


def revisar_nube(e):
    """Segunda revision, independiente de nube.py, de lo que la nube le contesto a imagent (plan, pasos 2.3 y 2.4).
    Devuelve [{"nivel": "grave"|"aviso", "texto": ...}]. grave: puede desinstalar o instalar apps, cambiar la
    contrasena del dispositivo o tumbar la esfera."""
    av = []

    def a(nivel, texto):
        av.append({"nivel": nivel, "texto": texto})

    if e.get("error"):
        a("aviso", f"la nube anoto un error: {e['error']}")
    resp = e.get("respuesta") if isinstance(e.get("respuesta"), dict) else {}
    estado = resp.get("estado")
    if isinstance(estado, int) and estado >= 400:
        a("aviso", f"la nube contesto HTTP {estado}")
    if not urllib.parse.urlparse(str(e.get("ruta") or "")).path.endswith("/updatedevice") or estado != 200:
        return av
    c = resp.get("cuerpo")
    if not isinstance(c, dict):
        a("grave", "la respuesta a updatedevice no es un objeto JSON: imagent no la puede leer")
        return av
    if c.get("error") not in ERRORES_IMAGENT:
        a("grave", f"error {c.get('error')!r} no es un valor de UpdateDeviceError")
    elif c["error"] != "SUCCESS":
        a("aviso", f"error = {c['error']}: imagent no sigue el camino normal")
    pet = e.get("cuerpo") if isinstance(e.get("cuerpo"), dict) else {}
    pw, npw = pet.get("password"), c.get("newPassword")
    chequeo = e["chequeos"].get("newPassword_igual") if isinstance(e.get("chequeos"), dict) else None

    def claro(v):   # no enmascarado por nube.py
        return isinstance(v, str) and not v.startswith("<")

    if npw is None:
        if pw is not None:
            a("grave", "newPassword falta o es null: imagent guarda null como contrasena del dispositivo")
    elif chequeo is False or (chequeo is None and claro(pw) and claro(npw) and pw != npw):
        a("grave", "newPassword distinto del password recibido: imagent lo guarda como contrasena nueva")
    apps = c.get("apps", [])
    if not isinstance(apps, list):
        a("grave", "apps no es una lista")
        return av
    for app in apps:
        if not isinstance(app, dict):
            a("grave", "un elemento de apps no es un objeto")
            continue
        pid = app.get("id") if isinstance(app.get("id"), str) else "?"
        if pid == "?":
            a("grave", "una app sin id (texto)")
        if app.get("installed") is not True:
            a("grave", f"{pid}: installed no es true: si esta instalada, imagent la DESINSTALA")
        v = app.get("version", 0)
        if not isinstance(v, int) or isinstance(v, bool) or v != 0:
            a("grave", f"{pid}: version {v!r}: debe ser 0 (si supera el versionCode instalado, imagent descarga e instala)")
        if app.get("apk"):
            a("aviso", f"{pid}: trae apk: no debe llevarlo")
        if app.get("subscriptionExpired") is True:
            a("aviso", f"{pid}: subscriptionExpired=true: imagent no le pasa appData")
        d = app.get("appData")
        if d is None:
            a("aviso", f"{pid}: sin appData")
            continue
        if not isinstance(d, str):
            a("grave", f"{pid}: appData debe ser TEXTO con el JSON dentro (UpdateApp.appData es String)")
            continue
        try:
            datos = json.loads(d)
        except ValueError:
            a("aviso", f"{pid}: appData no es JSON valido")
            continue
        if pid == CLIMA:
            _revisar_clima(datos, a)
    return av


def _iso(t):
    return datetime.datetime.fromtimestamp(t).astimezone().isoformat(timespec="seconds")


def _edad(iso):
    """Segundos desde una hora ISO 8601 (sin zona = hora local), o None."""
    try:
        return time.time() - datetime.datetime.fromisoformat(str(iso)).timestamp()
    except (TypeError, ValueError):
        return None


class RegistroNube:
    """Lee el registro JSONL de la nube falsa a medida que crece. Nunca lo escribe ni lo borra. Tolera que todavia no
    exista, que lo trunquen o lo roten y una ultima linea a medio escribir. Cada linea recibe un numero propio "_n"
    (el cursor de /api/nube) y la revision "_revision"; los secretos se tapan antes de mandarla al navegador."""

    def __init__(self, ruta, sonda=None):
        self.ruta = os.path.abspath(ruta)
        self.ruta_estado = os.path.join(os.path.dirname(self.ruta), NUBE_ESTADO)
        self.sonda = sonda                     # (host, puerto) o None
        self.lock = threading.Lock()
        self.base = secrets.token_hex(3)       # cambia si se reinicia el espejo
        self.reinicios = 0                     # cambia si el registro se trunca, se rota o desaparece
        self.n = 0
        self.entradas = []
        self.st = None
        self.error = None
        self._servidor_cache = (0.0, None)
        self._limpiar()

    @property
    def gen(self):
        return f"{self.base}-{self.reinicios}"

    def _limpiar(self):
        self.ident, self.pos, self.resto, self.descartar, self.lineas = None, 0, b"", False, 0
        self.entradas = []

    def _leer(self):
        try:
            st = os.stat(self.ruta)
        except FileNotFoundError:
            if self.ident is not None:
                self.reinicios += 1
                self._limpiar()
            self.st, self.error = None, None
            return
        except OSError as e:
            self.st, self.error = None, str(e)
            return
        if self.ident is not None and ((st.st_dev, st.st_ino) != self.ident or st.st_size < self.pos):
            self.reinicios += 1                # rotado, recreado o truncado
            self._limpiar()
        if self.ident is None:
            self.ident = (st.st_dev, st.st_ino)
            self.pos = max(0, st.st_size - NUBE_COLA)
            self.descartar = self.pos > 0      # empezamos a mitad de una linea
        self.st = st
        if st.st_size <= self.pos:
            self.error = None
            return
        try:
            with open(self.ruta, "rb") as f:
                f.seek(self.pos)
                datos = f.read(st.st_size - self.pos)
        except OSError as e:
            self.error = str(e)
            return
        self.error = None
        self.pos += len(datos)
        lineas = (self.resto + datos).split(b"\n")
        self.resto = lineas.pop()              # sin "\n" final: nube.py aun la esta escribiendo
        for crudo in lineas:
            if self.descartar:
                self.descartar = False
                continue
            if crudo.strip():
                self._agregar(crudo)

    def _agregar(self, crudo):
        self.n += 1
        self.lineas += 1
        try:
            e = json.loads(crudo.decode("utf-8", errors="replace"))
            if not isinstance(e, dict):
                raise ValueError("no es un objeto JSON")
        except ValueError as ex:
            e = {"id": None, "error": f"linea ilegible en el registro: {ex}",
                 "crudo": _ocultar_texto(crudo[:400].decode("utf-8", errors="replace"))}
        else:
            revision = revisar_nube(e)         # antes de ocultar: compara password con newPassword
            if len(crudo) > NUBE_LINEA_MAX:
                aviso = f"<linea de {len(crudo)} bytes: mira el registro>"
                e["cuerpo"] = aviso
                if isinstance(e.get("respuesta"), dict):
                    e["respuesta"] = dict(e["respuesta"], cuerpo=aviso)
            e = ocultar(e)
            e["_revision"] = revision
        e["_n"] = self.n
        self.entradas.append(e)
        if len(self.entradas) > NUBE_MAX:
            del self.entradas[:len(self.entradas) - NUBE_MAX]

    def nuevas(self, desde, gen, maximo=200):
        """Lineas con _n > desde. Si gen no es el actual (espejo o registro reiniciados), todas otra vez."""
        maximo = max(1, min(NUBE_MAX, maximo))
        with self.lock:
            self._leer()
            reinicio = gen != self.gen
            lista = self.entradas if reinicio else [e for e in self.entradas if e["_n"] > desde]
            recortadas = max(0, len(lista) - maximo)
            return {"ok": True, "gen": self.gen, "reinicio": reinicio, "ultimo": self.n, "recortadas": recortadas,
                    "entradas": lista[recortadas:], "estado": self._estado()}

    def estado(self):
        with self.lock:
            self._leer()
            return self._estado()

    def _estado(self):
        servidor, detalle = self._servidor()
        return {"registro": self.ruta, "existe": self.st is not None,
                "bytes": self.st.st_size if self.st else None,
                "modificado": _iso(self.st.st_mtime) if self.st else None,
                "lineas": self.lineas, "ultima_t": next((e["t"] for e in reversed(self.entradas) if e.get("t")), None),
                "servidor": servidor, "detalle": detalle, "error": self.error}

    def _servidor(self):
        """activo | parado | colgado | desconocido, con el latido de nube.py o, si no hay, la sonda TCP opcional."""
        t, valor = self._servidor_cache
        if valor and time.time() - t < (10 if self.sonda else 2):
            return valor
        valor = self._servidor_ahora()
        self._servidor_cache = (time.time(), valor)
        return valor

    def _servidor_ahora(self):
        try:
            with open(self.ruta_estado, encoding="utf-8") as f:
                info = json.load(f)
        except FileNotFoundError:
            info = None
        except (OSError, ValueError) as e:
            return "desconocido", f"{NUBE_ESTADO} ilegible: {e}"
        if isinstance(info, dict):
            pid = info.get("pid")
            if info.get("parado"):
                return "parado", f"nube.py se detuvo {info['parado']}"
            if isinstance(pid, int) and not isinstance(pid, bool) and pid > 0:
                try:
                    os.kill(pid, 0)            # senal 0: solo pregunta si existe
                except ProcessLookupError:
                    return "parado", f"el proceso {pid} ya no existe"
                except PermissionError:
                    pass                       # existe, de otro usuario (root)
            edad = _edad(info.get("latido"))
            escucha = ", ".join(map(str, info.get("escucha") or [])) or "?"
            if edad is not None and edad > NUBE_LATIDO:
                return "colgado", f"pid {pid}, escucha {escucha}; ultimo latido hace {int(edad)} s"
            return "activo", f"pid {pid}, escucha {escucha}" + (f"; latido hace {int(edad)} s" if edad is not None else "")
        if self.sonda:
            try:
                socket.create_connection(self.sonda, timeout=0.5).close()
                return "activo", f"acepta conexiones en {self.sonda[0]}:{self.sonda[1]} (sonda TCP)"
            except OSError as e:
                return "parado", f"no acepta conexiones en {self.sonda[0]}:{self.sonda[1]}: {e}"
        return "desconocido", f"no hay {NUBE_ESTADO}: mira la hora de la ultima peticion"


PAGINA = """<!DOCTYPE html>
<html lang="es"><head><meta charset="utf-8"><title>Espejo i'm Watch: __NOMBRE__</title>
<style>
 :root { color-scheme: light dark; }
 body { margin:0; font:14px -apple-system, system-ui, sans-serif; background:#1b1b1d; color:#e8e8ea;
        display:flex; flex-wrap:wrap; justify-content:center; align-items:flex-start; gap:24px; padding:24px; }
 .columna { display:flex; flex-direction:column; align-items:center; gap:14px; }
 .bisel { background:#0c0c0d; border-radius:56px; padding:44px; box-shadow:0 0 0 2px #333, 0 12px 40px #000a; }
 #pantalla { width:__W2__px; height:__H2__px; image-rendering:pixelated; display:block; cursor:crosshair;
             background:#000; user-select:none; -webkit-user-drag:none; }
 .botones { display:flex; gap:8px; flex-wrap:wrap; justify-content:center; }
 button { font:inherit; padding:7px 14px; border-radius:8px; border:1px solid #444; background:#2a2a2d; color:inherit; cursor:pointer; }
 button:hover { background:#36363a; }
 #estado { font-variant-numeric:tabular-nums; color:#a0a0a8; min-height:1.2em; text-align:center; max-width:560px; }
 .ayuda { color:#8a8a92; font-size:12px; max-width:560px; text-align:center; }
__NUBE_CSS__
</style></head><body>
<main class="columna">
<div class="bisel"><img id="pantalla" alt="pantalla del reloj" draggable="false"></div>
<div class="botones">
__BOTONES__
 <button id="captura">Captura</button>
 <button id="pausa">Pausar</button>
</div>
<div id="estado">conectando…</div>
<div class="ayuda">Clic = toque. Mantener &gt; 0,6 s = pulsación larga. Arrastrar = deslizar. __AVISO__</div>
</main>
<script>
const TOKEN = "__TOKEN__";
const img = document.getElementById('pantalla'), estado = document.getElementById('estado');
let pausado = false, n = 0, t0 = performance.now(), ultimaUrl = null, seq = -1;
async function post(ruta) {
  const r = await fetch(ruta, {method:'POST', headers:{'X-Token':TOKEN}});
  const j = await r.json(); if (!j.ok) throw new Error(j.error || 'error'); return j;
}
async function bucle() {
  if (pausado) { setTimeout(bucle, 300); return; }
  try {
    const r = await fetch('/cuadro.png?desde=' + seq);
    if (!r.ok) throw new Error(await r.text());
    const s = parseInt(r.headers.get('X-Seq') || '-1');
    const blob = await r.blob();
    if (s !== seq) {
      const url = URL.createObjectURL(blob);
      img.src = url; if (ultimaUrl) URL.revokeObjectURL(ultimaUrl); ultimaUrl = url;
      seq = s; n++;
    }
    const dt = (performance.now() - t0) / 1000;
    if (dt > 3) { estado.textContent = (n / dt).toFixed(1) + ' cuadros nuevos/s (solo cuando cambia la pantalla)'; n = 0; t0 = performance.now(); }
    setTimeout(bucle, 0);
  } catch (e) { estado.textContent = 'sin imagen: ' + e.message; setTimeout(bucle, 1500); }
}
function coords(ev) {
  const r = img.getBoundingClientRect();
  return [Math.round((ev.clientX - r.left) / r.width * __W__), Math.round((ev.clientY - r.top) / r.height * __H__)];
}
let ini = null;
img.addEventListener('mousedown', ev => { ev.preventDefault(); ini = {p: coords(ev), t: performance.now()}; });
window.addEventListener('mouseup', async ev => {
  if (!ini) return; const fin = coords(ev), d = Math.hypot(fin[0]-ini.p[0], fin[1]-ini.p[1]);
  const ms = Math.round(performance.now() - ini.t), a = ini; ini = null;
  try {
    if (d < 6) await post(`/toque?x=${a.p[0]}&y=${a.p[1]}&ms=${ms > 600 ? ms : 0}`);
    else await post(`/deslizar?x1=${a.p[0]}&y1=${a.p[1]}&x2=${fin[0]}&y2=${fin[1]}`);
  } catch (e) { estado.textContent = 'toque fallido: ' + e.message; }
});
document.querySelectorAll('[data-tecla]').forEach(b => b.onclick = async () => {
  try { await post('/tecla?nombre=' + b.dataset.tecla); } catch (e) { estado.textContent = 'tecla fallida: ' + e.message; }
});
document.getElementById('captura').onclick = async () => {
  try { const j = await post('/captura'); estado.textContent = 'guardada: ' + j.ruta; } catch (e) { estado.textContent = 'captura fallida: ' + e.message; }
};
document.getElementById('pausa').onclick = ev => { pausado = !pausado; ev.target.textContent = pausado ? 'Seguir' : 'Pausar'; };
bucle();
</script>
__NUBE__
</body></html>"""

NUBE_CSS = """ #nube { width:600px; max-width:100%; box-sizing:border-box; background:#232326; border-radius:14px; padding:14px 16px;
         display:flex; flex-direction:column; gap:10px; max-height:calc(100vh - 48px); }
 #nube header { display:flex; align-items:center; justify-content:space-between; gap:10px; }
 #nube h2 { font-size:15px; margin:0; }
 #nube h4 { margin:10px 0 4px; font-size:12px; color:#a0a0a8; font-weight:600; }
 .pastilla { font-size:12px; padding:3px 10px; border-radius:999px; background:#333; }
 .pastilla.bien { background:#1f4d2b; color:#8ee6a0; } .pastilla.grave { background:#5a1f1f; color:#ffb3ad; }
 .pastilla.aviso { background:#5a4a12; color:#ffd77a; } .pastilla.gris { color:#a0a0a8; }
 .nube-barra { display:flex; gap:8px; align-items:center; flex-wrap:wrap; font-size:12.5px; }
 #nube-filtro { flex:1; min-width:160px; font:inherit; padding:6px 10px; border-radius:8px; border:1px solid #444;
                background:#1b1b1d; color:inherit; }
 #nube-info { font-size:12px; color:#a0a0a8; font-variant-numeric:tabular-nums; }
 #nube-pend { font-size:12.5px; } #nube-pend ul { margin:4px 0 0; padding-left:18px; max-height:140px; overflow:auto; }
 #nube-pend li { cursor:pointer; margin:2px 0; } #nube li.grave { color:#ffb3ad; } #nube li.aviso { color:#ffd77a; }
 #nube-vacio { color:#8a8a92; font-size:12.5px; margin:0; }
 #nube-lista { overflow:auto; flex:1; min-height:120px; display:flex; flex-direction:column; gap:6px; }
 details.peticion { background:#1b1b1d; border-radius:8px; border-left:4px solid #3fb950; padding:6px 10px; }
 details.peticion.aviso { border-left-color:#d29922; } details.peticion.grave { border-left-color:#e5534b; }
 details.peticion > summary { list-style:none; display:flex; flex-wrap:wrap; gap:8px; align-items:baseline;
                              cursor:pointer; font-size:12.5px; }
 details.peticion > summary::-webkit-details-marker { display:none; }
 details.peticion > summary::before { content:'▸'; color:#8a8a92; }
 details.peticion[open] > summary::before { content:'▾'; }
 .peticion .num, .peticion .hora, .peticion .ms { color:#8a8a92; font-variant-numeric:tabular-nums; }
 .peticion .met { font-weight:600; }
 .peticion .ruta { font-family:ui-monospace, Menlo, monospace; flex:1; min-width:14em; overflow-wrap:anywhere; }
 .chip { font-size:11px; padding:1px 7px; border-radius:999px; background:#333; }
 .chip.aviso { background:#5a4a12; } .chip.grave { background:#5a1f1f; }
 #nube pre { background:#141416; border-radius:6px; padding:8px; margin:0; max-height:360px; overflow:auto;
             font:12px/1.4 ui-monospace, Menlo, monospace; white-space:pre; }
 #nube pre .k { color:#9ecbff; } #nube pre .s { color:#a5d6a7; } #nube pre .n { color:#f8c555; }
 #nube pre .b { color:#d2a8ff; } #nube pre .m { color:#8a8a92; font-style:italic; }
 table.apps { border-collapse:collapse; width:100%; font-size:12px; }
 table.apps th, table.apps td { text-align:left; padding:3px 6px; border-bottom:1px solid #333; vertical-align:top; }
 table.apps tr.pend td { color:#ffd77a; }
 .revision { margin:0; padding-left:18px; font-size:12.5px; }
 .peticion .meta { font-size:12px; color:#8a8a92; margin-top:8px; } .peticion .error { color:#ffb3ad; margin-top:6px; }
 .peticion button { margin-top:8px; font-size:12px; padding:4px 10px; }"""

# r""": el JavaScript lleva "\\n" que Python no debe convertir. Usa TOKEN del script principal.
NUBE_PANEL = r"""<section id="nube">
 <header><h2>Peticiones de la nube</h2><span id="nube-servidor" class="pastilla gris">nube: …</span></header>
 <div class="nube-barra">
  <input id="nube-filtro" type="search" placeholder="filtrar: ruta, app, origen, estado">
  <label><input id="nube-solo" type="checkbox"> solo con avisos</label>
  <button id="nube-pausa">Pausar</button>
  <button id="nube-limpiar" title="Oculta lo ya recibido. No borra el registro.">Limpiar vista</button>
 </div>
 <div id="nube-info">leyendo el registro…</div>
 <details id="nube-pend" open><summary>Qué falta resolver (<span id="nube-npend">0</span>)</summary><ul id="nube-lpend"></ul></details>
 <p id="nube-vacio">Todavía no hay peticiones.</p>
 <div id="nube-lista"></div>
</section>
<script>
(() => {
  const $ = id => document.getElementById(id);
  const lista = $('nube-lista'), info = $('nube-info'), pastilla = $('nube-servidor'), filtro = $('nube-filtro'),
        solo = $('nube-solo'), lpend = $('nube-lpend'), npend = $('nube-npend'), vacio = $('nube-vacio');
  const MAXFILAS = 300, CADA = 2000;
  const PENDIENTE = /pendiente|sin resolver|sin datos|falta/i;   // en apps[].accion, origen_datos o nota
  const NOMBRES = {'it.kynetics.imwatch.weather': 'Clima', 'it.kynetics.imwatch.appointments': 'Citas',
    'it.kynetics.imwatch.facebook': 'Facebook', 'it.kynetics.imwatch.twitter': 'Twitter',
    'it.kynetics.imwatch.news': 'Noticias', 'it.kynetics.imwatch.stockmarket': 'Bolsa',
    'it.kynetics.imwatch.email': 'Correo', 'it.kynetics.imwatch.images': 'Imágenes',
    'it.kynetics.imwatch.imarket': 'iMarket', 'it.imwatch.instagram': 'Instagram'};
  let gen = '', ultimo = 0, piso = 0, pausado = false;
  const pend = new Map();

  const el = (tag, cls, txt) => { const e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; };
  const nombre = p => NOMBRES[p] ? `${NOMBRES[p]} (${p})` : String(p ?? '?');
  const hora = t => { const d = t ? new Date(t) : null; return d && !isNaN(d) ? d.toLocaleTimeString('es-MX', {hour12: false}) : '—'; };
  const hace = t => { const s = (Date.now() - new Date(t)) / 1000;
    return isNaN(s) ? '' : s < 90 ? `hace ${Math.round(s)} s` : s < 5400 ? `hace ${Math.round(s / 60)} min` : `hace ${(s / 3600).toFixed(1)} h`; };
  const kb = b => b == null ? '' : b < 1024 ? b + ' B' : b < 1048576 ? (b / 1024).toFixed(1) + ' KB' : (b / 1048576).toFixed(1) + ' MB';
  const esPend = a => PENDIENTE.test([a.accion, a.origen_datos, a.nota].join(' '));
  function comoJSON(s) {
    const c = s.trimStart()[0];
    if (c !== '{' && c !== '[') return undefined;
    try { const j = JSON.parse(s); return j && typeof j === 'object' ? j : undefined; } catch (_) { return undefined; }
  }
  function pintar(v, pre, sang) {   // JSON con sangria y colores; los textos que son JSON (appData) se abren
    const t = (s, c) => pre.appendChild(el('span', c, s));
    if (v === null || typeof v !== 'object') {
      const j = typeof v === 'string' ? comoJSON(v) : undefined;
      if (j !== undefined) { t('«texto con JSON» ', 'm'); pintar(j, pre, sang); }
      else t(typeof v === 'string' ? JSON.stringify(v) : String(v), typeof v === 'string' ? 's' : typeof v === 'number' ? 'n' : 'b');
      return;
    }
    const arr = Array.isArray(v), ks = arr ? [...v.keys()] : Object.keys(v);
    if (!ks.length) { t(arr ? '[]' : '{}'); return; }
    t(arr ? '[\n' : '{\n');
    ks.forEach((k, i) => {
      t(sang + '  ');
      if (!arr) { t(JSON.stringify(k), 'k'); t(': '); }
      pintar(v[k], pre, sang + '  ');
      t(i < ks.length - 1 ? ',\n' : '\n');
    });
    t(sang + (arr ? ']' : '}'));
  }
  function bloque(titulo, v) {
    const d = el('div', 'bloque'), pre = el('pre');
    if (v === undefined) pre.textContent = '(nada)'; else pintar(v, pre, '');
    d.append(el('h4', null, titulo), pre);
    return d;
  }
  function resumen(id, d) {   // lo que importa del appData, en una linea
    if (!d || typeof d !== 'object') return '';
    if (id === 'it.kynetics.imwatch.weather' && Array.isArray(d.locations)) {
      const casa = d.locations.find(l => l && l.isHomeLocation) || d.locations[0] || {};
      const act = (casa.conditions || []).find(c => c && c.tempCurrent) || {};
      return `${d.locations.length} ubic.; casa ${String(casa.location || '?').split(',')[0]}: ${act.tempCurrent || '?'}, weatherId ${act.weatherId ?? '?'}`;
    }
    for (const k of ['notifications', 'appointments', 'feeds', 'photos', 'titles'])
      if (Array.isArray(d[k])) return `${d[k].length} ${k}` + (d.errorCode ? ` · ${d.errorCode}` : '');
    return 'claves: ' + Object.keys(d).join(', ');
  }
  function tablaApps(e) {   // apps[] de nube.py + apps[] de la respuesta, por paquete
    const r = (e.respuesta || {}).cuerpo, deResp = new Map();
    if (r && Array.isArray(r.apps)) for (const a of r.apps) if (a && typeof a === 'object') deResp.set(a.id, a);
    const nube = Array.isArray(e.apps) ? e.apps.filter(a => a && typeof a === 'object') : [];
    const ids = [...new Set([...nube.map(a => a.paquete), ...deResp.keys()])];
    if (!ids.length) return null;
    const tabla = el('table', 'apps'), cab = el('tr');
    for (const h of ['App', 'Acción', 'Datos de', 'Nota', 'Respuesta']) cab.append(el('th', null, h));
    tabla.append(cab);
    for (const id of ids) {
      const n = nube.find(a => a.paquete === id) || {}, a = deResp.get(id), tr = el('tr', esPend(n) ? 'pend' : '');
      let resp = '—';
      if (a) {
        const d = typeof a.appData === 'string' ? comoJSON(a.appData) : undefined;
        resp = `installed ${a.installed} · v${a.version ?? 0}`
             + (typeof a.appData === 'string' ? ` · appData ${kb(a.appData.length)}` : ' · sin appData') + (d ? ' · ' + resumen(id, d) : '');
      }
      for (const c of [nombre(id), n.accion ?? '—', n.origen_datos ?? '—', n.nota ?? '', resp]) tr.append(el('td', null, String(c)));
      tabla.append(tr);
    }
    return tabla;
  }
  function detalle(e) {
    const f = document.createDocumentFragment(), rev = e._revision || [], r = e.respuesta || {};
    if (rev.length) {
      const ul = el('ul', 'revision');
      for (const x of rev) ul.append(el('li', x.nivel, x.texto));
      f.append(el('h4', null, 'Revisión del espejo'), ul);
    }
    if (e.error) f.append(el('div', 'error', 'Error: ' + e.error));
    if (e.crudo) f.append(bloque('Línea (cruda)', e.crudo));
    const t = tablaApps(e);
    if (t) f.append(el('h4', null, 'Apps'), t);
    f.append(el('div', 'meta', `${e.metodo || ''} ${e.ruta || ''} · desde ${e.origen || '?'} · ${e.t || ''} · id ${e.id ?? '?'}`));
    f.append(bloque('Petición: cabeceras', e.cabeceras), bloque('Petición: cuerpo', e.cuerpo),
             bloque(`Respuesta: HTTP ${r.estado ?? '—'}`, r.cuerpo));
    const copiar = el('button', null, 'Copiar JSON');
    copiar.onclick = async () => {
      try { await navigator.clipboard.writeText(JSON.stringify(e, null, 2)); copiar.textContent = 'Copiado'; }
      catch (_) { copiar.textContent = 'No se pudo copiar'; }
    };
    f.append(copiar);
    return f;
  }
  function gravedad(e) {
    const rev = e._revision || [], r = e.respuesta || {};
    if (e.error || rev.some(x => x.nivel === 'grave') || r.estado >= 500) return 'grave';
    if (rev.length || r.estado >= 400 || (Array.isArray(e.apps) ? e.apps : []).some(a => a && esPend(a))) return 'aviso';
    return 'bien';
  }
  function fila(e) {
    const d = el('details', 'peticion ' + gravedad(e)), s = el('summary'), r = e.respuesta || {}, rev = e._revision || [];
    const apps = Array.isArray(e.apps) ? e.apps.filter(a => a && typeof a === 'object') : [];
    const npen = apps.filter(esPend).length;
    s.append(el('span', 'num', '#' + (e.id ?? '?')), el('span', 'hora', hora(e.t)), el('span', 'met', e.metodo || '?'),
             el('span', 'ruta', e.ruta || ('crudo' in e ? 'línea ilegible del registro' : '?')), el('span', 'cod', r.estado ?? '—'), el('span', 'ms', e.ms != null ? e.ms + ' ms' : ''));
    if (apps.length) s.append(el('span', 'chip', apps.length + ' apps'));
    if (npen) s.append(el('span', 'chip aviso', npen + ' pendientes'));
    if (rev.length) s.append(el('span', 'chip ' + (rev.some(x => x.nivel === 'grave') ? 'grave' : 'aviso'), rev.length + ' avisos'));
    if (e.error) s.append(el('span', 'chip grave', 'error'));
    d.append(s);
    d.title = `${e.t || ''} desde ${e.origen || '?'}`;
    d.dataset.buscar = [e.metodo, e.ruta, e.origen, r.estado, ...apps.map(a => a.paquete + ' ' + (NOMBRES[a.paquete] || ''))].join(' ').toLowerCase();
    d.dataset.avisos = rev.length || npen || e.error ? '1' : '';
    d.addEventListener('toggle', () => { if (d.open && !d.dataset.listo) { d.append(detalle(e)); d.dataset.listo = '1'; } });
    return d;
  }
  function filtrar(d) {
    const q = filtro.value.trim().toLowerCase();
    d.hidden = Boolean(q && !d.dataset.buscar.includes(q)) || (solo.checked && !d.dataset.avisos);
  }
  function anotar(clave, texto, e, buscar) {
    const p = pend.get(clave) || {texto, veces: 0, buscar};
    p.veces++; p.t = e.t; pend.set(clave, p);
  }
  function sumarPendientes(e) {   // lo que hay que decidir: rutas sin manejar, apps sin resolver, avisos graves
    const r = e.respuesta || {};
    if ([404, 405, 501].includes(r.estado)) anotar('ruta ' + e.metodo + ' ' + e.ruta, `${e.metodo} ${e.ruta}: la nube no lo maneja (HTTP ${r.estado})`, e, e.ruta);
    for (const a of Array.isArray(e.apps) ? e.apps : [])
      if (a && esPend(a)) anotar('app ' + a.paquete, `${nombre(a.paquete)}: ${[a.accion, a.origen_datos, a.nota].filter(Boolean).join(' · ')}`, e, a.paquete);
    for (const x of e._revision || [])
      if (x.nivel === 'grave') anotar('grave ' + x.texto, 'GRAVE: ' + x.texto, e, '');
  }
  function pintarPendientes() {
    lpend.replaceChildren(); npend.textContent = pend.size;
    for (const p of [...pend.values()].sort((a, b) => String(b.t).localeCompare(String(a.t)))) {
      const li = el('li', p.texto.startsWith('GRAVE') ? 'grave' : 'aviso', `${p.texto} (×${p.veces}, última ${hora(p.t)})`);
      if (p.buscar) { li.title = 'clic: filtrar la lista'; li.onclick = () => { filtro.value = p.buscar; filtrarTodo(); }; }
      lpend.append(li);
    }
  }
  const filtrarTodo = () => lista.querySelectorAll('details.peticion').forEach(filtrar);
  function agregar(e) {
    if (e._n <= piso) return;
    const d = fila(e);
    filtrar(d); lista.prepend(d);   // la mas nueva arriba
    while (lista.children.length > MAXFILAS) lista.lastElementChild.remove();
    sumarPendientes(e);
  }
  function mostrarEstado(est, recortadas) {
    const s = est.servidor || 'desconocido';
    pastilla.textContent = 'nube: ' + ({activo: 'activa', parado: 'parada', colgado: 'colgada'}[s] || 'desconocida');
    pastilla.className = 'pastilla ' + ({activo: 'bien', parado: 'grave', colgado: 'aviso'}[s] || 'gris');
    pastilla.title = est.detalle || '';
    info.textContent = !est.existe ? `Todavía no hay registro en ${est.registro}. Arranca la nube y espera la primera petición.`
      : `${est.lineas} peticiones leídas · última ${est.ultima_t ? hora(est.ultima_t) + ' (' + hace(est.ultima_t) + ')' : '—'} · ${kb(est.bytes)}`
        + (recortadas ? ` · ${recortadas} antiguas sin mostrar` : '') + (est.error ? ' · error: ' + est.error : '');
    info.title = `${est.registro}\n${est.detalle || ''}`;
    vacio.hidden = lista.children.length > 0;
  }
  async function sondear() {
    if (!pausado) {
      try {
        const r = await fetch(`/api/nube?desde=${ultimo}&gen=${encodeURIComponent(gen)}`, {headers: {'X-Token': TOKEN}, cache: 'no-store'});
        if (r.status === 403) throw new Error('el espejo se reinició: recarga la página');
        const j = await r.json();
        if (!j.ok) throw new Error(j.error || 'HTTP ' + r.status);
        if (j.reinicio) { lista.replaceChildren(); pend.clear(); piso = 0; }
        gen = j.gen;
        for (const e of j.entradas) agregar(e);
        if (j.reinicio || j.entradas.length) pintarPendientes();
        ultimo = j.ultimo;
        mostrarEstado(j.estado, j.recortadas);
      } catch (err) {
        pastilla.textContent = 'espejo sin respuesta'; pastilla.className = 'pastilla gris';
        info.textContent = 'panel de la nube: ' + err.message;
      }
    }
    setTimeout(sondear, CADA);
  }
  filtro.oninput = solo.onchange = filtrarTodo;
  $('nube-pausa').onclick = ev => { pausado = !pausado; ev.target.textContent = pausado ? 'Seguir' : 'Pausar'; };
  $('nube-limpiar').onclick = () => { piso = ultimo; lista.replaceChildren(); pend.clear(); pintarPendientes(); vacio.hidden = false; };
  sondear();
})();
</script>"""


def pagina(reloj, token, nube=None):
    p = reloj.p
    botones = "\n".join(f' <button data-tecla="{k}">{ETIQUETAS.get(k, k)}</button>' for k in reloj.keys)
    html = PAGINA
    # las marcas del panel van primero (su texto no lleva otras marcas); __W2__/__H2__ antes que __W__/__H__
    for marca, valor in (("__NUBE_CSS__", NUBE_CSS if nube else ""), ("__NUBE__", NUBE_PANEL if nube else ""),
                         ("__TOKEN__", token), ("__NOMBRE__", p["nombre"]), ("__W2__", str(2 * reloj.W)),
                         ("__H2__", str(2 * reloj.H)), ("__BOTONES__", botones), ("__AVISO__", p["aviso"]),
                         ("__W__", str(reloj.W)), ("__H__", str(reloj.H))):
        html = html.replace(marca, valor)
    return html


def servidor(reloj, token, nube=None):
    html = pagina(reloj, token, nube).encode()

    class H(http.server.BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, fmt, *a):
            pass

        def _enviar(self, codigo, tipo, cuerpo):
            self.send_response(codigo)
            self.send_header("Content-Type", tipo)
            self.send_header("Content-Length", str(len(cuerpo)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(cuerpo)

        def _json(self, codigo, obj):
            self._enviar(codigo, "application/json; charset=utf-8", json.dumps(obj, ensure_ascii=False).encode())

        def _nube(self, ruta):
            # solo con Host 127.0.0.1/localhost (contra DNS rebinding); las peticiones, ademas, con el token de la pagina
            puerto = self.server.server_address[1]
            if self.headers.get("Host") not in (f"127.0.0.1:{puerto}", f"localhost:{puerto}", f"[::1]:{puerto}"):
                return self._json(403, {"ok": False, "error": "host no permitido"})
            q = {k: v[0] for k, v in urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query).items()}
            try:
                if ruta == "/api/nube/estado":   # sin datos personales: vale para curl sin token
                    return self._json(200, {"ok": True, "estado": nube.estado()})
                if ruta != "/api/nube":
                    return self._json(404, {"ok": False, "error": "no existe"})
                if self.headers.get("X-Token") != token:
                    return self._json(403, {"ok": False, "error": "token invalido"})
                return self._json(200, nube.nuevas(int(q.get("desde", 0)), q.get("gen", ""), int(q.get("max", 200))))
            except ValueError:
                return self._json(400, {"ok": False, "error": "parametro invalido"})
            except Exception as e:
                return self._json(500, {"ok": False, "error": str(e)})

        def do_GET(self):
            ruta = urllib.parse.urlparse(self.path).path
            if ruta == "/":
                self._enviar(200, "text/html; charset=utf-8", html)
            elif ruta == "/cuadro.png":
                q = urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query)
                try:
                    desde = int(q.get("desde", ["-1"])[0])
                    seq, png = reloj.esperar(desde)
                    self.send_response(200)
                    self.send_header("Content-Type", "image/png")
                    self.send_header("Content-Length", str(len(png)))
                    self.send_header("Cache-Control", "no-store")
                    self.send_header("X-Seq", str(seq))
                    self.end_headers()
                    self.wfile.write(png)
                except Exception as e:  # reloj desconectado, adb caido...
                    self._enviar(503, "text/plain; charset=utf-8", str(e).encode())
            elif nube is not None and ruta.startswith("/api/nube"):
                self._nube(ruta)
            else:
                self._enviar(404, "text/plain", b"no existe")

        def do_POST(self):
            if self.headers.get("X-Token") != token:
                return self._json(403, {"ok": False, "error": "token invalido"})
            u = urllib.parse.urlparse(self.path)
            q = {k: v[0] for k, v in urllib.parse.parse_qs(u.query).items()}
            try:
                if u.path == "/toque":
                    reloj.toque(float(q["x"]), float(q["y"]), int(q.get("ms", 0)))
                elif u.path == "/deslizar":
                    reloj.deslizar(float(q["x1"]), float(q["y1"]), float(q["x2"]), float(q["y2"]))
                elif u.path == "/tecla":
                    if q.get("nombre") not in reloj.keys:
                        return self._json(400, {"ok": False, "error": "tecla desconocida"})
                    reloj.tecla(q["nombre"])
                elif u.path == "/captura":
                    return self._json(200, {"ok": True, "ruta": reloj.captura()})
                else:
                    return self._json(404, {"ok": False, "error": "no existe"})
                self._json(200, {"ok": True})
            except Exception as e:
                self._json(500, {"ok": False, "error": str(e)})

    return H


def _host_puerto(s):
    host, _, puerto = s.rpartition(":")
    if not host or not puerto.isdigit():
        raise argparse.ArgumentTypeError("usa HOST:PUERTO, por ejemplo 127.0.0.1:443")
    return host.strip("[]"), int(puerto)


def main():
    ap = argparse.ArgumentParser(description="Espejo del i'm Watch")
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--serial", default="10.0.0.168:5555")
    ap.add_argument("--fps", type=float, default=5.0, help="lecturas maximas del framebuffer por segundo (carga del reloj)")
    ap.add_argument("--perfil", choices=["auto", "reloj", "emulador"], default="auto",
                    help="auto: 'emulador' si el serial es emulator-NNNN, si no 'reloj'")
    ap.add_argument("--nube-registro", default=NUBE_REGISTRO, metavar="RUTA",
                    help="registro JSONL de la nube falsa para el panel 'Peticiones de la nube' (solo se lee)")
    ap.add_argument("--nube-sonda", type=_host_puerto, metavar="HOST:PUERTO",
                    help=f"si la nube no deja {NUBE_ESTADO}, ver si acepta conexiones TCP ahi (cada 10 s)")
    ap.add_argument("--sin-nube", action="store_true", help="sin el panel de la nube")
    a = ap.parse_args()
    perfil = a.perfil
    if perfil == "auto":
        perfil = "emulador" if a.serial.startswith("emulator-") else "reloj"
    reloj = Reloj(Adb(a.serial), perfil=perfil, fps=a.fps)
    token = secrets.token_hex(16)
    nube = None if a.sin_nube else RegistroNube(a.nube_registro, sonda=a.nube_sonda)
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", a.port), servidor(reloj, token, nube))
    srv.daemon_threads = True
    print(f"Espejo ({perfil}) de {a.serial} en http://127.0.0.1:{a.port}", flush=True)
    if nube:
        print(f"Panel de la nube: {nube.ruta}", flush=True)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
