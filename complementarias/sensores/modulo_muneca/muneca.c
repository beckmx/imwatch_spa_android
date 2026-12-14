/*
 * muneca: encender la pantalla del i'm Watch al girar la muñeca (i.MX233, Linux 2.6.35.7, ARMv5, Android 1.6).
 *
 * El acelerómetro del LSM303DLHC (I2C 0x19) avisa por INT1 (GPIO1_13 = IRQ 173), con latch y sin filtro
 * pasa-altos (hace falta la gravedad). Dos estados, cada uno con una condición de nivel y umbral distinto
 * (histéresis: el 6D del LSM303 no tiene):
 *   - esperando subir: posición 6D "pantalla hacia arriba" (AOI=1, 6D=1, solo ZH; |Z| > umbral, ~704 mg).
 *     Se confirma 200 ms después con el bit ZH de INT1_SRC (posición actual). Si la pantalla está apagada
 *     (early_suspend) y en este apagado aún no se mandó, manda KEY_POWER por un input_dev propio. En
 *     Android 1.6, con la pantalla apagada cualquier tecla WAKE solo la enciende (interceptKeyTq devuelve
 *     "poke user activity" sin entregarla); con la pantalla encendida KEY_POWER llega a la app, que la ignora.
 *   - esperando bajar: Z bajo en modo OR (|Z| < umbral_abajo, ~256 mg: brazo colgando), sostenido 600 ms
 *     (3 lecturas cada 200 ms) y no antes de 1,5 s desde que el gesto encendió la pantalla. Si la
 *     pantalla la encendió el gesto y sigue encendida, manda KEY_END (ENDCALL, lo mismo que el botón para
 *     apagar): PhoneWindowManager la duerme (end_button_behavior = 2 por defecto). El reloj no tiene servicio
 *     "phone", así que ENDCALL no cuelga nada. Si la encendió otra cosa (botón, llamada, alarma) no la toca.
 * La IRQ se pide con IRQF_NO_SUSPEND: el gesto saca al i.MX233 de la suspensión (comprobado el 2026-12-14).
 * Al descargarse deja los registros del sensor como estaban (salvo CTRL_REG1).
 *
 * Se compila a mano con clang (ver construir.sh): este archivo trae también __this_module, .modinfo y
 * __versions, que normalmente genera modpost.
 */
#include <linux/module.h>
#include <linux/kernel.h>
#include <linux/interrupt.h>
#include <linux/i2c.h>
#include <linux/gpio.h>
#include <linux/delay.h>
#include <linux/wakelock.h>
#include <linux/input.h>

/*
 * early_suspend tal como está en el kernel del reloj: sin el campo pm_mode de los headers de Freescale.
 * Comprobado con genksyms: sin pm_mode da los CRC del reloj (register_early_suspend 0xb5eeb329,
 * unregister_early_suspend 0xb227ae83); con pm_mode no. Por eso no se incluye <linux/earlysuspend.h>.
 */
struct early_suspend {
	struct list_head link;
	int level;
	void (*suspend)(struct early_suspend *h);
	void (*resume)(struct early_suspend *h);
};
extern void register_early_suspend(struct early_suspend *handler);
extern void unregister_early_suspend(struct early_suspend *handler);

#define GPIO_INT1	(32 + 13)		/* banco 1, pin 13 */
#define IRQ_INT1	(128 + GPIO_INT1)	/* MXS_GPIO_IRQ_START + gpio */
#define ACC		0x19

/* registros del acelerómetro del LSM303DLHC */
#define CTRL_REG1	0x20
#define CTRL_REG2	0x21
#define CTRL_REG3	0x22
#define CTRL_REG5	0x24
#define CTRL_REG6	0x25
#define INT1_CFG	0x30
#define INT1_SRC	0x31
#define INT1_THS	0x32
#define INT1_DUR	0x33

#define CFG_POS_6D	0xc0	/* AOI=1, 6D=1: reconocimiento de posición en 6 direcciones */
#define SRC_IA		0x40

