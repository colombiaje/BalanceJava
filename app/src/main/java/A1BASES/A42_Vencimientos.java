package A1BASES;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ⭐ NUEVO (30-nov, Jorge, fase 1): ⏰ Vencimientos.
 * Unos 15 entre obligaciones (tarjetas, servicios públicos) e inversiones (CDT, ahorro fijo).
 *  - MENSUAL: el día varía cada mes; se guarda el día habitual y la fecha real del mes, que se
 *    corrige cuando se conoce. Al cumplir, pasa al día habitual del mes siguiente.
 *  - UNICO (inversión): al vencer se renueva (nueva fecha) o se cierra (se archiva).
 *  - Aviso previo: días antes para el paso previo (trasladar del bolsillo un día antes, analizar
 *    la renovación unos dos días antes), con su nota.
 * Sin notificaciones del teléfono: indicador "⏰" dentro de F1 (donde se registra a diario) y la
 * lista, que se abre desde F2 (⏰) o tocando el indicador. Tabla en A1_1 (BD v36).
 */
public final class A42_Vencimientos {

    private A42_Vencimientos() { }

    private static final String T = A1_1_AyudanteBD.TABLE_VENCIMIENTOS;
    private static final String TAG_INDICADOR = "A42_indicador_vencimientos";
    private static A1_1_AyudanteBD ayudante;

    static synchronized SQLiteDatabase abrir(Context ctx) { // (6-dic) también A45
        if (ayudante == null) {
            ayudante = new A1_1_AyudanteBD(ctx.getApplicationContext(), A1_1_AyudanteBD.balanceSqlite_String_PSF,
                    null, A1_1_AyudanteBD.version1BalanceSqlite_int_PSF);
        }
        return ayudante.getWritableDatabase();
    }

    // ─────────────────────────────────────────────
    //  Datos
    // ─────────────────────────────────────────────

    static class V {
        long id;
        String nombre, cuenta, tipo, nota;
        String clase = "", subcategoria = ""; // ⭐ (30-nov) agrupación: Pasivo › Tarjetas de crédito
        Long cuentaId;
        int dia, fecha, aviso;
        int periodo = 1, holgura = 1;         // ⭐ (30-nov, BD v37) meses entre vencimientos
        boolean confirmada = true;            // ⭐ (2-dic, BD v38) false = fecha estimada (≈)
        Integer suspension;                   // ⭐ (2-dic, BD v39) de la factura de este pago
        // ⭐ (4-dic, BD v41) cómo se paga: cuenta de pago, bolsillo aparte (vacío = interno del
        // banco) y segunda cuenta del mismo pago (energía + aseo)
        Long pagoId, bolsilloId, cuenta2Id;
        String pago = "", bolsillo = "", cuenta2 = "";
        // ⭐ (20-dic, Jorge, BD v46) valor estimado (configuración) y valor a pagar de la factura
        // del período actual; valorAPagar() usa el de la factura y, si no hay, el estimado.
        Long valorEstimado, valorFactura;
        Integer periodoDesde, periodoHasta;   // ⭐ (24-dic, BD v47) de la factura del período actual

        Long valorAPagar() { return valorFactura != null ? valorFactura : valorEstimado; }

        boolean esUnico() { return "UNICO".equals(tipo); }
    }

    static List<V> leer(SQLiteDatabase db) { // (6-dic) también A45
        List<V> l = new ArrayList<>();
        // ⭐ (30-nov, Jorge) Agrupado por clase (Pasivo primero, luego Activo, luego el resto) y tipo
        // de cuenta; dentro de cada grupo, por fecha.
        try (Cursor c = db.rawQuery("SELECT v.vencimiento_id, v.nombre, v.cuenta_id, IFNULL(cu.Cuenta, ''), v.tipo,"
                + " IFNULL(v.dia_habitual, 0), v.fecha_proxima, v.dias_aviso, IFNULL(v.nota, ''),"
                + " v.periodo_meses, v.holgura, IFNULL(cl.nombre, ''), IFNULL(tc.nombre, ''), v.fecha_confirmada,"
                + " (SELECT f.suspension FROM " + A1_1_AyudanteBD.TABLE_VENCIMIENTOS_FACTURAS + " f"
                + "  WHERE f.vencimiento_id = v.vencimiento_id AND f.fecha = v.fecha_proxima),"
                + " v.cuenta_pago_id, IFNULL(cp.Cuenta, ''), v.cuenta_bolsillo_id, IFNULL(cb.Cuenta, ''),"
                + " v.cuenta2_id, IFNULL(c2.Cuenta, ''), v.valor_estimado,"
                + " (SELECT f.valor FROM " + A1_1_AyudanteBD.TABLE_VENCIMIENTOS_FACTURAS + " f"
                + "  WHERE f.vencimiento_id = v.vencimiento_id AND f.fecha = v.fecha_proxima),"
                + " (SELECT f.periodo_desde FROM " + A1_1_AyudanteBD.TABLE_VENCIMIENTOS_FACTURAS + " f"
                + "  WHERE f.vencimiento_id = v.vencimiento_id AND f.fecha = v.fecha_proxima),"
                + " (SELECT f.periodo_hasta FROM " + A1_1_AyudanteBD.TABLE_VENCIMIENTOS_FACTURAS + " f"
                + "  WHERE f.vencimiento_id = v.vencimiento_id AND f.fecha = v.fecha_proxima)"
                + " FROM " + T + " v LEFT JOIN cuentas cu ON cu.cuenta_id = v.cuenta_id"
                + " LEFT JOIN cuentas cp ON cp.cuenta_id = v.cuenta_pago_id"
                + " LEFT JOIN cuentas cb ON cb.cuenta_id = v.cuenta_bolsillo_id"
                + " LEFT JOIN cuentas c2 ON c2.cuenta_id = v.cuenta2_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_TIPO_CUENTA + " tc ON tc.tipo_cuenta_id = cu.tipo_cuenta_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASIFICACION_CONTABLE + " cc ON cc.clasificacion_id = tc.clasificacion_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASE_CONTABLE + " cl ON cl.clase_id = cc.clase_id"
                + " WHERE v.activo = 1"
                + " ORDER BY CASE WHEN cl.nombre = 'Pasivo' THEN 0 WHEN cl.nombre = 'Activo' THEN 1"
                + " WHEN cl.nombre IS NULL THEN 9 ELSE 2 END, cl.nombre," // (2-dic) por fecha, del más cercano
                + " v.fecha_proxima, v.nombre COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                V v = new V();
                v.id = c.getLong(0);
                v.nombre = c.getString(1);
                v.cuentaId = c.isNull(2) ? null : c.getLong(2);
                v.cuenta = c.getString(3);
                v.tipo = c.getString(4);
                v.dia = c.getInt(5);
                v.fecha = c.getInt(6);
                v.aviso = c.getInt(7);
                v.nota = c.getString(8);
                v.periodo = Math.max(1, c.getInt(9));
                v.holgura = c.getInt(10);
                v.clase = c.getString(11);
                v.subcategoria = c.getString(12);
                v.confirmada = c.getInt(13) != 0 || v.esUnico();
                v.suspension = c.isNull(14) ? null : c.getInt(14);
                v.pagoId = c.isNull(15) ? null : c.getLong(15);
                v.pago = c.getString(16);
                v.bolsilloId = c.isNull(17) ? null : c.getLong(17);
                v.bolsillo = c.getString(18);
                v.cuenta2Id = c.isNull(19) ? null : c.getLong(19);
                v.cuenta2 = c.getString(20);
                v.valorEstimado = c.isNull(21) ? null : c.getLong(21);
                v.valorFactura = c.isNull(22) ? null : c.getLong(22);
                v.periodoDesde = entero(c, 23);
                v.periodoHasta = entero(c, 24);
                l.add(v);
            }
        }
        return l;
    }

    /**
     * ⭐ (4-dic, Jorge) Líneas de la notificación de las 7:00 a.m. (A44_AvisosVencimientos): el día
     * del aviso previo (con el paso previo, p. ej. trasladar del bolsillo) y el día del vencimiento.
     */
    static List<String> lineasAviso(SQLiteDatabase db, int hoy) {
        List<String> l = new ArrayList<>();
        for (V v : leer(db)) {
            if (v.fecha == hoy) {
                l.add("🟠 Hoy vence: " + v.nombre);
            } else if (v.aviso > 0 && aEntero(aFecha(v.fecha).minusDays(v.aviso)) == hoy) {
                l.add("⏰ " + v.nombre + " vence el " + fecha(v.fecha)
                        + (v.nota == null || v.nota.isEmpty() ? "" : " · " + v.nota));
            }
        }
        return l;
    }

    // ─────────────────────────────────────────────
    //  ⭐ (4-dic, Jorge, BD v42) Pasos del período: "✔ Ya trasladé" / "✔ Ya pagué"
    // ─────────────────────────────────────────────

    private static final String TP = A1_1_AyudanteBD.TABLE_VENCIMIENTOS_PASOS;

