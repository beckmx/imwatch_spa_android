#!/usr/bin/env python3
"""nube.py: i'm Cloud falso para el i'm Watch y su emulador.

imagent (it.kynetics.imwatch.imagent) hace POST a
https://www.imcloud.com/imenterprise/updatedevice con {"firmware","id","password"}
y reparte el campo appData de cada app de la respuesta a las apps nativas.
Este servidor contesta en ese formato, con datos que puede resolver solo
(clima de Open-Meteo, noticias RSS re-servidas por la Mac), y anota cada peticion en
registros/peticiones.jsonl para verla en el panel del espejo.

Uso (el emulador llega a la Mac por 10.0.2.2, que aqui es 127.0.0.1):
    python3 -I nube.py                       # 0.0.0.0:443, solo atiende 127.0.0.1
    python3 -I nube.py --modo general        # respuesta inerte {"error":"GENERAL"}
    python3 -I nube.py --permitir 10.0.0.168 # anade el reloj real (aun no probado): a todo
                                             # origen que no sea 127.0.0.1 se le responde GENERAL
                                             # salvo con --reloj-success (ver README, "Reloj real")

Reglas que protegen al reloj (vienen del dex de imagent, ver README.md):
- error siempre "SUCCESS" o "GENERAL"; nunca "apps": null;
- newPassword = el password recibido, u omitido si no vino;
- solo apps instaladas del sistema, con installed true, version 0,
  subscriptionExpired false, sin apk y con appData valido.
"""
import argparse
import concurrent.futures
import datetime
import http.server
import json
import os
import re
import signal
import sys
import threading
import time
import urllib.parse

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)  # python3 -I no agrega la carpeta del script

import datos  # noqa: E402
import transporte  # noqa: E402

RUTA_UPDATE = "/imenterprise/updatedevice"
RUTA_CONFIRM = "/imenterprise/confirmdevice"
OCULTAR = {"password", "newpassword", "devicepassword", "pass", "passwd", "pwd", "token",
           "authtoken", "accesstoken", "secret", "authorization", "cookie", "setcookie", "xtoken"}
MAX_CUERPO = 16 << 10  # imagent manda ~100 bytes
MAX_REG = 8000         # bytes de cuerpo/respuesta que se anotan por peticion
PLAZO_APPS = 25        # s para armar todos los appData (imagent espera 60 s la respuesta)
LOCAL = "127.0.0.1"
# paquete -> unica fuente que puede recibir. Solo apps del sistema con servicio UPDATE.
FUENTE_DE = {
    "it.kynetics.imwatch.weather": "clima",
    "it.kynetics.imwatch.news": "noticias",
    "it.kynetics.imwatch.appointments": "citas",
}
# imagent arma el appData de imarket; imusic provoca "New apps!" y borrados en cada ciclo
PROHIBIDAS = {"it.kynetics.imwatch.imarket", "it.kynetics.imwatch.imusic"}
_CONTROL = {c: "\\x%02x" % c for c in list(range(0x20)) + list(range(0x7f, 0xa0))}


def ahora_iso():
    return datetime.datetime.now().astimezone().isoformat(timespec="milliseconds")


def _clave(k):
    return re.sub(r"[_\-]", "", str(k).lower())


def ocultar(v, clave=None):
    """Tapa secretos (textos no vacios); deja null como null. Entra en appData si es JSON."""
    if clave is not None and _clave(clave) in OCULTAR and isinstance(v, str) and v:
        return "<oculto>"
    if clave is not None and _clave(clave) == "id" and isinstance(v, str) and v:
        return v[:3] + "…" + v[-2:] if len(v) >= 8 else "<oculto>"  # android_id del reloj
    if isinstance(v, dict):
        return {k: ocultar(x, k) for k, x in v.items()}
    if isinstance(v, list):
        return [ocultar(x) for x in v]
    if isinstance(v, str) and v[:1] in "{[":
        try:
            dentro = json.loads(v)
        except ValueError:
            return v
        tapado = ocultar(dentro)
        return json.dumps(tapado, ensure_ascii=False) if tapado != dentro else v
    return v


