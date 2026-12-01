package tasks.IVREmpresas.OpcionesAsteriscos;

import tasks.IVREmpresas.IrAlMenuPrincipalEmpresas;
import interactions.comunes.MarcarOpcion;
import interactions.comunes.ColgarSiSigueActiva;
import interactions.comunes.WaitFor;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Performable;
import net.serenitybdd.screenplay.Task;
import net.serenitybdd.screenplay.actions.Click;
import userinterfaces.WaitTimes;
import utils.EvidenciaUtils;

import static net.serenitybdd.screenplay.Tasks.instrumented;
import static userinterfaces.IVRPage.*;

public class IvrEmpresasAsteriscoOp4Op4Op2 implements Task {

    private final String numero;

    public IvrEmpresasAsteriscoOp4Op4Op2(String numero) {
        this.numero = numero;
    }

    @Override
    public <T extends Actor> void performAs(T actor) {

        actor.attemptsTo(
                IrAlMenuPrincipalEmpresas.con(numero),
                MarcarOpcion.conBoton(BOTON_ASTERISCO_EN_GRABACION),
                WaitFor.aTime(24000),
                MarcarOpcion.conBoton(BOTON_4_EN_GRABACION),
                WaitFor.aTime(25000),
                MarcarOpcion.conBoton(BOTON_4_EN_GRABACION),
                WaitFor.aTime(24000),
                MarcarOpcion.conBoton(BOTON_2_EN_GRABACION),
                WaitFor.aTime(12000),
                ColgarSiSigueActiva.laLlamada()
        );
    }

    public static Performable validar(String numero) {
        return instrumented(
                IvrEmpresasAsteriscoOp4Op4Op2.class,
                numero
        );
    }
}