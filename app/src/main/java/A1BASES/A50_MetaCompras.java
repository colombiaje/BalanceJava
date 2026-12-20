package A1BASES;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ⭐ (20-dic, Jorge) 🛒 Meta de compras al mes por cuenta (p. ej. CxP TC Davibank 9,
 * Banco Davibank Flexicuenta 6). Dato pasajero: la meta se guarda en el teléfono
 * (SharedPreferences), sin tocar la base de datos.
 *
 * El conteo NO se guarda: se calcula cada vez =
 *   compras guardadas del mes calendario de la fecha del documento (sin el documento abierto)
 *   + líneas de compra del documento en pantalla (guardado o no).
 * Así, editar un documento (quitar, cambiar de cuenta o agregar líneas) nunca desfasa el número.
 *
 * Compra = línea con valor negativo en la cuenta cuya descripción dice "compra", o, en un documento con
 * alguna línea positiva en cuenta que no es efectivo/bancos ni pasivo (gasto, inventario, CxC…), la
 * línea que NO tiene pareja (mismo valor o misma descripción) positiva en efectivo/bancos o pasivo.
 * Traslados (a otro banco, efectivo) y pagos de la tarjeta no cuentan. Cada línea cuenta como una.
 * Tampoco cuenta la línea cuya descripción dice seguro, manejo, interés, 4x1000 o GMF.
 *
 * Aviso arriba (A47) cuando el conteo de una cuenta sube al agregar una línea al documento:
 * "🛒 cuenta: compra x de N"; al llegar a N, "✔ Meta cumplida (N de N)"; después no sale más.
 */
public final class A50_MetaCompras {

    private static final String PREFS = "meta_compras";

    private A50_MetaCompras() { }

    // ── Meta por cuenta ──────────────────────────

