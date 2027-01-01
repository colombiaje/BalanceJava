package A1BASES;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * ⭐ (1-ene-2027, Jorge) Volver a Informes después de editar un documento.
 * En Informes (F3_1) se consulta una cuenta (F3_2) y se toca un documento: se edita en F1. Al
 * GUARDAR o al SALIR de la edición se vuelve solo a Informes con la consulta de esa cuenta, y
 * mientras tanto hay un botón flotante "◀ Volver a Informes" en F1 por si se sale de otra forma.
 */
public final class A52_VolverInformes {

    private A52_VolverInformes() { }

    private static final String TAG_BOTON = "boton_volver_informes";
    /** Cuenta que se consultaba en Informes (null = no se vino de Informes). */
    private static String cuenta = null;
    /** Consulta que F3_1 debe reabrir al volver. */
    public static String pendienteConsulta = null;

    public static void marcar(String c) {
        cuenta = (c == null || c.trim().isEmpty()) ? null : c;
    }

    public static boolean activo() {
        return cuenta != null;
    }

    public static void olvidar() {
        cuenta = null;
    }

    /** Vuelve a Informes si se vino de allí. true si volvió. */
    public static boolean volver(Activity act) {
        if (act == null || cuenta == null) return false;
        String c = cuenta;
        cuenta = null;
        ocultar(act);
        try {
            pendienteConsulta = c;
            androidx.navigation.Navigation.findNavController(act, com.jj.appbalancev31.R.id.contenedor_fragments_f0_Xf)
                    .navigate(com.jj.appbalancev31.R.id.navf3);
            return true;
        } catch (Exception e) {
            pendienteConsulta = null;
            return false;
        }
    }

    public static void ocultar(Activity act) {
        if (act == null) return;
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        View viejo = content.findViewWithTag(TAG_BOTON);
        if (viejo != null) content.removeView(viejo);
    }

    /** Botón flotante abajo a la derecha, solo mientras se vino de Informes. */
    public static void actualizarBoton(Activity act) {
        ocultar(act);
        if (act == null || cuenta == null) return;
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        float d = act.getResources().getDisplayMetrics().density;
        TextView b = new TextView(act);
        b.setTag(TAG_BOTON);
        b.setText("◀ Volver a Informes\n" + cuenta);
        b.setMaxWidth((int) (act.getResources().getDisplayMetrics().widthPixels * 0.40));
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.BLACK);
        b.setBackgroundResource(com.jj.appbalancev31.R.drawable.bg_opcion_accion);
        b.setElevation(8 * d);
        b.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        p.setMargins(0, 0, (int) (6 * d), (int) (70 * d));
        b.setLayoutParams(p);
        b.setOnClickListener(v -> volver(act));
        content.addView(b);
    }
}