static int umbral = 0x2c;	/* subir: 1 LSB = 16 mg a ±2 g, 0x2c = 704 mg (cono de ~43° con |g| = 963 mg) */
module_param(umbral, int, 0444);
static int umbral_abajo = 0x10;	/* bajar: 0x10 = 256 mg (pantalla a más de ~75° de la horizontal) */
module_param(umbral_abajo, int, 0444);
static int cara = 0x20;		/* bit de INT1_CFG con la pantalla hacia arriba: ZH (+Z, medido boca arriba: Z = +960 mg) */
module_param(cara, int, 0444);
static int tecla = KEY_POWER;	/* 116, "POWER WAKE" en qwerty.kl */
module_param(tecla, int, 0444);
static int tecla_apagar = KEY_END;	/* 107, ENDCALL en qwerty.kl; 0 = no apagar al bajar */
module_param(tecla_apagar, int, 0444);

static struct i2c_adapter *bus;
static struct wake_lock wl;
static struct input_dev *teclado;
static int eventos, espurios, sin_confirmar, encendidas, apagadas, gpio_ok, irq_ok, input_ok, es_ok;
static int esperando_bajar;
static volatile int pantalla_apagada, enviada;	/* escritos por early_suspend, leídos por el hilo */
static volatile int por_gesto;		/* la pantalla encendida ahora la encendió este módulo */
static unsigned long encendida_en;	/* jiffies en que el gesto mandó la tecla de encender */
#define GRACIA		(3 * HZ / 2)	/* sin apagar en este tiempo tras encender: el gesto de subir sacude Z */
#define LECTURAS_ABAJO	3		/* Z bajo sostenido: 3 lecturas cada 200 ms */
static u8 cfg_arriba, cfg_abajo;
static unsigned long ventana;		/* jiffies del inicio de la ventana del tope de frecuencia */
static int en_ventana;
#define VENTANA		(10 * HZ)
#define TOPE_VENTANA	30		/* entradas al hilo (con ecos) en 10 s */
static unsigned long hasta;		/* vencimiento del wake lock: nunca se acorta */

static const u8 guardar_regs[] = { CTRL_REG1, CTRL_REG2, CTRL_REG3, CTRL_REG5, INT1_CFG, INT1_THS, INT1_DUR };
static u8 guardado[sizeof(guardar_regs)];
static int hay_guardado;

static int leer(u8 reg, u8 *v)
{
	struct i2c_msg m[2] = {
		{ .addr = ACC, .flags = 0, .len = 1, .buf = &reg },
		{ .addr = ACC, .flags = I2C_M_RD, .len = 1, .buf = v },
	};
	return i2c_transfer(bus, m, 2) == 2 ? 0 : -EIO;
}

static int escribir(u8 reg, u8 v)
{
	u8 b[2] = { reg, v };
	struct i2c_msg m = { .addr = ACC, .flags = 0, .len = 2, .buf = b };
	return i2c_transfer(bus, &m, 1) == 1 ? 0 : -EIO;
}

/* early_suspend: Android apagó / encendió la pantalla */
static void pantalla_se_apaga(struct early_suspend *h)
{
	enviada = 0;
	por_gesto = 0;
	pantalla_apagada = 1;
}

static void pantalla_se_enciende(struct early_suspend *h)
{
	pantalla_apagada = 0;
}

/* Nivel 200 (> fb 150): su resume corre primero y su suspend al final, así la ventana en que el módulo
 * cree "apagada" con la pantalla ya encendida es la más corta posible. Con KEY_POWER no importa. */
static struct early_suspend es = {
	.level = 200,
	.suspend = pantalla_se_apaga,
	.resume = pantalla_se_enciende,
};

static void soltar_wl(unsigned long t)
{
	unsigned long nuevo = jiffies + t;

	if (time_after(hasta, nuevo))
		nuevo = hasta;
	hasta = nuevo;
	wake_lock_timeout(&wl, nuevo - jiffies);
}

/* Cambia de estado: apaga la fuente, suelta el latch de la condición vieja y pone umbral y condición nuevos.
 * Si la condición nueva ya se cumple, el latch salta enseguida (así el estado sigue a la posición real). */
