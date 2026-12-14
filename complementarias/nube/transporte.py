"""transporte.py: servidor HTTP/1.1 sobre TLS 1.0 para el i'm Cloud falso.

El cliente del reloj (Android 1.6) solo habla TLS 1.0 sin SNI, con AES128-SHA,
AES256-SHA o DES-CBC3-SHA. OpenSSL 3 lo permite con @SECLEVEL=0.
Solo stdlib. El handshake TLS se hace en el hilo de cada conexion, no en accept().
"""
import http.server
import ipaddress
import socket
import ssl
import threading

CIFRADOS = "AES128-SHA:AES256-SHA:DES-CBC3-SHA:@SECLEVEL=0"


def contexto_tls(cert, clave):
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.minimum_version = ssl.TLSVersion.TLSv1
    ctx.maximum_version = ssl.TLSVersion.TLSv1_2
    ctx.set_ciphers(CIFRADOS)
    ctx.load_cert_chain(cert, clave)
    return ctx


class ServidorFiltrado(http.server.ThreadingHTTPServer):
    """ThreadingHTTPServer que solo atiende IPs permitidas y, si hay ctx, envuelve en TLS."""

    daemon_threads = True
    allow_reuse_address = True

    def __init__(self, direccion, manejador, permitidas, ctx=None, aviso=None):
        self.permitidas = [ipaddress.ip_network(p, strict=False) for p in permitidas]
        self.ctx = ctx
        self.aviso = aviso or (lambda *a: None)
        super().__init__(direccion, manejador)

    def get_request(self):
        sock, dir_cliente = self.socket.accept()
        if self.ctx is not None:
            sock = self.ctx.wrap_socket(sock, server_side=True, do_handshake_on_connect=False)
        return sock, dir_cliente

    def verify_request(self, request, dir_cliente):
        ip = ipaddress.ip_address(dir_cliente[0])
        if any(ip in red for red in self.permitidas):
            return True
        self.aviso("rechazada conexion de %s" % dir_cliente[0])
        return False

    def finish_request(self, request, dir_cliente):
        if self.ctx is not None:
            request.settimeout(15)
            try:
                request.do_handshake()
            except (ssl.SSLError, OSError) as e:
                self.aviso("handshake TLS fallido con %s: %s" % (dir_cliente[0], e))
                return
            request.settimeout(None)
        super().finish_request(request, dir_cliente)

    def handle_error(self, request, dir_cliente):
        self.aviso("error atendiendo a %s" % (dir_cliente,))


def arrancar(servidor, nombre):
    h = threading.Thread(target=servidor.serve_forever, name=nombre, daemon=True)
    h.start()
    return h


def puerto_libre(host, puerto):
    s = socket.socket()
    try:
        s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        s.bind((host, puerto))
        return True
    except OSError:
        return False
    finally:
        s.close()
