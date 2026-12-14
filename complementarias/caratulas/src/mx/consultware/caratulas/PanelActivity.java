package mx.consultware.caratulas;

public class PanelActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new PanelView(this);
    }
}
