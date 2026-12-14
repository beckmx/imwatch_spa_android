package mx.consultware.caratulas;

public class BuceoActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new BuceoView(this);
    }
}
