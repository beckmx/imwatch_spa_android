package mx.consultware.caratulas;

public class FranjasActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new FranjasView(this);
    }
}
