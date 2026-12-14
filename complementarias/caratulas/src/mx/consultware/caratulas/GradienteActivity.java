package mx.consultware.caratulas;

public class GradienteActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new GradienteView(this);
    }
}
