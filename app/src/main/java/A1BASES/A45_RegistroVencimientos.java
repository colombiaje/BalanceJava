package A1BASES;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * ⭐ NUEVO (6-dic, Jorge, proyecto vencimientos → registro contable, fase 2)
 * Al tocar un 📝 pendiente se piden los valores y se arma el documento como BORRADOR en
 * F1 › Nuevo (decisión A-a de Jorge: siempre documento nuevo), por el mismo camino probado de
 * los ajustes de renta (A17.generarBorrador): caché del área Nuevo + abrir F1, que lo restaura.
 * Jorge revisa y toca Guardar (validaciones, respaldo y avisos de conciliación). El número del
 * documento lo vuelve a tomar F1 al guardar.
 *
 * Signos (Jorge, 6-dic): "+" débito, "−" crédito.
 *  - Traslado: cuenta de pago +, bolsillo −.
 *  - Pago:     cuenta del vencimiento + (valor 1), segunda cuenta + (valor 2), cuenta de pago − (suma).
 *
 * El pendiente sigue 📝 hasta la fase 3 (cerrarlo al guardar); se recuerda cuál quedó en el
 * borrador en las preferencias "vencimientos_borrador".
 */
public class A45_RegistroVencimientos {

    static final String PREFS_BORRADOR = "vencimientos_borrador";

