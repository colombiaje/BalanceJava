package A1BASES;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import B_FRAGMENTS.F6_Calculadora;

/**
 * ⭐ (11-dic, Jorge) Calculadora a la mano en los diálogos de inventario: un título con un botón
 * 🧮 a la derecha que abre la calculadora libre (F6) encima del diálogo, sin cerrarlo.
 * Uso: builder.setCustomTitle(A49_Calculadora.titulo(ctx, "📊 Informe de inventario")).
 */
public final class A49_Calculadora {

    private A49_Calculadora() {}

    public static void abrir(Context ctx) {
        Context c = ctx;
        while (c instanceof ContextWrapper && !(c instanceof FragmentActivity)) {
            c = ((ContextWrapper) c).getBaseContext();
        }
        if (!(c instanceof FragmentActivity)) return;
        FragmentActivity act = (FragmentActivity) c;
        if (act.isFinishing() || act.getSupportFragmentManager().isStateSaved()) return;
        F6_Calculadora.newInstanceLibre().show(act.getSupportFragmentManager(), "calculadora_inventario");
    }

    /** Título de diálogo con el botón 🧮 a la derecha. */
    public static LinearLayout titulo(Context ctx, String texto) {
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout fila = new LinearLayout(ctx);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding((int) (24 * d), (int) (18 * d), (int) (12 * d), (int) (4 * d));

        TextView t = new TextView(ctx);
        t.setText(texto);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setTextColor(Color.parseColor("#212121"));
        t.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        fila.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button b = new Button(ctx);
        b.setText("🧮");
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));
        b.setContentDescription("Calculadora");
        A31_EstiloBoton.accion(b);
        b.setOnClickListener(v -> abrir(ctx));
        fila.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return fila;
    }
}
