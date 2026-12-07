package monitoreo;

/** Resultado de la llamada según el teléfono, sin mirar la transcripción. */
public final class Veredicto {

  public enum Categoria {
    LLAMADA_COMPLETA("Llamada completa"),
    SIN_SERVICIO("Sin servicio"),
    NO_CONECTO("La llamada no se estableció"),
    NO_CONTESTO("La llamada no fue contestada"),
    IVR_COLGO("El IVR colgó antes de terminar el recorrido"),
    CAIDA_DE_RED("Caída de red"),
    GRABACION("Problema con la grabación"),
    SIN_DATOS("Sin datos del monitoreo");

    public final String titulo;

    Categoria(String titulo) {
      this.titulo = titulo;
    }
  }

  public final Categoria categoria;
  public final String detalle;

  Veredicto(Categoria categoria, String detalle) {
    this.categoria = categoria;
    this.detalle = detalle;
  }

  public boolean exitoso() {
    return categoria == Categoria.LLAMADA_COMPLETA;
  }

  /** Sin lecturas del teléfono no hay veredicto: la validación vuelve a decidir por el texto. */
  public boolean sinDatos() {
    return categoria == Categoria.SIN_DATOS;
  }

  @Override
  public String toString() {
    return categoria.titulo + ": " + detalle;
  }
}
