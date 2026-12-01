package tasks.IVREmpresas.OpcionesNumeral;

import tasks.IVREmpresas.IrAlMenuPrincipalEmpresas;
import interactions.comunes.MarcarOpcion;
import interactions.comunes.ColgarSiSigueActiva;
import interactions.comunes.WaitFor;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Performable;
import net.serenitybdd.screenplay.Task;
import net.serenitybdd.screenplay.Tasks;
import net.serenitybdd.screenplay.actions.Click;
import tasks.IVREmpresas.OpcionesAsteriscos.IvrEmpresasAsteriscoOp4Op4Op3;
import userinterfaces.WaitTimes;
import utils.EvidenciaUtils;

import static net.serenitybdd.screenplay.Tasks.instrumented;
import static userinterfaces.IVRPage.*;
import static userinterfaces.IVRPage.BOTON_1_EN_GRABACION;
import static userinterfaces.IVRPage.BOTON_3_EN_GRABACION;
import static userinterfaces.IVRPage.BOTON_4_EN_GRABACION;
import static userinterfaces.IVRPage.BOTON_ASTERISCO;
import static userinterfaces.IVRPage.BTN_COLGAR;

public class IvrEmpresasNumeralOp1 implements Task {
    private final String numero;

    public IvrEmpresasNumeralOp1(String numero) {
        this.numero = numero;
    }

    @Override
    public <T extends Actor> void performAs(T actor) {

        actor.attemptsTo(
                IrAlMenuPrincipalEmpresas.con(numero),
                MarcarOpcion.conBoton(BOTON_NUMERAL_EN_GRABACION),
                WaitFor.aTime(16000),
                MarcarOpcion.conBoton(BOTON_1_EN_GRABACION),
                WaitFor.aTime(59000),
                ColgarSiSigueActiva.laLlamada()
        );
    }

    public static Performable validar(String numero) {
        return instrumented(
                IvrEmpresasNumeralOp1.class,
                numero
        );
    }
}
