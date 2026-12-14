package mx.consultware.caratulas;

public class TourbillonActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new TourbillonView(this);
    }
}
