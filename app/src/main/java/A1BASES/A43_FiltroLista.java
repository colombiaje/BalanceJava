package A1BASES;

import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Normalizer;
import java.util.Locale;

/**
 * ⭐ NUEVO (4-dic, Jorge) Filtro en la parte superior de las listas de Conciliación y
 * Vencimientos: para no recorrer toda la lista buscando una cuenta o un vencimiento.
 *
 * Uso: cada fila filtrable se marca con {@link #fila(View, String)} (texto en que se busca) y
 * cada encabezado de grupo con {@link #encabezado(View)}; luego {@link #crear} devuelve el campo
 * de texto ya conectado. Busca sin distinguir mayúsculas ni tildes, por todas las palabras
 * escritas (en cualquier orden). Un encabezado se oculta si no queda visible ninguna fila suya.
 */
public final class A43_FiltroLista {

    private A43_FiltroLista() { }

    private static final class Encabezado { }

    private static final Object ENCABEZADO = new Encabezado();

    /** Marca una fila filtrable con el texto en que se busca. */
    public static void fila(View v, String texto) {
        v.setTag(normalizar(texto));
    }

    /** Marca un encabezado de grupo (se oculta si su grupo queda vacío). */
    public static void encabezado(View v) {
        v.setTag(ENCABEZADO);
    }

    static String normalizar(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT);
    }

    /**
     * Campo de filtro para las filas de {@code caja}. Agregarlo a la caja ANTES de las filas;
     * el aviso "sin coincidencias" se agrega al final de la caja.
     */
    public static EditText crear(Context ctx, LinearLayout caja, String pista) {
        float d = ctx.getResources().getDisplayMetrics().density;
        EditText et = new EditText(ctx);
        et.setHint("🔎 " + pista);
        et.setSingleLine(true);
        et.setTextSize(16);
        et.setPadding((int) (8 * d), (int) (8 * d), (int) (8 * d), (int) (8 * d));
        TextView sinNada = new TextView(ctx);
        sinNada.setText("Sin coincidencias.");
        sinNada.setTextColor(Color.parseColor("#C62828"));
        sinNada.setPadding(0, (int) (8 * d), 0, (int) (8 * d));
        sinNada.setVisibility(View.GONE);
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (sinNada.getParent() == null) caja.addView(sinNada);
                aplicar(caja, normalizar(s.toString()).trim(), sinNada);
            }
        });
        return et;
    }

    private static void aplicar(LinearLayout caja, String q, TextView sinNada) {
        String[] palabras = q.isEmpty() ? new String[0] : q.split("\\s+");
        View encabezadoActual = null;
        boolean grupoConFilas = false;
        int visibles = 0, filas = 0;
        for (int i = 0; i < caja.getChildCount(); i++) {
            View v = caja.getChildAt(i);
            Object tag = v.getTag();
            if (tag == ENCABEZADO) {
                if (encabezadoActual != null) encabezadoActual.setVisibility(grupoConFilas ? View.VISIBLE : View.GONE);
                encabezadoActual = v;
                grupoConFilas = false;
            } else if (tag instanceof String) {
                filas++;
                boolean ok = true;
                for (String p : palabras) {
                    if (!((String) tag).contains(p)) { ok = false; break; }
                }
                v.setVisibility(ok ? View.VISIBLE : View.GONE);
                if (ok) { grupoConFilas = true; visibles++; }
            }
        }
        if (encabezadoActual != null) encabezadoActual.setVisibility(grupoConFilas ? View.VISIBLE : View.GONE);
        sinNada.setVisibility(filas > 0 && visibles == 0 ? View.VISIBLE : View.GONE);
    }
}
