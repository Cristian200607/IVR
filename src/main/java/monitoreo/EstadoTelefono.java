package monitoreo;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lectura de `dumpsys telephony.registry` en un instante. Los celulares con dos SIM traen una
 * sección por SIM: se toma la que tenga la llamada o el mejor valor entre ellas.
 */
final class EstadoTelefono {

  /** TelephonyManager.CALL_STATE_*: 0 libre, 1 timbrando (entrante), 2 en llamada (marcando o activa). */
  static final int LIBRE = 0;
  static final int EN_LLAMADA = 2;

  /** PreciseCallState del primer plano: 1 activa, 3 marcando, 4 timbrando al otro lado. */
  static final int PRECISA_ACTIVA = 1;
  static final int PRECISA_TIMBRANDO = 4;

  private static final Pattern CALL_STATE = Pattern.compile("mCallState=(\\d+)");
  private static final Pattern PRECISA = Pattern.compile("Foreground call state[:=]\\s*(-?\\d+)");
  private static final Pattern SERVICIO = Pattern.compile("mVoiceRegState=\\d+\\((\\w+)\\)");
  private static final Pattern NIVEL = Pattern.compile("\\blevel=(\\d)");

  /** -1 si no se pudo leer. */
  final int estadoLlamada;
  /** -1 si el celular no la reporta. */
  final int estadoPreciso;
  /** IN_SERVICE, OUT_OF_SERVICE, EMERGENCY_ONLY, POWER_OFF; null si no se pudo leer. */
  final String servicio;
  /** 0 a 4; -1 si no se pudo leer. */
  final int nivelSenal;

  private EstadoTelefono(int estadoLlamada, int estadoPreciso, String servicio, int nivelSenal) {
    this.estadoLlamada = estadoLlamada;
    this.estadoPreciso = estadoPreciso;
    this.servicio = servicio;
    this.nivelSenal = nivelSenal;
  }

  boolean leido() {
    return estadoLlamada >= 0;
  }

  boolean conServicio() {
    return "IN_SERVICE".equals(servicio);
  }

  static EstadoTelefono leer(String udid) {
    return interpretar(Adb.shell(udid, "dumpsys", "telephony.registry"));
  }

  static EstadoTelefono interpretar(String dump) {
    if (dump == null || dump.isEmpty()) {
      return new EstadoTelefono(-1, -1, null, -1);
    }
    int llamada = -1;
    Matcher m = CALL_STATE.matcher(dump);
    while (m.find()) {
      llamada = Math.max(llamada, Integer.parseInt(m.group(1)));
    }

    // Con dos SIM, la que no tiene llamada reporta 0: se prefiere activa, luego timbrando, luego otra.
    int precisa = -1;
    m = PRECISA.matcher(dump);
    while (m.find() && precisa != PRECISA_ACTIVA) {
      int valor = Integer.parseInt(m.group(1));
      if (precisa <= 0 || valor == PRECISA_ACTIVA) {
        precisa = valor;
      }
    }

    String servicio = null;
    m = SERVICIO.matcher(dump);
    while (m.find()) {
      if (servicio == null || "IN_SERVICE".equals(m.group(1))) {
        servicio = m.group(1);
      }
    }

    int nivel = -1;
    int inicioSenal = dump.indexOf("mSignalStrength");
    if (inicioSenal >= 0) {
      int finSenal = dump.indexOf('\n', inicioSenal);
      // CDMA no se usa aquí, pero Android lo reporta con level=4 aunque no haya red: se ignora
      String senal = dump.substring(inicioSenal, finSenal < 0 ? dump.length() : finSenal)
          .replaceAll("mCdma=[^,]*,", "");
      m = NIVEL.matcher(senal);
      while (m.find()) {
        nivel = Math.max(nivel, Integer.parseInt(m.group(1)));
      }
    }
    return new EstadoTelefono(llamada, precisa, servicio, nivel);
  }
}
