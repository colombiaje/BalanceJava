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
 * Fase 3 (6-dic, Jorge): traslado y pago del mismo período van en UN documento (el traslado
 * espera al pago, decisión a); al guardar, el 📝 queda ✅ REGISTRADO con el número del documento
 * (sincronizar); si ya está en el borrador sin guardar, no se arma otra vez.
 */
public class A45_RegistroVencimientos {

    static final String PREFS_BORRADOR = "vencimientos_borrador";

    // ─────────────────────────────────────────────
    //  ⭐ (6-dic, fase 3) Borrador en curso y cierre del 📝 al guardar
    // ─────────────────────────────────────────────

    /**
     * Revisa el borrador armado (preferencias): si F1 ya lo guardó (sus líneas están en
     * "transacciones" con la misma descripción) los pasos quedan REGISTRADO con el número del
     * documento; si se descartó (ya no está en la caché de Nuevo) se olvida y el 📝 sigue
     * pendiente. Se llama al abrir la lista, el indicador de F1, el vencimiento y al registrar.
     * @return true si el borrador sigue sin guardar en F1 › Nuevo.
     */
    static boolean sincronizar(Context ctx) {
        android.content.SharedPreferences p = ctx.getApplicationContext()
                .getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE);
        String desc = p.getString("desc", null);
        // ⭐ (10-dic, Jorge) 📎 registros libres: detectar los que el usuario ya hizo por su cuenta
        try {
            A42_Vencimientos.detectarLibres(ctx, A42_Vencimientos.abrir(ctx));
        } catch (Exception ignorada) { /* nunca debe impedir el resto de la sincronización */ }
        if (desc == null) return false;
        SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
        String doc = null;
        try (android.database.Cursor c = db.rawQuery("SELECT c1_Documento FROM transacciones"
                + " WHERE c6_Descripcion = ? ORDER BY rowid DESC LIMIT 1", new String[]{desc})) {
            if (c.moveToFirst()) doc = c.getString(0);
        }
        if (doc != null) {
            long vid = p.getLong("vid", -1);
            int fecha = p.getInt("fecha", 0);
            for (String paso : p.getString("pasos", "").split(",")) {
                if (paso.isEmpty()) continue;
                db.execSQL("UPDATE " + A1_1_AyudanteBD.TABLE_VENCIMIENTOS_PASOS + " SET estado = 'REGISTRADO',"
                        + " documento = ? WHERE vencimiento_id = ? AND paso = ? AND fecha_vencimiento = ?",
                        new Object[]{doc, vid, paso, fecha});
            }
            // ⭐ (6-dic, Jorge) registrado el pago: el vencimiento pasa al siguiente período
            if (("," + p.getString("pasos", "") + ",").contains(",PAGO,")) {
                int sig = A42_Vencimientos.avanzarTrasRegistro(db, vid, fecha);
                if (sig > 0) {
                    Toast.makeText(ctx, "✅ Pago registrado (documento " + doc + "). Próximo vencimiento ≈ "
                            + A42_Vencimientos.fecha(sig) + ": confírmalo con la factura.", Toast.LENGTH_LONG).show();
                }
            }
            p.edit().clear().apply();
            return false;
        }
        boolean enCache;
        try (android.database.Cursor c = db.rawQuery("SELECT COUNT(*) FROM cache_registros"
                + " WHERE area_id = ? AND c6_Descripcion = ?",
                new String[]{String.valueOf(A1_1_AyudanteBD.AREA_CREATE), desc})) {
            enCache = c.moveToFirst() && c.getInt(0) > 0;
        }
        if (!enCache) p.edit().clear().apply(); // descartado: el 📝 sigue pendiente
        return enCache;
    }

    /** true si ese paso está en el borrador sin guardar de F1 › Nuevo. */
    static boolean enBorrador(Context ctx, long vid, String paso, int fecha) {
        android.content.SharedPreferences p = ctx.getApplicationContext()
                .getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE);
        return p.getString("desc", null) != null && p.getLong("vid", -1) == vid && p.getInt("fecha", 0) == fecha
                && ("," + p.getString("pasos", "") + ",").contains("," + paso + ",");
    }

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
        // ⭐ (fase 3) no repetir: ya en el borrador sin guardar
        if (sincronizar(ctx) && enBorrador(ctx, vid, paso, fechaVenc)) {
            new AlertDialog.Builder(ctx).setTitle("Ya está en el borrador")
                    .setMessage("Este registro ya está armado en F1 › Nuevo, sin guardar. Revísalo y toca Guardar.")
                    .setPositiveButton("Ir a F1 › Nuevo", (d, w) -> irAF1Nuevo(ctx))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
        String estT = A42_Vencimientos.estadoPaso(db, vid, "TRASLADO", fechaVenc);
        String estP = A42_Vencimientos.estadoPaso(db, vid, "PAGO", fechaVenc);
        // ⭐ (6-dic, decisión a de Jorge) el traslado espera y se registra con el pago, en un documento
        if ("TRASLADO".equals(paso) && estP == null) {
            new AlertDialog.Builder(ctx).setTitle("Se registra junto con el pago")
                    .setMessage("El traslado de " + v.nombre + " se registra en el mismo documento del pago. "
                            + "Cuando pagues, marca ✔ Ya pagué y toca el 📝.")
                    .setPositiveButton("Entendido", null).show();
            return;
        }
        boolean conTraslado = "PENDIENTE".equals(estT);
        boolean conPago = "PENDIENTE".equals(estP);
        if (!conTraslado && !conPago) {
            Toast.makeText(ctx, "No hay nada pendiente de registrar.", Toast.LENGTH_SHORT).show();
            return;
        }
        // Cuentas necesarias
        String falta = null;
        if (v.pagoId == null) falta = "🏦 Se paga desde";
        else if (conTraslado && v.bolsilloId == null) falta = "👛 Bolsillo";
        else if (conPago && v.cuentaId == null) falta = "Cuenta";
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
        pedirValores(ctx, v, conTraslado, conPago, fechaVenc);
    }

    private static void pedirValores(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                     int fechaVenc) {
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (20 * d), (int) (8 * d), (int) (20 * d), 0);
        boolean dos = conPago && v.cuenta2Id != null;
        EditText eT = campoValor(ctx), e1 = campoValor(ctx), e2 = campoValor(ctx);
        if (conTraslado) {
            caja.addView(etiqueta(ctx, "Valor trasladado de " + v.bolsillo + " a " + v.pago + ":", 0));
            caja.addView(eT);
        }
        if (conPago) {
            caja.addView(etiqueta(ctx, "Valor pagado de " + v.cuenta + ":", conTraslado ? (int) (8 * d) : 0));
            caja.addView(e1);
        }
        if (dos) {
            caja.addView(etiqueta(ctx, "Valor pagado de " + v.cuenta2 + ":", (int) (8 * d)));
            caja.addView(e2);
        }
        String titulo = conTraslado && conPago ? "📝 Traslado y pago · " : conTraslado ? "📝 Traslado · " : "📝 Pago · ";
        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle(titulo + v.nombre)
                .setView(caja)
                .setPositiveButton("Armar en F1", null)
                .setNegativeButton("Cancelar", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            long vt = conTraslado ? valor(eT) : 0, v1 = conPago ? valor(e1) : 0, v2 = dos ? valor(e2) : 0;
            if ((conTraslado && vt <= 0) || (conPago && v1 <= 0) || v2 < 0) {
                Toast.makeText(ctx, "Escribe valores mayores que cero.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (vt > Integer.MAX_VALUE || v1 + v2 > Integer.MAX_VALUE) {
                Toast.makeText(ctx, "Valor demasiado grande.", Toast.LENGTH_SHORT).show();
                return;
            }
            dlg.dismiss();
            if (armarBorrador(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2)) irAF1Nuevo(ctx);
        }));
        dlg.show();
        (conTraslado ? eT : e1).requestFocus();
    }

    private static TextView etiqueta(Context ctx, String t, int arriba) {
        TextView tv = new TextView(ctx);
        tv.setText(t);
        tv.setPadding(0, arriba, 0, 0);
        return tv;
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

    /** Escribe las líneas en la caché de F1 › Nuevo (traslado y pago en un solo documento). */
    private static boolean armarBorrador(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                         int fechaVenc, long vt, long v1, long v2) {
        int hoy = A42_Vencimientos.hoy();
        ArrayList<A3_2_TipoTransaccionesGetsYSets> items = new ArrayList<>();
        SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
        String documento = A1_1_AyudanteBD.siguienteNumeroDocumento(db);
        String ahora = new java.text.SimpleDateFormat("yyyy.MM.dd HH:mm:ss", java.util.Locale.ROOT)
                .format(new java.util.Date());
        Map<Long, Object[]> cuentas = new HashMap<>();
        for (Object[] c : A1_1_AyudanteBD.cuentasParaAjuste(db)) cuentas.put((Long) c[0], c);
        // La descripción identifica el borrador para cerrar el 📝 al guardar: no cambiarla en F1.
        String desc = (conTraslado && conPago ? "Traslado y pago " : conTraslado ? "Traslado del bolsillo para "
                : "Pago ") + v.nombre + " (venció " + A42_Vencimientos.fecha(fechaVenc) + ")"; // (6-dic, Jorge) en pasado
        int n = 0;
        if (conTraslado) {
            items.add(item(documento, ++n, v.pagoId, vt, desc, ahora, hoy, cuentas));
            items.add(item(documento, ++n, v.bolsilloId, -vt, desc, ahora, hoy, cuentas));
        }
        if (conPago) {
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
        // qué pasos quedaron en el borrador (para cerrarlos al guardar)
        String pasos = (conTraslado ? "TRASLADO" : "") + (conTraslado && conPago ? "," : "") + (conPago ? "PAGO" : "");
        ctx.getApplicationContext().getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE).edit()
                .putLong("vid", v.id).putString("pasos", pasos).putInt("fecha", fechaVenc)
                .putString("desc", desc).apply();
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

    static B_FRAGMENTS.F1_CrudDocumento f1Visible(Context ctx) {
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
