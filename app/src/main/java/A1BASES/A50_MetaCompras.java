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
 * Compra = línea con valor negativo en la cuenta, en un documento que tiene alguna línea
 * positiva en una cuenta que no es de efectivo/bancos ni de pasivo (gasto, inventario, CxC…).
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
                + " AND EXISTS (SELECT 1 FROM transacciones o WHERE o.c1_Documento = t.c1_Documento"
                + " AND IFNULL(o.c5_Valor, 0) > 0 AND NOT " + String.format(EXCLUIDA, "o.cuenta_id") + ")";
        try (Cursor c = db.rawQuery(sql, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * ⭐ (20-dic, Jorge) Palabras en la descripción que marcan que la línea no es una compra
     * (seguro, cuota de manejo, intereses, 4x1000/GMF). Sin tildes ni mayúsculas.
     */
    private static final String[] NO_ES_COMPRA = {"seguro", "manejo", "interes", "4x1000", "4 x 1000", "gmf"};

    private static final String NO_ES_COMPRA_SQL;
    static {
        StringBuilder sb = new StringBuilder();
        for (String w : new String[]{"seguro", "manejo", "interes", "interés", "INTERÉS", "4x1000", "4 x 1000", "gmf"}) {
            sb.append(" AND IFNULL(t.c6_Descripcion, '') NOT LIKE '%").append(w).append("%'");
        }
        NO_ES_COMPRA_SQL = sb.toString();
    }

    private static boolean noEsCompra(String descripcion) {
        if (descripcion == null) return false;
        String d = java.text.Normalizer.normalize(descripcion, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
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
            // ¿El documento tiene contrapartida de compra (línea positiva en cuenta no excluida)?
            boolean hayCompra = false;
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
                if (!ex) {
                    hayCompra = true;
                    break;
                }
            }
            // Líneas de compra en pantalla por cuenta con meta.
            Map<Long, Integer> enPantalla = new HashMap<>();
            Map<Long, String> nombres = new HashMap<>();
            for (A3_2_TipoTransaccionesGetsYSets t : lineas) {
                Long id = t.tipoTget_14CuentaIdMetodoEnA5();
                if (id == null || meta(ctx, id) <= 0) continue;
                nombres.put(id, t.tipoTget_3CuentaMetodoEnA5());
                Integer v = t.tipoTget_5ValorMetodoEnA5();
                int suma = enPantalla.containsKey(id) ? enPantalla.get(id) : 0;
                if (hayCompra && v != null && v < 0 && !noEsCompra(t.tipoTget_6DescripcionMetodoEnA5())) suma++;
                enPantalla.put(id, suma);
            }
            if (enPantalla.isEmpty()) return;
            int desde = (fecha / 100) * 100 + 1;
            int hasta = (fecha / 100) * 100 + 31;
            long numDoc;
            try {
                numDoc = Long.parseLong(doc == null ? "" : doc.trim());
            } catch (Exception ex) {
                numDoc = -1;
            }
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
}
