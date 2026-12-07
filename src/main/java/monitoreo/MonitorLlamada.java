package monitoreo;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vigila la llamada desde el celular mientras ocurre, sin depender de la transcripción: si
 * conectó, si hubo servicio, cuándo terminó, quién colgó y si la grabación sirve. Con eso da el
 * veredicto de la prueba; la transcripción queda como evidencia y como aviso si el texto cambió.
 *
 * <p>Una llamada a la vez: el estado es estático y se reinicia en cada {@link #iniciar(String)}.
 */
public final class MonitorLlamada {

  private static final long INTERVALO_MS = 1000;
  /** Lecturas seguidas en "libre" para dar la llamada por terminada (evita falsos cortes). */
  private static final int LECTURAS_PARA_FIN = 2;
  /** La grabación no puede durar menos que esta fracción de la llamada. */
  private static final double FRACCION_MINIMA_AUDIO = 0.6;
  /**
   * Si ni el pico de la grabación llega a esto, no hay voz (dB). Se usa el pico y no el promedio para
   * que las pausas del IVR, por largas que sean, no cuenten: la voz llega a 0/-10 dB, una grabación
   * vacía o con solo ruido de línea no pasa de -54 dB.
   */
  private static final double VOLUMEN_SILENCIO_DB = -40.0;

  private static final Pattern CAUSA_TELECOM =
      Pattern.compile("Call TC@(\\d+).*?DisconnectCause \\[ Code: \\((\\w+)\\)", Pattern.DOTALL);

  private static Sesion sesion;

  private MonitorLlamada() {}

  // ---------------------------------------------------------------- ganchos desde las pruebas

  /**
   * Justo antes de pulsar "llamar". Falla de inmediato si el celular no está conectado o no tiene
   * servicio: no tiene sentido gastar la llamada.
   */
  public static synchronized void iniciar(String udid) {
    detenerHilo();
    if (!Adb.dispositivoConectado(udid)) {
      throw new AssertionError("Entorno: el celular " + udid + " no está conectado por adb.");
    }
    sesion = new Sesion(udid);
    EstadoTelefono estado = EstadoTelefono.leer(udid);
    sesion.registrarLectura(estado);
    if (estado.servicio != null && !estado.conServicio()) {
      sesion.evento("Sin servicio antes de marcar (" + estado.servicio + ")");
      throw new AssertionError(Veredicto.Categoria.SIN_SERVICIO.titulo
          + ": el celular no tiene servicio antes de marcar (" + estado.servicio + ").");
    }
    sesion.iniciarHilo();
  }

  /** Paso de Serenity en curso, para ubicar en qué parte del recorrido terminó la llamada. */
  public static void pasoActual(String paso) {
    Sesion s = sesion;
    if (s != null && paso != null) {
      s.paso = paso;
    }
  }

  /**
   * Antes de marcar una tecla. Devuelve false si la llamada ya terminó: la tecla no se marca y
   * queda registrada, para que el veredicto diga dónde se cortó.
   */
  public static boolean puedeMarcar(String tecla) {
    Sesion s = sesion;
    if (s == null || !s.terminada()) {
      return true;
    }
    s.teclasSinLlamada.add(tecla);
    s.evento("Tecla " + tecla + " no marcada: la llamada ya había terminado");
    return false;
  }

  /** Antes de pulsar colgar. Devuelve false si la llamada ya terminó (no hay botón que pulsar). */
  public static boolean antesDeColgar() {
    Sesion s = sesion;
    if (s == null) {
      return true;
    }
    if (s.terminada()) {
      return false;
    }
    s.colgamosNosotros = true;
    s.evento("Se cuelga desde la prueba");
    return true;
  }

  /** Revisa la grabación traída del celular: que exista, su duración y que no sea silencio. */
  public static void revisarAudio(String carpeta) {
    Sesion s = sesion;
    if (s == null) {
      return;
    }
    File audio = Audio.buscar(carpeta);
    if (audio == null) {
      s.problemaAudio = "no se encontró el archivo de audio de la llamada";
      return;
    }
    s.duracionAudioSeg = Audio.duracionSegundos(audio.toPath());
    s.volumenMaximoDb = Audio.volumenMaximoDb(audio.toPath());
    s.evento(String.format(Locale.ROOT, "Grabación: %.0f s, volumen máximo %.1f dB",
        s.duracionAudioSeg, s.volumenMaximoDb));
  }

  /** Detiene el monitoreo y da el veredicto. Se puede llamar varias veces. */
  public static synchronized Veredicto finalizar() {
    Sesion s = sesion;
    if (s == null) {
      return new Veredicto(Veredicto.Categoria.SIN_DATOS, "la llamada no se monitoreó");
    }
    detenerHilo();
    if (s.veredicto == null) {
      s.causaTelecom = causaDeLaUltimaLlamada(s.udid);
      if (s.causaTelecom != null) {
        s.evento("Causa de fin según Android: " + s.causaTelecom);
      }
      s.veredicto = s.calcularVeredicto();
    }
    return s.veredicto;
  }

  public static synchronized List<String> lineaDeTiempo() {
    return sesion == null ? Collections.emptyList() : new ArrayList<>(sesion.eventos);
  }

  /** Para los @After: que no quede el hilo corriendo si la prueba falló antes del veredicto. */
  public static synchronized void detenerHilo() {
    if (sesion != null) {
      sesion.activo = false;
      if (sesion.hilo != null) {
        sesion.hilo.interrupt();
        try {
          sesion.hilo.join(3000);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
        sesion.hilo = null;
      }
    }
  }

  /** Código de fin (LOCAL, REMOTE, ERROR, BUSY…) de la llamada más reciente que guarda Android. */
  static String causaDeLaUltimaLlamada(String udid) {
    return causaEn(Adb.shell(udid, "dumpsys", "telecom"));
  }

  static String causaEn(String dump) {
    if (dump == null) {
      return null;
    }
    String causa = null;
    int mayor = -1;
    for (String bloque : dump.split("(?=Call TC@)")) {
      Matcher m = CAUSA_TELECOM.matcher(bloque);
      if (m.find()) {
        int id = Integer.parseInt(m.group(1));
        if (id > mayor) {
          mayor = id;
          causa = m.group(2);
        }
      }
    }
    return causa;
  }

  // ---------------------------------------------------------------- estado de una llamada

  private static final class Sesion {
    final String udid;
    final long inicio = System.currentTimeMillis();
    final List<String> eventos = Collections.synchronizedList(new ArrayList<>());
    final List<String> teclasSinLlamada = Collections.synchronizedList(new ArrayList<>());

    volatile boolean activo = true;
    Thread hilo;
    volatile String paso = "";

    volatile int lecturasOk;
    volatile boolean vioLlamada;
    volatile boolean reportaPreciso;
    volatile boolean vioContestada;
    volatile long contestadaMs = -1;
    volatile long finMs = -1;
    volatile String pasoAlTerminar;
    volatile String servicioAlTerminar;
    volatile boolean perdioServicioEnLlamada;
    volatile boolean colgamosNosotros;
    private int lecturasLibresSeguidas;
    private int ultimoPreciso = -1;
    private String ultimoServicio;
    private int ultimoNivel = -1;

    String causaTelecom;
    double duracionAudioSeg = -1;
    double volumenMaximoDb = Double.NaN;
    String problemaAudio;
    Veredicto veredicto;

    Sesion(String udid) {
      this.udid = udid;
    }

    void iniciarHilo() {
      hilo = new Thread(() -> {
        while (activo && finMs < 0) {
          registrarLectura(EstadoTelefono.leer(udid));
          try {
            Thread.sleep(INTERVALO_MS);
          } catch (InterruptedException e) {
            return;
          }
        }
      }, "monitor-llamada");
      hilo.setDaemon(true);
      hilo.start();
    }

    boolean terminada() {
      return finMs >= 0;
    }

    long segundos(long ms) {
      return Math.max(0, Math.round((ms - inicio) / 1000.0));
    }

    void evento(String texto) {
      String linea = String.format(Locale.ROOT, "[%3d s] %s", segundos(System.currentTimeMillis()), texto);
      eventos.add(linea);
      System.out.println("📞 " + linea);
    }

    synchronized void registrarLectura(EstadoTelefono e) {
      if (!e.leido()) {
        return;
      }
      lecturasOk++;
      long ahora = System.currentTimeMillis();

      if (e.servicio != null && !e.servicio.equals(ultimoServicio)) {
        evento("Servicio: " + e.servicio);
        if (vioLlamada && finMs < 0 && !e.conServicio()) {
          perdioServicioEnLlamada = true;
        }
        ultimoServicio = e.servicio;
      }
      if (e.nivelSenal >= 0 && e.nivelSenal != ultimoNivel) {
        evento("Señal: " + e.nivelSenal + "/4");
        ultimoNivel = e.nivelSenal;
      }
      if (e.estadoLlamada == EstadoTelefono.EN_LLAMADA && !vioLlamada) {
        vioLlamada = true;
        evento("Llamada en curso");
      }
      if (e.estadoPreciso >= 0) {
        reportaPreciso = true;
        if (e.estadoPreciso != ultimoPreciso) {
          if (e.estadoPreciso == EstadoTelefono.PRECISA_TIMBRANDO) {
            evento("Timbrando");
          } else if (e.estadoPreciso == EstadoTelefono.PRECISA_ACTIVA && !vioContestada) {
            vioContestada = true;
            contestadaMs = ahora;
            evento("Contestó");
          }
          ultimoPreciso = e.estadoPreciso;
        }
      }
      if (e.estadoLlamada == EstadoTelefono.EN_LLAMADA) {
        lecturasLibresSeguidas = 0;
      } else if (e.estadoLlamada == EstadoTelefono.LIBRE && vioLlamada && finMs < 0) {
        if (++lecturasLibresSeguidas >= LECTURAS_PARA_FIN) {
          finMs = ahora - INTERVALO_MS * (LECTURAS_PARA_FIN - 1);
          pasoAlTerminar = paso;
          servicioAlTerminar = ultimoServicio;
          evento("La llamada terminó" + (colgamosNosotros ? " (colgada desde la prueba)" : "")
              + (paso.isEmpty() ? "" : " — paso: " + paso));
        }
      }
    }

    Veredicto calcularVeredicto() {
      if (lecturasOk == 0) {
        return new Veredicto(Veredicto.Categoria.SIN_DATOS, "no se pudo leer el estado del celular por adb");
      }
      String causa = causaTelecom == null ? "" : " Causa según Android: " + causaTelecom + ".";
      if (!vioLlamada) {
        return new Veredicto(Veredicto.Categoria.NO_CONECTO,
            "el celular nunca entró en llamada." + causa);
      }
      if (reportaPreciso && !vioContestada) {
        return new Veredicto(Veredicto.Categoria.NO_CONTESTO,
            "la llamada nunca pasó a activa (nadie contestó)." + causa);
      }
      long duracion = finMs >= 0 ? segundos(finMs) : segundos(System.currentTimeMillis());

      if (!teclasSinLlamada.isEmpty() && !colgamosNosotros) {
        String donde = "La llamada terminó a los " + duracion + " s"
            + (pasoAlTerminar == null || pasoAlTerminar.isEmpty() ? "" : " (paso: " + pasoAlTerminar + ")")
            + " y quedaron sin marcar: " + String.join(", ", teclasSinLlamada) + "." + causa;
        boolean red = perdioServicioEnLlamada
            || (servicioAlTerminar != null && !"IN_SERVICE".equals(servicioAlTerminar))
            || (causaTelecom != null && causaTelecom.matches("ERROR|OTHER|RESTRICTED|UNKNOWN"));
        return new Veredicto(red ? Veredicto.Categoria.CAIDA_DE_RED : Veredicto.Categoria.IVR_COLGO,
            red ? "se perdió el servicio o la red durante la llamada. " + donde : donde);
      }
      if (perdioServicioEnLlamada && finMs >= 0 && !colgamosNosotros) {
        return new Veredicto(Veredicto.Categoria.CAIDA_DE_RED,
            "se perdió el servicio y la llamada terminó a los " + duracion + " s." + causa);
      }
      if (problemaAudio != null) {
        return new Veredicto(Veredicto.Categoria.GRABACION, problemaAudio + ".");
      }
      if (duracionAudioSeg >= 0 && duracion > 0 && duracionAudioSeg < duracion * FRACCION_MINIMA_AUDIO) {
        return new Veredicto(Veredicto.Categoria.GRABACION, String.format(Locale.ROOT,
            "la grabación dura %.0f s y la llamada %d s: no se grabó completa.", duracionAudioSeg, duracion));
      }
      if (!Double.isNaN(volumenMaximoDb) && volumenMaximoDb < VOLUMEN_SILENCIO_DB) {
        return new Veredicto(Veredicto.Categoria.GRABACION, String.format(Locale.ROOT,
            "la grabación está en silencio (volumen máximo %.1f dB).", volumenMaximoDb));
      }
      String quien = colgamosNosotros ? "se colgó desde la prueba al final"
          : "el IVR terminó la llamada después del recorrido";
      return new Veredicto(Veredicto.Categoria.LLAMADA_COMPLETA,
          "duró " + duracion + " s y " + quien + "." + causa);
    }
  }

  // ---------------------------------------------------------------- audio

  private static final class Audio {
    private static final Pattern MAX = Pattern.compile("max_volume:\\s*(-?[\\d.]+) dB");

    static File buscar(String carpeta) {
      File[] archivos = new File(carpeta).listFiles((dir, nombre) ->
          nombre.toLowerCase(Locale.ROOT).matches(".*\\.(wav|mp3|m4a|aac|ogg|amr)$"));
      return archivos == null || archivos.length == 0 ? null : archivos[0];
    }

    static double duracionSegundos(Path audio) {
      String salida = Adb.ejecutar(java.util.Arrays.asList("ffprobe", "-v", "error",
          "-show_entries", "format=duration", "-of", "csv=p=0", audio.toString()));
      try {
        return salida == null ? -1 : Double.parseDouble(salida.trim());
      } catch (NumberFormatException e) {
        return -1;
      }
    }

    static double volumenMaximoDb(Path audio) {
      String salida = Adb.ejecutar(java.util.Arrays.asList("ffmpeg", "-hide_banner", "-nostats",
          "-i", audio.toString(), "-af", "volumedetect", "-f", "null", "-"));
      if (salida == null) {
        return Double.NaN;
      }
      Matcher m = MAX.matcher(salida);
      return m.find() ? Double.parseDouble(m.group(1)) : Double.NaN;
    }
  }
}
