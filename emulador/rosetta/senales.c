// senales.c: interposer para emulator64-arm (x86_64) bajo Rosetta 2.
//
// El motor clasico arma setitimer(ITIMER_REAL) cada 999 us. Esa SIGALRM es de
// proceso: el kernel la entrega a cualquier hilo (casi siempre al principal de
// Qt/Cocoa) y Rosetta aborta con "unexpectedly got a signal in sigtramp" cuando
// le cae a un hilo metido en una llamada al sistema (mach_msg, nanosleep...).
//
// Se carga con DYLD_INSERT_LIBRARIES (el binario no esta firmado). Variables:
//   EMU_ALRM_HILO=1          no arma el timer del kernel: un hilo propio manda
//                            SIGALRM con pthread_kill solo al hilo que armo el
//                            timer (MainLoopThread), con el mismo periodo
//   EMU_SIN_APPNAP=1         pide a macOS que no aplique App Nap al emulador (como
//                            hace el emulador moderno de Google): con la ventana
//                            oculta o la pantalla bloqueada, App Nap baja el timer
//                            de 1 kHz a ~20 Hz y la prioridad a 4
//   EMU_ITIMER_US=N          periodo del timer en us (por defecto el que pide QEMU)
//   EMU_SENALES_DIR=carpeta  registro senales_<pid>.log (diagnostico)
//   EMU_CONTAR=1             ademas cuenta entregas por hilo (envuelve el manejador;
//                            perturba lo que mide: solo para diagnostico)
//
// Compilar: clang -arch x86_64 -dynamiclib -O2 -lobjc -o senales.dylib senales.c

#include <errno.h>
#include <fcntl.h>
#include <objc/message.h>
#include <objc/runtime.h>
#include <pthread.h>
#include <signal.h>
#include <stdarg.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/time.h>
#include <time.h>
#include <unistd.h>

#define INTERPONER(nuevo, viejo)                                              \
    __attribute__((used)) static struct {                                     \
        const void *n;                                                        \
        const void *v;                                                        \
    } interpuesto_##viejo __attribute__((section("__DATA,__interpose"))) = { \
        (const void *)(unsigned long)&nuevo, (const void *)(unsigned long)&viejo};

static int g_fd = -1;
static long g_itimer_us;
static int g_alrm_hilo, g_contar, g_sin_appnap;
static _Atomic int g_appnap_hecho;

/* hilo que armo el timer: destino de las SIGALRM en modo EMU_ALRM_HILO */
static _Atomic(pthread_t) g_destino;

/* estado del timer emulado */
static _Atomic int g_ritmo_activo;
static _Atomic long g_periodo_us, g_primero_us;
static _Atomic unsigned long g_ritmo_gen, g_envios, g_setitimer;
static struct itimerval g_emulado;
static pthread_once_t g_ritmo_una = PTHREAD_ONCE_INIT;

/* conteo opcional de entregas: 0 principal, 1 destino, 2 otro */
static void (*g_orig_h[NSIG])(int);
static void (*g_orig_sa[NSIG])(int, siginfo_t *, void *);
static int g_es_siginfo[NSIG];
static _Atomic unsigned long g_entregas[NSIG][3];

static void registrar(const char *fmt, ...) {
    if (g_fd < 0) return;
    char b[1536];
    struct timespec ts;
    struct tm tm;
    clock_gettime(CLOCK_REALTIME, &ts);
    localtime_r(&ts.tv_sec, &tm);
    int n = snprintf(b, sizeof b, "%02d:%02d:%02d.%03ld ", tm.tm_hour, tm.tm_min,
                     tm.tm_sec, ts.tv_nsec / 1000000);
    va_list ap;
    va_start(ap, fmt);
    n += vsnprintf(b + n, sizeof b - (size_t)n, fmt, ap);
    va_end(ap);
    if (n > (int)sizeof b - 2) n = (int)sizeof b - 2;
    b[n++] = '\n';
    (void)write(g_fd, b, (size_t)n);
}

static const char *nombre(int s) {
    return (s > 0 && s < NSIG) ? sys_signame[s] : "?";
}

static const char *hilo_txt(char *b, size_t n) {
    if (pthread_main_np()) return "principal";
    b[0] = 0;
    pthread_getname_np(pthread_self(), b, n);
    if (!b[0]) snprintf(b, n, "%p", (void *)pthread_self());
    return b;
}

static long us_de(const struct timeval *t) {
    return (long)t->tv_sec * 1000000L + t->tv_usec;
}

