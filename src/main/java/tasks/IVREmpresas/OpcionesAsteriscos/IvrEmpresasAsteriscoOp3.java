package tasks.IVREmpresas.OpcionesAsteriscos;


import interactions.comunes.MarcarOpcion;
import interactions.comunes.Colgar;
import tasks.IVREmpresas.IrAlMenuPrincipalEmpresas;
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

public class IvrEmpresasAsteriscoOp3 implements Task {

    private final String numero;

    public IvrEmpresasAsteriscoOp3(String numero) {
        this.numero = numero;
    }

    @Override
    public <T extends Actor> void performAs(T actor) {

        actor.attemptsTo(
                IrAlMenuPrincipalEmpresas.con(numero),
                WaitFor.aTime(2000),
                MarcarOpcion.conBoton(BOTON_ASTERISCO_EN_GRABACION),
                WaitFor.aTime(25000),
                MarcarOpcion.conBoton(BOTON_3_EN_GRABACION),
                WaitFor.aTime(19000),
                Colgar.laLlamada()
        );
    }

    public static Performable validar(String numero) {
        return instrumented(
                IvrEmpresasAsteriscoOp3.class,
                numero
        );
    }
}