    /** Punto de entrada: vid, paso (TRASLADO | PAGO) y período (fecha del vencimiento). */
    static void registrar(Context ctx, long vid, String paso, int fechaVenc) {
        A42_Vencimientos.V v = null;
        for (A42_Vencimientos.V x : A42_Vencimientos.leer(A42_Vencimientos.abrir(ctx))) {
            if (x.id == vid) v = x;
        }
        if (v == null) {
            Toast.makeText(ctx, "No encontré el vencimiento.", Toast.LENGTH_LONG).show();
            return;
        }
        boolean traslado = "TRASLADO".equals(paso);
        // Cuentas necesarias
        String falta = null;
        if (v.pagoId == null) falta = "🏦 Se paga desde";
        else if (traslado && v.bolsilloId == null) falta = "👛 Bolsillo";
        else if (!traslado && v.cuentaId == null) falta = "Cuenta";
        if (falta != null) {
            new AlertDialog.Builder(ctx).setTitle("Falta una cuenta")
                    .setMessage("Para registrar, asigna \"" + falta + "\" en el vencimiento " + v.nombre + ".")
                    .setPositiveButton("Entendido", null).show();
            return;
        }
        // F1 › Nuevo ocupado: no se pisa
        B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
        boolean nuevoEnPantalla = f1 != null && f1.currentRadioButtonId == com.jj.appbalancev31.R.id.create_XRb
                && f1.hayDatosEnAreaActual(); // datos en pantalla que aún no están en la caché
        if (nuevoEnPantalla || A5_CacheManager.tieneTrabajoPendienteReal(ctx, A1_1_AyudanteBD.AREA_CREATE)) {
            new AlertDialog.Builder(ctx).setTitle("F1 › Nuevo está ocupado")
                    .setMessage("F1 › Nuevo tiene un documento sin terminar. Guárdalo o descártalo y vuelve a "
                            + "tocar el 📝: no lo voy a reemplazar.")
                    .setPositiveButton("Ir a F1 › Nuevo", (d, w) -> irAF1Nuevo(ctx))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        pedirValores(ctx, v, traslado, fechaVenc);
    }

    private static void pedirValores(Context ctx, A42_Vencimientos.V v, boolean traslado, int fechaVenc) {
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (20 * d), (int) (8 * d), (int) (20 * d), 0);
        boolean dos = !traslado && v.cuenta2Id != null;
        TextView t1 = new TextView(ctx);
        t1.setText(traslado ? "Valor trasladado de " + v.bolsillo + " a " + v.pago + ":"
                : "Valor de " + v.cuenta + ":");
        caja.addView(t1);
        EditText e1 = campoValor(ctx);
        caja.addView(e1);
        EditText e2 = campoValor(ctx);
        if (dos) {
            TextView t2 = new TextView(ctx);
            t2.setText("Valor de " + v.cuenta2 + ":");
            t2.setPadding(0, (int) (8 * d), 0, 0);
            caja.addView(t2);
            caja.addView(e2);
        }
        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle((traslado ? "📝 Traslado · " : "📝 Pago · ") + v.nombre)
                .setView(caja)
                .setPositiveButton("Armar en F1", null)
                .setNegativeButton("Cancelar", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            long v1 = valor(e1), v2 = dos ? valor(e2) : 0;
            if (v1 <= 0 || (dos && v2 < 0)) {
                Toast.makeText(ctx, "Escribe un valor mayor que cero.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (v1 + v2 > Integer.MAX_VALUE) {
                Toast.makeText(ctx, "Valor demasiado grande.", Toast.LENGTH_SHORT).show();
                return;
            }
            dlg.dismiss();
            if (armarBorrador(ctx, v, traslado, fechaVenc, v1, v2)) irAF1Nuevo(ctx);
        }));
        dlg.show();
        e1.requestFocus();
    }

    private static EditText campoValor(Context ctx) {
        EditText e = new EditText(ctx);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setHint("0");
        return e;
    }

    private static long valor(EditText e) {
        try {
            return Long.parseLong(e.getText().toString().trim());
        } catch (Exception ex) {
            return -1;
        }
    }

    /** Escribe las líneas en la caché de F1 › Nuevo. */
    private static boolean armarBorrador(Context ctx, A42_Vencimientos.V v, boolean traslado, int fechaVenc,
                                         long v1, long v2) {
        int hoy = A42_Vencimientos.hoy();
        ArrayList<A3_2_TipoTransaccionesGetsYSets> items = new ArrayList<>();
        SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
        String documento = A1_1_AyudanteBD.siguienteNumeroDocumento(db);
        String ahora = new java.text.SimpleDateFormat("yyyy.MM.dd HH:mm:ss", java.util.Locale.ROOT)
                .format(new java.util.Date());
        Map<Long, Object[]> cuentas = new HashMap<>();
        for (Object[] c : A1_1_AyudanteBD.cuentasParaAjuste(db)) cuentas.put((Long) c[0], c);
        String venceTx = " (vence " + A42_Vencimientos.fecha(fechaVenc) + ")";
        if (traslado) {
            String desc = "Traslado del bolsillo para " + v.nombre + venceTx;
            items.add(item(documento, 1, v.pagoId, v1, desc, ahora, hoy, cuentas));
            items.add(item(documento, 2, v.bolsilloId, -v1, desc, ahora, hoy, cuentas));
        } else {
            String desc = "Pago " + v.nombre + venceTx;
            int n = 0;
            items.add(item(documento, ++n, v.cuentaId, v1, desc, ahora, hoy, cuentas));
            if (v.cuenta2Id != null && v2 > 0) items.add(item(documento, ++n, v.cuenta2Id, v2, desc, ahora, hoy, cuentas));
            items.add(item(documento, ++n, v.pagoId, -(v1 + v2), desc, ahora, hoy, cuentas));
        }
        A5_CacheManager.Encabezado enc = A5_CacheManager.restaurarEncabezado(ctx, A1_1_AyudanteBD.AREA_CREATE);
        if (enc == null) enc = new A5_CacheManager.Encabezado();
        enc.campo_0_otraFechaChb = "true";
        enc.campo_1_otraFechaTv = String.valueOf(hoy);
        if (!A5_CacheManager.guardarRegistros(ctx, A1_1_AyudanteBD.AREA_CREATE, items)
                || !A5_CacheManager.guardarEncabezado(ctx, A1_1_AyudanteBD.AREA_CREATE, enc)) {
            Toast.makeText(ctx, "No se pudo armar el borrador en F1.", Toast.LENGTH_LONG).show();
            return false;
        }
        // para la fase 3: qué pendiente quedó en el borrador
        ctx.getApplicationContext().getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE).edit()
                .putLong("vid", v.id).putString("paso", traslado ? "TRASLADO" : "PAGO")
                .putInt("fecha", fechaVenc).apply();
        Toast.makeText(ctx, "📝 Borrador armado en F1 › Nuevo: revísalo y toca Guardar.", Toast.LENGTH_LONG).show();
        return true;
    }

    private static A3_2_TipoTransaccionesGetsYSets item(String documento, int n, Long cuentaId, long valor,
                                                        String descripcion, String ahora, int fecha,
                                                        Map<Long, Object[]> cuentas) {
        Object[] c = cuentaId == null ? null : cuentas.get(cuentaId);
        String nombre = c == null ? "" : (String) c[1];
        A3_2_TipoTransaccionesGetsYSets t = new A3_2_TipoTransaccionesGetsYSets(documento, String.valueOf(n), nombre,
                valor < 0 ? "-" : "+", (int) valor, descripcion, ahora, fecha, "No Aplica", "", "", "na", "na");
        t.tipoTset_14CuentaIdMetodoEnA5(cuentaId);
        t.tipoTset_16TipoCuentaIdMetodoEnA5(c == null ? null : (Long) c[4]);
        t.tipoTset_17TipoCuentaNombreMetodoEnA5(c == null ? null : (String) c[5]);
        t.tipoTset_18ConInventarioMetodoEnA5(false);
        return t;
    }

    /**
     * Lleva al borrador. Si F1 está a la vista (se llegó desde su indicador ⏰), NO se navega:
     * al salir, F1.onPause borraría la caché de Nuevo (vacío en pantalla) y el borrador se
     * perdería; se usa su camino probado del visor (irAAreaYRestaurarDesdeVisor), que respalda
     * el área actual si tiene datos y muestra Nuevo restaurado desde la caché.
     * Si F1 no está a la vista, se va como A17.irAF1Nuevo.
     */
    static void irAF1Nuevo(Context ctx) {
        B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
        if (f1 != null) {
            f1.irAAreaYRestaurarDesdeVisor(A1_1_AyudanteBD.AREA_CREATE);
            return;
        }
        ctx.getSharedPreferences("MyAppPreferences", Context.MODE_PRIVATE).edit()
                .putInt("lastSelectedRadioButtonId", com.jj.appbalancev31.R.id.create_XRb)
                .putInt("areaGuardadaCanalA", com.jj.appbalancev31.R.id.create_XRb)
                .apply();
        if (ctx instanceof C_ACTIVITYS.C2_ActivityMenu) {
            ((C_ACTIVITYS.C2_ActivityMenu) ctx).cambiarElFragmentPredeterminado();
        } else {
            Toast.makeText(ctx, "Abre F1 desde el menú: quedará en Nuevo con el borrador.", Toast.LENGTH_LONG).show();
        }
    }

    private static B_FRAGMENTS.F1_CrudDocumento f1Visible(Context ctx) {
        if (!(ctx instanceof androidx.fragment.app.FragmentActivity)) return null;
        androidx.fragment.app.Fragment host = ((androidx.fragment.app.FragmentActivity) ctx).getSupportFragmentManager()
                .findFragmentById(com.jj.appbalancev31.R.id.contenedor_fragments_f0_Xf);
        if (host == null) return null;
        for (androidx.fragment.app.Fragment f : host.getChildFragmentManager().getFragments()) {
            if (f instanceof B_FRAGMENTS.F1_CrudDocumento && f.isResumed()) return (B_FRAGMENTS.F1_CrudDocumento) f;
        }
        return null;
    }
}
