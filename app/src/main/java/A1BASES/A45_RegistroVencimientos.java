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
import java.util.List;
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
 *
 * ⭐ (10-dic, Jorge, pendiente 11) Destino a elegir: documento abierto en Edición, documento
 * nuevo, un documento de hoy u otra fecha. En un documento existente las líneas van al final, con
 * la fecha del documento (para el cuadre del día con las cuentas de conciliación), y se guarda en
 * Edición. Lo que estuviera en Edición pasa a Espera ⇄ (o se cierra, a elección); al guardar se
 * ofrece traerlo de vuelta.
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
                    A1BASES.A47_Aviso.makeText(ctx, "✅ Pago registrado (documento " + doc + "). Próximo vencimiento ≈ "
                            + A42_Vencimientos.fecha(sig) + ": confírmalo con la factura.", Toast.LENGTH_LONG).show();
                }
            }
            boolean fueEdicion = p.getInt("area", A1_1_AyudanteBD.AREA_CREATE) == A1_1_AyudanteBD.AREA_UPDATE;
            String esperaAntes = p.getString("espera", "");
            p.edit().clear().apply();
            if (fueEdicion) ofrecerTraerDeEspera(ctx, esperaAntes);
            return false;
        }
        boolean enCache;
        boolean enEdicion = p.getInt("area", A1_1_AyudanteBD.AREA_CREATE) == A1_1_AyudanteBD.AREA_UPDATE;
        String areas = enEdicion ? A1_1_AyudanteBD.AREA_UPDATE + ", " + A1_1_AyudanteBD.AREA_UPDATE_ESPERA
                : String.valueOf(A1_1_AyudanteBD.AREA_CREATE);
        try (android.database.Cursor c = db.rawQuery("SELECT COUNT(*) FROM cache_registros"
                + " WHERE area_id IN (" + areas + ") AND c6_Descripcion = ?", new String[]{desc})) {
            enCache = c.moveToFirst() && c.getInt(0) > 0;
        }
        if (!enCache && enEdicion) { // ⭐ (10-dic) aún solo en la pantalla de Edición
            B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
            enCache = f1 != null && f1.tieneLineaConDescripcion(desc);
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
            A1BASES.A47_Aviso.makeText(ctx, "No encontré el vencimiento.", Toast.LENGTH_LONG).show();
            return;
        }
        // ⭐ (fase 3) no repetir: ya en el borrador sin guardar
        if (sincronizar(ctx) && enBorrador(ctx, vid, paso, fechaVenc)) {
            boolean enEd = ctx.getApplicationContext().getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE)
                    .getInt("area", A1_1_AyudanteBD.AREA_CREATE) == A1_1_AyudanteBD.AREA_UPDATE;
            AlertDialog.Builder b = new AlertDialog.Builder(ctx).setTitle("Ya está armado")
                    .setMessage("Este registro ya está en F1 › " + (enEd ? "Edición" : "Nuevo")
                            + ", sin guardar. Revísalo y toca Guardar.");
            if (enEd) b.setPositiveButton("Entendido", null);
            else b.setPositiveButton("Ir a F1 › Nuevo", (d, w) -> irAF1Nuevo(ctx)).setNegativeButton("Cancelar", null);
            b.show();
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
            A1BASES.A47_Aviso.makeText(ctx, "No hay nada pendiente de registrar.", Toast.LENGTH_SHORT).show();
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
        // ⭐ (20-dic, Jorge, BD v46) valor del vencimiento (factura o estimado) ya escrito; el
        // usuario lo confirma o lo corrige. Con segunda cuenta es el total: se reparte.
        Long sugerido = v.valorAPagar();
        if (sugerido != null) {
            String origen = v.valorFactura != null ? "de la factura" : "estimado";
            if (conPago) e1.setText(A54_Dinero.editable(sugerido));
            if (conTraslado) eT.setText(A54_Dinero.editable(sugerido));
            TextView nota = etiqueta(ctx, "💲 Valor " + origen + ": $ " + A54_Dinero.texto(sugerido) + ". Puedes corregirlo"
                    + (dos ? " (es el total: repártelo entre las dos cuentas)." : "."), (int) (6 * d));
            nota.setTextColor(android.graphics.Color.parseColor("#1F3FA6"));
            caja.addView(nota, 0);
        }
        if (dos) {
            caja.addView(etiqueta(ctx, "Valor pagado de " + v.cuenta2 + ":", (int) (8 * d)));
            caja.addView(e2);
        }
        String titulo = conTraslado && conPago ? "📝 Traslado y pago · " : conTraslado ? "📝 Traslado · " : "📝 Pago · ";
        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle(titulo + v.nombre)
                .setView(caja)
                .setPositiveButton("Continuar", null)
                .setNegativeButton("Cancelar", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            long vt = conTraslado ? valor(eT) : 0, v1 = conPago ? valor(e1) : 0, v2 = dos ? valor(e2) : 0;
            if ((conTraslado && vt <= 0) || (conPago && v1 <= 0) || v2 < 0) {
                A1BASES.A47_Aviso.makeText(ctx, "Escribe valores mayores que cero (ej. 350,4).", Toast.LENGTH_SHORT).show();
                return;
            }
            if (vt > Integer.MAX_VALUE || v1 + v2 > Integer.MAX_VALUE) {
                A1BASES.A47_Aviso.makeText(ctx, "Valor demasiado grande.", Toast.LENGTH_SHORT).show();
                return;
            }
            dlg.dismiss();
            elegirDestino(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2); // ⭐ (10-dic, pendiente 11)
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
        A54_Dinero.campoDinero(e, false); // ⭐ v48
        e.setHint("0");
        return e;
    }

    private static long valor(EditText e) {
        try {
            return A54_Dinero.largo(e.getText().toString());
        } catch (Exception ex) {
            return -1;
        }
    }

    /** Escribe las líneas en la caché de F1 › Nuevo (traslado y pago en un solo documento). */
    private static boolean armarBorrador(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                         int fechaVenc, long vt, long v1, long v2) {
        int hoy = A42_Vencimientos.hoy();
        SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
        String documento = A1_1_AyudanteBD.siguienteNumeroDocumento(db);
        String desc = descripcion(v, conTraslado, conPago, fechaVenc);
        ArrayList<A3_2_TipoTransaccionesGetsYSets> items = lineas(ctx, v, conTraslado, conPago, vt, v1, v2,
                documento, hoy, 0, desc);
        A5_CacheManager.Encabezado enc = A5_CacheManager.restaurarEncabezado(ctx, A1_1_AyudanteBD.AREA_CREATE);
        if (enc == null) enc = new A5_CacheManager.Encabezado();
        enc.campo_0_otraFechaChb = "true";
        enc.campo_1_otraFechaTv = String.valueOf(hoy);
        if (!A5_CacheManager.guardarRegistros(ctx, A1_1_AyudanteBD.AREA_CREATE, items)
                || !A5_CacheManager.guardarEncabezado(ctx, A1_1_AyudanteBD.AREA_CREATE, enc)) {
            A1BASES.A47_Aviso.makeText(ctx, "No se pudo armar el borrador en F1.", Toast.LENGTH_LONG).show();
            return false;
        }
        // qué pasos quedaron en el borrador (para cerrarlos al guardar)
        String pasos = (conTraslado ? "TRASLADO" : "") + (conTraslado && conPago ? "," : "") + (conPago ? "PAGO" : "");
        ctx.getApplicationContext().getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE).edit()
                .putLong("vid", v.id).putString("pasos", pasos).putInt("fecha", fechaVenc)
                .putString("desc", desc).putInt("area", A1_1_AyudanteBD.AREA_CREATE).apply();
        A1BASES.A47_Aviso.makeText(ctx, "📝 Borrador armado en F1 › Nuevo: revísalo y toca Guardar.", Toast.LENGTH_LONG).show();
        return true;
    }

    /** La descripción identifica el registro para cerrar el 📝 al guardar: no cambiarla en F1. */
    private static String descripcion(A42_Vencimientos.V v, boolean conTraslado, boolean conPago, int fechaVenc) {
        return (conTraslado && conPago ? "Traslado y pago " : conTraslado ? "Traslado del bolsillo para "
                : "Pago ") + v.nombre + " (venció " + A42_Vencimientos.fecha(fechaVenc) + ")"; // (6-dic, Jorge) en pasado
    }

    /** Líneas del traslado y del pago; numeradas desde n0 + 1, con la fecha indicada. */
    private static ArrayList<A3_2_TipoTransaccionesGetsYSets> lineas(Context ctx, A42_Vencimientos.V v,
            boolean conTraslado, boolean conPago, long vt, long v1, long v2, String documento, int fecha, int n0,
            String desc) {
        ArrayList<A3_2_TipoTransaccionesGetsYSets> items = new ArrayList<>();
        String ahora = new java.text.SimpleDateFormat("yyyy.MM.dd HH:mm:ss", java.util.Locale.ROOT)
                .format(new java.util.Date());
        Map<Long, Object[]> cuentas = new HashMap<>();
        for (Object[] c : A1_1_AyudanteBD.cuentasParaAjuste(A42_Vencimientos.abrir(ctx))) cuentas.put((Long) c[0], c);
        int n = n0;
        if (conTraslado) {
            items.add(item(documento, ++n, v.pagoId, vt, desc, ahora, fecha, cuentas));
            items.add(item(documento, ++n, v.bolsilloId, -vt, desc, ahora, fecha, cuentas));
        }
        if (conPago) {
            items.add(item(documento, ++n, v.cuentaId, v1, desc, ahora, fecha, cuentas));
            if (v.cuenta2Id != null && v2 > 0) items.add(item(documento, ++n, v.cuenta2Id, v2, desc, ahora, fecha, cuentas));
            items.add(item(documento, ++n, v.pagoId, -(v1 + v2), desc, ahora, fecha, cuentas));
        }
        return items;
    }

    // ─────────────────────────────────────────────
    //  ⭐ (10-dic, Jorge, pendiente 11) ¿Dónde se registra?
    // ─────────────────────────────────────────────

    private static void elegirDestino(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                      int fechaVenc, long vt, long v1, long v2) {
        B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
        String abierto = f1 == null ? "" : f1.documentoAbiertoEnEdicion();
        List<String> op = new ArrayList<>();
        List<Runnable> acc = new ArrayList<>();
        if (!abierto.isEmpty()) {
            op.add("➕ Al documento abierto en Edición (" + abierto + ")");
            acc.add(() -> agregarEnEdicion(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2, abierto));
        }
        op.add("📄 Documento nuevo");
        acc.add(() -> enNuevo(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2));
        op.add("📂 Un documento de hoy");
        acc.add(() -> elegirDocumento(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2, A42_Vencimientos.hoy()));
        op.add("🔎 Otra fecha…");
        acc.add(() -> {
            java.time.LocalDate h = java.time.LocalDate.now();
            android.app.DatePickerDialog dp = new android.app.DatePickerDialog(ctx, (vw, a, m, d) ->
                    elegirDocumento(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2, a * 10000 + (m + 1) * 100 + d),
                    h.getYear(), h.getMonthValue() - 1, h.getDayOfMonth());
            dp.show();
        });
        new AlertDialog.Builder(ctx).setTitle("¿Dónde lo registro?")
                .setItems(op.toArray(new String[0]), (d, w) -> acc.get(w).run())
                .setNegativeButton("Cancelar", null).show();
    }

    /** Documento nuevo: como antes (borrador en F1 › Nuevo), sin pisar un Nuevo ocupado. */
    private static void enNuevo(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                int fechaVenc, long vt, long v1, long v2) {
        B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
        boolean nuevoEnPantalla = f1 != null && f1.currentRadioButtonId == com.jj.appbalancev31.R.id.create_XRb
                && f1.hayDatosEnAreaActual(); // datos en pantalla que aún no están en la caché
        if (nuevoEnPantalla || A5_CacheManager.tieneTrabajoPendienteReal(ctx, A1_1_AyudanteBD.AREA_CREATE)) {
            new AlertDialog.Builder(ctx).setTitle("F1 › Nuevo está ocupado")
                    .setMessage("F1 › Nuevo tiene un documento sin terminar. Guárdalo o descártalo, o elige un "
                            + "documento existente: no lo voy a reemplazar.")
                    .setPositiveButton("Ir a F1 › Nuevo", (d, w) -> irAF1Nuevo(ctx))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        if (armarBorrador(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2)) irAF1Nuevo(ctx);
    }

    /** Documentos con esa fecha: {doc, líneas, una descripción}. */
    // ⭐ (15-dic) público: también lo usa la conciliación (A41, 📝 Agregar a existente).
    public static List<String[]> documentosDeFecha(Context ctx, int fecha) {
        List<String[]> l = new ArrayList<>();
        String f = A12_InventarioHelper.SQL_FECHA_LINEA;
        try (android.database.Cursor c = A42_Vencimientos.abrir(ctx).rawQuery("SELECT CAST(t.c1_Documento AS TEXT) AS doc,"
                + " COUNT(*), MAX(IFNULL(t.c6_Descripcion, '')) FROM transacciones t WHERE " + f + " = " + fecha
                + " AND CAST(t.c1_Documento AS INTEGER) <> 0 GROUP BY doc ORDER BY CAST(doc AS INTEGER) DESC", null)) {
            while (c.moveToNext()) l.add(new String[]{c.getString(0), String.valueOf(c.getInt(1)), c.getString(2)});
        }
        return l;
    }

    private static void elegirDocumento(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                        int fechaVenc, long vt, long v1, long v2, int fecha) {
        if (f1Visible(ctx) == null) {
            new AlertDialog.Builder(ctx).setTitle("Abre F1")
                    .setMessage("Para agregar a un documento existente, toca el 📝 desde F1 (indicador ⏰).")
                    .setPositiveButton("Entendido", null).show();
            return;
        }
        List<String[]> docs = documentosDeFecha(ctx, fecha);
        if (docs.isEmpty()) {
            new AlertDialog.Builder(ctx).setTitle("Sin documentos el " + A42_Vencimientos.fecha(fecha))
                    .setMessage("No hay documentos con esa fecha. Elige otra fecha o un documento nuevo.")
                    .setPositiveButton("Volver", (d, w) -> elegirDestino(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        String[] items = new String[docs.size()];
        for (int i = 0; i < docs.size(); i++) {
            items[i] = "Doc " + docs.get(i)[0] + " · " + docs.get(i)[1] + " línea(s)\n      " + docs.get(i)[2];
        }
        new AlertDialog.Builder(ctx).setTitle("📂 Documentos del " + A42_Vencimientos.fecha(fecha))
                .setItems(items, (d, w) -> agregarEnEdicion(ctx, v, conTraslado, conPago, fechaVenc, vt, v1, v2, docs.get(w)[0]))
                .setNegativeButton("Cancelar", null).show();
    }

    /** Abre el documento en Edición y le agrega las líneas al final, con la fecha del documento. */
    private static void agregarEnEdicion(Context ctx, A42_Vencimientos.V v, boolean conTraslado, boolean conPago,
                                         int fechaVenc, long vt, long v1, long v2, String doc) {
        B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
        if (f1 == null) {
            A1BASES.A47_Aviso.makeText(ctx, "Abre F1 para agregar a un documento existente.", Toast.LENGTH_LONG).show();
            return;
        }
        android.content.SharedPreferences.Editor ed = ctx.getApplicationContext()
                .getSharedPreferences(PREFS_BORRADOR, Context.MODE_PRIVATE).edit();
        String esperaAntes = f1.navManager.obtenerNumeroDocDeSlot(A1_1_AyudanteBD.AREA_UPDATE_ESPERA);
        f1.abrirDocumentoEnEdicionYLuego(doc, () -> {
            if (!f1.isAdded() || !f1.enEdicionDocumento(doc)) {
                A1BASES.A47_Aviso.makeText(ctx, "No se pudo abrir el documento " + doc + " en Edición.", Toast.LENGTH_LONG).show();
                return;
            }
            int fechaDoc = A42_Vencimientos.hoy();
            int n0 = 0;
            for (A3_2_TipoTransaccionesGetsYSets t : f1.listaDocumento_ArrayLTT) {
                Integer fd = t.tipoTget_8FechaInicialMetodoEnA5();
                if (n0 == 0 && fd != null && fd >= 19000101) fechaDoc = fd; // fecha del documento
                try {
                    n0 = Math.max(n0, Integer.parseInt(t.tipoTget_2ItemDocMetodoEnA5().trim()));
                } catch (Exception ignorada) { n0 = Math.max(n0, 1); }
            }
            String desc = descripcion(v, conTraslado, conPago, fechaVenc);
            f1.agregarLineasExternas(lineas(ctx, v, conTraslado, conPago, vt, v1, v2, doc, fechaDoc, n0, desc));
            String pasos = (conTraslado ? "TRASLADO" : "") + (conTraslado && conPago ? "," : "") + (conPago ? "PAGO" : "");
            ed.putLong("vid", v.id).putString("pasos", pasos).putInt("fecha", fechaVenc).putString("desc", desc)
                    .putInt("area", A1_1_AyudanteBD.AREA_UPDATE).putString("doc", doc)
                    .putString("espera", esperaAntes == null ? "" : esperaAntes).apply();
            A1BASES.A47_Aviso.makeText(ctx, "📝 Líneas agregadas al documento " + doc + " (fecha " + A42_Vencimientos.fecha(fechaDoc)
                    + "): revísalo y toca Guardar.", Toast.LENGTH_LONG).show();
        });
    }

    /** Tras guardar en Edición: si un documento pasó a Espera por esto, ofrecer traerlo de vuelta. */
    private static void ofrecerTraerDeEspera(Context ctx, String esperaAntes) {
        B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(ctx);
        if (f1 == null) return;
        java.util.ArrayList<A3_2_TipoTransaccionesGetsYSets> regs = A5_CacheManager.restaurarRegistros(ctx,
                A1_1_AyudanteBD.AREA_UPDATE_ESPERA);
        if (regs == null || regs.isEmpty()) return;
        String ahora = f1.navManager.obtenerNumeroDocDeSlot(A1_1_AyudanteBD.AREA_UPDATE_ESPERA);
        if (ahora == null || "?".equals(ahora) || ahora.equals(esperaAntes)) return; // no lo pusimos nosotros
        new AlertDialog.Builder(ctx).setTitle("⇄ Volver al documento " + ahora)
                .setMessage("El registro del vencimiento quedó guardado. El documento " + ahora
                        + " quedó en Espera: ¿lo traigo de vuelta a Edición?")
                .setPositiveButton("Traerlo", (d, w) -> f1.antesDeTraerDeEspera(false))
                .setNegativeButton("Después", null).show();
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
            A1BASES.A47_Aviso.makeText(ctx, "Abre F1 desde el menú: quedará en Nuevo con el borrador.", Toast.LENGTH_LONG).show();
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