def tapar_texto(texto):
    """Cuerpo que no es JSON valido (p. ej. cortado): tapa password/token/id igual."""
    texto = re.sub(r'(?i)("[^"]*(?:pass|pwd|token|secret|authorization|cookie)[^"]*"\s*:\s*")(?:[^"\\]|\\.)*"?',
                   r'\1<oculto>"', texto)
    return re.sub(r'("id"\s*:\s*")((?:[^"\\]|\\.){0,3})(?:[^"\\]|\\.)*"?', r'\1\2…"', texto)


def recortar(s, n=MAX_REG):
    return s if len(s) <= n else s[:n] + "…(recortado, %d en total)" % len(s)


class Registro:
    """peticiones.jsonl (una linea por peticion, un solo write) y latido nube_estado.json."""

    def __init__(self, ruta, escucha):
        self.ruta = ruta
        self.estado = os.path.join(os.path.dirname(ruta), "nube_estado.json")
        self.lock = threading.Lock()
        self.escucha = escucha
        self.inicio = ahora_iso()
        os.makedirs(os.path.dirname(ruta), exist_ok=True)
        self.n = self._ultimo_id()

    def _ultimo_id(self):
        try:
            with open(self.ruta, "rb") as f:
                f.seek(0, 2)
                f.seek(max(0, f.tell() - 65536))
                lineas = f.read().splitlines()
            for l in reversed(lineas):
                try:
                    return int(json.loads(l).get("id") or 0)
                except (ValueError, AttributeError):
                    continue
        except OSError:
            pass
        return 0

    def anotar(self, entrada):
        with self.lock:
            n = self.n + 1
            linea = json.dumps({"id": n, **entrada}, ensure_ascii=False) + "\n"
            os.makedirs(os.path.dirname(self.ruta), exist_ok=True)
            # errors=replace: un surrogate suelto sale como "?" y la linea sigue siendo JSON valido
            with open(self.ruta, "a", encoding="utf-8", errors="replace") as f:
                f.write(linea)
                f.flush()
            self.n = n
            return n

    def latir(self, parado=False):
        d = {"pid": os.getpid()}
        if parado:
            d["parado"] = ahora_iso()
        else:
            d.update(inicio=self.inicio, latido=ahora_iso(), escucha=self.escucha)
        tmp = self.estado + ".tmp"
        os.makedirs(os.path.dirname(self.estado), exist_ok=True)
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(d, f)
        os.replace(tmp, self.estado)


def aviso(msg):
    try:  # sin stderr (tuberia cerrada) el servidor debe seguir atendiendo
        print(time.strftime("%H:%M:%S"), str(msg).translate(_CONTROL), file=sys.stderr, flush=True)
    except (OSError, ValueError):
        pass


