"""datos.py: arma el appData de cada app del reloj (formatos sacados del dex; ver README.md).

generar(fuente, conf) -> (objeto_appData | None, origen_datos, nota)
  None significa "no listar la app en esta respuesta" (nunca mandar appData vacio por error:
  weather borra su base de datos antes de leerlo).
feed(ruta, conf) -> (bytes RSS | None): feeds que el reloj baja de la Mac (news).
validar_config(conf): revisa config.json al arrancar; lanza ValueError con el motivo.
"""
import calendar
import email.utils
import json
import math
import os
import re
import ssl
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape

UA = "imwatch-nube-falsa/1.0 (uso personal)"
ESPERA_TRAS_FALLO = 180  # s sin reintentar una fuente externa caida (hay valor viejo que servir)
_cache = {}   # clave -> (monotonic, valor)
_fallos = {}  # clave -> (monotonic, error)
_lock = threading.Lock()

# El Python de python.org no trae CAs: se usan las de macOS (/etc/ssl/cert.pem), verificando.
_CAS = "/etc/ssl/cert.pem" if os.path.exists("/etc/ssl/cert.pem") else None
_CTX = ssl.create_default_context(cafile=_CAS)
ERRORES_RED = (urllib.error.URLError, OSError, ValueError)  # ValueError: JSON/XML ilegible


class ReglaRota(ValueError):
    """Un dato rompe una regla del reloj o de config.json (no es un fallo de red)."""


def _exigir(condicion, motivo):
    # no assert: python -O los quitaria y estas reglas protegen al reloj
    if not condicion:
        raise ReglaRota(motivo)


def _bajar(url, segundos=15):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=segundos, context=_CTX) as r:
        return r.read()