    /** Estado del paso en ese período: null (sin marcar), HECHO, PENDIENTE o REGISTRADO. */
    static String estadoPaso(SQLiteDatabase db, long vid, String paso, int fechaVenc) {
        try (Cursor c = db.rawQuery("SELECT estado FROM " + TP
                + " WHERE vencimiento_id = ? AND paso = ? AND fecha_vencimiento = ?",
                new String[]{String.valueOf(vid), paso, String.valueOf(fechaVenc)})) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    static void marcarPaso(SQLiteDatabase db, long vid, String paso, int fechaVenc, String estado) {
        db.execSQL("INSERT OR REPLACE INTO " + TP + " (vencimiento_id, paso, fecha_vencimiento, marcado, estado)"
                + " VALUES (?, ?, ?, ?, ?)", new Object[]{vid, paso, fechaVenc, hoy(), estado});
    }

    /** Deshace un paso marcado por error (nunca uno ya registrado). */
    static void deshacerPaso(SQLiteDatabase db, long vid, String paso, int fechaVenc) {
        db.execSQL("DELETE FROM " + TP + " WHERE vencimiento_id = ? AND paso = ? AND fecha_vencimiento = ?"
                + " AND estado <> 'REGISTRADO'", new Object[]{vid, paso, fechaVenc});
    }

    // ─────────────────────────────────────────────
    //  ⭐ (10-dic, Jorge) 📎 "Esta vez lo registro yo" (solo ese período; no cambia la configuración).
    //  El usuario registra libremente: en el documento del día, en otro buscado en Edición, antes
    //  o después de la fecha. No sale el 📝; la app detecta el registro: un débito (+) a la cuenta
    //  del vencimiento (o a la segunda cuenta) desde el período anterior, en un documento que no
    //  esté ya asignado a otro período. Uno solo y con "pago"/"abono" en el detalle → se marca
    //  solo; si hay varios, o no dice "pago", el usuario lo elige (🔎 por verificar). El traslado
    //  del bolsillo queda solo como recordatorio.
    // ─────────────────────────────────────────────

    static final String PASO_LIBRE = "LIBRE";
    /** Estado del paso LIBRE tras "Ninguno: haré un registro nuevo" (los pagos anteriores no cuentan). */
    static final String LIBRE_NUEVOS = "NUEVOS";

    /** ⭐ (10-dic, Jorge) "✔ Ya pagué" marcado en el período actual (periódicos): ya no cuenta como vencido. */
    static boolean pagado(SQLiteDatabase db, V v) {
        return !v.esUnico() && estadoPaso(db, v.id, "PAGO", v.fecha) != null;
    }

    static boolean esLibre(SQLiteDatabase db, long vid, int fechaVenc) {
        return estadoPaso(db, vid, PASO_LIBRE, fechaVenc) != null;
    }

    /** Documentos candidatos: {doc, fecha AAAAMMDD, valor, detalle, conPago (0/1)}, del más antiguo. */
    static List<Object[]> candidatosLibre(SQLiteDatabase db, V v) {
        List<Object[]> l = new ArrayList<>();
        if (v.cuentaId == null || v.esUnico()) return l;
        // ⭐ (10-dic, build 201) la ventana arranca al día siguiente del vencimiento anterior; ya NO se
        // corta en ultimo_cumplido (ocultaba pagos reales: Agua, doc 2871). Lo dudoso lo elige el usuario.
        int inicio = inicioVentanaLibre(v);
        // ⭐ (10-dic, build 203) "Ninguno: haré un registro nuevo" → solo cuentan los del día del 📎 en adelante
        try (Cursor c = db.rawQuery("SELECT marcado FROM " + TP + " WHERE vencimiento_id = ? AND paso = '"
                + PASO_LIBRE + "' AND fecha_vencimiento = ? AND estado = '" + LIBRE_NUEVOS + "'",
                new String[]{String.valueOf(v.id), String.valueOf(v.fecha)})) {
            if (c.moveToFirst()) inicio = Math.max(inicio, c.getInt(0));
        }
        String f = A12_InventarioHelper.SQL_FECHA_LINEA;
        String cuentas = v.cuentaId + (v.cuenta2Id != null ? ", " + v.cuenta2Id : "");
        String sql = "SELECT CAST(t.c1_Documento AS TEXT) AS doc, MIN(" + f + ") AS fe, SUM(t.c5_Valor),"
                + " MAX(IFNULL(t.c6_Descripcion, '')),"
                + " MAX(CASE WHEN LOWER(IFNULL(t.c6_Descripcion, '')) LIKE '%pago%'"
                + "  OR LOWER(IFNULL(t.c6_Descripcion, '')) LIKE '%abono%' THEN 1 ELSE 0 END)"
                + " FROM transacciones t WHERE t.cuenta_id IN (" + cuentas + ") AND t.c5_Valor > 0"
                // ⭐ (10-dic, build 202) CAST: el parámetro llega como texto y la fecha calculada no tiene
                // afinidad; en SQLite un número nunca es >= un texto, así que no salía ningún candidato.
                + " AND " + f + " >= CAST(? AS INTEGER)"
                + " AND CAST(t.c1_Documento AS TEXT) NOT IN (SELECT documento FROM " + TP
                + "  WHERE vencimiento_id = ? AND documento IS NOT NULL)"
                + " GROUP BY doc ORDER BY fe, CAST(doc AS INTEGER)";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(inicio), String.valueOf(v.id)})) {
            while (c.moveToNext()) {
                l.add(new Object[]{c.getString(0), c.getInt(1), c.getLong(2), c.getString(3), c.getInt(4)});
            }
        }
        return l;
    }

    static int inicioVentanaLibre(V v) {
        return aEntero(aFecha(v.fecha).minusMonths(Math.max(1, v.periodo)).plusDays(1));
    }

    static int ultimoCumplido(SQLiteDatabase db, long vid) {
        try (Cursor c = db.rawQuery("SELECT IFNULL(ultimo_cumplido, 0) FROM " + T + " WHERE vencimiento_id = ?",
                new String[]{String.valueOf(vid)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** Diagnóstico para "Aún no encuentro tu registro": qué hay en la cuenta y desde cuándo se busca. */
    static String diagnosticoLibre(SQLiteDatabase db, V v) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n\nDiagnóstico: busco desde el ").append(fecha(inicioVentanaLibre(v)))
                .append(" en la cuenta id ").append(v.cuentaId);
        if (v.cuenta2Id != null) sb.append(" y id ").append(v.cuenta2Id);
        int uc = ultimoCumplido(db, v.id);
        if (uc > 0) sb.append(" · último cumplido ").append(fecha(uc));
        String f = A12_InventarioHelper.SQL_FECHA_LINEA;
        String cuentas = v.cuentaId + (v.cuenta2Id != null ? ", " + v.cuenta2Id : "");
        try (Cursor c = db.rawQuery("SELECT COUNT(*), MAX(" + f + ") FROM transacciones t WHERE t.cuenta_id IN ("
                + cuentas + ") AND t.c5_Valor > 0", null)) {
            if (c.moveToFirst()) sb.append("\nValores positivos en la cuenta: ").append(c.getInt(0))
                    .append(c.isNull(1) ? "" : " · el más reciente " + fecha(c.getInt(1)));
        } catch (Exception e) {
            sb.append("\nError: ").append(e.getMessage());
        }
        try (Cursor c = db.rawQuery("SELECT documento FROM " + TP + " WHERE vencimiento_id = ? AND documento IS NOT NULL",
                new String[]{String.valueOf(v.id)})) {
            StringBuilder ds = new StringBuilder();
            while (c.moveToNext()) ds.append(ds.length() == 0 ? "" : ", ").append(c.getString(0));
            if (ds.length() > 0) sb.append("\nDocumentos ya asignados a otros períodos: ").append(ds);
        }
        return sb.toString();
    }

    /** Deja el pago del período registrado con ese documento y pasa el vencimiento al siguiente. */
    static int registrarLibre(SQLiteDatabase db, V v, String doc) {
        int fechaVenc = v.fecha;
        db.execSQL("INSERT OR REPLACE INTO " + TP + " (vencimiento_id, paso, fecha_vencimiento, marcado, estado, documento)"
                + " VALUES (?, 'PAGO', ?, ?, 'REGISTRADO', ?)", new Object[]{v.id, fechaVenc, hoy(), doc});
        db.execSQL("UPDATE " + TP + " SET estado = 'HECHO' WHERE vencimiento_id = ? AND paso = 'TRASLADO'"
                + " AND fecha_vencimiento = ? AND estado = 'PENDIENTE'", new Object[]{v.id, fechaVenc});
        return avanzarTrasRegistro(db, v.id, fechaVenc);
    }

    /**
     * Detección perezosa (lista, formulario, indicador, al guardar en F1): marca sola los 📎 con un
     * único candidato que dice "pago". Devuelve los que quedan por verificar: {V, candidatos}.
     */
    static List<Object[]> detectarLibres(Context ctx, SQLiteDatabase db) {
        List<Object[]> porVerificar = new ArrayList<>();
        try {
            revisarRegistrosBorrados(ctx, db); // ⭐ (10-dic, Jorge)
        } catch (Exception ignorada) { /* nunca debe impedir lo demás */ }
        // ⭐ (10-dic, Jorge) pago ya registrado pero el vencimiento sigue en ese período (p. ej.
        // registrado antes de la fase 3, caso tc nu): pasa solo al siguiente.
        for (V v : leer(db)) {
            if (!v.esUnico() && "REGISTRADO".equals(estadoPaso(db, v.id, "PAGO", v.fecha))) {
                int sig = avanzarTrasRegistro(db, v.id, v.fecha);
                if (ctx != null && sig > 0) A1BASES.A47_Aviso.makeText(ctx, "✅ " + v.nombre + ": pago ya registrado; próximo vencimiento ≈ "
                        + fecha(sig), Toast.LENGTH_LONG).show();
            }
        }
        for (V v : leer(db)) {
            if (v.esUnico() || !esLibre(db, v.id, v.fecha)) continue;
            String estP = estadoPaso(db, v.id, "PAGO", v.fecha);
            if ("REGISTRADO".equals(estP)) continue;
            List<Object[]> cands = candidatosLibre(db, v);
            // solo se marca solo si es posterior al último cumplido (lo anterior pudo ser del período pasado)
            if (cands.size() == 1 && (Integer) cands.get(0)[4] == 1
                    && (Integer) cands.get(0)[1] > ultimoCumplido(db, v.id)) {
                String doc = (String) cands.get(0)[0];
                int sig = registrarLibre(db, v, doc);
                if (ctx != null) A1BASES.A47_Aviso.makeText(ctx, "✅ " + v.nombre + ": pago detectado en el documento " + doc
                        + (sig > 0 ? ". Próximo vencimiento ≈ " + fecha(sig) : ""), Toast.LENGTH_LONG).show();
            } else if (!cands.isEmpty() || estP != null) {
                porVerificar.add(new Object[]{v, cands});
            }
        }
        return porVerificar;
    }

    /**
     * ⚠ Al activar 📎 ya hay pagos en la ventana: elegir el de este período o "Ninguno" (desde hoy
     * solo cuentan los registros nuevos).
     */
    private static void advertirConflictoLibre(Context ctx, V v, List<Object[]> cands, Runnable alAsignar, Runnable alNinguno) {
        String[] items = new String[cands.size()];
        for (int i = 0; i < cands.size(); i++) {
            Object[] c = cands.get(i);
            items[i] = ((Integer) c[4] == 1 ? "💳 " : "") + fecha((Integer) c[1]) + " · Doc " + c[0] + " · $ " + A54_Dinero.texto((Long) c[2]) + "\n      " + c[3];
        }
        new AlertDialog.Builder(ctx)
                .setTitle("⚠ Ya hay " + cands.size() + " pago(s) desde el " + fecha(inicioVentanaLibre(v))
                        + ". ¿Alguno es el de " + v.nombre + " (" + fecha(v.fecha) + ")?")
                .setItems(items, (dd, w) -> {
                    String doc = (String) cands.get(w)[0];
                    int sig = registrarLibre(abrir(ctx), v, doc);
                    A1BASES.A47_Aviso.makeText(ctx, "✅ Pago asignado: documento " + doc
                            + (sig > 0 ? ". Próximo vencimiento ≈ " + fecha(sig) : ""), Toast.LENGTH_LONG).show();
                    if (alAsignar != null) alAsignar.run();
                })
                .setPositiveButton("Ninguno: haré un registro nuevo", (dd, w) -> {
                    marcarPaso(abrir(ctx), v.id, PASO_LIBRE, v.fecha, LIBRE_NUEVOS);
                    A1BASES.A47_Aviso.makeText(ctx, "📎 Desde hoy solo cuento tus registros nuevos.", Toast.LENGTH_LONG).show();
                    if (alNinguno != null) alNinguno.run();
                })
                .setNegativeButton("Después", (dd, w) -> { if (alNinguno != null) alNinguno.run(); })
                .show();
    }

    /**
     * ⭐ (10-dic, Jorge) Si se borró el documento (o sus líneas) con que quedó registrado un paso,
     * ese paso vuelve a "📝 por registrar" (el pago sí ocurrió; lo que falta es su registro). El
     * vencimiento NO regresa de período (decisión de Jorge). Se busca también en "historial"
     * (los cierres mueven ahí las líneas) y solo en registros de los últimos 60 días, para que un
     * cambio posterior de cuentas del vencimiento no reabra períodos viejos.
     */
    static void revisarRegistrosBorrados(Context ctx, SQLiteDatabase db) {
        java.util.Map<Long, V> porId = new java.util.HashMap<>();
        for (V v : leer(db)) porId.put(v.id, v);
        int desde = aEntero(LocalDate.now().minusDays(60));
        List<Object[]> revisar = new ArrayList<>(); // {vid, paso, fecha, doc}
        try (Cursor c = db.rawQuery("SELECT vencimiento_id, paso, fecha_vencimiento, documento FROM " + TP
                + " WHERE estado = 'REGISTRADO' AND documento IS NOT NULL AND paso IN ('PAGO', 'TRASLADO')"
                + " AND marcado >= " + desde, null)) {
            while (c.moveToNext()) revisar.add(new Object[]{c.getLong(0), c.getString(1), c.getInt(2), c.getString(3)});
        }
        for (Object[] r : revisar) {
            V v = porId.get((Long) r[0]);
            if (v == null || v.cuentaId == null) continue;
            boolean pago = "PAGO".equals(r[1]);
            String cond;
            if (pago) {
                cond = "cuenta_id IN (" + v.cuentaId + (v.cuenta2Id != null ? ", " + v.cuenta2Id : "") + ") AND c5_Valor > 0";
            } else {
                if (v.bolsilloId == null) continue; // traslado sin registro propio
                cond = "cuenta_id = " + v.bolsilloId + " AND c5_Valor < 0";
            }
            boolean sigue;
            try (Cursor c = db.rawQuery("SELECT 1 FROM (SELECT cuenta_id, c5_Valor, CAST(c1_Documento AS TEXT) AS d"
                    + " FROM transacciones UNION ALL SELECT cuenta_id, c5_Valor, CAST(c1_Documento AS TEXT) FROM historial)"
                    + " WHERE d = ? AND " + cond + " LIMIT 1", new String[]{(String) r[3]})) {
                sigue = c.moveToFirst();
            }
            if (sigue) continue;
            db.execSQL("UPDATE " + TP + " SET estado = 'PENDIENTE', documento = NULL WHERE vencimiento_id = ?"
                    + " AND paso = ? AND fecha_vencimiento = ?", new Object[]{r[0], r[1], r[2]});
            // si era 📎 libre, vuelve al 📝 guiado para que aparezca en la lista
            db.execSQL("DELETE FROM " + TP + " WHERE vencimiento_id = ? AND paso = '" + PASO_LIBRE
                    + "' AND fecha_vencimiento = ?", new Object[]{r[0], r[2]});
            if (ctx != null) A1BASES.A47_Aviso.makeText(ctx, "⚠ Se borró el registro de " + v.nombre + " (documento " + r[3]
                    + "): el " + (pago ? "pago" : "traslado") + " del " + fecha((Integer) r[2])
                    + " vuelve a quedar 📝 por registrar.", Toast.LENGTH_LONG).show();
        }
    }

    /** 🔎 El usuario elige cuál documento es el registro del pago. */
    private static void elegirRegistroLibre(Context ctx, V v, List<Object[]> cands, Runnable alTerminar) {
        String[] items = new String[cands.size()];
        for (int i = 0; i < cands.size(); i++) {
            Object[] c = cands.get(i);
            int fe = (Integer) c[1];
            items[i] = ((Integer) c[4] == 1 ? "💳 " : "") + fecha(fe) + " · Doc " + c[0] + " · $ " + A54_Dinero.texto((Long) c[2]) + "\n      " + c[3];
        }
        new AlertDialog.Builder(ctx)
                .setTitle("🔎 ¿Cuál es el pago de " + v.nombre + " (" + fecha(v.fecha) + ")?")
                .setItems(items, (dd, w) -> {
                    String doc = (String) cands.get(w)[0];
                    int sig = registrarLibre(abrir(ctx), v, doc);
                    A1BASES.A47_Aviso.makeText(ctx, "✅ Pago registrado con el documento " + doc
                            + (sig > 0 ? ". Próximo vencimiento ≈ " + fecha(sig) : ""), Toast.LENGTH_LONG).show();
                    if (alTerminar != null) alTerminar.run();
                })
                .setNegativeButton("Ninguno", null)
                .show();
    }

    /**
     * 📝 Pendientes por registrar, UNA fila por vencimiento y período: {vid, paso, fecha, texto}.
     * ⭐ (6-dic, Jorge) Traslado y pago van juntos: la fila aparece después de "✔ Ya pagué"
     * ("tc nu · traslado y pago 2/12/2026"); un traslado que todavía espera al pago no se lista.
     * (Si el pago ya quedó registrado aparte, el traslado pendiente sí se lista solo.)
     */
    static List<Object[]> porRegistrar(SQLiteDatabase db) {
        List<Object[]> l = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT v.nombre, p.fecha_vencimiento, p.vencimiento_id,"
                + " MAX(CASE WHEN p.paso = 'TRASLADO' THEN p.estado END) AS t,"
                + " MAX(CASE WHEN p.paso = 'PAGO' THEN p.estado END) AS pg"
                + " FROM " + TP + " p JOIN " + T + " v ON v.vencimiento_id = p.vencimiento_id"
                // ⭐ (10-dic, Jorge) con 📎 "esta vez lo registro yo" el período no lleva 📝
                + " WHERE NOT EXISTS (SELECT 1 FROM " + TP + " l WHERE l.vencimiento_id = p.vencimiento_id"
                + "  AND l.fecha_vencimiento = p.fecha_vencimiento AND l.paso = '" + PASO_LIBRE + "')"
                + " GROUP BY p.vencimiento_id, p.fecha_vencimiento"
                + " HAVING pg = 'PENDIENTE' OR (t = 'PENDIENTE' AND pg IS NOT NULL)"
                + " ORDER BY p.fecha_vencimiento, v.nombre", null)) {
            while (c.moveToNext()) {
                boolean t = "PENDIENTE".equals(c.getString(3)), pg = "PENDIENTE".equals(c.getString(4));
                l.add(new Object[]{c.getLong(2), pg ? "PAGO" : "TRASLADO", c.getInt(1),
                        c.getString(0) + " · " + (t && pg ? "traslado y pago " : pg ? "pago " : "traslado ")
                                + fecha(c.getInt(1))});
            }
        }
        return l;
    }

    /**
     * ⭐ (6-dic, Jorge, fase 3) Verificar pagos anteriores: por período, traslado y pago con su
     * estado y el documento con que se registraron. Con F1 a la vista, tocar uno abre ese documento.
     */
    private static void registrosPorPeriodo(Context ctx, V v, AlertDialog formulario) {
        A45_RegistroVencimientos.sincronizar(ctx);
        List<String> lineas = new ArrayList<>();
        List<String> docs = new ArrayList<>();
        try (Cursor c = abrir(ctx).rawQuery("SELECT fecha_vencimiento,"
                + " MAX(CASE WHEN paso = 'TRASLADO' THEN estado END), MAX(CASE WHEN paso = 'TRASLADO' THEN documento END),"
                + " MAX(CASE WHEN paso = 'PAGO' THEN estado END), MAX(CASE WHEN paso = 'PAGO' THEN documento END),"
                + " MAX(CASE WHEN paso = '" + PASO_LIBRE + "' THEN 1 ELSE 0 END)" // ⭐ (10-dic) 📎
                + " FROM " + TP + " WHERE vencimiento_id = ? GROUP BY fecha_vencimiento ORDER BY fecha_vencimiento DESC",
                new String[]{String.valueOf(v.id)})) {
            while (c.moveToNext()) {
                String dT = c.getString(2), dP = c.getString(4);
                lineas.add("📅 " + fecha(c.getInt(0)) + (c.getInt(5) == 1 ? "  📎 registro libre" : "") + "\n   Traslado: " + estadoCorto(c.getString(1), dT)
                        + "\n   Pago: " + estadoCorto(c.getString(3), dP));
                docs.add(dP != null ? dP : dT);
            }
        }
        AlertDialog.Builder b = new AlertDialog.Builder(ctx).setTitle("✅ Registros · " + v.nombre)
                .setNegativeButton("Cerrar", null);
        if (lineas.isEmpty()) {
            b.setMessage("Aún no hay pasos marcados en ningún período.");
        } else {
            b.setItems(lineas.toArray(new String[0]), (dd, w) -> {
                String doc = docs.get(w);
                if (doc == null) return;
                B_FRAGMENTS.F1_CrudDocumento f1 = A45_RegistroVencimientos.f1Visible(ctx);
                if (f1 == null) {
                    A1BASES.A47_Aviso.makeText(ctx, "Documento " + doc + ": ábrelo desde F1 (lista 📅).", Toast.LENGTH_LONG).show();
                    return;
                }
                if (formulario != null) formulario.dismiss();
                f1.abrirDocumentoEnEdicion(doc);
            });
        }
        b.show();
    }

    private static String estadoCorto(String estado, String doc) {
        if (estado == null) return "— sin marcar";
        switch (estado) {
            case "HECHO":
                return "✅ hecho (bolsillo interno, sin registro)";
            case "PENDIENTE":
                return "📝 falta registrar";
            default:
                return "✅ registrado" + (doc == null ? "" : " · documento " + doc);
        }
    }

    private static String textoPaso(String paso, String estado) {
        boolean pago = "PAGO".equals(paso);
        if (estado == null) return pago ? "✔ Ya pagué" : "✔ Ya trasladé";
        switch (estado) {
            case "HECHO":
                return "✅ Trasladado";
            case "PENDIENTE":
                return (pago ? "📝 Pagado" : "📝 Trasladado") + "\npor registrar";
            default:
                return pago ? "✅ Pago registrado" : "✅ Traslado registrado";
        }
    }

    /** ⭐ (4-dic, Jorge) Cambiar la hora del aviso diario o mostrarlo ya. */
    private static void configurarAviso(Context ctx) {
        String[] op = {"🕖 Cambiar la hora (ahora: " + A44_AvisosVencimientos.horaTexto(ctx) + ")", "🔔 Probar el aviso ahora"};
        A44_AvisosVencimientos.programar(ctx); // ⭐ (4-dic) asegura la alarma y refresca el diagnóstico
        TextView diag = new TextView(ctx);
        float d = ctx.getResources().getDisplayMetrics().density;
        diag.setPadding((int) (20 * d), (int) (8 * d), (int) (20 * d), 0);
        // (un mensaje oculta la lista de opciones: el diagnóstico va en el título)
        diag.setText("🔔 Aviso diario de vencimientos\n\n" + A44_AvisosVencimientos.diagnostico(ctx));
        diag.setTextSize(15);
        new AlertDialog.Builder(ctx).setCustomTitle(diag)
                .setItems(op, (dd, w) -> {
                    if (w == 0) {
                        int[] h = A44_AvisosVencimientos.hora(ctx);
                        new android.app.TimePickerDialog(ctx, (tp, hh, mm) -> {
                            A44_AvisosVencimientos.guardarHora(ctx, hh, mm);
                            A1BASES.A47_Aviso.makeText(ctx, "Aviso diario a las " + A44_AvisosVencimientos.horaTexto(ctx),
                                    Toast.LENGTH_LONG).show();
                            mostrar(ctx);
                        }, h[0], h[1], false).show();
                    } else {
                        if (!A44_AvisosVencimientos.notificar(ctx, true)) {
                            A1BASES.A47_Aviso.makeText(ctx, "Sin permiso de notificaciones: actívalo en Ajustes › Apps › Balance.",
                                    Toast.LENGTH_LONG).show();
                        }
                        mostrar(ctx);
                    }
                })
                .setNegativeButton("Cancelar", (dd, w) -> mostrar(ctx))
                .show();
    }

    /** 2 = vencido, 1 = dentro del aviso previo (o hoy), 0 = lejano. */
    static int estado(V v, int hoy) {
        if (v.fecha < hoy) return 2;
        LocalDate desde = aFecha(v.fecha).minusDays(Math.max(0, v.aviso));
        return aEntero(desde) <= hoy ? 1 : 0;
    }

    /** Cuántos piden atención hoy (vencidos o dentro del aviso previo). */
    public static int pendientes(Context ctx) {
        try {
            int hoy = hoy(), n = 0;
            for (V v : leer(abrir(ctx))) if (estado(v, hoy) > 0) n++;
            return n;
        } catch (Exception e) {
            return 0;
        }
    }

    static final int[] PERIODOS = {1, 2, 3, 6, 12};
    static final String[] PERIODOS_TX = {"Mensual", "Bimestral", "Trimestral", "Semestral", "Anual"};

    static String periodoTx(int meses) {
        for (int i = 0; i < PERIODOS.length; i++) if (PERIODOS[i] == meses) return PERIODOS_TX[i];
        return "Cada " + meses + " meses";
    }

    /** Día habitual del período siguiente (si el mes es más corto, su último día). */
    static int siguienteMensual(int fecha, int dia) {
        return siguientePeriodo(fecha, dia, 1);
    }

    static int siguientePeriodo(int fecha, int dia, int meses) {
        LocalDate d = aFecha(fecha).withDayOfMonth(1).plusMonths(Math.max(1, meses));
        int diaReal = Math.min(dia <= 0 ? aFecha(fecha).getDayOfMonth() : dia, d.lengthOfMonth());
        return aEntero(d.withDayOfMonth(diaReal));
    }

    // ─────────────────────────────────────────────
    //  ⭐ (2-dic, Jorge, BD v38–v39) Estimar el próximo PAGO OPORTUNO desde las facturas.
    //  De cada factura se guarda el pago oportuno (obligatorio) y, opcionales, la suspensión, la
    //  fecha de esta factura y la de la próxima factura. Estimación por capas, la mejor que permitan
    //  los datos (quien solo anota el pago oportuno no queda peor que antes):
    //   1. fecha de la próxima factura + distancia típica factura → pago oportuno. La distancia sale
    //      de cada factura con su propia fecha (pago − esta factura) y de pares seguidos (pago de la
    //      siguiente − "próxima factura" de la anterior). Se descarta si no cuadra con la periodicidad
    //      (menos de 0,5 o más de 1,6 períodos desde el pago anterior).
    //   2. pago anterior + intervalo típico entre pagos oportunos (mediana de los 6 últimos válidos;
    //      se descartan saltos que no cuadran con la periodicidad, p. ej. un mes sin anotar).
    //   3. el mismo día del período siguiente.
    //  La estimada se muestra con ≈ y dice de dónde salió, hasta confirmarla con la factura.
    // ─────────────────────────────────────────────
    private static final String TF = A1_1_AyudanteBD.TABLE_VENCIMIENTOS_FACTURAS;

    static class Factura {
        int pago;                                   // pago oportuno (obligatorio)
        Integer suspension, refActual, refProxima;  // opcionales
        Long valor;                                 // ⭐ (20-dic, BD v46) valor a pagar (opcional)
        // ⭐ (24-dic, Jorge, BD v47) período de consumo (servicios) o de corte (tarjetas), de tal día a
        // tal día. Solo informativo: no entra en la estimación de fechas.
        Integer periodoDesde, periodoHasta;

        Factura copia() {
            Factura f = new Factura();
            f.pago = pago;
            f.valor = valor;
            f.suspension = suspension;
            f.refActual = refActual;
            f.refProxima = refProxima;
            f.periodoDesde = periodoDesde;
            f.periodoHasta = periodoHasta;
            return f;
        }
    }

    private static Integer entero(Cursor c, int i) {
        return c.isNull(i) ? null : c.getInt(i);
    }

    static List<Factura> leerFacturas(SQLiteDatabase db, long id) {
        List<Factura> l = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT fecha, suspension, ref_actual, ref_proxima, valor, periodo_desde, periodo_hasta FROM " + TF
                + " WHERE vencimiento_id = ? ORDER BY fecha", new String[]{String.valueOf(id)})) {
            while (c.moveToNext()) {
                Factura f = new Factura();
                f.pago = c.getInt(0);
                f.suspension = entero(c, 1);
                f.refActual = entero(c, 2);
                f.refProxima = entero(c, 3);
                f.valor = c.isNull(4) ? null : c.getLong(4);
                f.periodoDesde = entero(c, 5);
                f.periodoHasta = entero(c, 6);
                l.add(f);
            }
        }
        return l;
    }

    static Factura facturaDe(SQLiteDatabase db, long id, int pago) {
        for (Factura f : leerFacturas(db, id)) if (f.pago == pago) return f;
        return null;
    }

    static List<Integer> pagos(List<Factura> fs) {
        List<Integer> l = new ArrayList<>();
        for (Factura f : fs) l.add(f.pago);
        return l;
    }

    static List<Integer> facturas(SQLiteDatabase db, long id) {
        return pagos(leerFacturas(db, id));
    }

    private static long dias(int desde, int hasta) {
        return ChronoUnit.DAYS.between(aFecha(desde), aFecha(hasta));
    }

    /** Intervalos válidos (días) entre pagos oportunos seguidos, los 6 más recientes. */
    static List<Integer> intervalos(List<Integer> fechas, int periodo) {
        List<Integer> l = new ArrayList<>();
        int min = (int) Math.round(periodo * 30 * 0.6), max = (int) Math.round(periodo * 30 * 1.4);
        for (int i = 1; i < fechas.size(); i++) {
            int dd = (int) dias(fechas.get(i - 1), fechas.get(i));
            if (dd >= min && dd <= max) l.add(dd);
        }
        return ultimos6(l);
    }

    private static List<Integer> ultimos6(List<Integer> l) {
        return l.size() > 6 ? new ArrayList<>(l.subList(l.size() - 6, l.size())) : l;
    }

    static Integer mediana(List<Integer> l) {
        if (l.isEmpty()) return null;
        List<Integer> o = new ArrayList<>(l);
        java.util.Collections.sort(o);
        int n = o.size();
        return n % 2 == 1 ? o.get(n / 2) : (int) Math.round((o.get(n / 2 - 1) + o.get(n / 2)) / 2.0);
    }

    static Integer intervaloTipico(List<Integer> fechas, int periodo) {
        return mediana(intervalos(fechas, periodo));
    }

    /** Distancias (días) de la fecha de la factura a su pago oportuno, las 6 más recientes. */
    static List<Integer> distancias(List<Factura> fs) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < fs.size(); i++) {
            Factura x = fs.get(i);
            if (x.refActual != null) {
                long dd = dias(x.refActual, x.pago);
                if (dd >= 0 && dd <= 60) l.add((int) dd);
            }
            if (i > 0 && fs.get(i - 1).refProxima != null) {
                long dd = dias(fs.get(i - 1).refProxima, x.pago);
                if (dd >= 0 && dd <= 60) l.add((int) dd);
            }
        }
        return ultimos6(l);
    }

    static class Estimacion {
        int fecha;
        String origen;
    }

    /** Próximo pago oportuno después de fechaBase (el pago que se vence). */
    static Estimacion estimar(SQLiteDatabase db, long id, int fechaBase, int periodo) {
        Estimacion e = new Estimacion();
        List<Factura> fs = id > 0 ? leerFacturas(db, id) : new ArrayList<>();
        // Capa 1: la factura de este pago (o una del mismo ciclo) trae la fecha de la próxima factura
        Factura base = null;
        for (Factura f : fs) {
            if (Math.abs(dias(f.pago, fechaBase)) < 12L * Math.max(1, periodo)) base = f;
        }
        if (base != null && base.refProxima != null) {
            Integer dist = mediana(distancias(fs));
            if (dist != null) {
                int est = aEntero(aFecha(base.refProxima).plusDays(dist));
                long sep = dias(fechaBase, est);
                if (sep >= Math.round(periodo * 30 * 0.5) && sep <= Math.round(periodo * 30 * 1.6)) {
                    e.fecha = est;
                    e.origen = "próxima factura " + fechaCorta(base.refProxima) + " + " + dist + " días hasta el pago";
                    return e;
                }
            }
        }
        // Capa 2: intervalo típico entre pagos oportunos
        Integer tip = intervaloTipico(pagos(fs), periodo);
        if (tip != null) {
            e.fecha = aEntero(aFecha(fechaBase).plusDays(tip));
            e.origen = "intervalo típico de " + tip + " días entre pagos";
            return e;
        }
        // Capa 3
        e.fecha = siguientePeriodo(fechaBase, aFecha(fechaBase).getDayOfMonth(), periodo);
        e.origen = "mismo día del período siguiente (aún sin datos)";
        return e;
    }

    static int estimarSiguiente(SQLiteDatabase db, long id, int fechaBase, int periodo) {
        return estimar(db, id, fechaBase, periodo).fecha;
    }

    /** Resumen de lo aprendido, para el historial. */
    static String textoAprendizaje(SQLiteDatabase db, long id, int periodo) {
        List<Factura> fs = id > 0 ? leerFacturas(db, id) : new ArrayList<>();
        Integer tip = intervaloTipico(pagos(fs), periodo);
        Integer dist = mediana(distancias(fs));
        return fs.size() + " factura(s) · " + (tip == null ? "aún sin intervalo entre pagos" : "intervalo típico " + tip + " días")
                + (dist == null ? "" : " · de la factura al pago " + dist + " días");
    }

    /**
     * Guarda la factura del pago oportuno confirmado. Si ya había otra del mismo ciclo (a menos de 12
     * días por mes de periodicidad), la reemplaza: es una corrección, no otra factura.
     * @param soloSiFalta true = no pisar los datos opcionales si ese pago ya estaba guardado.
     */
    static void registrarFactura(SQLiteDatabase db, long id, Factura f, int periodo, boolean soloSiFalta) {
        int cerca = 12 * Math.max(1, periodo);
        for (int p : facturas(db, id)) {
            if (p != f.pago && Math.abs(dias(p, f.pago)) < cerca) {
                db.delete(TF, "vencimiento_id = ? AND fecha = ?", new String[]{String.valueOf(id), String.valueOf(p)});
            }
        }
        guardarFactura(db, id, f, soloSiFalta);
    }

    static void guardarFactura(SQLiteDatabase db, long id, Factura f, boolean soloSiFalta) {
        db.execSQL("INSERT OR " + (soloSiFalta ? "IGNORE" : "REPLACE") + " INTO " + TF
                + " (vencimiento_id, fecha, suspension, ref_actual, ref_proxima, valor, periodo_desde, periodo_hasta)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{id, f.pago, f.suspension, f.refActual, f.refProxima, f.valor, f.periodoDesde, f.periodoHasta});
    }

    interface AlFactura { void lista(Factura f); }

    /**
     * Las 4 fechas de una factura: pago oportuno (obligatorio) y suspensión, fecha de esta factura y
     * fecha de la próxima factura (opcionales: mejoran la estimación del mes siguiente).
     */
    static void datosFactura(Context ctx, String titulo, Factura inicial, AlFactura alAceptar) {
        float d = ctx.getResources().getDisplayMetrics().density;
        final Factura f = inicial.copia();
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), 0);
        TextView ayuda = new TextView(ctx);
        ayuda.setText("Solo el pago oportuno es obligatorio. Las otras fechas, si la factura las trae,"
                + " mejoran la estimación del próximo pago. Si la factura no trae fecha de factura, usa la"
                + " lectura: fin del período facturado y próxima lectura. Usa siempre el mismo tipo de fecha"
                + " para este servicio.");
        ayuda.setTextColor(Color.parseColor("#1F3FA6"));
        caja.addView(ayuda);
        String[] nombres = {"🧾 Pago oportuno", "⛔ Suspensión (opcional)", "📄 Fecha de esta factura (opcional)",
                "➡ Fecha de la próxima factura (opcional)",
                // ⭐ (24-dic, Jorge, BD v47) período de consumo o de corte, aparte de lo anterior
                "📊 Período desde (opcional)", "📊 Período hasta (opcional)"};
        Button[] bts = new Button[6];
        Runnable[] pintar = new Runnable[1];
        for (int k = 0; k < 6; k++) {
            final int i = k;
            if (k == 4) {
                TextView tp = new TextView(ctx);
                tp.setText("Período de consumo (servicios) o de corte (tarjetas): de tal día a tal día."
                        + " Solo queda registrado; no cambia la estimación.");
                tp.setTextColor(Color.parseColor("#1F3FA6"));
                tp.setPadding(0, (int) (8 * d), 0, 0);
                caja.addView(tp);
            }
            LinearLayout fila = new LinearLayout(ctx);
            fila.setBaselineAligned(false);
            fila.setGravity(Gravity.CENTER_VERTICAL);
            Button b = boton(ctx, "");
            b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            fila.addView(b);
            bts[i] = b;
            if (i > 0) {
                Button x = boton(ctx, "✕");
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (44 * d), ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins((int) (4 * d), 0, 0, 0);
                x.setLayoutParams(lp);
                x.setOnClickListener(y -> {
                    poner(f, i, null);
                    pintar[0].run();
                });
                fila.addView(x);
            }
            b.setOnClickListener(y -> {
                Integer actual = valor(f, i);
                // (24-dic) "hasta" arranca desde el "desde" ya elegido
                Integer base = actual != null ? actual : i == 5 && f.periodoDesde != null ? f.periodoDesde : f.pago;
                elegirFecha(ctx, base, nf -> {
                    poner(f, i, nf);
                    pintar[0].run();
                }, null);
            });
            caja.addView(fila);
        }
        // ⭐ (20-dic, Jorge, BD v46) valor a pagar de esta factura (opcional): la tarjeta lo trae al
        // actualizar; el servicio, cuando llega el recibo.
        LinearLayout filaValor = new LinearLayout(ctx);
        filaValor.setBaselineAligned(false);
        filaValor.setGravity(Gravity.CENTER_VERTICAL);
        Button valorBt = boton(ctx, "");
        valorBt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        filaValor.addView(valorBt);
        Button valorX = boton(ctx, "✕");
        LinearLayout.LayoutParams lpx = new LinearLayout.LayoutParams((int) (44 * d), ViewGroup.LayoutParams.WRAP_CONTENT);
        lpx.setMargins((int) (4 * d), 0, 0, 0);
        valorX.setLayoutParams(lpx);
        filaValor.addView(valorX);
        caja.addView(filaValor);
        valorX.setOnClickListener(y -> {
            f.valor = null;
            pintar[0].run();
        });
        valorBt.setOnClickListener(y -> pedirValor(ctx, "💲 Valor a pagar", f.valor, nv -> {
            f.valor = nv;
            pintar[0].run();
        }));
        pintar[0] = () -> {
            for (int i = 0; i < 6; i++) {
                Integer v = valor(f, i);
                bts[i].setText(nombres[i] + ":  " + (v == null ? "—" : fecha(v)));
            }
            valorBt.setText("💲 Valor a pagar (opcional):  " + (f.valor == null ? "—" : "$ " + A54_Dinero.texto(f.valor)));
        };
        pintar[0].run();
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(caja);
        new AlertDialog.Builder(ctx)
                .setTitle(titulo)
                .setView(scroll)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Aceptar", (dd, w) -> {
                    // (24-dic) si las fechas del período quedaron al revés, se ordenan
                    if (f.periodoDesde != null && f.periodoHasta != null && f.periodoDesde > f.periodoHasta) {
                        int x = f.periodoDesde;
                        f.periodoDesde = f.periodoHasta;
                        f.periodoHasta = x;
                    }
                    alAceptar.lista(f);
                })
                .show();
    }

    interface AlValor { void listo(Long v); }

    /** ⭐ (20-dic) Pide un valor (vacío = sin valor). */
    static void pedirValor(Context ctx, String titulo, Long actual, AlValor alAceptar) {
        EditText et = new EditText(ctx);
        A54_Dinero.campoDinero(et, false); // ⭐ v48
        et.setHint("Vacío = sin valor");
        if (actual != null) et.setText(A54_Dinero.editable(actual));
        new AlertDialog.Builder(ctx)
                .setTitle(titulo)
                .setView(et)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Aceptar", (dd, w) -> {
                    String escrito = et.getText().toString().trim();
                    Long nv = A54_Dinero.leer(escrito);
                    if (nv == null && !escrito.isEmpty()) { // ⭐ v48: no borrar el valor por una cifra mal escrita
                        A47_Aviso.makeText(ctx, A54_Dinero.AYUDA, Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (nv != null && nv <= 0) nv = null;
                    alAceptar.listo(nv);
                })
                .show();
    }

    private static Integer valor(Factura f, int i) {
        return i == 0 ? Integer.valueOf(f.pago) : i == 1 ? f.suspension : i == 2 ? f.refActual
                : i == 3 ? f.refProxima : i == 4 ? f.periodoDesde : f.periodoHasta;
    }

    private static void poner(Factura f, int i, Integer v) {
        if (i == 0) { if (v != null) f.pago = v; }
        else if (i == 1) f.suspension = v;
        else if (i == 2) f.refActual = v;
        else if (i == 3) f.refProxima = v;
        else if (i == 4) f.periodoDesde = v;
        else f.periodoHasta = v;
    }

    /** Facturas de un vencimiento: ver, agregar pasadas, editar, quitar. */
    private static void historialFacturas(Context ctx, V v, int periodo, Runnable alCambiar) {
        SQLiteDatabase db = abrir(ctx);
        List<Factura> fs = leerFacturas(db, v.id);
        List<String> filas = new ArrayList<>();
        filas.add("📊 " + textoAprendizaje(db, v.id, periodo));
        for (int i = fs.size() - 1; i >= 0; i--) {
            Factura x = fs.get(i);
            StringBuilder t = new StringBuilder("🧾 ").append(fecha(x.pago));
            if (i > 0) t.append("   (+").append(dias(fs.get(i - 1).pago, x.pago)).append(" días)");
            if (x.refActual != null) t.append("\n    📄 factura ").append(fechaCorta(x.refActual));
            if (x.refProxima != null) t.append(x.refActual != null ? " · " : "\n    ").append("➡ próxima ").append(fechaCorta(x.refProxima));
            if (x.suspension != null) t.append("\n    ⛔ suspensión ").append(fechaCorta(x.suspension));
            if (x.valor != null) t.append("\n    💲 $ ").append(A54_Dinero.texto(x.valor));
            if (x.periodoDesde != null || x.periodoHasta != null) t.append("\n    📊 período ").append(textoPeriodo(x.periodoDesde, x.periodoHasta));
            filas.add(t.toString());
        }
        Runnable reabrir = () -> historialFacturas(ctx, v, periodo, alCambiar);
        new AlertDialog.Builder(ctx)
                .setTitle("📆 Facturas · " + v.nombre)
                .setItems(filas.toArray(new String[0]), (dd, w) -> {
                    if (w == 0) {
                        reabrir.run();
                        return;
                    }
                    Factura x = fs.get(fs.size() - w);
                    new AlertDialog.Builder(ctx)
                            .setTitle("Factura del " + fecha(x.pago))
                            .setItems(new String[]{"✎ Editar", "🗑 Quitar"}, (d2, w2) -> {
                                if (w2 == 0) {
                                    datosFactura(ctx, "✎ Factura", x, nf -> {
                                        db.delete(TF, "vencimiento_id = ? AND fecha = ?",
                                                new String[]{String.valueOf(v.id), String.valueOf(x.pago)});
                                        guardarFactura(db, v.id, nf, false);
                                        if (alCambiar != null) alCambiar.run();
                                        reabrir.run();
                                    });
                                } else {
                                    db.delete(TF, "vencimiento_id = ? AND fecha = ?",
                                            new String[]{String.valueOf(v.id), String.valueOf(x.pago)});
                                    if (alCambiar != null) alCambiar.run();
                                    reabrir.run();
                                }
                            })
                            .setNegativeButton("Volver", (d2, w2) -> reabrir.run())
                            .show();
                })
                .setPositiveButton("＋ Agregar factura pasada", (dd, w) -> {
                    Factura nueva = new Factura();
                    nueva.pago = fs.isEmpty() ? hoy() : fs.get(0).pago;
                    datosFactura(ctx, "＋ Factura pasada", nueva, nf -> {
                        guardarFactura(db, v.id, nf, false);
                        if (alCambiar != null) alCambiar.run();
                        reabrir.run();
                    });
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    /** ⭐ (24-dic, BD v47) "15/11/2026 – 14/12/2026"; un extremo vacío se ve con "…". */
    static String textoPeriodo(Integer desde, Integer hasta) {
        return (desde == null ? "…" : fecha(desde)) + " – " + (hasta == null ? "…" : fecha(hasta));
    }

    private static String fechaCorta(int f) {
        return String.format(Locale.ROOT, "%02d/%02d", f % 100, (f / 100) % 100);
    }

    // ─────────────────────────────────────────────
    //  ⭐ (30-nov, Jorge, fase 2b) Sugerencia desde la historia de pagos de la cuenta.
    //  Pagos = valores positivos de la cuenta (en el pasivo el pago la acerca a cero) cuya
    //  descripción dice "pago" o "abono" (deja fuera ajustes y traslados), en el período abierto y
    //  en el historial de períodos cerrados. Con los últimos 6:
    //   - periodicidad = mediana de los días entre pagos, llevada a 1, 2, 3, 6 o 12 meses;
    //   - día = el más temprano de los pagos (circular, para que 30 y 2 queden juntos), sin los
    //     atípicos (a más de 7 días de la mediana), menos la holgura → nunca después del pago real;
    //   - próximo = el último pago llevado a ese día, más un período.
    //  Probado sobre la base de Jorge (30-nov): Agua bimestral día 1; TC Nu día 15; Davibank día 2.
    // ─────────────────────────────────────────────

    static class Sugerencia {
        List<LocalDate> pagos = new ArrayList<>();
        int periodo, dia, proxima;
        long mediana;
        boolean antigua;
    }

    static Sugerencia sugerir(SQLiteDatabase db, long cuentaId, int holgura) {
        String f = A12_InventarioHelper.SQL_FECHA_LINEA;
        String sql = "SELECT f FROM ("
                + "SELECT " + f + " AS f, t.c5_Valor AS v, LOWER(IFNULL(t.c6_Descripcion, '')) AS d FROM transacciones t"
                + " WHERE t.cuenta_id = ? AND t.c1_Documento <> '0'"
                + " UNION ALL SELECT " + f.replace("t.", "h.") + ", h.c5_Valor, LOWER(IFNULL(h.c6_Descripcion, ''))"
                + " FROM historial h WHERE h.cuenta_id = ?)"
                + " WHERE v > 0 AND (d LIKE '%pago%' OR d LIKE '%abono%') AND f BETWEEN 19000101 AND 21001231"
                + " ORDER BY f";
        java.util.TreeSet<Integer> todas = new java.util.TreeSet<>();
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(cuentaId), String.valueOf(cuentaId)})) {
            while (c.moveToNext()) todas.add(c.getInt(0));
        } catch (Exception e) {
            return null;
        }
        if (todas.size() < 3) return null;
        List<Integer> l = new ArrayList<>(todas);
        Sugerencia s = new Sugerencia();
        for (int i = Math.max(0, l.size() - 6); i < l.size(); i++) s.pagos.add(aFecha(l.get(i)));
        List<Long> brechas = new ArrayList<>();
        for (int i = 1; i < s.pagos.size(); i++) brechas.add(ChronoUnit.DAYS.between(s.pagos.get(i - 1), s.pagos.get(i)));
        java.util.Collections.sort(brechas);
        s.mediana = brechas.get(brechas.size() / 2);
        s.periodo = 1;
        for (int p : PERIODOS) if (Math.abs(p * 30.44 - s.mediana) < Math.abs(s.periodo * 30.44 - s.mediana)) s.periodo = p;
        // referencia circular que minimiza la distancia a todos los días
        int mejorRef = 1;
        long mejorSuma = Long.MAX_VALUE;
        for (int r = 1; r <= 31; r++) {
            long suma = 0;
            for (LocalDate d : s.pagos) suma += Math.abs(desfase(d.getDayOfMonth(), r));
            if (suma < mejorSuma) {
                mejorSuma = suma;
                mejorRef = r;
            }
        }
        List<Integer> des = new ArrayList<>();
        for (LocalDate d : s.pagos) des.add(desfase(d.getDayOfMonth(), mejorRef));
        List<Integer> orden = new ArrayList<>(des);
        java.util.Collections.sort(orden);
        int med = orden.get(orden.size() / 2);
        int temprano = Integer.MAX_VALUE;
        for (int o : des) if (Math.abs(o - med) <= 7 && o < temprano) temprano = o;
        s.dia = Math.floorMod(mejorRef + temprano - Math.max(0, holgura) - 1, 30) + 1;
        LocalDate u = s.pagos.get(s.pagos.size() - 1);
        LocalDate ancla = null;
        for (int k = -1; k <= 1; k++) {
            LocalDate c = conDia(u.withDayOfMonth(1).plusMonths(k), s.dia);
            if (ancla == null || Math.abs(ChronoUnit.DAYS.between(u, c)) < Math.abs(ChronoUnit.DAYS.between(u, ancla))) ancla = c;
        }
        s.proxima = aEntero(conDia(ancla.withDayOfMonth(1).plusMonths(s.periodo), s.dia));
        s.antigua = ChronoUnit.DAYS.between(u, LocalDate.now()) > 3L * 31 * s.periodo;
        return s;
    }

    private static int desfase(int dia, int ref) {
        return Math.floorMod(dia - ref + 15, 30) - 15;
    }

    private static LocalDate conDia(LocalDate primeroDelMes, int dia) {
        return primeroDelMes.withDayOfMonth(Math.min(dia, primeroDelMes.lengthOfMonth()));
    }

    /** Ventana con la sugerencia; "Aplicar" entrega periodicidad y fecha. */
    interface AlAplicar { void aplicar(int periodo, int fecha); }

    static void mostrarSugerencia(Context ctx, Long cuentaId, String cuenta, int holgura, AlAplicar alAplicar) {
        if (cuentaId == null) {
            A1BASES.A47_Aviso.makeText(ctx, "Primero escoge la cuenta del vencimiento.", Toast.LENGTH_LONG).show();
            return;
        }
        Sugerencia s = sugerir(abrir(ctx), cuentaId, holgura);
        if (s == null) {
            new AlertDialog.Builder(ctx).setTitle("📊 " + cuenta)
                    .setMessage("No hay suficientes pagos en la historia (al menos 3 valores positivos con"
                            + " \"pago\" o \"abono\" en la descripción).")
                    .setPositiveButton("Entendido", null).show();
            return;
        }
        StringBuilder p = new StringBuilder();
        for (LocalDate d : s.pagos) p.append(p.length() == 0 ? "" : ", ").append(d.getDayOfMonth()).append("/").append(d.getMonthValue());
        String msg = "Pagos recientes: " + p
                + "\n\nCada ~" + s.mediana + " días → " + periodoTx(s.periodo)
                + "\nDía sugerido: " + s.dia + " (el pago más temprano menos " + holgura + " día(s) de holgura)"
                + "\nPróximo vencimiento: " + fecha(s.proxima)
                + (s.antigua ? "\n\n⚠ El último pago es antiguo: la sugerencia puede no estar vigente." : "");
        new AlertDialog.Builder(ctx).setTitle("📊 Sugerencia · " + cuenta)
                .setMessage(msg)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Aplicar", (dd, w) -> alAplicar.aplicar(s.periodo, s.proxima))
                .show();
    }

    // ─────────────────────────────────────────────
    //  Lista
    // ─────────────────────────────────────────────

    // ⭐ (24-dic, Jorge) Dos formas de ver la lista, recordadas en SharedPreferences:
    //  agrupar: false = todo junto (por defecto) / true = por categoría (PASIVO, ACTIVO…);
    //  az: false = por vencimiento, la fecha más cercana arriba (por defecto) / true = A-Z.
    private static final String PREF_ORDEN = "vencimientos_orden";

    private static void ordenar(Context ctx, List<V> lista) {
        android.content.SharedPreferences sp = ctx.getSharedPreferences(PREF_ORDEN, Context.MODE_PRIVATE);
        boolean agrupar = sp.getBoolean("agrupar", false), az = sp.getBoolean("az", false);
        java.text.Collator col = java.text.Collator.getInstance(new Locale("es"));
        col.setStrength(java.text.Collator.PRIMARY); // sin mayúsculas ni tildes
        java.util.Comparator<V> porNombre = (a, b) -> col.compare(a.nombre, b.nombre);
        java.util.Comparator<V> porFecha = (a, b) -> Integer.compare(a.fecha, b.fecha);
        java.util.Comparator<V> dentro = az ? porNombre.thenComparing(porFecha) : porFecha.thenComparing(porNombre);
        if (agrupar) {
            // mismo orden de grupos que leer(): Pasivo, Activo, el resto, Sin cuenta
            java.util.Comparator<V> grupo = java.util.Comparator.comparingInt((V v) -> "Pasivo".equals(v.clase) ? 0
                    : "Activo".equals(v.clase) ? 1 : v.clase.isEmpty() ? 9 : 2);
            java.util.Collections.sort(lista, grupo.thenComparing(v -> v.clase).thenComparing(dentro));
        } else {
            java.util.Collections.sort(lista, dentro);
        }
    }

    public static void mostrar(Context ctx) {
        SQLiteDatabase db = abrir(ctx);
        List<V> lista = leer(db);
        ordenar(ctx, lista);
        android.content.SharedPreferences spOrden = ctx.getSharedPreferences(PREF_ORDEN, Context.MODE_PRIVATE);
        final boolean agrupar = spOrden.getBoolean("agrupar", false), az = spOrden.getBoolean("az", false);
        int hoy = hoy();
        float d = ctx.getResources().getDisplayMetrics().density;

        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), 0);
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(caja);

        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle("⏰ Vencimientos")
                .setView(scroll)
                .setNegativeButton("Cerrar", null)
                // ⭐ (4-dic, Jorge) hora del aviso configurable y prueba inmediata
                .setNeutralButton("🔔 Aviso " + A44_AvisosVencimientos.horaTexto(ctx), (dd, w) -> configurarAviso(ctx))
                .create();
        dialogo.setOnDismissListener(x -> refrescarIndicador(ctx));

        int nVencidos = 0, nProximos = 0, nPagados = 0;
        for (V v : lista) {
            if (pagado(db, v)) { nPagados++; continue; } // ⭐ (10-dic, Jorge)
            int est = estado(v, hoy);
            if (est == 2) nVencidos++;
            if (est == 1) nProximos++;
        }
        TextView resumen = new TextView(ctx);
        resumen.setTextColor(Color.parseColor("#1F3FA6"));
        resumen.setPadding(0, 0, 0, (int) (6 * d));
        resumen.setText(lista.isEmpty()
                ? "Aún no hay vencimientos. Agrega el primero con ＋."
                // ⭐ (2-dic, Jorge) "pendientes" = los que aún no vencen; los vencidos aparte.
                : (nVencidos > 0 ? "🔴 " + nVencidos + " vencido(s)" : "✓ Ninguno vencido por ahora")
                + "  ·  " + (lista.size() - nVencidos - nPagados) + " pendiente(s)"
                + (nPagados > 0 ? "  ·  " + nPagados + " pagado(s)" : "")
                + "\nToca uno para ver su información; otra vez para abrirlo.");
        caja.addView(resumen);
        // ⭐ (4-dic, BD v42) 📝 pasos marcados que aún falta registrar en la contabilidad
        A45_RegistroVencimientos.sincronizar(ctx); // ⭐ (fase 3) cierra los 📝 ya guardados en F1
        List<Object[]> pend = porRegistrar(db);
        if (!pend.isEmpty()) {
            TextView pr = new TextView(ctx);
            pr.setText("📝 Por registrar (" + pend.size() + "): toca uno para armarlo en F1");
            pr.setTextColor(Color.parseColor("#0D47A1"));
            pr.setTypeface(Typeface.DEFAULT_BOLD);
            caja.addView(pr);
            // ⭐ (6-dic, fase 2) cada pendiente abre el registro: valores → borrador en F1 › Nuevo
            for (Object[] p : pend) {
                boolean enB = A45_RegistroVencimientos.enBorrador(ctx, (Long) p[0], (String) p[1], (Integer) p[2]);
                TextView f = opcion(ctx, "📝 " + p[3] + (enB ? "  ·  en borrador de F1 › Nuevo" : ""));
                GradientDrawable gp = new GradientDrawable();
                gp.setCornerRadius(10 * d);
                gp.setColor(Color.parseColor("#BBDEFB"));
                gp.setStroke((int) d, Color.parseColor("#1565C0"));
                f.setBackground(gp);
                f.setOnClickListener(x -> {
                    dialogo.dismiss();
                    A45_RegistroVencimientos.registrar(ctx, (Long) p[0], (String) p[1], (Integer) p[2]);
                });
                caja.addView(f);
            }
        }
        // ⭐ (10-dic, build 203, Jorge) sin sección 🔎: el conflicto se resuelve al activar 📎; aquí solo
        // se marcan solos los registros libres claros.
        detectarLibres(ctx, db);
        // ⭐ (4-dic, Jorge) filtro arriba: buscar un vencimiento sin recorrer la lista
        if (!lista.isEmpty()) caja.addView(A43_FiltroLista.crear(ctx, caja, "Filtrar vencimientos"));
        // ⭐ (2-dic, Jorge) "＋ Nuevo vencimiento" al comienzo de la lista
        TextView nuevo = opcion(ctx, "＋ Nuevo vencimiento");
        nuevo.setOnClickListener(x -> {
            dialogo.dismiss();
            // ⭐ (1-dic, Jorge) Primero la categoría: define el tipo y filtra las cuentas.
            new AlertDialog.Builder(ctx)
                    .setTitle("＋ Nuevo vencimiento: categoría")
                    .setItems(new String[]{"PASIVO  (tarjetas, servicios)", "ACTIVO  (inversiones)"},
                            (dd, w) -> formulario(ctx, null, w == 0 ? "Pasivo" : "Activo"))
                    .setNegativeButton("Cancelar", (dd, w) -> mostrar(ctx))
                    .show();
        });
        caja.addView(nuevo);
        // ⭐ (24-dic, Jorge) botones de orden: cada uno cambia a la otra forma y vuelve a abrir la lista
        if (lista.size() > 1) {
            LinearLayout filaOrden = new LinearLayout(ctx);
            filaOrden.setBaselineAligned(false);
            // (24-dic, Jorge) cada botón muestra la opción a la que se pasa, no la actual
            Button btGrupo = boton(ctx, agrupar ? "📋 Todo junto" : "📂 Por categoría");
            Button btOrden = boton(ctx, az ? "📅 Por vencimiento" : "🔤 A-Z");
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp2.setMargins((int) (6 * d), 0, 0, 0);
            btGrupo.setLayoutParams(lp1);
            btOrden.setLayoutParams(lp2);
            btGrupo.setOnClickListener(x -> {
                spOrden.edit().putBoolean("agrupar", !agrupar).apply();
                dialogo.setOnDismissListener(null);
                dialogo.dismiss();
                mostrar(ctx);
            });
            btOrden.setOnClickListener(x -> {
                spOrden.edit().putBoolean("az", !az).apply();
                dialogo.setOnDismissListener(null);
                dialogo.dismiss();
                mostrar(ctx);
            });
            filaOrden.addView(btGrupo);
            filaOrden.addView(btOrden);
            caja.addView(filaOrden);
        }

        String claseActual = null, subActual = null;
        A43_FiltroLista.Plegables plegables = new A43_FiltroLista.Plegables(); // ⭐ (1-ene-2027)
        for (V v : lista) {
            String clase = v.clase.isEmpty() ? "Sin cuenta" : v.clase;
            if (agrupar && !clase.equals(claseActual)) {
                TextView h = new TextView(ctx);
                h.setText(clase.toUpperCase(Locale.ROOT));
                h.setTextSize(16);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setTextColor(Color.parseColor("#4A148C"));
                h.setPadding(0, (int) (10 * d), 0, (int) (2 * d));
                A43_FiltroLista.encabezado(h);
                caja.addView(h);
                claseActual = clase;
                subActual = null;
            }
            if (false) { // (2-dic, Jorge) sin subtítulos: dentro de la categoría, por fecha; el tipo va en la fila
                TextView h = new TextView(ctx);
                h.setText("  " + v.subcategoria);
                h.setTextSize(14);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setTextColor(Color.parseColor("#1F3FA6"));
                caja.addView(h);
                subActual = v.subcategoria;
            }
            int est = estado(v, hoy);
            // ⭐ (10-dic, Jorge) la fila refleja los pasos ya hechos del período
            String estP = v.esUnico() ? null : estadoPaso(db, v.id, "PAGO", v.fecha);
            String estT = v.esUnico() ? null : estadoPaso(db, v.id, "TRASLADO", v.fecha);
            boolean pagadoV = estP != null;
            if (pagadoV) est = 0;
            long dias = ChronoUnit.DAYS.between(aFecha(hoy), aFecha(v.fecha));
            String cuando = pagadoV ? "pagado" : dias == 0 ? "hoy" : dias == 1 ? "mañana" : dias > 1 ? "en " + dias + " días"
                    : "vencido hace " + (-dias) + " día(s)";
            StringBuilder t = new StringBuilder();
            t.append(pagadoV ? "✔ " : est == 2 ? "🔴 " : dias == 0 ? "🟠 HOY · " : dias == 1 ? "🟠 MAÑANA · " : est == 1 ? "🟡 " : "")
                    .append(v.nombre);
            if (!v.cuenta.isEmpty()) t.append("  ·  ").append(v.cuenta);
            if (!v.subcategoria.isEmpty()) t.append("  (").append(v.subcategoria).append(")");
            t.append("\n📅 ").append(v.confirmada ? "" : "≈ ").append(fecha(v.fecha))
                    .append(v.confirmada ? "" : " estimada").append(" (").append(cuando).append(")  ·  ")
                    .append(v.esUnico() ? "Inversión" : periodoTx(v.periodo) + ", día " + v.dia);
            // ⭐ (2-dic, BD v39) suspensión de la factura: el límite si se pasa el pago oportuno
            if (!pagadoV && v.suspension != null && v.suspension >= v.fecha) {
                long ds = ChronoUnit.DAYS.between(aFecha(hoy), aFecha(v.suspension));
                t.append("\n⛔ Suspensión ").append(fecha(v.suspension));
                if (est == 2) t.append(ds > 0 ? " (en " + ds + " día(s))" : ds == 0 ? " (HOY)" : " (pasó)");
            }
            // ⭐ (20-dic, Jorge, BD v46) valor a pagar (de la factura) o estimado
            if (!v.esUnico() && v.valorAPagar() != null) {
                t.append("\n💲 ").append(v.valorFactura != null ? "A pagar $ " + A54_Dinero.texto(v.valorFactura)
                        : "≈ $ " + A54_Dinero.texto(v.valorEstimado) + " (estimado)");
            }
            // ⭐ (24-dic, Jorge, BD v47) período de consumo o de corte de la factura actual
            if (v.periodoDesde != null || v.periodoHasta != null) {
                t.append("\n📊 Período ").append(textoPeriodo(v.periodoDesde, v.periodoHasta));
            }
            if (pagadoV) {
                t.append("\n✔ Pagado · ").append("REGISTRADO".equals(estP) ? "registrado"
                        : esLibre(db, v.id, v.fecha) ? "falta tu registro (📎)" : "📝 por registrar");
            } else if (estT != null) {
                t.append("\n✅ Trasladado · falta pagar");
            } else if (v.aviso > 0 || !v.nota.isEmpty()) {
                t.append("\n⏰ ");
                if (v.aviso > 0) t.append("Desde el ").append(fecha(aEntero(aFecha(v.fecha).minusDays(v.aviso)))).append(": ");
                t.append(v.nota.isEmpty() ? (v.esUnico() ? "analizar la renovación" : "preparar el pago") : v.nota);
            }
            TextView fila = opcion(ctx, t.toString());
            A43_FiltroLista.fila(fila, clase + " " + t);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(10 * d);
            // ⭐ (1-dic) hoy y mañana en naranja, más fuerte que el resto del aviso previo
            boolean cerca = est == 1 && (dias == 0 || dias == 1);
            g.setColor(Color.parseColor(est == 2 ? "#EF9A9A" : cerca ? "#FFB74D" : est == 1 ? "#FFE082" : "#C5E1A5"));
            g.setStroke((int) ((cerca ? 2 : 1) * d), Color.parseColor(est == 2 ? "#C62828" : cerca ? "#E65100"
                    : est == 1 ? "#F9A825" : "#7CB342"));
            if (pagadoV) { // ⭐ (10-dic, Jorge) pagado: color neutro, ya no es una alerta
                g.setColor(Color.parseColor("#CFD8DC"));
                g.setStroke((int) d, Color.parseColor("#607D8B"));
            }
            fila.setBackground(g);
            // ⭐ (1-ene-2027, Jorge) una línea por vencimiento (ícono + nombre); toque = desplegar,
            // segundo toque = abrir la edición (1-dic: directo a la edición, con todas las acciones)
            String corto = t.substring(0, t.indexOf("  ·  ") > 0 ? t.indexOf("  ·  ") : t.indexOf("\n") > 0
                    ? t.indexOf("\n") : t.length()) + "  ▸";
            plegables.agregar(fila, corto, t.toString(), () -> {
                dialogo.dismiss();
                formulario(ctx, v);
            });
            caja.addView(fila);
        }

        dialogo.show();
    }

    private static void acciones(Context ctx, V v) {
        String[] op = {"✔ Cumplido", "📅 Corregir la fecha de " + (v.esUnico() ? "vencimiento" : "este mes"),
                "✎ Editar", "🗑 Eliminar", "📊 Recalcular desde la historia de pagos"};
        new AlertDialog.Builder(ctx)
                .setTitle(v.nombre + " · " + fecha(v.fecha))
                .setItems(op, (dd, w) -> {
                    if (w == 0) cumplir(ctx, v);
                    else if (w == 1) elegirFecha(ctx, v.fecha, f -> {
                        abrir(ctx).execSQL("UPDATE " + T + " SET fecha_proxima = ? WHERE vencimiento_id = ?",
                                new Object[]{f, v.id});
                        A1BASES.A47_Aviso.makeText(ctx, v.nombre + ": " + fecha(f), Toast.LENGTH_SHORT).show();
                        mostrar(ctx);
                    }, () -> mostrar(ctx));
                    else if (w == 2) formulario(ctx, v);
                    else if (w == 3) confirmarEliminar(ctx, v);
                    else {
                        mostrarSugerencia(ctx, v.cuentaId, v.cuenta.isEmpty() ? v.nombre : v.cuenta, v.holgura, (per, f) -> {
                            abrir(ctx).execSQL("UPDATE " + T + " SET periodo_meses = ?, fecha_proxima = ?, dia_habitual = ?,"
                                    + " tipo = 'MENSUAL' WHERE vencimiento_id = ?",
                                    new Object[]{per, f, aFecha(f).getDayOfMonth(), v.id});
                            A1BASES.A47_Aviso.makeText(ctx, v.nombre + ": " + periodoTx(per) + ", próximo " + fecha(f), Toast.LENGTH_LONG).show();
                            mostrar(ctx);
                        });
                    }
                })
                .setNegativeButton("Volver", (dd, w) -> mostrar(ctx))
                .setOnCancelListener(dd -> mostrar(ctx))
                .show();
    }

    /**
     * ⭐ (6-dic, Jorge, fase 3) Al quedar registrado el pago del período, el vencimiento pasa solo
     * al siguiente (igual que "✔ Cumplido": fecha estimada ≈, se corrige con la factura). Solo si
     * sigue en ese período (si ya se pasó a mano, no se toca). Devuelve la nueva fecha o 0.
     */
    static int avanzarTrasRegistro(SQLiteDatabase db, long vid, int fechaPeriodo) {
        for (V v : leer(db)) {
            if (v.id != vid) continue;
            if (v.esUnico() || v.fecha != fechaPeriodo) return 0;
            int sig = estimarSiguiente(db, v.id, v.fecha, v.periodo);
            db.execSQL("UPDATE " + T + " SET fecha_proxima = ?, ultimo_cumplido = ?, fecha_confirmada = 0 WHERE vencimiento_id = ?",
                    new Object[]{sig, hoy(), v.id});
            return sig;
        }
        return 0;
    }

    private static void cumplir(Context ctx, V v) {
        SQLiteDatabase db = abrir(ctx);
        if (!v.esUnico()) {
            int sig = estimarSiguiente(db, v.id, v.fecha, v.periodo);
            db.execSQL("UPDATE " + T + " SET fecha_proxima = ?, ultimo_cumplido = ?, fecha_confirmada = 0 WHERE vencimiento_id = ?",
                    new Object[]{sig, hoy(), v.id});
            A1BASES.A47_Aviso.makeText(ctx, "✔ " + v.nombre + ": fecha vencida. Próximo: " + fecha(sig) + " (corrígelo con la factura).",
                    Toast.LENGTH_LONG).show();
            mostrar(ctx);
            return;
        }
        new AlertDialog.Builder(ctx)
                .setTitle("✔ " + v.nombre)
                .setMessage("¿Qué pasó con la inversión?")
                .setPositiveButton("🔁 Se renovó", (dd, w) -> renovar(ctx, v))
                .setNeutralButton("✔ Se cerró", (dd, w) -> {
                    db.execSQL("UPDATE " + T + " SET activo = 0, ultimo_cumplido = ? WHERE vencimiento_id = ?",
                            new Object[]{hoy(), v.id});
                    A1BASES.A47_Aviso.makeText(ctx, "✔ " + v.nombre + ": cerrada, sale de la lista.", Toast.LENGTH_LONG).show();
                    mostrar(ctx);
                })
                .setNegativeButton("Cancelar", (dd, w) -> mostrar(ctx))
                .show();
    }

    /**
     * ⭐ (30-nov, Jorge) Renovación de una inversión: plazo de 90, 180 o 360 días contados desde el
     * vencimiento (la fecha nueva se calcula sola), otra fecha, o cambio de destino (otra entidad o
     * cuenta, con su nueva fecha).
     */
    private static void renovar(Context ctx, V v) {
        String[] op = {"90 días", "180 días", "360 días", "📅 Otra fecha", "🔀 Cambió de destino (otra entidad)"};
        new AlertDialog.Builder(ctx)
                .setTitle("🔁 " + v.nombre + ": nuevo plazo")
                .setItems(op, (dd, w) -> {
                    if (w <= 2) {
                        int dias = w == 0 ? 90 : w == 1 ? 180 : 360;
                        guardarRenovacion(ctx, v, v.cuentaId, aEntero(aFecha(v.fecha).plusDays(dias)));
                    } else if (w == 3) {
                        elegirFecha(ctx, v.fecha, f -> guardarRenovacion(ctx, v, v.cuentaId, f), () -> mostrar(ctx));
                    } else {
                        elegirCuenta(ctx, "Activo", (id, n) -> elegirFecha(ctx, v.fecha,
                                f -> guardarRenovacion(ctx, v, id, f), () -> mostrar(ctx)));
                    }
                })
                .setNegativeButton("Cancelar", (dd, w) -> mostrar(ctx))
                .show();
    }

    private static void guardarRenovacion(Context ctx, V v, Long cuentaId, int f) {
        abrir(ctx).execSQL("UPDATE " + T + " SET fecha_proxima = ?, cuenta_id = ?, ultimo_cumplido = ? WHERE vencimiento_id = ?",
                new Object[]{f, cuentaId, hoy(), v.id});
        A1BASES.A47_Aviso.makeText(ctx, "🔁 " + v.nombre + ": nuevo vencimiento " + fecha(f), Toast.LENGTH_LONG).show();
        mostrar(ctx);
    }

    private static void confirmarEliminar(Context ctx, V v) {
        new AlertDialog.Builder(ctx)
                .setTitle("🗑 Eliminar vencimiento")
                .setMessage("¿Eliminar \"" + v.nombre + "\"? La cuenta y sus registros no cambian.")
                .setNegativeButton("Cancelar", (dd, w) -> mostrar(ctx))
                .setPositiveButton("Eliminar", (dd, w) -> {
                    abrir(ctx).delete(T, "vencimiento_id = ?", new String[]{String.valueOf(v.id)});
                    mostrar(ctx);
                })
                .show();
    }

    // ─────────────────────────────────────────────
    //  Nuevo / editar
    // ─────────────────────────────────────────────

    private static void formulario(Context ctx, V original) {
        formulario(ctx, original, null);
    }

    /**
     * @param claseNueva para un vencimiento nuevo, la categoría escogida ("Pasivo"/"Activo"); en la
     *                   edición se toma de la cuenta. ⭐ (1-dic, Jorge) La categoría va de título, fija el
     *                   tipo y filtra las cuentas (en Pasivo no puede quedar una cuenta del Activo).
     */
    private static void formulario(Context ctx, V original, String claseNueva) {
        float d = ctx.getResources().getDisplayMetrics().density;
        final boolean nuevo = original == null;
        final V v = nuevo ? new V() : original;
        if (nuevo) {
            boolean activo = "Activo".equalsIgnoreCase(claseNueva);
            v.tipo = activo ? "UNICO" : "MENSUAL";
            v.fecha = hoy();
            v.aviso = activo ? 2 : 1;
            v.nota = "";
            v.cuenta = "";
        }
        final String claseFija = nuevo ? (claseNueva == null ? "" : claseNueva) : claseDe(ctx, v.cuentaId);

        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), 0);
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(caja);

        EditText nombre = new EditText(ctx);
        nombre.setHint("Nombre (p. ej. Claro, Tarjeta Nu, CDT Banco X)");
        nombre.setSingleLine(true);
        nombre.setTextSize(20);                 // ⭐ (1-dic) el nombre, una sola vez y arriba
        nombre.setTypeface(Typeface.DEFAULT_BOLD);
        if (!nuevo) nombre.setText(v.nombre);
        // ⭐ (1-dic, Jorge) Subtítulo con el tipo cuando la categoría deja una sola opción.
        TextView subtitulo = new TextView(ctx);
        subtitulo.setTextColor(Color.parseColor("#4A148C"));
        subtitulo.setTypeface(Typeface.DEFAULT_BOLD);
        caja.addView(nombre);   // ⭐ (2-dic, Jorge) el nombre va primero, después de la categoría
        caja.addView(subtitulo);
        // ⭐ (1-dic, Jorge) Acciones arriba de la edición. Todo cambia dentro de este diálogo: se
        // cierra solo con Cancelar (sin guardar) o Guardar.
        final AlertDialog[] dlg = new AlertDialog[1];
        final Button[] acc = new Button[3]; // fecha vencida, corregir fecha, eliminar
        final Button[] facturasBtRef = new Button[1];
        if (!nuevo) {
            LinearLayout fila1 = new LinearLayout(ctx);
            fila1.setBaselineAligned(false);
            Button vencidaBt = boton(ctx, "✔ Fecha vencida");
            Button corregirBt = boton(ctx, v.esUnico() ? "📅 Corregir\nfecha" : "🧾 Pago\noportuno");
            fila1.addView(vencidaBt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.4f));
            fila1.addView(corregirBt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            LinearLayout fila2 = new LinearLayout(ctx);
            fila2.setBaselineAligned(false);
            Button historialBt = boton(ctx, "💳 Historial\nde pagos");
            fila2.addView(historialBt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            // ⭐ (2-dic, BD v38) fechas reales de las facturas (solo periódicos)
            Button facturasBt = boton(ctx, "📆 Historial\nde facturas");
            if (!v.esUnico()) fila2.addView(facturasBt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            facturasBtRef[0] = facturasBt;
            for (Button bt : new Button[]{vencidaBt, corregirBt, historialBt, facturasBt}) {
                ((LinearLayout.LayoutParams) bt.getLayoutParams()).setMargins((int) (2 * d), (int) (2 * d), (int) (2 * d), (int) (2 * d));
            }
            caja.addView(fila1);
            caja.addView(fila2);
            acc[0] = vencidaBt;
            acc[1] = corregirBt;
            historialBt.setOnClickListener(x -> historialPagos(ctx, v.cuentaId, v.cuenta.isEmpty() ? v.nombre : v.cuenta));
        }

        RadioGroup tipo = new RadioGroup(ctx);
        RadioButton mensual = new RadioButton(ctx);
        mensual.setText("Periódico (tarjeta, servicio)");
        mensual.setId(View.generateViewId());
        RadioButton unico = new RadioButton(ctx);
        unico.setText("Inversión de vencimiento único (CDT, ahorro fijo)");
        unico.setId(View.generateViewId());
        tipo.addView(mensual);
        tipo.addView(unico);
        tipo.check(v.esUnico() ? unico.getId() : mensual.getId());
        caja.addView(tipo);

        // ⭐ (30-nov) periodicidad del periódico: toca para cambiarla
        final int[] periodo = {nuevo ? 1 : v.periodo};
        Button periodoBt = boton(ctx, "");
        caja.addView(periodoBt);
        Button fechaBt = boton(ctx, "");
        caja.addView(fechaBt);
        Button cuentaBt = boton(ctx, "");
        caja.addView(cuentaBt);
        // ⭐ (4-dic, Jorge, BD v41) Cómo se paga (solo periódicos): a la vista y modificable.
        Button pagoBt = boton(ctx, "");
        caja.addView(pagoBt);
        Button bolsilloBt = boton(ctx, "");
        caja.addView(bolsilloBt);
        Button cuenta2Bt = boton(ctx, "");
        caja.addView(cuenta2Bt);
        // ⭐ (20-dic, Jorge, BD v46) valor estimado (opcional) para todos los períodos; el real se
        // escribe en la factura de cada período (🧾 Pago oportuno).
        final Long[] estimado = {nuevo ? null : v.valorEstimado};
        Button estimadoBt = boton(ctx, "");
        caja.addView(estimadoBt);
        // ⭐ (4-dic, Jorge, BD v42) Pasos de este período (solo periódicos ya guardados): cada uno
        // queda marcado al tocarlo; "Ya pagué" no pasa el período (decisión b de Jorge).
        LinearLayout pasosFila = new LinearLayout(ctx);
        pasosFila.setOrientation(LinearLayout.HORIZONTAL);
        Button trasladoBt = boton(ctx, "");
        Button pagadoBt = boton(ctx, "");
        for (Button b : new Button[]{trasladoBt, pagadoBt}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins((int) (2 * d), (int) (4 * d), (int) (2 * d), (int) (4 * d));
            b.setLayoutParams(lp);
            pasosFila.addView(b);
        }
        caja.addView(pasosFila);
        Button libreBt = boton(ctx, ""); // ⭐ (10-dic, Jorge) 📎 esta vez lo registro yo
        caja.addView(libreBt);
        Button registrosBt = boton(ctx, "✅ Registros por período"); // ⭐ (6-dic, fase 3)
        caja.addView(registrosBt);

        TextView avisoTx = new TextView(ctx);
        avisoTx.setText("Días de aviso previo:");
        avisoTx.setPadding(0, (int) (8 * d), 0, 0);
        caja.addView(avisoTx);
        EditText aviso = new EditText(ctx);
        aviso.setInputType(InputType.TYPE_CLASS_NUMBER);
        aviso.setText(String.valueOf(v.aviso));
        caja.addView(aviso);

        TextView holguraTx = new TextView(ctx);
        holguraTx.setText("Días de holgura para la sugerencia:");
        caja.addView(holguraTx);
        EditText holgura = new EditText(ctx);
        holgura.setInputType(InputType.TYPE_CLASS_NUMBER);
        holgura.setText(String.valueOf(nuevo ? 1 : v.holgura));
        caja.addView(holgura);
        Button sugerirBt = boton(ctx, "📊 Sugerir periodicidad y fecha desde la historia de pagos");
        caja.addView(sugerirBt);

        // ⭐ (1-dic, Jorge) El paso previo es un filtro: ofrece los ya escritos en otros
        // vencimientos (suelen repetirse) y deja escribir uno nuevo.
        android.widget.AutoCompleteTextView nota = new android.widget.AutoCompleteTextView(ctx);
        nota.setHint("Paso previo (p. ej. trasladar del bolsillo)");
        nota.setText(v.nota);
        // ⭐ (1-dic, Jorge) Solo los pasos previos de la misma categoría (Pasivo/Activo): uno de
        // inversiones ("Analizar otras rentabilidades") no debe ofrecerse en una obligación.
        final List<String> notasUsadas = new ArrayList<>();
        final Runnable[] cargarNotas = new Runnable[1];
        final String[] claseNotas = {claseFija.isEmpty() ? claseDe(ctx, v.cuentaId) : claseFija};
        cargarNotas[0] = () -> {
            notasUsadas.clear();
            notasUsadas.addAll(notasDeClase(ctx, claseNotas[0]));
            nota.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_dropdown_item_1line, new ArrayList<>(notasUsadas)));
        };
        cargarNotas[0].run();
        nota.setThreshold(1);
        nota.setOnClickListener(x -> { if (!notasUsadas.isEmpty()) nota.showDropDown(); });
        nota.setOnFocusChangeListener((vw, foco) -> { if (foco && !notasUsadas.isEmpty()) nota.post(nota::showDropDown); });
        caja.addView(nota);

        final int[] fecha = {v.fecha};
        final Long[] cuentaId = {v.cuentaId};
        final String[] cuenta = {v.cuenta};
        final boolean[] avisoTocado = {!nuevo};
        final String[] claseCuenta = {claseFija.isEmpty() ? claseDe(ctx, v.cuentaId) : claseFija};
        final boolean[] vencida = {false}; // se aplicó "Fecha vencida" (se guarda con Guardar)
        final boolean[] cerrada = {false}; // inversión que se cerró: sale de la lista al guardar
        final boolean[] confirmada = {nuevo || v.confirmada}; // ⭐ (2-dic) ≈ estimada si false
        // ⭐ (4-dic, BD v41) cuentas de pago, bolsillo y segunda cuenta; un pasivo nuevo arranca
        // con Banco Popular (Jorge: hoy casi todo se paga por ahí)
        final Long[] pagoId = {v.pagoId};
        final String[] pago = {v.pago};
        if (nuevo && "Pasivo".equalsIgnoreCase(claseFija)) {
            try (Cursor c = abrir(ctx).rawQuery("SELECT cuenta_id, Cuenta FROM cuentas WHERE Cuenta = 'Banco Popular' LIMIT 1", null)) {
                if (c.moveToFirst()) {
                    pagoId[0] = c.getLong(0);
                    pago[0] = c.getString(1);
                }
            }
        }
        final Long[] bolsilloId = {v.bolsilloId};
        final String[] bolsillo = {v.bolsillo};
        final Long[] cuenta2Id = {v.cuenta2Id};
        final String[] cuenta2 = {v.cuenta2};
        // ⭐ (2-dic, BD v39) factura escrita en este diálogo (se guarda con Guardar) y de dónde
        // salió la fecha estimada
        final Factura[] facturaPend = {null};
        final String[] aprendido = {""};
        if (!nuevo && !v.confirmada) {
            List<Integer> ps = facturas(abrir(ctx), v.id);
            Integer previo = null;
            for (int pg : ps) if (pg < v.fecha) previo = pg;
            // ⭐ (3-dic, Jorge) Si no sale de la última factura confirmada (p. ej. se tocó "Fecha
            // vencida" dos veces), es una estimación sobre otra estimación: decirlo, no "a mano".
            Estimacion es = previo == null ? null : estimar(abrir(ctx), v.id, previo, v.periodo);
            aprendido[0] = es != null && es.fecha == v.fecha ? "según " + es.origen
                    : "estimada sin factura confirmada del período anterior: carga esa factura";
        }
        Runnable pintar = () -> {
            // ⭐ (1-dic, Jorge) Una sola opción por categoría: Pasivo → periódico, Activo → inversión;
            // entonces el tipo va como subtítulo y no como botón de opción. Sin cuenta, los dos.
            boolean soloPeriodico = "Pasivo".equalsIgnoreCase(claseCuenta[0]);
            boolean soloInversion = "Activo".equalsIgnoreCase(claseCuenta[0]);
            if (soloPeriodico && tipo.getCheckedRadioButtonId() != mensual.getId()) tipo.check(mensual.getId());
            if (soloInversion && tipo.getCheckedRadioButtonId() != unico.getId()) tipo.check(unico.getId());
            boolean esUnico = tipo.getCheckedRadioButtonId() == unico.getId();
            // ⭐ (1-dic, Jorge) "Fecha vencida" en rojo mientras la fecha ya pasó.
            if (acc[0] != null) {
                // ⭐ (2-dic, Jorge) Si aún no vence, no dice "Fecha vencida": es un pago (o una
                // decisión, en inversiones) anticipado.
                boolean yaVencio = fecha[0] < hoy();
                // ⭐ (2-dic, Jorge) tres estados: vencida (rojo), "Hoy se vence" (naranja, como en la
                // lista; activo para pasar al siguiente período tras pagar) o "Aún no se vence"
                // (verde, solo informa; para cambiar la fecha antes está "Fecha de la factura").
                boolean esHoy = fecha[0] == hoy();
                acc[0].setText(yaVencio ? "✔ Fecha vencida" : esHoy ? "🟠 Hoy se vence" : "Aún no se vence");
                acc[0].setEnabled((yaVencio || esHoy) && !cerrada[0]);
                // ⭐ (10-dic, Jorge) concordancia con la lista: con "Ya pagué" marcado en este período
                // el estado es "Pagado" (gris), no vencido.
                boolean pagadoAqui = !nuevo && !esUnico && !vencida[0] && fecha[0] == v.fecha && pagado(abrir(ctx), v);
                if (pagadoAqui && !cerrada[0]) {
                    acc[0].setText("✔ Pagado");
                    GradientDrawable gris = new GradientDrawable();
                    gris.setCornerRadius(10 * d);
                    gris.setColor(Color.parseColor("#CFD8DC"));
                    gris.setStroke((int) (2 * d), Color.parseColor("#607D8B"));
                    acc[0].setBackground(gris);
                    acc[0].setTextColor(Color.BLACK);
                } else if (esHoy && !cerrada[0]) {
                    GradientDrawable naranja = new GradientDrawable();
                    naranja.setCornerRadius(10 * d);
                    naranja.setColor(Color.parseColor("#FFB74D"));
                    naranja.setStroke((int) (2 * d), Color.parseColor("#E65100"));
                    acc[0].setBackground(naranja);
                    acc[0].setTextColor(Color.BLACK);
                } else if (yaVencio && !cerrada[0]) {
                    GradientDrawable rojo = new GradientDrawable();
                    rojo.setCornerRadius(10 * d);
                    rojo.setColor(Color.parseColor("#EF5350"));
                    rojo.setStroke((int) (2 * d), Color.parseColor("#B71C1C"));
                    acc[0].setBackground(rojo);
                    acc[0].setTextColor(Color.WHITE);
                } else {
                    GradientDrawable verde = new GradientDrawable();
                    verde.setCornerRadius(10 * d);
                    verde.setColor(Color.parseColor("#C8E6C9"));
                    verde.setStroke((int) (1 * d), Color.parseColor("#2E7D32"));
                    acc[0].setBackground(verde);
                    acc[0].setTextColor(Color.parseColor("#1B5E20"));
                }
            }
            tipo.setVisibility(soloPeriodico || soloInversion ? View.GONE : View.VISIBLE);
            subtitulo.setVisibility(soloPeriodico || soloInversion ? View.VISIBLE : View.GONE);
            subtitulo.setText(esUnico ? "Inversión de vencimiento único (CDT, ahorro fijo)" : "Periódico (tarjeta, servicio)");
            fechaBt.setText(cerrada[0] ? "✔ Inversión cerrada: sale de la lista al guardar"
                    : esUnico ? "📅 Vence: " + fecha(fecha[0])
                    : confirmada[0] ? "📅 Pago oportuno: " + fecha(fecha[0]) + "  ✓ de la factura"
                            + (suspensionActual(facturaPend[0], v, fecha[0]) != null
                                ? "\n⛔ Suspensión: " + fecha(suspensionActual(facturaPend[0], v, fecha[0])) : "")
                    : "📅 Pago oportuno: ≈ " + fecha(fecha[0]) + " (estimada)"
                            + (aprendido[0].isEmpty() ? "" : "\n   " + aprendido[0])
                            + "\n   Confírmala con 🧾 Pago oportuno cuando llegue la factura"
                    + (vencida[0] ? "\n✔ Aplicado: toca Guardar" : ""));
            cuentaBt.setText("Cuenta: " + (cuenta[0].isEmpty() ? "(ninguna)" : cuenta[0]));
            pagoBt.setText("🏦 Se paga desde: " + (pago[0].isEmpty() ? "(sin asignar)" : pago[0]));
            bolsilloBt.setText("👛 Bolsillo: " + (bolsillo[0].isEmpty()
                    ? "interno del banco (el traslado es solo recordatorio)"
                    : bolsillo[0] + " (el traslado lleva registro)"));
            cuenta2Bt.setText("➕ Segunda cuenta del pago: " + (cuenta2[0].isEmpty() ? "(ninguna)" : cuenta2[0]));
            Long real = facturaPend[0] != null ? facturaPend[0].valor
                    : (!nuevo && fecha[0] == v.fecha ? v.valorFactura : null);
            estimadoBt.setText("💲 Valor estimado (opcional): " + (estimado[0] == null ? "—" : "$ " + A54_Dinero.texto(estimado[0]))
                    + (real != null ? "\n💲 A pagar este período: $ " + A54_Dinero.texto(real) + " (de la factura)"
                    : "\n   El real va en 🧾 Pago oportuno cuando llegue la factura"));
            for (Button b : new Button[]{pagoBt, bolsilloBt, cuenta2Bt, estimadoBt}) b.setVisibility(esUnico ? View.GONE : View.VISIBLE);
            periodoBt.setVisibility(esUnico ? View.GONE : View.VISIBLE);
            // ⭐ (1-dic, Jorge) Sugerencia desde los pagos retirada: los servicios se pagan antes del
            // vencimiento real y la fecha salía muy temprano. Por ahora la fecha es manual (de la
            // factura). El código de sugerir() queda para cuando se aprenda de las facturas.
            sugerirBt.setVisibility(View.GONE);
            holguraTx.setVisibility(View.GONE);
            holgura.setVisibility(View.GONE);
            // ⭐ (1-dic, Jorge) Tipo según la clase de la cuenta: en Pasivo solo "Periódico"; la
            // inversión de vencimiento único queda para el Activo. Sin cuenta, los dos.

            periodoBt.setText("🔁 Periodicidad: " + periodoTx(periodo[0]));
            nota.setHint(esUnico ? "Paso previo (p. ej. analizar la renovación)"
                    : "Paso previo (p. ej. trasladar del bolsillo)");
        };
        pintar.run();
        aviso.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { avisoTocado[0] = true; }
            @Override public void afterTextChanged(Editable s) { }
        });
        tipo.setOnCheckedChangeListener((g, id) -> {
            if (!avisoTocado[0]) {
                aviso.setText(id == unico.getId() ? "2" : "1");
                avisoTocado[0] = false;
            }
            pintar.run();
        });
        // ⭐ (2-dic, BD v39) En periódicos la fecha se escribe con las fechas de la factura.
        final Runnable abrirFactura = () -> {
            Factura ini = facturaPend[0];
            if (ini == null && !nuevo && confirmada[0]) ini = facturaDe(abrir(ctx), v.id, fecha[0]);
            if (ini == null) {
                ini = new Factura();
                ini.pago = fecha[0];
            }
            datosFactura(ctx, "🧾 Factura · " + (nombre.getText().toString().trim().isEmpty() ? "nueva"
                    : nombre.getText().toString().trim()), ini, f -> {
                facturaPend[0] = f;
                fecha[0] = f.pago;
                confirmada[0] = true;
                pintar.run();
            });
        };
        fechaBt.setOnClickListener(x -> {
            if (tipo.getCheckedRadioButtonId() != unico.getId()) {
                abrirFactura.run();
                return;
            }
            elegirFecha(ctx, fecha[0], f -> {
                fecha[0] = f;
                confirmada[0] = true;
                pintar.run();
            }, null);
        });
        periodoBt.setOnClickListener(x -> new AlertDialog.Builder(ctx)
                .setTitle("Periodicidad")
                .setItems(PERIODOS_TX, (dd, w) -> {
                    periodo[0] = PERIODOS[w];
                    pintar.run();
                })
                .show());
        sugerirBt.setOnClickListener(x -> {
            int h;
            try {
                h = Integer.parseInt(holgura.getText().toString().trim());
            } catch (NumberFormatException ex) {
                h = 1;
            }
            mostrarSugerencia(ctx, cuentaId[0], cuenta[0], h, (per, f) -> {
                periodo[0] = per;
                fecha[0] = f;
                pintar.run();
            });
        });
        cuentaBt.setOnClickListener(x -> elegirCuenta(ctx, claseFija, (id, n) -> {
            cuentaId[0] = id;
            cuenta[0] = n;
            claseCuenta[0] = claseDe(ctx, id);
            claseNotas[0] = claseCuenta[0];
            cargarNotas[0].run();
            pintar.run();
        }));
        // ⭐ (4-dic, BD v41) pago y bolsillo salen del Activo; la segunda cuenta, de la misma categoría
        pagoBt.setOnClickListener(x -> elegirCuenta(ctx, "Activo", "🏦 ¿Desde qué cuenta se paga?", (id, n) -> {
            pagoId[0] = id;
            pago[0] = n;
            pintar.run();
        }));
        bolsilloBt.setOnClickListener(x -> elegirCuenta(ctx, "Activo",
                "👛 Bolsillo aparte (ninguna = interno del banco)", (id, n) -> {
            bolsilloId[0] = id;
            bolsillo[0] = n;
            pintar.run();
        }));
        estimadoBt.setOnClickListener(x -> pedirValor(ctx, "💲 Valor estimado", estimado[0], nv -> {
            estimado[0] = nv;
            pintar.run();
        }));
        cuenta2Bt.setOnClickListener(x -> elegirCuenta(ctx, claseCuenta[0],
                "➕ Segunda cuenta del pago (p. ej. aseo)", (id, n) -> {
            cuenta2Id[0] = id;
            cuenta2[0] = n;
            pintar.run();
        }));
        // ⭐ (4-dic, BD v42) ✔ Ya trasladé / ✔ Ya pagué del período que se está mostrando
        if (nuevo || v.esUnico()) {
            pasosFila.setVisibility(View.GONE);
            libreBt.setVisibility(View.GONE);
            registrosBt.setVisibility(View.GONE);
        } else {
            registrosBt.setOnClickListener(x -> registrosPorPeriodo(ctx, v, dlg[0]));
            final Runnable[] pintarPasos = new Runnable[1];
            pintarPasos[0] = () -> {
                A45_RegistroVencimientos.sincronizar(ctx); // ⭐ (fase 3)
                SQLiteDatabase db = abrir(ctx);
                for (String ps : new String[]{"TRASLADO", "PAGO"}) {
                    String est = estadoPaso(db, v.id, ps, v.fecha);
                    String tx = textoPaso(ps, est);
                    if ("PENDIENTE".equals(est) && A45_RegistroVencimientos.enBorrador(ctx, v.id, ps, v.fecha)) {
                        tx = tx.replace("por registrar", "en borrador F1");
                    }
                    ("PAGO".equals(ps) ? pagadoBt : trasladoBt).setText(tx);
                }
                // ⭐ (10-dic, Jorge) 📎 esta vez lo registro yo: sin 📝, la app detecta el registro
                boolean libre = esLibre(db, v.id, v.fecha);
                libreBt.setText(libre ? "📎 Esta vez lo registro yo ✔\n(toca para volver al 📝)"
                        : "📎 Esta vez lo registro yo");
                libreBt.setTextColor(Color.parseColor(libre ? "#E65100" : "#455A64"));
                if (libre) {
                    String estP = estadoPaso(db, v.id, "PAGO", v.fecha);
                    if (!"REGISTRADO".equals(estP)) {
                        int n = candidatosLibre(db, v).size();
                        pagadoBt.setText(n > 0 ? "🔎 Elige tu registro\n(" + n + " posible" + (n == 1 ? ")" : "s)")
                                : estP != null ? "📎 Pagado\nfalta tu registro" : "✔ Ya pagué");
                    }
                }
            };
            pintarPasos[0].run();
            libreBt.setOnClickListener(x -> {
                SQLiteDatabase db = abrir(ctx);
                if ("REGISTRADO".equals(estadoPaso(db, v.id, "PAGO", v.fecha))) {
                    A1BASES.A47_Aviso.makeText(ctx, "El pago de este período ya está registrado.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (esLibre(db, v.id, v.fecha)) {
                    deshacerPaso(db, v.id, PASO_LIBRE, v.fecha);
                    A1BASES.A47_Aviso.makeText(ctx, "Vuelve el registro con 📝 para este período.", Toast.LENGTH_SHORT).show();
                } else {
                    if (A45_RegistroVencimientos.enBorrador(ctx, v.id, "PAGO", v.fecha)
                            || A45_RegistroVencimientos.enBorrador(ctx, v.id, "TRASLADO", v.fecha)) {
                        A1BASES.A47_Aviso.makeText(ctx, "Hay un borrador de este vencimiento en F1 › Nuevo: guárdalo o descártalo primero.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    marcarPaso(db, v.id, PASO_LIBRE, v.fecha, "HECHO");
                    // el traslado queda solo como recordatorio
                    db.execSQL("UPDATE " + TP + " SET estado = 'HECHO' WHERE vencimiento_id = ? AND paso = 'TRASLADO'"
                            + " AND fecha_vencimiento = ? AND estado = 'PENDIENTE'", new Object[]{v.id, v.fecha});
                    // ⭐ (10-dic, build 203, Jorge) el posible conflicto se resuelve ya, no queda en la lista
                    List<Object[]> cands = candidatosLibre(db, v);
                    if (cands.size() == 1 && (Integer) cands.get(0)[4] == 1
                            && (Integer) cands.get(0)[1] > ultimoCumplido(db, v.id)) {
                        String doc = (String) cands.get(0)[0];
                        int sig = registrarLibre(db, v, doc);
                        A1BASES.A47_Aviso.makeText(ctx, "✅ " + v.nombre + ": pago ya registrado en el documento " + doc
                                + (sig > 0 ? ". Próximo vencimiento ≈ " + fecha(sig) : ""), Toast.LENGTH_LONG).show();
                        if (dlg[0] != null) dlg[0].dismiss();
                        mostrar(ctx);
                        return;
                    } else if (!cands.isEmpty()) {
                        advertirConflictoLibre(ctx, v, cands, () -> {
                            if (dlg[0] != null) dlg[0].dismiss();
                            mostrar(ctx);
                        }, () -> pintarPasos[0].run());
                    } else {
                        A1BASES.A47_Aviso.makeText(ctx, "📎 Registra donde quieras (documento del día o uno en Edición), con la fecha que"
                                + " quieras. Al guardar lo detecto (mejor si el detalle dice \"pago\").", Toast.LENGTH_LONG).show();
                    }
                }
                pintarPasos[0].run();
            });
            for (String paso : new String[]{"TRASLADO", "PAGO"}) {
                Button bt = "PAGO".equals(paso) ? pagadoBt : trasladoBt;
                bt.setOnClickListener(x -> {
                    SQLiteDatabase db = abrir(ctx);
                    String est = estadoPaso(db, v.id, paso, v.fecha);
                    boolean libre = esLibre(db, v.id, v.fecha); // ⭐ (10-dic) 📎
                    if (libre && "PAGO".equals(paso) && !"REGISTRADO".equals(est)) {
                        List<Object[]> cands = candidatosLibre(db, v);
                        if (!cands.isEmpty()) {
                            elegirRegistroLibre(ctx, v, cands, () -> {
                                if (dlg[0] != null) dlg[0].dismiss();
                                mostrar(ctx);
                            });
                        } else if (est == null) {
                            marcarPaso(db, v.id, paso, v.fecha, "PENDIENTE");
                            A1BASES.A47_Aviso.makeText(ctx, "📎 Pagado: haz tu registro en F1; al guardar lo detecto.",
                                    Toast.LENGTH_LONG).show();
                            pintarPasos[0].run();
                        } else {
                            new AlertDialog.Builder(ctx)
                                    .setTitle("📎 Aún no encuentro tu registro")
                                    .setMessage("Busco un valor positivo (débito) a " + (v.cuenta.isEmpty() ? "la cuenta" : v.cuenta)
                                            + (v.cuenta2Id != null ? " o " + v.cuenta2 : "")
                                            + " desde el período anterior, en un documento que no sea de otro período."
                                            + diagnosticoLibre(db, v))
                                    .setPositiveButton("🔎 Buscar otra vez", (dd, w) -> pintarPasos[0].run())
                                    .setNeutralButton("↩ Deshacer la marca", (dd, w) -> {
                                        deshacerPaso(abrir(ctx), v.id, paso, v.fecha);
                                        pintarPasos[0].run();
                                    })
                                    .setNegativeButton("Cerrar", null)
                                    .show();
                        }
                        return;
                    }
                    if (est == null) {
                        // traslado con bolsillo interno del banco (o con 📎): solo recordatorio, sin registro
                        boolean soloRecordatorio = "TRASLADO".equals(paso) && (bolsilloId[0] == null || libre);
                        marcarPaso(db, v.id, paso, v.fecha, soloRecordatorio ? "HECHO" : "PENDIENTE");
                        A1BASES.A47_Aviso.makeText(ctx, soloRecordatorio ? (libre ? "✅ Traslado hecho (recordatorio: el registro lo haces tú)"
                                : "✅ Traslado hecho (bolsillo interno: sin registro)")
                                : "📝 Queda pendiente el registro en F1", Toast.LENGTH_LONG).show();
                        pintarPasos[0].run();
                    } else if ("REGISTRADO".equals(est)) {
                        A1BASES.A47_Aviso.makeText(ctx, "Ya está registrado en la contabilidad.", Toast.LENGTH_SHORT).show();
                    } else if ("PENDIENTE".equals(est)) {
                        // ⭐ (6-dic, fase 2) registrar ahora o deshacer
                        new AlertDialog.Builder(ctx)
                                .setTitle("📝 " + textoPaso(paso, null).substring(2) + " · " + fecha(v.fecha))
                                .setItems(new String[]{"📝 Registrar ahora (armar en F1 › Nuevo)", "↩ Deshacer la marca"},
                                        (dd, w) -> {
                                            if (w == 0) {
                                                // el formulario se cierra solo si se va a armar (no queda encima de F1)
                                                boolean esperaPago = "TRASLADO".equals(paso)
                                                        && estadoPaso(abrir(ctx), v.id, "PAGO", v.fecha) == null;
                                                if (!esperaPago && dlg[0] != null) dlg[0].dismiss();
                                                A45_RegistroVencimientos.registrar(ctx, v.id, paso, v.fecha);
                                            } else {
                                                deshacerPaso(abrir(ctx), v.id, paso, v.fecha);
                                                pintarPasos[0].run();
                                            }
                                        })
                                .setNegativeButton("Cancelar", null)
                                .show();
                    } else {
                        new AlertDialog.Builder(ctx)
                                .setTitle("¿Deshacer \"" + textoPaso(paso, null).substring(2) + "\"?")
                                .setMessage("Del vencimiento del " + fecha(v.fecha) + ".")
                                .setPositiveButton("Deshacer", (dd, w) -> {
                                    deshacerPaso(abrir(ctx), v.id, paso, v.fecha);
                                    pintarPasos[0].run();
                                })
                                .setNegativeButton("No", null)
                                .show();
                    }
                });
            }
        }

        // Acciones de la edición (ya existen el estado y pintar)
        if (acc[0] != null) {
            acc[0].setOnClickListener(x -> {
                boolean esUnico = tipo.getCheckedRadioButtonId() == unico.getId();
                if (!esUnico) {
                    // ⭐ (2-dic, BD v38–v39) el próximo pago oportuno se estima de las facturas
                    Estimacion es = estimar(abrir(ctx), v.id, fecha[0], periodo[0]);
                    fecha[0] = es.fecha;
                    aprendido[0] = "según " + es.origen;
                    facturaPend[0] = null;
                    confirmada[0] = false;
                    vencida[0] = true;
                    pintar.run();
                    return;
                }
                String[] op = {"🔁 Se renovó: 90 días", "🔁 Se renovó: 180 días", "🔁 Se renovó: 360 días",
                        "🔁 Se renovó: otra fecha", "🔀 Cambió de destino (otra entidad)", "✔ Se cerró"};
                new AlertDialog.Builder(ctx).setTitle("¿Qué pasó con la inversión?")
                        .setItems(op, (dd, w) -> {
                            if (w <= 2) {
                                fecha[0] = aEntero(aFecha(fecha[0]).plusDays(w == 0 ? 90 : w == 1 ? 180 : 360));
                                vencida[0] = true;
                                pintar.run();
                            } else if (w == 3) {
                                elegirFecha(ctx, fecha[0], f -> {
                                    fecha[0] = f;
                                    vencida[0] = true;
                                    pintar.run();
                                }, null);
                            } else if (w == 4) {
                                elegirCuenta(ctx, claseFija, (id, n) -> {
                                    cuentaId[0] = id;
                                    cuenta[0] = n;
                                    claseCuenta[0] = claseDe(ctx, id);
                                    elegirFecha(ctx, fecha[0], f -> {
                                        fecha[0] = f;
                                        vencida[0] = true;
                                        pintar.run();
                                    }, pintar);
                                });
                            } else {
                                cerrada[0] = true;
                                vencida[0] = true;
                                pintar.run();
                            }
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });
            acc[1].setOnClickListener(x -> {
                if (tipo.getCheckedRadioButtonId() != unico.getId()) {
                    abrirFactura.run(); // ⭐ (2-dic) pago oportuno y fechas de la factura
                    return;
                }
                elegirFecha(ctx, fecha[0], f -> {
                    fecha[0] = f;
                    pintar.run();
                }, null);
            });
            if (facturasBtRef[0] != null) {
                facturasBtRef[0].setOnClickListener(x -> historialFacturas(ctx, v, periodo[0], pintar));
            }
            acc[2] = null; // ⭐ (1-dic) Eliminar pasa abajo a la izquierda (botón del diálogo)
        }
        final Runnable confirmarBorrado = () -> new AlertDialog.Builder(ctx)
                    .setTitle("🗑 Eliminar vencimiento")
                    .setMessage("¿Eliminar \"" + v.nombre + "\"? La cuenta y sus registros no cambian.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Eliminar", (dd, w) -> {
                        abrir(ctx).delete(T, "vencimiento_id = ?", new String[]{String.valueOf(v.id)});
                        dlg[0].dismiss();
                        mostrar(ctx);
                    })
                    .show();

        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle(claseFija.isEmpty() ? (nuevo ? "＋ Nuevo vencimiento" : "VENCIMIENTO")
                        : claseFija.toUpperCase(Locale.ROOT))
                .setView(scroll)
                .setNegativeButton("Cancelar", (dd, w) -> mostrar(ctx))
                .setPositiveButton("Guardar", null)
                .setNeutralButton(nuevo ? null : "🗑 Eliminar", null)
                .create();
        dlg[0] = dialogo;
        dialogo.setCancelable(false);            // (1-dic) solo Cancelar o Guardar
        dialogo.setCanceledOnTouchOutside(false);
        dialogo.setOnShowListener(x -> {
            if (!nuevo) {
                Button del = dialogo.getButton(AlertDialog.BUTTON_NEUTRAL);
                del.setTextColor(Color.parseColor("#C62828"));
                del.setOnClickListener(z -> confirmarBorrado.run()); // no cierra: pregunta antes
            }
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y -> {
            String n = nombre.getText().toString().trim();
            if (n.isEmpty()) {
                nombre.setError("Escribe un nombre");
                return;
            }
            int av;
            try {
                av = Integer.parseInt(aviso.getText().toString().trim());
            } catch (NumberFormatException ex) {
                av = 0;
            }
            boolean esUnico = tipo.getCheckedRadioButtonId() == unico.getId();
            Object dia = esUnico ? null : aFecha(fecha[0]).getDayOfMonth();
            SQLiteDatabase db = abrir(ctx);
            String notaTx = nota.getText().toString().trim();
            int hol;
            try {
                hol = Integer.parseInt(holgura.getText().toString().trim());
            } catch (NumberFormatException ex) {
                hol = 1;
            }
            if (nuevo) {
                db.execSQL("INSERT INTO " + T + " (nombre, cuenta_id, tipo, dia_habitual, fecha_proxima, dias_aviso, nota,"
                        + " periodo_meses, holgura, cuenta_pago_id, cuenta_bolsillo_id, cuenta2_id)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        new Object[]{n, cuentaId[0], esUnico ? "UNICO" : "MENSUAL", dia, fecha[0], av, notaTx, periodo[0], hol,
                                pagoId[0], bolsilloId[0], cuenta2Id[0]});
                if (!esUnico) {
                    long nuevoId;
                    try (Cursor c = db.rawQuery("SELECT last_insert_rowid()", null)) {
                        nuevoId = c.moveToFirst() ? c.getLong(0) : 0;
                    }
                    if (nuevoId > 0) db.execSQL("UPDATE " + T + " SET valor_estimado = ? WHERE vencimiento_id = ?",
                            new Object[]{estimado[0], nuevoId}); // ⭐ (20-dic, BD v46)
                    if (nuevoId > 0) {
                        Factura f = facturaPend[0];
                        if (f == null) {
                            f = new Factura();
                            f.pago = fecha[0];
                        }
                        registrarFactura(db, nuevoId, f, periodo[0], false);
                    }
                }
            } else {
                db.execSQL("UPDATE " + T + " SET nombre = ?, cuenta_id = ?, tipo = ?, dia_habitual = ?, fecha_proxima = ?,"
                        + " dias_aviso = ?, nota = ?, periodo_meses = ?, holgura = ?,"
                        + " cuenta_pago_id = ?, cuenta_bolsillo_id = ?, cuenta2_id = ? WHERE vencimiento_id = ?",
                        new Object[]{n, cuentaId[0], esUnico ? "UNICO" : "MENSUAL", dia, fecha[0], av, notaTx, periodo[0], hol,
                                pagoId[0], bolsilloId[0], cuenta2Id[0], v.id});
                db.execSQL("UPDATE " + T + " SET valor_estimado = ? WHERE vencimiento_id = ?",
                        new Object[]{esUnico ? null : estimado[0], v.id}); // ⭐ (20-dic, BD v46)
                if (vencida[0]) {
                    db.execSQL("UPDATE " + T + " SET ultimo_cumplido = ?" + (cerrada[0] ? ", activo = 0" : "")
                            + " WHERE vencimiento_id = ?", new Object[]{hoy(), v.id});
                }
                // ⭐ (2-dic, BD v38) estimada o confirmada; la confirmada alimenta el aprendizaje
                boolean conf = esUnico || confirmada[0];
                db.execSQL("UPDATE " + T + " SET fecha_confirmada = ? WHERE vencimiento_id = ?",
                        new Object[]{conf ? 1 : 0, v.id});
                if (!esUnico && conf) {
                    if (facturaPend[0] != null) {
                        registrarFactura(db, v.id, facturaPend[0], periodo[0], false);
                    } else {
                        Factura f = new Factura();
                        f.pago = fecha[0];
                        registrarFactura(db, v.id, f, periodo[0], true); // no pisa datos ya guardados
                    }
                }
            }
            dialogo.dismiss();
            mostrar(ctx);
            });
        });
        dialogo.show();
    }

    /** Suspensión de la factura del pago mostrado: la escrita en el diálogo o la guardada. */
    private static Integer suspensionActual(Factura pend, V v, int fecha) {
        if (pend != null) return pend.suspension;
        return fecha == v.fecha ? v.suspension : null;
    }

    /** Pasos previos ya escritos en vencimientos de la misma clase (sin cuenta: los sin cuenta). */
    private static List<String> notasDeClase(Context ctx, String clase) {
        List<String> l = new ArrayList<>();
        try (Cursor c = abrir(ctx).rawQuery("SELECT DISTINCT TRIM(v.nota) FROM " + T + " v"
                + " LEFT JOIN cuentas cu ON cu.cuenta_id = v.cuenta_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_TIPO_CUENTA + " tc ON tc.tipo_cuenta_id = cu.tipo_cuenta_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASIFICACION_CONTABLE + " cc ON cc.clasificacion_id = tc.clasificacion_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASE_CONTABLE + " cl ON cl.clase_id = cc.clase_id"
                + " WHERE IFNULL(TRIM(v.nota), '') <> '' AND IFNULL(cl.nombre, '') = ?"
                + " ORDER BY TRIM(v.nota) COLLATE NOCASE", new String[]{clase == null ? "" : clase})) {
            while (c.moveToNext()) l.add(c.getString(0));
        } catch (Exception ignored) { }
        return l;
    }

    /** Clase contable (Activo, Pasivo, …) de la cuenta, o "" si no tiene. */
    private static String claseDe(Context ctx, Long cuentaId) {
        if (cuentaId == null) return "";
        try (Cursor c = abrir(ctx).rawQuery("SELECT IFNULL(cl.nombre, '') FROM cuentas cu"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_TIPO_CUENTA + " tc ON tc.tipo_cuenta_id = cu.tipo_cuenta_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASIFICACION_CONTABLE + " cc ON cc.clasificacion_id = tc.clasificacion_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASE_CONTABLE + " cl ON cl.clase_id = cc.clase_id"
                + " WHERE cu.cuenta_id = ?", new String[]{String.valueOf(cuentaId)})) {
            return c.moveToFirst() ? c.getString(0) : "";
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * ⭐ (1-dic, Jorge) Historial de la cuenta como una consulta: los registros más recientes
     * (período abierto e historial), con los pagos marcados con 💳.
     */
    private static void historialPagos(Context ctx, Long cuentaId, String titulo) {
        if (cuentaId == null) {
            A1BASES.A47_Aviso.makeText(ctx, "El vencimiento no tiene cuenta.", Toast.LENGTH_LONG).show();
            return;
        }
        String f = A12_InventarioHelper.SQL_FECHA_LINEA;
        String sql = "SELECT f, doc, v, d FROM ("
                + "SELECT " + f + " AS f, t.c1_Documento AS doc, t.c5_Valor AS v, IFNULL(t.c6_Descripcion, '') AS d"
                + " FROM transacciones t WHERE t.cuenta_id = ?"
                + " UNION ALL SELECT " + f.replace("t.", "h.") + ", h.c1_Documento, h.c5_Valor, IFNULL(h.c6_Descripcion, '')"
                + " FROM historial h WHERE h.cuenta_id = ?)"
                + " WHERE v > 0 AND (LOWER(d) LIKE '%pago%' OR LOWER(d) LIKE '%abono%')" // (1-dic) solo pagos
                + " ORDER BY f DESC, CAST(doc AS INTEGER) DESC LIMIT 80";
        List<String> filas = new ArrayList<>();
        try (Cursor c = abrir(ctx).rawQuery(sql, new String[]{String.valueOf(cuentaId), String.valueOf(cuentaId)})) {
            while (c.moveToNext()) {
                int fe = c.getInt(0);
                long val = c.getLong(2);
                String desc = c.getString(3);
                String dl = desc.toLowerCase(Locale.ROOT);
                boolean pago = val > 0 && (dl.contains("pago") || dl.contains("abono"));
                filas.add((pago ? "💳 " : "") + String.format(Locale.ROOT, "%02d/%02d/%02d", fe % 100, (fe / 100) % 100,
                        (fe / 10000) % 100) + " · Doc " + c.getString(1) + " · $ " + A54_Dinero.texto(val) + "\n      " + desc);
            }
        } catch (Exception e) {
            filas.add("No se pudo leer la historia: " + e.getMessage());
        }
        if (filas.isEmpty()) filas.add("Sin pagos registrados (valores positivos con \"pago\" o \"abono\").");
        new AlertDialog.Builder(ctx)
                .setTitle("🧾 Pagos · " + titulo)
                .setItems(filas.toArray(new String[0]), null)
                .setPositiveButton("Cerrar", null)
                .show();
    }

    interface AlElegirFecha { void elegida(int aaaammdd); }

    interface AlElegirCuenta { void elegida(Long cuentaId, String nombre); }

    private static void elegirFecha(Context ctx, int actual, AlElegirFecha alElegir, Runnable alCancelar) {
        LocalDate f = aFecha(actual);
        DatePickerDialog dp = new DatePickerDialog(ctx, (vw, a, m, dia) -> alElegir.elegida(a * 10000 + (m + 1) * 100 + dia),
                f.getYear(), f.getMonthValue() - 1, f.getDayOfMonth());
        if (alCancelar != null) dp.setOnCancelListener(x -> alCancelar.run());
        dp.show();
    }

    /** Cuentas de una clase contable ("" = todas). */
    private static void elegirCuenta(Context ctx, String clase, AlElegirCuenta alElegir) {
        elegirCuenta(ctx, clase, null, alElegir);
    }

    /** ⭐ (4-dic) Con título propio (cuenta de pago, bolsillo, segunda cuenta). */
    private static void elegirCuenta(Context ctx, String clase, String titulo, AlElegirCuenta alElegir) {
        final List<Long> ids = new ArrayList<>();
        final List<String> nombres = new ArrayList<>();
        ids.add(null);
        nombres.add("(ninguna)");
        boolean porClase = clase != null && !clase.isEmpty();
        try (Cursor c = abrir(ctx).rawQuery("SELECT cu.cuenta_id, cu.Cuenta FROM cuentas cu"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_TIPO_CUENTA + " tc ON tc.tipo_cuenta_id = cu.tipo_cuenta_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASIFICACION_CONTABLE + " cc ON cc.clasificacion_id = tc.clasificacion_id"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASE_CONTABLE + " cl ON cl.clase_id = cc.clase_id"
                + (porClase ? " WHERE cl.nombre = ?" : "")
                + " ORDER BY cu.Cuenta COLLATE NOCASE", porClase ? new String[]{clase} : null)) {
            while (c.moveToNext()) {
                ids.add(c.getLong(0));
                nombres.add(c.getString(1));
            }
        }
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), 0);
        EditText filtro = new EditText(ctx);
        filtro.setHint("Escribe para filtrar");
        filtro.setSingleLine(true);
        caja.addView(filtro);
        final List<Integer> visibles = new ArrayList<>();
        ArrayAdapter<String> adaptador = new ArrayAdapter<>(ctx, android.R.layout.simple_list_item_1, new ArrayList<>());
        ListView lista = new ListView(ctx);
        lista.setAdapter(adaptador);
        caja.addView(lista, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.5)));
        Runnable filtrar = () -> {
            String q = filtro.getText().toString().trim().toLowerCase(Locale.ROOT);
            visibles.clear();
            adaptador.clear();
            for (int i = 0; i < nombres.size(); i++) {
                if (q.isEmpty() || nombres.get(i).toLowerCase(Locale.ROOT).contains(q)) {
                    visibles.add(i);
                    adaptador.add(nombres.get(i));
                }
            }
            adaptador.notifyDataSetChanged();
        };
        filtro.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { filtrar.run(); }
        });
        filtrar.run();
        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle(titulo != null ? titulo : porClase ? "Cuenta del " + clase : "Cuenta del vencimiento")
                .setView(caja)
                .setNegativeButton("Cancelar", null)
                .create();
        lista.setOnItemClickListener((p, vw, pos, idx) -> {
            int i = visibles.get(pos);
            alElegir.elegida(ids.get(i), i == 0 ? "" : nombres.get(i));
            dialogo.dismiss();
        });
        dialogo.show();
    }

    // ─────────────────────────────────────────────
    //  Indicador en F1 (sin notificaciones del teléfono)
    // ─────────────────────────────────────────────

    private static void refrescarIndicador(Context ctx) {
        if (ctx instanceof Activity && ((Activity) ctx).findViewById(android.R.id.content) != null) {
            View viejo = ((Activity) ctx).findViewById(android.R.id.content).findViewWithTag(TAG_INDICADOR);
            if (viejo != null) actualizarIndicador((Activity) ctx); // solo si ya estaba (F1 a la vista)
        }
    }

    /** F1.onResume: "⏰ N" arriba a la izquierda si hay vencidos o dentro del aviso previo. */
    public static void actualizarIndicador(Activity act) {
        if (act == null) return;
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        quitarDeBarra(act, TAG_INDICADOR);
        int hoy = hoy(), manana = aEntero(LocalDate.now().plusDays(1)), vencidos = 0, proximos = 0;
        StringBuilder hoyTx = new StringBuilder(), mananaTx = new StringBuilder();
        int porRegistrar, porVerificar; // ⭐ (4-dic, BD v42) 📝 · (10-dic) 🔎
        try {
            A45_RegistroVencimientos.sincronizar(act); // ⭐ (fase 3)
            porRegistrar = porRegistrar(abrir(act)).size();
            detectarLibres(act, abrir(act)); // ⭐ (10-dic, build 203) solo marca los claros; sin 🔎 en el indicador
            porVerificar = 0;
            for (V v : leer(abrir(act))) {
                if (pagado(abrir(act), v)) continue; // ⭐ (10-dic, Jorge) pagado: ya no avisa
                int est = estado(v, hoy);
                if (est == 2) vencidos++;
                else if (v.fecha == hoy) hoyTx.append(hoyTx.length() == 0 ? "" : ", ").append(v.nombre);
                else if (v.fecha == manana) mananaTx.append(mananaTx.length() == 0 ? "" : ", ").append(v.nombre);
                else if (est == 1) proximos++;
            }
        } catch (Exception e) {
            return;
        }
        // ⭐ (10-dic, Jorge) siempre visible, como ⚖: sin pendientes queda verde (antes se ocultaba, y
        // con los pagados fuera del conteo desaparecía del todo).
        boolean nada = vencidos + proximos + porRegistrar + porVerificar == 0 && hoyTx.length() == 0 && mananaTx.length() == 0;
        float d = act.getResources().getDisplayMetrics().density;
        TextView b = new TextView(act);
        b.setTag(TAG_INDICADOR);
        // ⭐ (1-dic) Los de hoy y mañana van aparte y con su nombre.
        List<String> lineas = new ArrayList<>();
        if (vencidos > 0) lineas.add(vencidos + " vencido(s)");
        if (hoyTx.length() > 0) lineas.add("HOY: " + hoyTx);
        if (mananaTx.length() > 0) lineas.add("Mañana: " + mananaTx);
        if (proximos > 0) lineas.add(proximos + " por atender");
        boolean soloPend = lineas.isEmpty();
        if (porRegistrar > 0) lineas.add("📝 " + porRegistrar + " por registrar");
        if (porVerificar > 0) lineas.add("🔎 " + porVerificar + " por verificar (📎)");
        // ⭐ (8-dic, Jorge) solo el ícono con su color; el detalle, al mantenerlo presionado
        if (nada) lineas.add("✓ Sin vencimientos pendientes");
        String detalle = (soloPend && !nada ? "" : "⏰ ") + android.text.TextUtils.join("\n", lineas);
        boolean soloVerif = soloPend && porRegistrar == 0 && !nada; // ⭐ (10-dic) solo 🔎 📎: sin el azul del 📝
        b.setText(nada ? "⏰" : soloVerif ? "🔎" : soloPend ? "📝" : "⏰");
        b.setContentDescription(detalle);
        b.setOnLongClickListener(x -> {
            A1BASES.A47_Aviso.makeText(act, detalle, Toast.LENGTH_LONG).show();
            return true;
        });
        b.setTextSize(24);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.BLACK);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(10 * d);
        boolean cerca = hoyTx.length() > 0 || mananaTx.length() > 0;
        g.setColor(Color.parseColor(nada ? "#C5E1A5" : vencidos > 0 ? "#EF9A9A" : cerca ? "#FFB74D" : soloVerif ? "#FFE0B2" : soloPend ? "#BBDEFB" : "#FFE082"));
        g.setStroke((int) (2 * d), Color.parseColor(nada ? "#7CB342" : vencidos > 0 ? "#C62828" : cerca ? "#E65100"
                : soloVerif ? "#E65100" : soloPend ? "#1565C0" : "#F9A825"));
        b.setBackground(g);
        b.setElevation(8 * d);
        b.setPadding((int) (8 * d), (int) (4 * d), (int) (8 * d), (int) (4 * d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        b.setLayoutParams(p);
        b.setOnClickListener(x -> mostrar(act));
        barra(act).addView(b, 0); // ⏰ al extremo izquierdo (antes del espaciador)
    }

    // ─────────────────────────────────────────────
    //  ⭐ (8-dic, Jorge) Barra de indicadores arriba a la izquierda: ⏰ vencimientos y ⚖
    //  conciliación (A46) apilados, sin taparse entre sí.
    // ─────────────────────────────────────────────

    static final String TAG_BARRA = "A42_barra_indicadores";

    /** La barra (la crea si no existe) en la capa de contenido de la actividad. */
    static LinearLayout barra(Activity act) {
        ViewGroup content = act.findViewById(android.R.id.content);
        View v = content.findViewWithTag(TAG_BARRA);
        if (v instanceof LinearLayout) return (LinearLayout) v;
        float d = act.getResources().getDisplayMetrics().density;
        LinearLayout barra = new LinearLayout(act);
        barra.setTag(TAG_BARRA);
        // ⭐ (8-dic, Jorge, captura del 13T) ⏰ en el extremo izquierdo y ⚖ en el derecho de la
        // fila de sumas (+ y −) del documento en F1: ahí no tapan nada. Un espaciador los separa.
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        p.setMargins((int) (2 * d), (int) (act.getResources().getDisplayMetrics().heightPixels * 0.50), (int) (2 * d), 0);
        barra.setLayoutParams(p);
        View espaciador = new View(act);
        espaciador.setTag(TAG_ESPACIADOR);
        espaciador.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        barra.addView(espaciador);
        content.addView(barra);
        ocultarConMenuLateral(act, barra);
        seguirFilaDeSumas(act, content);
        barra.post(() -> ubicar(act));
        return barra;
    }

    static final String TAG_ESPACIADOR = "A42_espaciador_indicadores";

    /**
     * Pone la barra a la altura de la fila de sumas de F1 (sumaPositivos_XTv) si está a la vista;
     * si no (otras áreas de F1, Informes), a media pantalla.
     */
    private static void ubicar(Activity act) {
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        View barra = content.findViewWithTag(TAG_BARRA);
        if (barra == null || !(barra.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
        int top = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.50);
        View fila = act.findViewById(com.jj.appbalancev31.R.id.sumaPositivos_XTv);
        if (fila != null && fila.isShown() && fila.getHeight() > 0) {
            int[] f = new int[2], c = new int[2];
            fila.getLocationInWindow(f);
            content.getLocationInWindow(c);
            top = f[1] - c[1] + fila.getHeight() / 2 - barra.getHeight() / 2;
        }
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) barra.getLayoutParams();
        if (p.topMargin != top) {
            p.topMargin = top;
            barra.setLayoutParams(p);
        }
    }

    /** Reubica la barra cuando cambia el diseño o se desplaza la pantalla (una sola escucha). */
    private static void seguirFilaDeSumas(Activity act, ViewGroup content) {
        if (content.getTag(com.jj.appbalancev31.R.id.sumaPositivos_XTv) != null) return;
        content.setTag(com.jj.appbalancev31.R.id.sumaPositivos_XTv, Boolean.TRUE);
        android.view.ViewTreeObserver vto = content.getViewTreeObserver();
        vto.addOnGlobalLayoutListener(() -> ubicar(act));
        vto.addOnScrollChangedListener(() -> ubicar(act));
    }

    /** Quita un indicador de la barra; si la barra queda vacía, la quita también. */
    static void quitarDeBarra(Activity act, String tag) {
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        View v = content.findViewWithTag(tag);
        if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        View barra = content.findViewWithTag(TAG_BARRA);
        if (barra instanceof ViewGroup && ((ViewGroup) barra).getChildCount() <= 1) content.removeView(barra); // solo el espaciador
    }

    /**
     * ⭐ (8-dic, Jorge) Causa raíz de "tapa el menú lateral" (13T): el indicador va en la capa de
     * contenido de la actividad, ENCIMA del DrawerLayout, así que el menú se abría por debajo.
     * Se oculta mientras el menú lateral está abierto o deslizándose y vuelve al cerrarlo.
     */
    private static void ocultarConMenuLateral(Activity act, View b) {
        View dv = act.findViewById(com.jj.appbalancev31.R.id.drawer_layout);
        if (!(dv instanceof androidx.drawerlayout.widget.DrawerLayout)) return;
        androidx.drawerlayout.widget.DrawerLayout drawer = (androidx.drawerlayout.widget.DrawerLayout) dv;
        if (drawer.isDrawerOpen(androidx.core.view.GravityCompat.START)) b.setVisibility(View.INVISIBLE);
        if (drawer.getTag(com.jj.appbalancev31.R.id.drawer_layout) != null) return; // escucha ya puesta
        drawer.setTag(com.jj.appbalancev31.R.id.drawer_layout, Boolean.TRUE);
        drawer.addDrawerListener(new androidx.drawerlayout.widget.DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerSlide(View drawerView, float offset) {
                ViewGroup content = act.findViewById(android.R.id.content);
                View ind = content == null ? null : content.findViewWithTag(TAG_BARRA);
                if (ind != null) ind.setVisibility(offset > 0f ? View.INVISIBLE : View.VISIBLE);
            }
        });
    }

    /** F1.onPause: el indicador solo se ve sobre F1. */
    public static void ocultarIndicador(Activity act) {
        if (act == null) return;
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        quitarDeBarra(act, TAG_INDICADOR);
    }

    // ─────────────────────────────────────────────
    //  Utilidades
    // ─────────────────────────────────────────────

    static int hoy() {
        return aEntero(LocalDate.now());
    }

    static LocalDate aFecha(int f) {
        try {
            return LocalDate.of(f / 10000, (f / 100) % 100, f % 100);
        } catch (Exception e) {
            return LocalDate.now();
        }
    }

    static int aEntero(LocalDate d) {
        return d.getYear() * 10000 + d.getMonthValue() * 100 + d.getDayOfMonth();
    }

    static String fecha(int f) { // (6-dic) también A45
        return (f % 100) + "/" + ((f / 100) % 100) + "/" + (f / 10000);
    }

    private static TextView opcion(Context ctx, String texto) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView b = new TextView(ctx);
        b.setText(texto);
        b.setTextSize(15);
        b.setTextColor(Color.BLACK);
        b.setBackgroundResource(com.jj.appbalancev31.R.drawable.bg_opcion_accion);
        b.setPadding((int) (12 * d), (int) (8 * d), (int) (12 * d), (int) (8 * d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, (int) (4 * d), 0, (int) (4 * d));
        b.setLayoutParams(p);
        return b;
    }

    private static Button boton(Context ctx, String texto) {
        float d = ctx.getResources().getDisplayMetrics().density;
        Button b = new Button(ctx);
        b.setText(texto);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setBackgroundResource(com.jj.appbalancev31.R.drawable.bg_opcion_accion);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, (int) (4 * d), 0, (int) (4 * d));
        b.setLayoutParams(p);
        return b;
    }
}