class Manejador(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"  # contesta "100 Continue" solo
    server_version = "imcloud-falso"
    sys_version = ""
    timeout = 30  # lectura por conexion (cubre 443 tras el handshake y 8080)

    def log_message(self, fmt, *args):
        aviso("%s %s" % (self.client_address[0], fmt % args))  # aviso() escapa caracteres de control

    def _leer_cuerpo(self):
        n = int(self.headers.get("Content-Length") or 0)
        if n < 0 or n > MAX_CUERPO:
            raise ValueError("Content-Length fuera de rango: %d" % n)
        crudo = self.rfile.read(n) if n else b""
        texto = crudo.decode("latin-1")  # Gson lo codifica en ISO-8859-1
        try:
            obj = json.loads(texto) if texto.strip() else None
            json.dumps(obj, allow_nan=False)  # NaN/Infinity romperian el JSON.parse del espejo
            return obj, texto
        except ValueError:
            return None, texto

    def _responder(self, estado, cuerpo):
        if isinstance(cuerpo, (dict, list)):
            datos_b = (json.dumps(cuerpo, ensure_ascii=True, separators=(",", ":")) + "\n").encode("ascii")
            tipo = "application/json; charset=utf-8"
        elif isinstance(cuerpo, bytes):
            datos_b, tipo = cuerpo, "application/rss+xml; charset=utf-8"
        else:
            datos_b = (cuerpo or "").encode("utf-8")
            tipo = "text/plain; charset=utf-8"
        self.send_response(estado)
        self.send_header("Content-Type", tipo)
        self.send_header("Content-Length", str(len(datos_b)))
        self.send_header("Connection", "close")  # el cliente nunca libera la conexion
        self.end_headers()
        self.wfile.write(datos_b)
        self.close_connection = True

    def _ruta(self):
        r = self.path
        if r.startswith("http://") or r.startswith("https://"):  # URI absoluta
            r = "/" + r.split("://", 1)[1].split("/", 1)[-1]
        return r.split("?", 1)[0]

    def _feed_valido(self, ruta):
        """El servidor de 8080 solo sirve GET /feeds/news/N.xml al cliente Java del reloj."""
        if self.command != "GET" or not re.fullmatch(r"/feeds/news/\d+\.xml", ruta):
            return False
        if self.headers.get("Origin") or any(k.lower().startswith("sec-fetch-") for k in self.headers):
            return False  # navegador: nunca lo es el reloj (User-Agent "Java0")
        puerto = self.server.server_address[1]
        base = urllib.parse.urlsplit(self.server.nube.conf.get("noticias", {}).get("base_url", ""))
        validos = {base.netloc, "127.0.0.1:%d" % puerto, "localhost:%d" % puerto}
        return self.headers.get("Host", "") in validos

    def _atender(self):
        t0 = time.monotonic()
        nube = self.server.nube
        ruta = self._ruta()
        if self.server.ctx is None and not self._feed_valido(ruta):
            # 8080 es HTTP plano en loopback: no se lee ni se anota nada que no sea un feed
            self._responder(404, "")
            aviso("feeds: rechazado %s %s" % (self.command, ruta[:200]))
            return
        entrada = {"t": ahora_iso(), "origen": "%s:%d" % self.client_address[:2],
                   "metodo": self.command, "ruta": recortar(self.path, 500),
                   "cabeceras": [[k, "<oculto>" if _clave(k) in OCULTAR and v else recortar(v, 256)]
                                 for k, v in list(self.headers.items())[:20]],
                   "cuerpo": None, "respuesta": None, "apps": [], "error": None}
        estado, resp = 404, ""
        try:
            cuerpo, texto = self._leer_cuerpo() if self.command == "POST" else (None, "")
            if cuerpo is not None:
                entrada["cuerpo"] = ocultar(cuerpo)
                if len(json.dumps(entrada["cuerpo"], ensure_ascii=False)) > MAX_REG:
                    entrada["cuerpo"] = recortar(json.dumps(entrada["cuerpo"], ensure_ascii=False))
            else:
                entrada["cuerpo"] = tapar_texto(recortar(texto)) or None
            if self.command == "POST" and ruta == RUTA_UPDATE:
                estado = 200
                resp, apps, chequeos, nota = nube.responder_update(cuerpo, self.client_address[0])
                entrada["apps"] = apps
                entrada["chequeos"] = chequeos
                if nota:
                    entrada["error"] = nota
            elif self.command == "POST" and ruta == RUTA_CONFIRM:
                # solo llega si alguna vez se respondio WAITING_CONFIRMATION (nunca lo hacemos)
                estado, resp = 200, {"error": "GENERAL"}
                entrada["error"] = "confirmdevice sin resolver: nunca deberia llegar"
            elif self.server.ctx is None:
                rss = datos.feed(ruta, nube.conf)
                if rss is None:
                    entrada["error"] = "feed sin resolver"
                else:
                    estado, resp = 200, rss
            else:
                entrada["error"] = "ruta sin resolver"
        except Exception as e:  # noqa: BLE001 - se anota y se responde algo inerte
            entrada["error"] = "excepcion: %r" % (e,)
            if ruta == RUTA_UPDATE:
                estado, resp = 200, {"error": "GENERAL"}
        try:
            self._responder(estado, resp)
        except OSError as e:  # el cliente se fue: igual se anota
            entrada["error"] = ((entrada["error"] + "; ") if entrada["error"] else "") + \
                "cliente cerro antes de la respuesta: %r" % (e,)
        if isinstance(resp, bytes):
            cuerpo_reg = "%d bytes RSS: %s" % (len(resp), resp[:600].decode("utf-8", "replace"))
        else:
            cuerpo_reg = ocultar(resp) if resp != "" else None
        entrada["respuesta"] = {"estado": estado, "cuerpo": cuerpo_reg}
        entrada["ms"] = int((time.monotonic() - t0) * 1000)
        n = nube.registro.anotar(entrada)
        aviso("#%d %s %s -> %d (%s)" % (n, self.command, ruta[:200], estado,
                                         ", ".join("%s:%s" % (a["paquete"].split(".")[-1], a["accion"])
                                                   for a in entrada["apps"]) or "-"))

    def do_POST(self):
        self._atender()

    def do_GET(self):
        self._atender()

    def do_HEAD(self):
        self._atender()


def validar_config(conf):
    """Errores que harian dano al reloj; se revisan al arrancar (sale con el motivo)."""
    datos._exigir(conf.get("modo", "success") in ("success", "general"),
                  "modo invalido en config.json: %r (success o general)" % conf.get("modo"))
    for paquete, fuente in conf.get("apps", {}).items():
        datos._exigir(paquete not in PROHIBIDAS, "%s no se lista nunca" % paquete)
        datos._exigir(FUENTE_DE.get(paquete) == fuente,
                      "app/fuente no permitida: %s=%s (permitidas: %s)" % (paquete, fuente, FUENTE_DE))
    for paquete in conf.get("pendientes", []):
        datos._exigir(paquete not in conf.get("apps", {}), "%s esta en apps y en pendientes" % paquete)
    datos.validar_config(conf)


class Nube:
    def __init__(self, conf, registro, success_remoto=False):
        self.conf = conf
        self.registro = registro
        self.modo = conf.get("modo", "success")
        self.success_remoto = success_remoto
        self.hilos = concurrent.futures.ThreadPoolExecutor(max_workers=8, thread_name_prefix="appdata")

    def _generar_todo(self):
        """Arma los appData en paralelo con un plazo total; lo que no llega no se lista."""
        apps = list(self.conf.get("apps", {}).items())
        fut = {self.hilos.submit(datos.generar, fuente, self.conf): (paquete, fuente) for paquete, fuente in apps}
        concurrent.futures.wait(fut, timeout=PLAZO_APPS)
        res = {}
        for f, (paquete, fuente) in fut.items():
            if not f.done():
                res[paquete] = (None, fuente, "pendiente: tardo mas de %d s (sigue en segundo plano)" % PLAZO_APPS)
            elif f.exception() is not None:
                res[paquete] = (None, fuente, "pendiente: fallo al generar (%r)" % (f.exception(),))
            else:
                res[paquete] = f.result()
        return [(paquete, res[paquete]) for paquete, _ in apps]

    def responder_update(self, peticion, origen=LOCAL):
        """Devuelve (respuesta, apps_para_registro, chequeos, nota)."""
        if (not isinstance(peticion, dict) or not isinstance(peticion.get("id"), str) or not peticion["id"]
                or not isinstance(peticion.get("firmware"), str)):
            return {"error": "GENERAL"}, [], {}, "peticion invalida (id/firmware): respuesta inerte GENERAL"
        password = peticion.get("password")
        if self.modo != "success":  # falla cerrado
            return {"error": "GENERAL"}, [], {"newPassword_igual": True}, None
        if origen != LOCAL and not self.success_remoto:
            # reloj real: SUCCESS borra datos (imarket, citas, noticias); hace falta --reloj-success
            return {"error": "GENERAL"}, [], {"newPassword_igual": True}, \
                "origen %s sin --reloj-success: respuesta inerte GENERAL" % origen
        resp = {"error": "SUCCESS", "apps": []}
        if isinstance(password, str):
            resp["newPassword"] = password  # nunca cambiar ni borrar la contrasena del reloj
        apps_reg = []
        for paquete, (app_data, origen_datos, nota) in self._generar_todo():
            if app_data is None:
                apps_reg.append({"paquete": paquete, "accion": "omitir", "origen_datos": origen_datos,
                                 "nota": nota or "sin datos: no se lista"})
                continue
            resp["apps"].append({"id": paquete, "installed": True, "version": 0,
                                 "subscriptionExpired": False, "notificationActive": False,
                                 "appData": json.dumps(app_data, ensure_ascii=False, separators=(",", ":"))})
            apps_reg.append({"paquete": paquete, "accion": "actualizar", "origen_datos": origen_datos,
                             "nota": nota or ""})
        for paquete in self.conf.get("pendientes", []):
            apps_reg.append({"paquete": paquete, "accion": "pendiente", "origen_datos": "ninguno",
                             "nota": "sin resolver: no se lista"})
        chequeos = {"newPassword_igual": resp.get("newPassword") == password}
        return resp, apps_reg, chequeos, None


def principal():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--escucha", default="0.0.0.0", help="direccion (sin root, macOS solo deja 0.0.0.0:443)")
    ap.add_argument("--puerto", type=int, default=443)
    ap.add_argument("--permitir", action="append", default=[],
                    help="IP o red que puede conectarse (127.0.0.1 siempre: el emulador)")
    ap.add_argument("--config", default=os.path.join(AQUI, "config.json"))
    ap.add_argument("--registro", default=os.path.join(AQUI, "registros", "peticiones.jsonl"))
    ap.add_argument("--modo", choices=["success", "general"], help="anula el modo de config.json")
    ap.add_argument("--puerto-feeds", type=int, default=8080, help="HTTP plano para los RSS (0 = apagado)")
    ap.add_argument("--reloj-success", action="store_true",
                    help="responder SUCCESS tambien a origenes de --permitir (borra datos del reloj: ver README)")
    a = ap.parse_args()

    with open(a.config, encoding="utf-8") as f:
        conf = json.load(f)
    if a.modo:
        conf["modo"] = a.modo
    try:
        validar_config(conf)
    except ValueError as e:
        sys.exit("config.json: %s" % e)
    permitidas = ["127.0.0.1/32"] + a.permitir
    ctx = transporte.contexto_tls(os.path.join(AQUI, "tls", "cert.pem"), os.path.join(AQUI, "tls", "key.pem"))
    escucha = "%s:%d" % (a.escucha, a.puerto)
    registro = Registro(a.registro, [escucha])
    srv = transporte.ServidorFiltrado((a.escucha, a.puerto), Manejador, permitidas, ctx, aviso)
    srv.nube = Nube(conf, registro, a.reloj_success)
    feeds = None
    if a.puerto_feeds:
        # el reloj baja los RSS de news por HTTP plano (10.0.2.2:8080 en el emulador)
        feeds = transporte.ServidorFiltrado(("127.0.0.1", a.puerto_feeds), Manejador, permitidas, None, aviso)
        feeds.nube = srv.nube
        transporte.arrancar(feeds, "feeds")
        registro.escucha.append("127.0.0.1:%d" % a.puerto_feeds)

    fin = threading.Event()

    def latidos():
        while not fin.wait(5):
            try:
                registro.latir()
            except OSError as e:
                aviso("latido: %s" % e)

    def parar(*_):
        fin.set()
        threading.Thread(target=srv.shutdown, daemon=True).start()

    signal.signal(signal.SIGTERM, parar)
    signal.signal(signal.SIGINT, parar)
    registro.latir()
    threading.Thread(target=latidos, name="latido", daemon=True).start()
    aviso("nube falsa en https://%s (permitidas: %s), modo %s%s, registro %s"
          % (escucha, ", ".join(permitidas), conf.get("modo", "success"),
             " (tambien a origenes remotos)" if a.reloj_success else " (solo a 127.0.0.1)", a.registro))
    try:
        srv.serve_forever()
    finally:
        fin.set()
        srv.server_close()
        if feeds:
            feeds.shutdown()
            feeds.server_close()
        try:
            registro.latir(parado=True)
        except OSError as e:
            aviso("latido final: %s" % e)
        srv.nube.hilos.shutdown(wait=False, cancel_futures=True)
        aviso("nube falsa parada")


if __name__ == "__main__":
    principal()
