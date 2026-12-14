package mx.consultware.caratulas;

public class AnilloActivity extends CaraActivity {
    @Override
    protected CaraView crearCara() {
        return new AnilloView(this);
    }
}