def _cacheado(clave, ttl, funcion):
    """Devuelve (valor, estado). estado: "nuevo", "cache" o "respaldo: <edad> (<error>)".

    Si funcion falla reusa el ultimo valor bueno (aunque haya vencido) y no reintenta
    durante ESPERA_TRAS_FALLO s. Sin valor bueno, relanza el error.
    """
    ahora = time.monotonic()
    with _lock:
        v = _cache.get(clave)
        f = _fallos.get(clave)
    if v and ahora - v[0] < ttl:
        return v[1], "cache"
    if v and f and ahora - f[0] < ESPERA_TRAS_FALLO:
        return v[1], "respaldo de hace %d min (fallo: %s)" % ((ahora - v[0]) // 60, f[1])
    try:
        nuevo = funcion()
    except Exception as e:
        with _lock:
            _fallos[clave] = (ahora, str(e)[:200])
        if v:
            return v[1], "respaldo de hace %d min (fallo: %s)" % ((ahora - v[0]) // 60, e)
        raise
    with _lock:
        _cache[clave] = (time.monotonic(), nuevo)
        _fallos.pop(clave, None)
    return nuevo, "nuevo"


# ---------------------------------------------------------------- clima (weather + launcher)
# WMO (Open-Meteo) -> weatherId del reloj (0..12; 13 y 14 son iconos duplicados, no se usan)
WMO = {0: 11, 1: 11, 2: 6, 3: 3, 45: 4, 48: 4, 51: 5, 53: 5, 55: 5, 56: 8, 57: 8, 61: 7, 63: 7, 65: 7,
       66: 8, 67: 8, 71: 9, 73: 9, 75: 9, 77: 9, 80: 7, 81: 7, 82: 7, 85: 9, 86: 9, 95: 12, 96: 10, 99: 10}
LLUVIA = {51, 53, 55, 61, 63, 65, 80, 81, 82}
NIEVE = {71, 73, 75, 77, 85, 86}
TORMENTA = {95, 96, 99}


def _weather_id(codigo, prob=None):
    if codigo is None:
        return 3
    codigo = int(codigo)
    w = WMO.get(codigo, 3)
    if prob is not None and prob < 50:
        if codigo in LLUVIA:
            return 0  # CHANCE_OF_RAIN
        if codigo in NIEVE:
            return 1  # CHANCE_OF_SNOW
        if codigo in TORMENTA:
            return 2  # CHANCE_OF_STORM
    return w


def _temp(v, unidad):
    # "32 °C": >= 4 bytes; getTemp del launcher quita los 3 bytes previos a la letra
    return "%d \u00b0%s" % (int(math.floor(float(v) + 0.5)), unidad)


def _nombre_ubicacion(u):
    ciudad = re.sub(r"\s*,\s*|\s+", " ", u["nombre"]).strip()
    pais = re.sub(r"\s+", " ", u["pais"]).strip()
    return "%s, %s" % (ciudad, pais)


def _ubicacion(u, casa, ahora_ms):
    unidad = u.get("unidad", "C")
    q = {"latitude": u["lat"], "longitude": u["lon"], "current": "temperature_2m,weather_code",
         "daily": "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max",
         "timezone": "auto", "forecast_days": 3}
    if unidad == "F":
        q["temperature_unit"] = "fahrenheit"
    d = json.loads(_bajar("https://api.open-meteo.com/v1/forecast?" + urllib.parse.urlencode(q)))
    c, dl = d["current"], d["daily"]
    # la actual lleva min/max: la Weather app los muestra ("null | null" si faltan)
    conds = [{"date": str(ahora_ms), "tempCurrent": _temp(c["temperature_2m"], unidad),
              "tempMax": _temp(dl["temperature_2m_max"][0], unidad),
              "tempMin": _temp(dl["temperature_2m_min"][0], unidad),
              "weatherId": _weather_id(c["weather_code"])}]
    probs = dl.get("precipitation_probability_max") or [None] * 3
    for k in range(3):
        y, m, dd = map(int, dl["time"][k].split("-"))
        mediodia = calendar.timegm((y, m, dd, 12, 0, 0)) * 1000
        conds.append({"date": str(max(mediodia, ahora_ms + 1 + k)),
                      "tempMax": _temp(dl["temperature_2m_max"][k], unidad),
                      "tempMin": _temp(dl["temperature_2m_min"][k], unidad),
                      "weatherId": _weather_id(dl["weather_code"][k], probs[k])})
    return {"location": _nombre_ubicacion(u), "conditions": conds, "isHomeLocation": casa, "isError": False}


def validar_clima(d):
    """Reglas del launcher (WeatherView.setWeather) y de la app weather; lanza ValueError."""
    _exigir(d.get("errorCode") == "SUCCESS", "errorCode distinto de SUCCESS")
    L = d.get("locations") or []
    _exigir(L and L[0].get("isHomeLocation") is True, "la casa debe ir primero")
    _exigir(sum(1 for l in L if l.get("isHomeLocation")) == 1, "debe haber exactamente una casa")
    _exigir(len({l["location"].lower() for l in L}) == len(L), "ubicaciones repetidas")
    for l in L:
        nombre = l["location"]
        _exigir(l.get("isError") is False, "%s: isError debe ser false" % nombre)
        _exigir("," in nombre and nombre.index(",") > 0, "%r: sin ciudad antes de la coma" % nombre)
        _exigir(nombre.split(",", 1)[1].strip(), "%r: sin pais" % nombre)
        cs = l["conditions"]
        _exigir(len(cs) == 4 and "tempCurrent" in cs[0], "%s: se esperan actual + 3 dias" % nombre)
        _exigir(all("tempCurrent" not in c for c in cs[1:]), "%s: tempCurrent solo en la actual" % nombre)
        _exigir(all(isinstance(c["date"], str) and len(c["date"]) == 13 and c["date"].isdigit() for c in cs),
                "%s: date debe ser texto de 13 digitos" % nombre)
        _exigir(int(cs[0]["date"]) < min(int(c["date"]) for c in cs[1:]),
                "%s: la actual debe tener la fecha menor" % nombre)
        for c in cs:
            _exigir(type(c["weatherId"]) is int and 0 <= c["weatherId"] <= 12, "%s: weatherId fuera de 0..12" % nombre)
            for k in ("tempCurrent", "tempMax", "tempMin"):
                if k in c:
                    b = c[k].encode("utf-8")
                    _exigir(len(b) >= 5 and b[-4:-1] == b" \xc2\xb0" and b[-1:] in (b"C", b"F"),
                            "%s: temperatura con formato malo %r" % (nombre, c[k]))


def clima(conf):
    ubic = conf.get("clima", {}).get("ubicaciones", [])
    if not ubic:
        return None, "ninguno", "pendiente: sin ubicaciones en config.json (no se lista)"

    def armar():
        ahora_ms = int(time.time() * 1000)
        d = {"errorCode": "SUCCESS",
             "locations": [_ubicacion(u, i == 0, ahora_ms) for i, u in enumerate(ubic)]}
        validar_clima(d)
        return d

    try:
        d, estado = _cacheado("clima", conf.get("clima", {}).get("cache_s", 900), armar)
    except ReglaRota as e:  # sin datos buenos: no listar (no vaciar la base del reloj)
        return None, "open-meteo", "pendiente: el clima rompe una regla del reloj (%s)" % (e,)
    except ERRORES_RED as e:
        return None, "open-meteo", "pendiente: open-meteo fallo y no hay cache (%s)" % (e,)
    except (KeyError, TypeError) as e:
        return None, "config", "pendiente: config de clima o respuesta inesperada (%r)" % (e,)
    casa = d["locations"][0]
    nota = "%s %s, weatherId %d" % (casa["location"], casa["conditions"][0]["tempCurrent"],
                                    casa["conditions"][0]["weatherId"])
    if estado.startswith("respaldo"):
        nota += "; " + estado
    return d, "open-meteo" if estado == "nuevo" else "cache", nota


# ---------------------------------------------------------------- noticias (news)
def noticias(conf):
    n = conf.get("noticias", {})
    fuentes = n.get("fuentes", [])
    if not fuentes:
        return None, "ninguno", "pendiente: sin fuentes en config.json (no se lista)"
    base = n.get("base_url", "http://10.0.2.2:8080").rstrip("/")
    # URLs estables: cambiar una URL borra las noticias guardadas de esa pagina
    d = {"feeds": [{"feed": "%s/feeds/news/%d.xml" % (base, i)} for i in range(len(fuentes))]}
    return d, "rss local", "%d paginas: %s" % (len(fuentes), ", ".join(f["titulo"] for f in fuentes))


def _limpiar(s):
    return re.sub(r"\s+", " ", s or "").strip()


def rss(titulo_canal, items):
    """RSS 2.0 minificado: el parser del reloj acumula el texto entre etiquetas."""
    o = ['<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"><channel><title>',
         escape(_limpiar(titulo_canal)), "</title>"]
    for t, fecha, desc in items:
        o.append("<item><title>%s</title><pubDate>%s</pubDate>" % (escape(_limpiar(t)), escape(fecha)))
        if desc is not None:
            o.append("<description>%s</description>" % escape(desc))
        o.append("</item>")
    o.append("</channel></rss>")
    return "".join(o).encode("utf-8")


def _feed_noticias(fuente, maximo):
    raiz = ET.fromstring(_bajar(fuente["url"]))
    items = []
    for it in raiz.iter("item"):
        t = _limpiar(it.findtext("title"))
        if not t:
            continue
        fecha = _limpiar(it.findtext("pubDate")) or email.utils.formatdate(time.time(), usegmt=True)
        items.append((t, fecha, None))
        if len(items) >= maximo:
            break
    # un feed sin items borraria todas las noticias de esa pagina en el reloj: es un fallo
    _exigir(items, "feed sin items: %s%s" % (fuente["titulo"], " (es Atom)" if raiz.tag.endswith("feed") else ""))
    return rss(fuente["titulo"], items)


def feed(ruta, conf):
    m = re.fullmatch(r"/feeds/news/(\d+)\.xml", ruta)
    if not m:
        return None
    fuentes = conf.get("noticias", {}).get("fuentes", [])
    i = int(m.group(1))
    if i >= len(fuentes):
        return None
    f = fuentes[i]
    datos, _ = _cacheado("news%d" % i, conf.get("noticias", {}).get("cache_s", 1800),
                         lambda: _feed_noticias(f, conf.get("noticias", {}).get("max_items", 15)))
    return datos


# ---------------------------------------------------------------- citas (appointments)
def citas(conf):
    """Citas de config.json. JSON determinista: la app solo reprocesa si cambia."""
    lista, malas = [], []
    for c in conf.get("citas", {}).get("lista", []):
        try:
            ini = int(c["inicio_ms"])
            fin = int(c.get("fin_ms", ini + 30 * 60000))
            tz = int(c.get("tz_min", -360))
            avisos = [int(x) for x in c.get("avisos_min", [10])]
            _exigir(all(0 <= x <= 10080 for x in avisos), "avisos_min fuera de 0..10080")
            lista.append({"id": str(c["id"]), "originalId": str(c["id"]),
                          "title": c.get("titulo") or "(sin titulo)",
                          "description": c.get("descripcion") or "",
                          "whens": [{"start": ini, "startTzShift": tz, "end": fin, "endTzShift": tz}],
                          "reminders": avisos})
        except (KeyError, TypeError, ValueError) as e:
            malas.append("%s (%r)" % (c.get("id", "?") if isinstance(c, dict) else "?", e))
    d = {"errorCode": "SUCCESS", "calendar": "local", "appointments": lista}
    nota = "%d citas de config.json" % len(lista)
    if malas:
        nota += "; descartadas: " + ", ".join(malas)
    return d, "fijo", nota


# Facebook, Twitter e Instagram se quitaron del sistema del emulador (2026-12-12): no se sirven.
FUENTES = {"clima": clima, "noticias": noticias, "citas": citas}


def generar(fuente, conf):
    f = FUENTES.get(fuente)
    if f is None:
        return None, fuente, "pendiente: fuente '%s' sin resolver" % fuente
    return f(conf)


def validar_config(conf):
    """Errores de config.json que de otro modo saldrian como fallos de red en cada ciclo."""
    vistos = set()
    for i, u in enumerate(conf.get("clima", {}).get("ubicaciones", [])):
        for k in ("nombre", "pais", "lat", "lon"):
            _exigir(k in u, "clima.ubicaciones[%d]: falta %s" % (i, k))
        _exigir(u.get("unidad", "C") in ("C", "F"), "clima.ubicaciones[%d]: unidad debe ser C o F" % i)
        nombre = _nombre_ubicacion(u)
        _exigir(nombre.split(",", 1)[0].strip() and nombre.split(",", 1)[1].strip(),
                "clima.ubicaciones[%d]: nombre o pais vacio" % i)
        _exigir(nombre.lower() not in vistos, "clima.ubicaciones[%d]: %s repetida" % (i, nombre))
        vistos.add(nombre.lower())
        float(u["lat"]), float(u["lon"])
    titulos = set()
    for i, f in enumerate(conf.get("noticias", {}).get("fuentes", [])):
        _exigir(f.get("titulo") and f.get("url", "").startswith(("http://", "https://")),
                "noticias.fuentes[%d]: falta titulo o url http(s)" % i)
        _exigir(f["titulo"] not in titulos, "noticias.fuentes[%d]: titulo repetido" % i)
        titulos.add(f["titulo"])
    base = urllib.parse.urlsplit(conf.get("noticias", {}).get("base_url", "http://10.0.2.2:8080"))
    _exigir(base.scheme == "http" and base.netloc, "noticias.base_url debe ser http://host:puerto")