    public static int meta(Context ctx, long cuentaId) {
        return prefs(ctx).getInt(String.valueOf(cuentaId), 0);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Diálogo de F2: escribir la meta (vacío o 0 = sin aviso). */
    public static void editarMeta(Context ctx, long cuentaId, String cuenta) {
        EditText et = new EditText(ctx);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setHint("Vacío = sin aviso");
        int m = meta(ctx, cuentaId);
        if (m > 0) et.setText(String.valueOf(m));
        new AlertDialog.Builder(ctx)
                .setTitle("🛒 Meta de compras al mes")
                .setMessage(cuenta + "\n\nCompras por mes calendario (desde el 1). Al registrar cada compra"
                        + " sale el aviso \"compra x de N\" hasta completar la meta.")
                .setView(et)
                .setPositiveButton("Guardar", (d, w) -> {
                    int n = 0;
                    try {
                        n = Integer.parseInt(et.getText().toString().trim());
                    } catch (Exception ignorada) { }
                    if (n > 0) prefs(ctx).edit().putInt(String.valueOf(cuentaId), n).apply();
                    else prefs(ctx).edit().remove(String.valueOf(cuentaId)).apply();
                    A47_Aviso.makeText(ctx, n > 0 ? "🛒 Meta: " + n + " compras al mes" : "🛒 Sin meta de compras",
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ── Conteo ───────────────────────────────────

    /** Cuenta de efectivo/bancos o de pasivo: no es contrapartida de una compra. */
    private static final String EXCLUIDA =
            "(SELECT COUNT(*) FROM cuentas c"
            + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_TIPO_CUENTA + " tc ON tc.tipo_cuenta_id = c.tipo_cuenta_id"
            + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASIFICACION_CONTABLE + " cl ON cl.clasificacion_id = tc.clasificacion_id"
            + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_CLASE_CONTABLE + " k ON k.clase_id = cl.clase_id"
            + " WHERE c.cuenta_id = %s AND (IFNULL(tc.nombre, '') LIKE 'Efectivo y bancos%%' OR IFNULL(k.nombre, '') = 'Pasivo')) > 0";

    private static boolean excluida(SQLiteDatabase db, Long cuentaId) {
        if (cuentaId == null) return true;
        try (Cursor c = db.rawQuery("SELECT " + String.format(EXCLUIDA, cuentaId), null)) {
            return c.moveToFirst() && c.getInt(0) == 1;
        }
    }

    /** Compras guardadas del mes [desde, hasta] en la cuenta, sin el documento "sinDoc". */
    private static int guardadas(SQLiteDatabase db, long cuentaId, int desde, int hasta, long sinDoc) {
        String f = A12_InventarioHelper.SQL_FECHA_LINEA;
        String sql = "SELECT COUNT(*) FROM transacciones t WHERE t.cuenta_id = " + cuentaId
                + " AND IFNULL(t.c5_Valor, 0) < 0 AND " + f + " BETWEEN " + desde + " AND " + hasta
                + " AND CAST(t.c1_Documento AS INTEGER) <> " + sinDoc
                + NO_ES_COMPRA_SQL
                // ⭐ (20-dic, v3) "compra" en la descripción, o bien: el documento tiene alguna línea
                // positiva en cuenta no excluida Y la línea no tiene pareja (mismo valor o misma
                // descripción) positiva en una cuenta excluida (traslado, pago, giro a deuda).
                + " AND (IFNULL(t.c6_Descripcion, '') LIKE '%compra%' OR ("
                + " EXISTS (SELECT 1 FROM transacciones o WHERE o.c1_Documento = t.c1_Documento"
                + " AND IFNULL(o.c5_Valor, 0) > 0 AND NOT " + String.format(EXCLUIDA, "o.cuenta_id") + ")"
                + " AND NOT EXISTS (SELECT 1 FROM transacciones o WHERE o.c1_Documento = t.c1_Documento"
                + " AND IFNULL(o.c5_Valor, 0) > 0"
                + " AND (o.c5_Valor = -t.c5_Valor"
                + " OR LOWER(TRIM(IFNULL(o.c6_Descripcion, ''))) = LOWER(TRIM(IFNULL(t.c6_Descripcion, ''))))"
                + " AND " + String.format(EXCLUIDA, "o.cuenta_id") + ")))";
        try (Cursor c = db.rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * ⭐ (20-dic, Jorge) Palabras en la descripción que marcan que la línea no es una compra
     * (seguro, cuota de manejo, intereses, 4x1000 / 4 por mil / GMF, giro, traslado). Sin tildes ni mayúsculas.
     */
    private static final String[] NO_ES_COMPRA = {"seguro", "manejo", "interes", "4x1000", "4 x 1000", "por mil", "gmf", "giro", "traslado"};

    private static final String NO_ES_COMPRA_SQL;
    static {
        StringBuilder sb = new StringBuilder();
        for (String w : new String[]{"seguro", "manejo", "interes", "interés", "INTERÉS", "4x1000", "4 x 1000", "por mil", "gmf", "giro", "traslado"}) {
            sb.append(" AND IFNULL(t.c6_Descripcion, '') NOT LIKE '%").append(w).append("%'");
        }
        NO_ES_COMPRA_SQL = sb.toString();
    }

    private static String normal(String descripcion) {
        if (descripcion == null) return "";
        return java.text.Normalizer.normalize(descripcion, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static boolean noEsCompra(String descripcion) {
        String d = normal(descripcion);
        for (String w : NO_ES_COMPRA) if (d.contains(w)) return true;
        return false;
    }

    /** Último conteo avisado por documento y cuenta (solo se avisa cuando sube). */
    private static final Map<String, Integer> avisado = new HashMap<>();

    /**
     * Llamar después de agregar una línea al documento en pantalla.
     *
     * @param doc    número del documento (el nuevo o el que está en Edición)
     * @param fecha  fecha del documento (AAAAMMDD)
     * @param lineas líneas del documento en pantalla
     */
    public static void alAgregarLinea(Context ctx, String doc, int fecha,
                                      List<A3_2_TipoTransaccionesGetsYSets> lineas) {
        if (ctx == null || lineas == null || lineas.isEmpty()) return;
        if (prefs(ctx).getAll().isEmpty()) return; // sin metas: nada que hacer
        try {
            SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
            Map<Long, String> nombres = new HashMap<>();
            Map<Long, Integer> enPantalla = comprasEnPantalla(ctx, db, lineas, nombres);
            if (enPantalla.isEmpty()) return;
            int desde = (fecha / 100) * 100 + 1;
            int hasta = (fecha / 100) * 100 + 31;
            long numDoc = numero(doc);
            StringBuilder msg = new StringBuilder();
            for (Map.Entry<Long, Integer> en : enPantalla.entrySet()) {
                long id = en.getKey();
                int n = meta(ctx, id);
                int total = guardadas(db, id, desde, hasta, numDoc) + en.getValue();
                String clave = doc + "|" + id;
                Integer antes = avisado.get(clave);
                avisado.put(clave, total);
                if (antes != null && total <= antes) continue;   // no subió
                if (en.getValue() == 0) continue;                 // esta cuenta sin compras en pantalla
                if (total > n) continue;                          // meta ya cumplida antes
                if (msg.length() > 0) msg.append("\n");
                msg.append(total == n
                        ? "✔ " + nombres.get(id) + ": meta cumplida (" + n + " de " + n + ")"
                        : "🛒 " + nombres.get(id) + ": compra " + total + " de " + n);
            }
            if (msg.length() > 0) A47_Aviso.makeText(ctx, msg.toString(), Toast.LENGTH_LONG).show();
        } catch (Exception ignorada) {
            // aviso informativo: nunca debe estorbar el registro
        }
    }

    private static long numero(String doc) {
        try {
            return Long.parseLong(doc == null ? "" : doc.trim());
        } catch (Exception ex) {
            return -1;
        }
    }

    /** Compras del documento en pantalla por cuenta con meta (0 si la cuenta está sin compras). */
    private static Map<Long, Integer> comprasEnPantalla(Context ctx, SQLiteDatabase db,
                                                       List<A3_2_TipoTransaccionesGetsYSets> lineas,
                                                       Map<Long, String> nombres) {
        Map<Long, Integer> enPantalla = new HashMap<>();
        if (lineas == null) return enPantalla;
        // ⭐ (20-dic, Jorge, v3) Un negativo es compra si su descripción dice "compra", o si el
        // documento tiene alguna línea positiva en cuenta no excluida y la línea NO tiene pareja
        // (mismo valor o misma descripción) positiva en una cuenta de efectivo/bancos o pasivo
        // (eso es traslado, pago de la tarjeta o giro). La v2 exigía la misma descripción en la
        // contrapartida y perdía compras registradas con otra descripción.
        boolean hayCompra = false;
        java.util.Set<String> descExcluidas = new java.util.HashSet<>();
        java.util.Set<Integer> valExcluidos = new java.util.HashSet<>();
        Map<Long, Boolean> cache = new HashMap<>();
        for (A3_2_TipoTransaccionesGetsYSets t : lineas) {
            Integer v = t.tipoTget_5ValorMetodoEnA5();
            if (v == null || v <= 0) continue;
            Long id = t.tipoTget_14CuentaIdMetodoEnA5();
            Boolean ex = cache.get(id);
            if (ex == null) {
                ex = excluida(db, id);
                cache.put(id, ex);
            }
            if (ex) {
                descExcluidas.add(normal(t.tipoTget_6DescripcionMetodoEnA5()));
                valExcluidos.add(v);
            } else {
                hayCompra = true;
            }
        }
        for (A3_2_TipoTransaccionesGetsYSets t : lineas) {
            Long id = t.tipoTget_14CuentaIdMetodoEnA5();
            if (id == null || meta(ctx, id) <= 0) continue;
            nombres.put(id, t.tipoTget_3CuentaMetodoEnA5());
            Integer v = t.tipoTget_5ValorMetodoEnA5();
            int suma = enPantalla.containsKey(id) ? enPantalla.get(id) : 0;
            String d = normal(t.tipoTget_6DescripcionMetodoEnA5());
            if (v != null && v < 0 && !noEsCompra(d)
                    && (d.contains("compra")
                        || (hayCompra && !valExcluidos.contains(-v) && !descExcluidas.contains(d)))) suma++;
            enPantalla.put(id, suma);
        }
        return enPantalla;
    }

    /** ⭐ (20-dic, Jorge) ¿Hay metas? (F1 muestra el botón 🛒 solo si hay alguna). */
    public static boolean hayMetas(Context ctx) {
        return ctx != null && !prefs(ctx).getAll().isEmpty();
    }

    private static final String[] MESES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
            "agosto", "septiembre", "octubre", "noviembre", "diciembre"};

    /**
     * ⭐ (20-dic, Jorge) Botón 🛒 de F1: acumulado del mes de cada cuenta con meta =
     * compras guardadas + las del documento en pantalla (aún sin guardar).
     */
    public static void mostrarResumen(Context ctx, String doc, int fecha,
                                      List<A3_2_TipoTransaccionesGetsYSets> lineas) {
        if (ctx == null) return;
        if (fecha < 19000101) fecha = A42_Vencimientos.hoy();
        StringBuilder sb = new StringBuilder();
        try {
            SQLiteDatabase db = A42_Vencimientos.abrir(ctx);
            Map<Long, String> nombres = new HashMap<>();
            Map<Long, Integer> enPantalla = comprasEnPantalla(ctx, db, lineas, nombres);
            int desde = (fecha / 100) * 100 + 1;
            int hasta = (fecha / 100) * 100 + 31;
            long numDoc = numero(doc);
            for (Map.Entry<String, ?> en : prefs(ctx).getAll().entrySet()) {
                long id;
                try {
                    id = Long.parseLong(en.getKey());
                } catch (Exception ex) {
                    continue;
                }
                int n = meta(ctx, id);
                if (n <= 0) continue;
                String nombre = nombres.get(id);
                if (nombre == null) {
                    try (Cursor c = db.rawQuery("SELECT Cuenta FROM cuentas WHERE cuenta_id = " + id, null)) {
                        nombre = c.moveToFirst() ? c.getString(0) : null;
                    }
                }
                if (nombre == null) continue; // cuenta eliminada
                int pantalla = enPantalla.containsKey(id) ? enPantalla.get(id) : 0;
                int total = guardadas(db, id, desde, hasta, numDoc) + pantalla;
                if (sb.length() > 0) sb.append("\n\n");
                sb.append(total >= n ? "✔ " : "🛒 ").append(nombre).append(": ")
                        .append(total).append(" de ").append(n)
                        .append(total >= n ? "  (meta cumplida)" : "  (faltan " + (n - total) + ")");
                if (pantalla > 0) {
                    sb.append("\n   incluye ").append(pantalla).append(" del documento en pantalla");
                }
            }
        } catch (Exception ex) {
            sb.setLength(0);
            sb.append("No se pudo calcular el acumulado.");
        }
        if (sb.length() == 0) {
            sb.append("No hay metas de compras.\n\nSe ponen en Cuentas → ✎ Modificar → 🛒.");
        }
        new AlertDialog.Builder(ctx)
                .setTitle("🛒 Compras de " + MESES[(fecha / 100) % 100 - 1] + " " + (fecha / 10000))
                .setMessage(sb.toString())
                .setPositiveButton("Entendido", null)
                .show();
    }
}