static void sumar_us(struct timespec *t, long us) {
    t->tv_sec += us / 1000000L;
    t->tv_nsec += (us % 1000000L) * 1000L;
    if (t->tv_nsec >= 1000000000L) {
        t->tv_sec++;
        t->tv_nsec -= 1000000000L;
    }
}

static long faltan_us(const struct timespec *fin) {
    struct timespec a;
    clock_gettime(CLOCK_MONOTONIC, &a);
    return (fin->tv_sec - a.tv_sec) * 1000000L + (fin->tv_nsec - a.tv_nsec) / 1000L;
}

static void dormir_us(long us) {
    struct timespec r = {us / 1000000L, (us % 1000000L) * 1000L};
    nanosleep(&r, NULL);
}

static void bloquear_todas(void) {
    sigset_t t;
    sigfillset(&t);
    pthread_sigmask(SIG_BLOCK, &t, NULL);
}

/* ---- conteo opcional (EMU_CONTAR=1) ---- */

static int clase_hilo(void) {
    if (pthread_main_np()) return 0;
    if (pthread_equal(pthread_self(), atomic_load(&g_destino))) return 1;
    return 2;
}

static void envoltura_h(int s) {
    atomic_fetch_add(&g_entregas[s][clase_hilo()], 1);
    void (*h)(int) = g_orig_h[s];
    if (h) h(s);
}

static void envoltura_sa(int s, siginfo_t *si, void *uc) {
    atomic_fetch_add(&g_entregas[s][clase_hilo()], 1);
    void (*h)(int, siginfo_t *, void *) = g_orig_sa[s];
    if (h) h(s, si, uc);
}

static int mi_sigaction(int s, const struct sigaction *act, struct sigaction *old) {
    struct sigaction nueva;
    const struct sigaction *usar = act;
    void *previo = NULL;
    char hb[64];
    if (s > 0 && s < NSIG)
        previo = g_es_siginfo[s] ? (void *)g_orig_sa[s] : (void *)g_orig_h[s];
    if (act && s > 0 && s < NSIG) {
        const char *tipo = (act->sa_flags & SA_SIGINFO) ? "siginfo"
                           : act->sa_handler == SIG_DFL ? "SIG_DFL"
                           : act->sa_handler == SIG_IGN ? "SIG_IGN"
                                                        : "manejador";
        if (g_contar) {
            nueva = *act;
            if (act->sa_flags & SA_SIGINFO) {
                if ((void *)act->sa_sigaction != (void *)envoltura_sa) {
                    g_orig_sa[s] = act->sa_sigaction;
                    g_es_siginfo[s] = 1;
                    nueva.sa_sigaction = envoltura_sa;
                }
            } else if (act->sa_handler != SIG_DFL && act->sa_handler != SIG_IGN &&
                       act->sa_handler != envoltura_h) {
                g_orig_h[s] = act->sa_handler;
                g_es_siginfo[s] = 0;
                nueva.sa_handler = envoltura_h;
            }
            usar = &nueva;
        }
        registrar("sigaction %s(%d) %s flags=0x%x mascara=0x%08x hilo=%s", nombre(s), s, tipo,
                  act->sa_flags, (unsigned)act->sa_mask, hilo_txt(hb, sizeof hb));
    }
    int r = sigaction(s, usar, old);
    if (g_contar && r == 0 && old && s > 0 && s < NSIG) {
        if ((old->sa_flags & SA_SIGINFO) && (void *)old->sa_sigaction == (void *)envoltura_sa)
            old->sa_sigaction = (void (*)(int, siginfo_t *, void *))previo;
        else if (!(old->sa_flags & SA_SIGINFO) && old->sa_handler == envoltura_h)
            old->sa_handler = (void (*)(int))previo;
    }
    return r;
}
INTERPONER(mi_sigaction, sigaction)

/* signal() de macOS: sigaction con SA_RESTART y mascara vacia */
static void (*mi_signal(int s, void (*h)(int)))(int) {
    struct sigaction a, o;
    memset(&a, 0, sizeof a);
    a.sa_handler = h;
    sigemptyset(&a.sa_mask);
    a.sa_flags = SA_RESTART;
    if (mi_sigaction(s, &a, &o) < 0) return SIG_ERR;
    return o.sa_handler;
}
INTERPONER(mi_signal, signal)

/* ---- sin App Nap (EMU_SIN_APPNAP=1) ---- */

