/*
 * sonda: lee y escribe registros de un dispositivo I2C por /dev/i2c-0, para el i'm Watch (ARM926, Linux 2.6.35).
 * Sin libc: syscalls EABI directas (svc 0, número en r7), binario estático.
 *
 *   sonda r <addr> <reg> [n]     lee n bytes (n>1: pone el bit 0x80 de auto-incremento, como pide el LSM303)
 *   sonda w <addr> <reg> <val>   escribe un byte
 *   sonda m <fisica> [n]         lee n palabras de 32 bits de memoria física (mmap de /dev/mem, solo lectura).
 *                                busybox 1.14.3 devmem no imprime nada si la salida no es una terminal.
 * Números en hexadecimal (con o sin 0x). Salida: "reg=valor" por byte.
 */

#define SYS_exit 1
#define SYS_read 3
#define SYS_write 4
#define SYS_open 5
#define SYS_close 6
#define SYS_ioctl 54
#define SYS_munmap 91
#define SYS_mmap2 192
#define I2C_SLAVE 0x0703
#define O_RDWR 2

static long sc3(long n, long a, long b, long c) {
    register long r0 __asm__("r0") = a;
    register long r1 __asm__("r1") = b;
    register long r2 __asm__("r2") = c;
    register long r7 __asm__("r7") = n;
    __asm__ volatile("svc 0" : "+r"(r0) : "r"(r1), "r"(r2), "r"(r7) : "memory");
    return r0;
}

static long sc6(long n, long a, long b, long c, long d, long e, long f) {
    register long r0 __asm__("r0") = a;
    register long r1 __asm__("r1") = b;
    register long r2 __asm__("r2") = c;
    register long r3 __asm__("r3") = d;
    register long r4 __asm__("r4") = e;
    register long r5 __asm__("r5") = f;
    register long r7 __asm__("r7") = n;
    __asm__ volatile("svc 0" : "+r"(r0) : "r"(r1), "r"(r2), "r"(r3), "r"(r4), "r"(r5), "r"(r7) : "memory");
    return r0;
}

static void salir(int c) { sc3(SYS_exit, c, 0, 0); for (;;) {} }

static int largo(const char *s) { int n = 0; while (s[n]) n++; return n; }
static void put(const char *s) { sc3(SYS_write, 1, (long)s, largo(s)); }
static void err(const char *s) { sc3(SYS_write, 2, (long)s, largo(s)); }

static void hex2(unsigned v, char *o) {
    const char *d = "0123456789abcdef";
    o[0] = d[(v >> 4) & 15]; o[1] = d[v & 15];
}

static int hexa(const char *s, unsigned *v) {
    unsigned r = 0; int n = 0;
    if (s[0] == '0' && (s[1] == 'x' || s[1] == 'X')) s += 2;
    for (; *s; s++, n++) {
        char c = *s;
        if (c >= '0' && c <= '9') r = r * 16 + (c - '0');
        else if (c >= 'a' && c <= 'f') r = r * 16 + (c - 'a' + 10);
        else if (c >= 'A' && c <= 'F') r = r * 16 + (c - 'A' + 10);
        else return 0;
    }
    *v = r;
    return n > 0;
}

static void uso(void) {
    err("uso: sonda r <addr> <reg> [n] | sonda w <addr> <reg> <val> | sonda m <fisica> [n]\n");
    salir(2);
}

static int memoria(int argc, char **argv) {
    unsigned fis, n = 1;
    if (argc < 3 || !hexa(argv[2], &fis) || (fis & 3)) uso();
    if (argc > 3 && !hexa(argv[3], &n)) uso();
    if (n < 1 || n > 256 || (fis & 0xfff) + n * 4 > 4096) uso();
    long fd = sc3(SYS_open, (long)"/dev/mem", 0x1000 /* O_RDONLY|O_SYNC */, 0);
    if (fd < 0) { err("no se pudo abrir /dev/mem\n"); salir(1); }
    long m = sc6(SYS_mmap2, 0, 4096, 1 /* PROT_READ */, 1 /* MAP_SHARED */, fd, fis >> 12);
    if (m < 0 && m > -4096) { err("mmap falló\n"); salir(1); }
    volatile unsigned *w = (volatile unsigned *)(m + (fis & 0xfff));
    char l[12];
    for (unsigned i = 0; i < n; i++) {
        unsigned v = w[i];
        for (int k = 0; k < 4; k++) hex2(v >> (24 - 8 * k), l + 2 * k);
        l[8] = (i + 1 == n) ? '\n' : ' '; l[9] = 0;
        put(l);
    }
    sc3(SYS_munmap, m, 4096, 0);
    sc3(SYS_close, fd, 0, 0);
    return 0;
}

int principal(int argc, char **argv) {
    unsigned addr, reg, x = 1;
    if (argc >= 2 && argv[1][0] == 'm') return memoria(argc, argv);
    if (argc < 4 || !hexa(argv[2], &addr) || !hexa(argv[3], &reg)) uso();
    if (argc > 4 && !hexa(argv[4], &x)) uso();
    if (addr > 0x7f || reg > 0xff) uso();
    long fd = sc3(SYS_open, (long)"/dev/i2c-0", O_RDWR, 0);
    if (fd < 0) { err("no se pudo abrir /dev/i2c-0\n"); salir(1); }
    if (sc3(SYS_ioctl, fd, I2C_SLAVE, addr) < 0) { err("ioctl I2C_SLAVE falló (¿dirección ocupada?)\n"); salir(1); }
    unsigned char b[64];
    if (argv[1][0] == 'w') {
        if (argc != 5 || x > 0xff) uso();
        b[0] = reg; b[1] = x;
        if (sc3(SYS_write, fd, (long)b, 2) != 2) { err("escritura sin ACK\n"); salir(1); }
        put("ok\n");
    } else if (argv[1][0] == 'r') {
        if (x < 1 || x > 64) uso();
        b[0] = reg | (x > 1 ? 0x80 : 0);
        if (sc3(SYS_write, fd, (long)b, 1) != 1) { err("sin ACK al registro\n"); salir(1); }
        if (sc3(SYS_read, fd, (long)b, x) != (long)x) { err("lectura falló\n"); salir(1); }
        char l[8];
        for (unsigned i = 0; i < x; i++) {
            hex2(reg + i, l); l[2] = '='; hex2(b[i], l + 3); l[5] = (i + 1 == x) ? '\n' : ' '; l[6] = 0;
            put(l);
        }
    } else {
        uso();
    }
    sc3(SYS_close, fd, 0, 0);
    return 0;
}

/* Punto de entrada: en la pila están argc, argv[0..]. */
__attribute__((naked, noreturn)) void _start(void) {
    __asm__ volatile(
        "ldr r0, [sp]\n"
        "add r1, sp, #4\n"
        "bl principal\n"
        "mov r7, #1\n"
        "svc 0\n");
}
