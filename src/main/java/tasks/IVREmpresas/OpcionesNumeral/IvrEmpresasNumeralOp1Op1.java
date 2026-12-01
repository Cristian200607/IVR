package tasks.IVREmpresas.OpcionesNumeral;

import tasks.IVREmpresas.IrAlMenuPrincipalEmpresas;

import utils.EvidenciaUtils;
import interactions.comunes.MarcarOpcion;
import interactions.comunes.ColgarSiSigueActiva;
import interactions.comunes.WaitFor;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Performable;
import net.serenitybdd.screenplay.Task;
import net.serenitybdd.screenplay.actions.Click;
import userinterfaces.WaitTimes;

import static net.serenitybdd.screenplay.Tasks.instrumented;
import static userinterfaces.IVRPage.*;

public class IvrEmpresasNumeralOp1Op1 implements Task {
    private final String numero;

    public IvrEmpresasNumeralOp1Op1(String numero) {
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
                MarcarOpcion.conBoton(BOTON_1_EN_GRABACION),
                WaitFor.aTime(71000),
                ColgarSiSigueActiva.laLlamada()
        );
    }

    public static Performable validar(String numero) {
        return instrumented(
                IvrEmpresasNumeralOp1Op1.class,
                numero
        );
    }
}