static int poner_estado(int bajar)
{
	u8 v;
	int r = 0;

	r |= escribir(INT1_CFG, 0);
	r |= leer(INT1_SRC, &v);
	r |= escribir(INT1_THS, bajar ? umbral_abajo : umbral);
	r |= escribir(INT1_CFG, bajar ? cfg_abajo : cfg_arriba);
	if (r == 0)
		esperando_bajar = bajar;
	return r;
}

static void rendirse(int irq, const char *por_que)
{
	printk(KERN_WARNING "muneca: %s, apago la interrupción\n", por_que);
	escribir(INT1_CFG, 0);
	disable_irq_nosync(irq);
	soltar_wl(HZ);
}

/* Hilo de la IRQ (puede dormir). Con IRQF_ONESHOT la línea sigue enmascarada hasta que vuelve. */
/* Z sigue bajo (bit L del eje en modo OR) en n lecturas cada 200 ms */
static int sigue_abajo(int n, u8 *src2)
{
	while (n--) {
		msleep(200);
		if (leer(INT1_SRC, src2) || !(*src2 & cfg_abajo))
			return 0;
	}
	return 1;
}

static void pulsar(int t)
{
	input_report_key(teclado, t, 1);
	input_sync(teclado);
	input_report_key(teclado, t, 0);
	input_sync(teclado);
}

static irqreturn_t hilo(int irq, void *dev)
{
	u8 src = 0, src2 = 0;
	int ok = 0, intentos = 0, mandar = 0;
	unsigned long fin = jiffies + 3 * HZ;

	wake_lock(&wl);		/* que no se vuelva a suspender a media lectura */
	/* Recién despierto el I2C puede tardar (un timeout de i2c-mxs dura 1 s): reintentar hasta 3 s. */
	do {
		intentos++;
		if (leer(INT1_SRC, &src) == 0) {
			ok = 1;
			break;
		}
		msleep(50);
	} while (time_before(jiffies, fin));
	if (!ok) {
		rendirse(irq, "sin I2C");
		return IRQ_HANDLED;
	}

	/* Tope de frecuencia, contando también los ecos: más de 30 entradas en 10 s es que algo está mal. */
	if (time_after(jiffies, ventana + VENTANA)) {
		ventana = jiffies;
		en_ventana = 0;
	}
	if (++en_ventana > TOPE_VENTANA) {
		rendirse(irq, "demasiadas interrupciones");
		return IRQ_HANDLED;
	}

	if (!(src & SRC_IA)) {	/* sin IA: eco de IRQSTAT tras un evento ya atendido */
		espurios++;
		soltar_wl(HZ / 2);
		return IRQ_HANDLED;
	}

	if (!esperando_bajar) {
		/* Confirmar 200 ms (2 muestras a 10 Hz) después: en modo posición INT1_SRC trae el bit de la
		 * posición actual (ZH) aunque IA no se vuelva a activar (medido: 0x60 y luego 0x20). */
		msleep(200);
		if (leer(INT1_SRC, &src2) || !(src2 & cara)) {
			sin_confirmar++;
			printk(KERN_INFO "muneca: arriba sin confirmar (INT1_SRC=%02x luego %02x)\n", src, src2);
			soltar_wl(HZ / 2);
			return IRQ_HANDLED;
		}
		eventos++;
		if (pantalla_apagada && !enviada) {
			mandar = 1;
			enviada = 1;	/* una sola tecla por apagado */
			por_gesto = 1;
			encendida_en = jiffies;
			pulsar(tecla);
			encendidas++;
		}
		printk(KERN_INFO "muneca: arriba %d (INT1_SRC=%02x, intentos=%d, pantalla %s)%s\n", eventos, src2,
		       intentos, pantalla_apagada ? "apagada" : "encendida", mandar ? ", mando tecla" : "");
		if (poner_estado(1)) {
			rendirse(irq, "no pude cambiar a esperando bajar");
			return IRQ_HANDLED;
		}
	} else {
		/* Confirmar: en modo OR el bit del eje bajo (ZL) refleja la muestra actual. */
		int ok_abajo = sigue_abajo(LECTURAS_ABAJO, &src2);

		if (ok_abajo && tecla_apagar && por_gesto && !pantalla_apagada) {
			long falta = (long)(encendida_en + GRACIA - jiffies);

			if (falta > 0) {	/* muy pronto: esperar la gracia y volver a mirar */
				msleep(falta * (1000 / HZ));
				ok_abajo = sigue_abajo(1, &src2);
			}
		}
		if (!ok_abajo) {
			sin_confirmar++;
			printk(KERN_INFO "muneca: abajo sin confirmar (INT1_SRC=%02x luego %02x)\n", src, src2);
			soltar_wl(HZ / 2);
			return IRQ_HANDLED;
		}
		eventos++;
		if (tecla_apagar && por_gesto && !pantalla_apagada) {
			mandar = 1;
			por_gesto = 0;
			pulsar(tecla_apagar);
			apagadas++;
		}
		printk(KERN_INFO "muneca: abajo %d (INT1_SRC=%02x, intentos=%d)%s\n", eventos, src2, intentos,
		       mandar ? ", mando tecla de apagar" : "");
		if (poner_estado(0)) {
			rendirse(irq, "no pude cambiar a esperando subir");
			return IRQ_HANDLED;
		}
	}
	soltar_wl(mandar ? 3 * HZ : HZ);	/* ENDCALL: que Android alcance a leerla */
	return IRQ_HANDLED;
}