/* exportadas por libobjc (las usa @autoreleasepool), sin cabecera publica */
extern void *objc_autoreleasePoolPush(void);
extern void objc_autoreleasePoolPop(void *);

/* [[NSProcessInfo processInfo] beginActivityWithOptions:... reason:...], sin Objective-C */
static void quitar_appnap(void) {
    int esperado = 0;
    if (!atomic_compare_exchange_strong(&g_appnap_hecho, &esperado, 1)) return;
    Class pi = objc_getClass("NSProcessInfo"), ns = objc_getClass("NSString");
    if (!pi || !ns) {
        registrar("sin App Nap: Foundation no esta cargada");
        atomic_store(&g_appnap_hecho, 0);
        return;
    }
    void *pool = objc_autoreleasePoolPush();
    id info = ((id(*)(Class, SEL))objc_msgSend)(pi, sel_registerName("processInfo"));
    id razon = ((id(*)(Class, SEL, const char *))objc_msgSend)(
        ns, sel_registerName("stringWithUTF8String:"), "emulador: timer de 1 kHz");
    /* NSActivityUserInitiatedAllowingIdleSystemSleep: no impide que la Mac duerma */
    unsigned long long op = 0x00FFFFFFULL & ~(1ULL << 20);
    id tok = ((id(*)(id, SEL, unsigned long long, id))objc_msgSend)(
        info, sel_registerName("beginActivityWithOptions:reason:"), op, razon);
    /* la actividad dura lo que viva el objeto: se retiene para siempre */
    if (tok) ((id(*)(id, SEL))objc_msgSend)(tok, sel_registerName("retain"));
    objc_autoreleasePoolPop(pool);
    registrar("sin App Nap: %s", tok ? "actividad activa" : "beginActivity fallo");
}

/* ---- timer emulado (EMU_ALRM_HILO=1) ---- */

static void *ritmo(void *x) {
    (void)x;
    bloquear_todas();
    pthread_setname_np("ritmo-SIGALRM");
    unsigned long gen_vista = 0;
    struct timespec prox;
    clock_gettime(CLOCK_MONOTONIC, &prox);
    for (;;) {
        unsigned long gen = atomic_load(&g_ritmo_gen);
        if (gen != gen_vista) {
            /* se rearmo: el primer disparo cuenta desde ahora */
            gen_vista = gen;
            clock_gettime(CLOCK_MONOTONIC, &prox);
            sumar_us(&prox, atomic_load(&g_primero_us));
        }
        if (!atomic_load(&g_ritmo_activo)) {
            dormir_us(2000);
            continue;
        }
        long f = faltan_us(&prox);
        if (f > 0) {
            dormir_us(f);
            continue;
        }
        if (atomic_load(&g_ritmo_gen) != gen_vista || !atomic_load(&g_ritmo_activo)) continue;
        pthread_kill(atomic_load(&g_destino), SIGALRM);
        atomic_fetch_add(&g_envios, 1);
        long periodo = atomic_load(&g_periodo_us);
        if (periodo <= 0) {
            atomic_store(&g_ritmo_activo, 0);
            continue;
        }
        sumar_us(&prox, periodo);
        /* si se atraso mas de 5 periodos, no dispara en rafaga: retoma desde ahora */
        if (faltan_us(&prox) < -5 * periodo) {
            clock_gettime(CLOCK_MONOTONIC, &prox);
            sumar_us(&prox, periodo);
        }
    }
    return NULL;
}

static void arrancar_ritmo(void) {
    pthread_t t;
    if (pthread_create(&t, NULL, ritmo, NULL) == 0) pthread_detach(t);
}

