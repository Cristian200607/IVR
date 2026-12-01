package tasks.IVREmpresas;


import utils.EvidenciaUtils;
import MarcarLinea.DialPadHelper;
import interactions.comunes.MarcarOpcion;
import interactions.comunes.WaitFor;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Performable;
import net.serenitybdd.screenplay.Task;
import net.serenitybdd.screenplay.actions.Click;
import utils.ContextoST;
import userinterfaces.WaitTimes;

import static net.serenitybdd.screenplay.Tasks.instrumented;
import static userinterfaces.IVRPage.*;

/** Tramo común de IVR Empresas: desde que contesta hasta que termina de leer el menú principal. */
public class IrAlMenuPrincipalEmpresas implements Task {

    /**
     * Oferta de WhatsApp después de "servicio al cliente marca 2": "ingresa whatsapp y ahorra tiempo ...
     * marca 1 para continuar en la llamada marca 2". El IVR la quitó el 01/12/2026; si vuelve, poner true
     * y se marca 2 para seguir en la llamada (también la vuelve a esperar en las validaciones).
     */
    public static final boolean OFERTA_WHATSAPP = false;

    private final String numero;

    public IrAlMenuPrincipalEmpresas(String numero) {
        this.numero = numero;
    }

    @Override
    public <T extends Actor> void performAs(T actor) {
        ContextoST.registrar("documento", numero);
        ContextoST.registrar("segmento", "E&N");

        actor.attemptsTo(
                WaitFor.aTime(WaitTimes.INICIO_LLAMADA),
                Click.on(TECLADO_TELEFONO_EN_GRABACION),
                MarcarOpcion.conBoton(BOTON_2_EN_GRABACION)
        );
        if (OFERTA_WHATSAPP) {
            actor.attemptsTo(
                    WaitFor.aTime(11000),
                    MarcarOpcion.conBoton(BOTON_2_EN_GRABACION)
            );
        }
        // "quieres continuar con el documento que comienza con 9800 marca 1 o ingresar otro documento marca 2":
        // siempre 2 y se digita el NIT, para que el texto del recorrido sea el mismo en todas las llamadas.
        actor.attemptsTo(
                WaitFor.aTime(10000),
                MarcarOpcion.conBoton(BOTON_2_EN_GRABACION),
                WaitFor.aTime(8000)
        );
        DialPadHelper.marcarNumeroMaximo(actor, numero);
        EvidenciaUtils.registrarCapturaSinAlterarTiempos("Se digita el documento " + numero);
        actor.attemptsTo(
                MarcarOpcion.conBoton(BOTON_NUMERAL_EN_GRABACION),
                WaitFor.aTime(16000),
                MarcarOpcion.conBoton(BOTON_1_EN_GRABACION),
                WaitFor.aTime(35000)
        );
    }

    public static Performable con(String numero) {
        return instrumented(IrAlMenuPrincipalEmpresas.class, numero);
    }
}
