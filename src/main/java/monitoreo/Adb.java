package monitoreo;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Ejecuta comandos de adb y devuelve su salida; null si falla o no responde a tiempo. */
final class Adb {

  private static final long TIEMPO_MAXIMO_MS = 8000;

  private Adb() {}

  static String shell(String udid, String... comando) {
    List<String> partes = new ArrayList<>(Arrays.asList("adb", "-s", udid, "shell"));
    partes.addAll(Arrays.asList(comando));
    return ejecutar(partes);
  }

  static boolean dispositivoConectado(String udid) {
    String salida = ejecutar(Arrays.asList("adb", "devices"));
    if (salida == null) {
      return false;
    }
    for (String linea : salida.split("\\R")) {
      String[] columnas = linea.trim().split("\\s+");
      if (columnas.length >= 2 && columnas[0].equals(udid) && columnas[1].equals("device")) {
        return true;
      }
    }
    return false;
  }

  static String ejecutar(List<String> comando) {
    try {
      Process proceso = new ProcessBuilder(comando).redirectErrorStream(true).start();
      ByteArrayOutputStream salida = new ByteArrayOutputStream();
      Thread lector = new Thread(() -> copiar(proceso.getInputStream(), salida));
      lector.setDaemon(true);
      lector.start();
      if (!proceso.waitFor(TIEMPO_MAXIMO_MS, TimeUnit.MILLISECONDS)) {
        proceso.destroyForcibly();
        return null;
      }
      lector.join(1000);
      return proceso.exitValue() == 0 ? salida.toString(StandardCharsets.UTF_8.name()) : null;
    } catch (Exception e) {
      return null;
    }
  }

  private static void copiar(InputStream entrada, ByteArrayOutputStream salida) {
    try {
      byte[] buffer = new byte[8192];
      int leidos;
      while ((leidos = entrada.read(buffer)) != -1) {
        salida.write(buffer, 0, leidos);
      }
    } catch (Exception ignorada) {
      // El proceso terminó o se cerró el flujo
    }
  }
}
