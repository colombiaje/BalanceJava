package A1BASES;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * ⭐ NUEVO (8-dic, Jorge) Indicador ⚖ de conciliación, siempre visible en F1 e Informes (F3_1)
 * porque se usa con mucha frecuencia. Va en la barra de indicadores de A42 (debajo del ⏰) y abre
 * la conciliación (A41.mostrar; A41 navega sola a F1 al tocar una línea).
 * Muestra lo que pide atención: ⏳ en curso, ⚠ modificadas después de conciliar, sin conciliar.
 * Se oculta con el menú lateral, igual que el ⏰.
 */
public final class A46_IndicadorConciliacion {

    private static final String TAG = "A46_indicador_conciliacion";

    private A46_IndicadorConciliacion() { }

    public static void actualizar(Activity act) {
        if (act == null || act.findViewById(android.R.id.content) == null) return;
        A42_Vencimientos.quitarDeBarra(act, TAG);
        int[] r;
        try {
            r = A41_Conciliacion.resumenParaIndicador(act);
        } catch (Exception e) {
            return;
        }
        StringBuilder tx = new StringBuilder("⚖ Conciliar");
        if (r[1] > 0) tx.append("\n    ⏳ ").append(r[1]).append(" en curso");
        if (r[2] > 0) tx.append("\n    ⚠ ").append(r[2]).append(" modificada(s)");
        if (r[3] > 0) tx.append("\n    ").append(r[3]).append(" sin conciliar");
        float d = act.getResources().getDisplayMetrics().density;
        TextView b = new TextView(act);
        b.setTag(TAG);
        // ⭐ (8-dic, Jorge) solo el ícono con su color; el detalle, al mantenerlo presionado
        b.setText("⚖");
        b.setContentDescription(tx);
        b.setOnLongClickListener(x -> {
            android.widget.Toast.makeText(act, tx, android.widget.Toast.LENGTH_LONG).show();
            return true;
        });
        b.setTextSize(24);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.BLACK);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(12 * d);
        boolean alerta = r[2] > 0;
        g.setColor(Color.parseColor(alerta ? "#FFE082" : "#D1C4E9"));
        g.setStroke((int) (2 * d), Color.parseColor(alerta ? "#F9A825" : "#4527A0"));
        b.setBackground(g);
        b.setElevation(8 * d);
        b.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins((int) (6 * d), 0, (int) (6 * d), 0);
        b.setLayoutParams(p);
        b.setOnClickListener(x -> A41_Conciliacion.mostrar(act, null));
        A42_Vencimientos.barra(act).addView(b); // debajo del ⏰
    }

    /** onPause de F1 / Informes: solo se ve sobre esas pantallas. */
    public static void ocultar(Activity act) {
        if (act == null) return;
        A42_Vencimientos.quitarDeBarra(act, TAG);
    }
}