static int mi_setitimer(int cual, const struct itimerval *nv, struct itimerval *ov) {
    unsigned long n = atomic_fetch_add(&g_setitimer, 1);
    char hb[64];
    /* aqui ya estan cargadas Qt y Foundation */
    if (g_sin_appnap && !atomic_load(&g_appnap_hecho)) quitar_appnap();
    if (cual == ITIMER_REAL && g_alrm_hilo) {
        if (ov) *ov = g_emulado;
        if (!nv) return 0;
        g_emulado = *nv;
        long valor = us_de(&nv->it_value), periodo = us_de(&nv->it_interval);
        if (g_itimer_us > 0) {
            if (periodo > 0) periodo = g_itimer_us;
            if (valor > 0 && valor < g_itimer_us) valor = g_itimer_us;
        }
        if (valor <= 0) {
            atomic_store(&g_ritmo_activo, 0);
        } else {
            atomic_store(&g_destino, pthread_self());
            atomic_store(&g_periodo_us, periodo);
            atomic_store(&g_primero_us, valor);
            atomic_fetch_add(&g_ritmo_gen, 1);
            atomic_store(&g_ritmo_activo, 1);
            pthread_once(&g_ritmo_una, arrancar_ritmo);
        }
        if (n < 20)
            registrar("setitimer REAL emulado: periodo=%ld us primero=%ld us destino=%s", periodo,
                      valor, hilo_txt(hb, sizeof hb));
        return 0;
    }
    struct itimerval v;
    const struct itimerval *usar = nv;
    if (nv && cual == ITIMER_REAL && g_itimer_us > 0 && us_de(&nv->it_value) > 0) {
        v = *nv;
        if (us_de(&v.it_interval) > 0) {
            v.it_interval.tv_sec = g_itimer_us / 1000000;
            v.it_interval.tv_usec = (int)(g_itimer_us % 1000000);
        }
        if (us_de(&v.it_value) < g_itimer_us) {
            v.it_value.tv_sec = g_itimer_us / 1000000;
            v.it_value.tv_usec = (int)(g_itimer_us % 1000000);
        }
        usar = &v;
    }
    if (nv && cual == ITIMER_REAL && us_de(&nv->it_value) > 0) atomic_store(&g_destino, pthread_self());
    if (nv && n < 20)
        registrar("setitimer(%d) intervalo=%ld us valor=%ld us%s hilo=%s", cual,
                  us_de(&nv->it_interval), us_de(&nv->it_value), usar != nv ? " (cambiado)" : "",
                  hilo_txt(hb, sizeof hb));
    return setitimer(cual, usar, ov);
}
INTERPONER(mi_setitimer, setitimer)

/* ---- registro periodico (solo con EMU_SENALES_DIR) ---- */

static void *vigia(void *x) {
    (void)x;
    bloquear_todas();
    pthread_setname_np("vigia-senales");
    static unsigned long prev[NSIG][3];
    unsigned long prev_envios = 0;
    struct timespec prox;
    clock_gettime(CLOCK_MONOTONIC, &prox);
    for (;;) {
        sumar_us(&prox, 5000000L);
        long f;
        while ((f = faltan_us(&prox)) > 0) dormir_us(f);
        char b[1200];
        int n = snprintf(b, sizeof b, "5s:");
        unsigned long e = atomic_load(&g_envios);
        if (g_alrm_hilo) n += snprintf(b + n, sizeof b - (size_t)n, " envios=%lu", e - prev_envios);
        prev_envios = e;
        for (int s = 1; s < NSIG && n < (int)sizeof b - 80; s++) {
            unsigned long c[3], d[3];
            for (int k = 0; k < 3; k++) {
                c[k] = atomic_load(&g_entregas[s][k]);
                d[k] = c[k] - prev[s][k];
                prev[s][k] = c[k];
            }
            if (d[0] || d[1] || d[2])
                n += snprintf(b + n, sizeof b - (size_t)n, " %s[p%lu d%lu o%lu]", nombre(s),
                              d[0], d[1], d[2]);
        }
        registrar("%s", b);
    }
    return NULL;
}

__attribute__((constructor)) static void iniciar(void) {
    const char *dir = getenv("EMU_SENALES_DIR");
    const char *us = getenv("EMU_ITIMER_US");
    const char *hilo = getenv("EMU_ALRM_HILO");
    const char *contar = getenv("EMU_CONTAR");
    const char *appnap = getenv("EMU_SIN_APPNAP");
    g_itimer_us = us ? strtol(us, NULL, 10) : 0;
    g_alrm_hilo = hilo && hilo[0] == '1';
    g_contar = contar && contar[0] == '1';
    g_sin_appnap = appnap && appnap[0] == '1';
    if (dir && dir[0]) {
        char ruta[1024];
        snprintf(ruta, sizeof ruta, "%s/senales_%d.log", dir, (int)getpid());
        g_fd = open(ruta, O_WRONLY | O_CREAT | O_APPEND | O_CLOEXEC, 0644);
        registrar("cargado en %s pid=%d itimer_us=%ld alrm_hilo=%d contar=%d sin_appnap=%d",
                  getprogname(), (int)getpid(), g_itimer_us, g_alrm_hilo, g_contar, g_sin_appnap);
        pthread_t t;
        if (pthread_create(&t, NULL, vigia, NULL) == 0) pthread_detach(t);
    }
}