static void restaurar(void)
{
	int i;
	u8 v;

	if (!hay_guardado)
		return;
	escribir(INT1_CFG, 0);		/* primero apagar la fuente */
	/* i > 0: CTRL_REG1 no se restaura. Si el módulo encendió el acelerómetro, se queda encendido a 10 Hz
	 * (lo mismo que pone libi2c-jni): apagarlo dejaría sin datos a iws o Compass si lo abrieron mientras. */
	for (i = sizeof(guardar_regs) - 1; i > 0; i--)
		escribir(guardar_regs[i], guardado[i]);
	leer(INT1_SRC, &v);		/* soltar un latch pendiente */
}

static void soltar_todo(void)
{
	if (es_ok)
		unregister_early_suspend(&es);
	if (input_ok)
		input_unregister_device(teclado);	/* libera también el input_dev */
	else if (teclado)
		input_free_device(teclado);
	restaurar();
	if (gpio_ok)
		gpio_free(GPIO_INT1);
	wake_lock_destroy(&wl);
	i2c_put_adapter(bus);
}

static int __init muneca_init(void)
{
	int i, r;
	u8 v;

	if (umbral < 1 || umbral > 0x7f || umbral_abajo < 1 || umbral_abajo >= umbral)
		return -EINVAL;
	if (cara <= 0 || cara > 0x20 || (cara & (cara - 1)))	/* un solo bit de XL..ZH */
		return -EINVAL;
	if (tecla <= 0 || tecla > KEY_MAX || tecla_apagar < 0 || tecla_apagar > KEY_MAX || tecla_apagar == tecla)
		return -EINVAL;
	cfg_arriba = CFG_POS_6D | cara;
	/* OR del evento "bajo" del mismo eje (|eje| < umbral_abajo): bit L del par XL/XH, YL/YH, ZL/ZH */
	for (i = 0; !(cara & (3 << i)); i += 2)
		;
	cfg_abajo = 1 << i;

	bus = i2c_get_adapter(0);
	if (!bus)
		return -ENODEV;
	wake_lock_init(&wl, WAKE_LOCK_SUSPEND, "muneca");

	for (i = 0; i < sizeof(guardar_regs); i++) {
		r = leer(guardar_regs[i], &guardado[i]);
		if (r)
			goto falla;
	}
	hay_guardado = 1;

	r = gpio_request(GPIO_INT1, "lsm303-int1");
	if (r)
		goto falla;
	gpio_ok = 1;
	r = gpio_direction_input(GPIO_INT1);
	if (r)
		goto falla;

	r = leer(CTRL_REG6, &v);		/* H_LACTIVE debe estar en 0 (INT activa en alto) */
	if (r == 0 && (v & 0x02)) {
		printk(KERN_ERR "muneca: CTRL_REG6=%02x, INT1 activa en bajo: no sigo\n", v);
		r = -EBUSY;
		goto falla;
	}
	if ((guardado[0] & 0xf0) == 0) {	/* acelerómetro apagado: encenderlo a 10 Hz, XYZ */
		r |= escribir(CTRL_REG1, 0x27);
		msleep(150);
	}
	r |= escribir(INT1_CFG, 0);
	r |= escribir(CTRL_REG2, 0x00);		/* sin filtro pasa-altos: el 6D necesita la gravedad */
	r |= escribir(INT1_DUR, 0x00);		/* sin duración mínima: la confirmación la hace el hilo */
	r |= escribir(CTRL_REG5, 0x08);		/* LIR_INT1: latch hasta leer INT1_SRC */
	r |= escribir(CTRL_REG3, 0x40);		/* I1_AOI1 hacia el pin INT1 */
	r |= leer(INT1_SRC, &v);		/* suelta un latch viejo */
	if (r) {
		r = -EIO;
		goto falla;
	}
	if (__gpio_get_value(GPIO_INT1)) {	/* con la fuente apagada y el latch suelto, INT1 debe estar baja */
		printk(KERN_ERR "muneca: INT1 sigue en alto con la interrupción apagada: no sigo\n");
		r = -EBUSY;
		goto falla;
	}

	teclado = input_allocate_device();
	if (!teclado) {
		r = -ENOMEM;
		goto falla;
	}
	teclado->name = "muneca";
	teclado->phys = "lsm303/int1";
	teclado->id.bustype = BUS_HOST;
	__set_bit(EV_KEY, teclado->evbit);
	__set_bit(tecla, teclado->keybit);
	if (tecla_apagar)
		__set_bit(tecla_apagar, teclado->keybit);
	r = input_register_device(teclado);
	if (r)
		goto falla;
	input_ok = 1;

	register_early_suspend(&es);		/* si la pantalla ya está apagada, llama a pantalla_se_apaga aquí */
	es_ok = 1;

	if (poner_estado(0)) {			/* si ya está arriba, salta enseguida y se acomoda */
		r = -EIO;
		goto falla;
	}
	ventana = jiffies;
	hasta = jiffies;
	r = request_threaded_irq(IRQ_INT1, NULL, hilo,
				 IRQF_TRIGGER_HIGH | IRQF_ONESHOT | IRQF_NO_SUSPEND, "muneca", NULL);
	if (r)
		goto falla;
	irq_ok = 1;
	printk(KERN_INFO "muneca: listo, IRQ %d, umbrales 0x%02x/0x%02x, INT1_CFG arriba %02x / abajo %02x, tecla %d, "
	       "pantalla %s, CTRL_REG1 era %02x\n", IRQ_INT1, umbral, umbral_abajo, cfg_arriba, cfg_abajo, tecla,
	       pantalla_apagada ? "apagada" : "encendida", guardado[0]);
	return 0;

falla:
	printk(KERN_ERR "muneca: no se pudo iniciar (%d)\n", r);
	soltar_todo();
	return r;
}

static void __exit muneca_exit(void)
{
	if (irq_ok)
		free_irq(IRQ_INT1, NULL);	/* espera a que termine el hilo */
	soltar_todo();
	printk(KERN_INFO "muneca: fuera, %d cambios, %d veces encendida, %d apagada, %d sin confirmar, %d ecos sin IA\n",
	       eventos, encendidas, apagadas, sin_confirmar, espurios);
}

module_init(muneca_init);
module_exit(muneca_exit);
MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("Encender la pantalla al girar la muñeca con el LSM303DLHC");

/* ---- lo que normalmente genera modpost (archivo .mod.c) ---- */
struct module __this_module
__attribute__((section(".gnu.linkonce.this_module"))) = {
	.name = KBUILD_MODNAME,
	.init = init_module,
#ifdef CONFIG_MODULE_UNLOAD
	.exit = cleanup_module,
#endif
	.arch = MODULE_ARCH_INIT,
};

static const char __module_depends[] __used __attribute__((section(".modinfo"))) = "depends=";
static const char __vermagic[] __used __attribute__((section(".modinfo"))) = "vermagic=" VERMAGIC_RELOJ;

#include "versiones.h"	/* __versions: CRC de cada símbolo importado, leídos del kernel del reloj */
