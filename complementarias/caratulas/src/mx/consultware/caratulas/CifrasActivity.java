package mx.consultware.caratulas;

public class CifrasActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new CifrasView(this);
    }
}
