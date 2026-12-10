package A1BASES;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ⭐ (10-dic, Jorge, BD v44) Catálogo general de artículos: asistente "🔗 Enlazar artículos".
 *
 * Cada artículo del catálogo (p. ej. "Dolar digital") existe una vez; cada cuenta lo usa con
 * su propio nombre (el sufijo de la plataforma: "Dolares USDc" en ARQ) y su propio costo promedio.
 * Aquí se enlaza cada artículo de cada cuenta a su artículo del catálogo, se crean o renombran
 * artículos del catálogo, y se aplica la sugerencia: divisa (USD/EUR) + forma (efectivo si la
 * cuenta es de efectivo o caja; si no, digital). Los artículos del catálogo que quedan sin uso se
 * borran solos. Se ofrece una única vez tras la migración y queda en "Ver artículos".
 */
public final class A48_CatalogoArticulos {

    private static final String PREFS = "catalogo_articulos";

    private A48_CatalogoArticulos() {}

    private static SQLiteDatabase abrir(Context ctx) {
        return new A1_1_AyudanteBD(ctx, A1_1_AyudanteBD.balanceSqlite_String_PSF, null,
                A1_1_AyudanteBD.version1BalanceSqlite_int_PSF).getWritableDatabase();
    }

    /** Artículo de una cuenta: {item_id, cuenta, nombre en la cuenta, unidad, decimales, articulo_id, catálogo}. */
    private static List<Object[]> itemsDeCuentas(SQLiteDatabase db) {
        List<Object[]> l = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT i.item_id, cu.Cuenta, TRIM(i.nombre), IFNULL(i.unidad, ''), IFNULL(i.decimales, 0),"
                + " IFNULL(a.articulo_id, 0), IFNULL(a.nombre || CASE WHEN a.unidad = '' THEN '' ELSE ' (' || a.unidad || ')' END, '')"
                + " FROM items_inventario i JOIN cuentas cu ON cu.cuenta_id = i.cuenta_id"
                + " LEFT JOIN articulos a ON a.articulo_id = i.articulo_id"
                + " ORDER BY cu.Cuenta COLLATE NOCASE, i.nombre COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                l.add(new Object[]{c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4),
                        c.getLong(5), c.getString(6)});
            }
        }
        return l;
    }

    /** Catálogo: {articulo_id, nombre, unidad, cuentas que lo usan}. */
    private static List<Object[]> catalogo(SQLiteDatabase db) {
        List<Object[]> l = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT a.articulo_id, a.nombre, a.unidad,"
                + " (SELECT COUNT(*) FROM items_inventario i WHERE i.articulo_id = a.articulo_id)"
                + " FROM articulos a ORDER BY a.nombre COLLATE NOCASE, a.unidad COLLATE NOCASE", null)) {
            while (c.moveToNext()) l.add(new Object[]{c.getLong(0), c.getString(1), c.getString(2), c.getInt(3)});
        }
        return l;
    }

    private static String etiqueta(String nombre, String unidad) {
        return nombre + (unidad == null || unidad.isEmpty() ? "" : " (" + unidad + ")");
    }

    /** Borra los artículos del catálogo que ya no usa ninguna cuenta. */
    private static void limpiarSinUso(SQLiteDatabase db) {
        db.execSQL("DELETE FROM articulos WHERE articulo_id NOT IN"
                + " (SELECT articulo_id FROM items_inventario WHERE articulo_id IS NOT NULL)");
    }

    private static void enlazar(SQLiteDatabase db, long itemId, long articuloId) {
        db.execSQL("UPDATE items_inventario SET articulo_id = ? WHERE item_id = ?", new Object[]{articuloId, itemId});
        limpiarSinUso(db);
    }

    // ─────────────────────────────────────────────
    //  Sugerencia: divisa + forma
    // ─────────────────────────────────────────────

    /** {nombre, unidad} sugeridos para el catálogo, o null si no se reconoce la divisa. */
    static String[] sugerir(String cuenta, String nombre, String unidad) {
        String t = (nombre + " " + unidad).toLowerCase(Locale.ROOT);
        String divisa;
        if (t.contains("usd") || t.contains("dolar") || t.contains("dólar")) divisa = "Dolar"; // sin tilde, como las cuentas
        else if (t.contains("eur")) divisa = "Euro";
        else return null;
        String cu = cuenta.toLowerCase(Locale.ROOT);
        String forma = cu.contains("efectivo") || cu.contains("caja") ? "efectivo" : "digital";
        // ⭐ (10-dic, Jorge) monedas sin unidad en el catálogo: el nombre ya dice la divisa y la forma
        return new String[]{divisa + " " + forma, ""};
    }

    private static int aplicarSugerencia(SQLiteDatabase db) {
        int n = 0;
        db.beginTransaction();
        try {
            for (Object[] it : itemsDeCuentas(db)) {
                String[] s = sugerir((String) it[1], (String) it[2], (String) it[3]);
                if (s == null) continue;
                long art = A1_1_AyudanteBD.articuloDelCatalogo(db, s[0], s[1], (Integer) it[4]);
                db.execSQL("UPDATE items_inventario SET articulo_id = ? WHERE item_id = ?", new Object[]{art, it[0]});
                n++;
            }
            limpiarSinUso(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return n;
    }

    // ─────────────────────────────────────────────
    //  Una única vez tras la migración
    // ─────────────────────────────────────────────

    public static void ofrecerSiPendiente(Context ctx) {
        if (ctx == null) return;
        SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (p.getBoolean("asistente_visto", false)) return;
        List<Object[]> items;
        try {
            items = itemsDeCuentas(abrir(ctx));
        } catch (Exception e) {
            return; // tabla aún no lista: se ofrece en otra ocasión
        }
        if (items.isEmpty()) { p.edit().putBoolean("asistente_visto", true).apply(); return; }
        p.edit().putBoolean("asistente_visto", true).apply();
        StringBuilder sb = new StringBuilder("Ahora cada artículo existe una sola vez en un catálogo general, y cada "
                + "cuenta lo usa con su propio nombre y su propio costo promedio.\n\nSugerencia:\n");
        for (Object[] it : items) {
            String[] s = sugerir((String) it[1], (String) it[2], (String) it[3]);
            sb.append("• ").append(it[1]).append(" · ").append(it[2]).append(" → ")
                    .append(s == null ? "(sin sugerencia)" : etiqueta(s[0], s[1])).append('\n');
        }
        new AlertDialog.Builder(ctx).setTitle("📚 Catálogo general de artículos")
                .setMessage(sb.toString())
                .setPositiveButton("Aplicar sugerencia", (d, w) -> {
                    int n = aplicarSugerencia(abrir(ctx));
                    A47_Aviso.makeText(ctx, "📚 " + n + " artículo(s) enlazados al catálogo", Toast.LENGTH_LONG).show();
                    mostrarAsistente(ctx);
                })
                .setNeutralButton("Lo hago yo", (d, w) -> mostrarAsistente(ctx))
                .setNegativeButton("Después", (d, w) -> A47_Aviso.makeText(ctx,
                        "Lo encuentras en Cuentas › Ver artículos › 🔗 Catálogo", Toast.LENGTH_LONG).show())
                .show();
    }

    // ─────────────────────────────────────────────
    //  Asistente
    // ─────────────────────────────────────────────

    public static void mostrarAsistente(Context ctx) {
        SQLiteDatabase db = abrir(ctx);
        List<Object[]> items = itemsDeCuentas(db);
        String[] filas = new String[items.size() + 2];
        filas[0] = "💡 Aplicar sugerencia (divisa + digital/efectivo)";
        filas[1] = "✏ Renombrar un artículo del catálogo";
        for (int i = 0; i < items.size(); i++) {
            Object[] it = items.get(i);
            filas[i + 2] = it[1] + " · " + etiqueta((String) it[2], (String) it[3]) + "\n      → 📚 "
                    + (((String) it[6]).isEmpty() ? "(sin catálogo)" : it[6]);
        }
        new AlertDialog.Builder(ctx).setTitle("🔗 Enlazar artículos")
                .setItems(filas, (d, w) -> {
                    if (w == 0) {
                        int n = aplicarSugerencia(abrir(ctx));
                        A47_Aviso.makeText(ctx, "📚 " + n + " artículo(s) enlazados", Toast.LENGTH_SHORT).show();
                        mostrarAsistente(ctx);
                    } else if (w == 1) {
                        elegirParaRenombrar(ctx);
                    } else {
                        elegirArticulo(ctx, items.get(w - 2));
                    }
                })
                .setPositiveButton("Cerrar", null)
                .show();
    }

    private static void elegirArticulo(Context ctx, Object[] item) {
        List<Object[]> cat = catalogo(abrir(ctx));
        String[] op = new String[cat.size() + 1];
        for (int i = 0; i < cat.size(); i++) {
            Object[] a = cat.get(i);
            op[i] = (((Long) a[0]).longValue() == ((Long) item[5]).longValue() ? "✔ " : "") + etiqueta((String) a[1], (String) a[2])
                    + "  · " + a[3] + " cuenta(s)";
        }
        op[cat.size()] = "➕ Nuevo artículo del catálogo";
        new AlertDialog.Builder(ctx).setTitle(item[1] + " · " + item[2])
                .setItems(op, (d, w) -> {
                    if (w < cat.size()) {
                        enlazar(abrir(ctx), (Long) item[0], (Long) cat.get(w)[0]);
                        mostrarAsistente(ctx);
                    } else {
                        String[] s = sugerir((String) item[1], (String) item[2], (String) item[3]);
                        pedirNombre(ctx, "➕ Nuevo artículo del catálogo", s == null ? (String) item[2] : s[0],
                                s == null ? (String) item[3] : s[1], (n, u) -> {
                                    SQLiteDatabase db = abrir(ctx);
                                    long art = A1_1_AyudanteBD.articuloDelCatalogo(db, n, u, (Integer) item[4]);
                                    enlazar(db, (Long) item[0], art);
                                    mostrarAsistente(ctx);
                                });
                    }
                })
                .setNegativeButton("Volver", (d, w) -> mostrarAsistente(ctx))
                .show();
    }

    private static void elegirParaRenombrar(Context ctx) {
        List<Object[]> cat = catalogo(abrir(ctx));
        if (cat.isEmpty()) { mostrarAsistente(ctx); return; }
        String[] op = new String[cat.size()];
        for (int i = 0; i < cat.size(); i++) op[i] = etiqueta((String) cat.get(i)[1], (String) cat.get(i)[2]);
        new AlertDialog.Builder(ctx).setTitle("✏ ¿Cuál renombrar?")
                .setItems(op, (d, w) -> {
                    Object[] a = cat.get(w);
                    pedirNombre(ctx, "✏ Renombrar", (String) a[1], (String) a[2], (n, u) -> {
                        try {
                            abrir(ctx).execSQL("UPDATE articulos SET nombre = ?, unidad = ? WHERE articulo_id = ?",
                                    new Object[]{n, u, a[0]});
                        } catch (Exception e) {
                            A47_Aviso.makeText(ctx, "Ya existe un artículo con ese nombre y unidad: enlaza las cuentas a ese.",
                                    Toast.LENGTH_LONG).show();
                        }
                        mostrarAsistente(ctx);
                    });
                })
                .setNegativeButton("Volver", (d, w) -> mostrarAsistente(ctx))
                .show();
    }

    private interface AlNombre { void listo(String nombre, String unidad); }

    private static void pedirNombre(Context ctx, String titulo, String nombre, String unidad, AlNombre al) {
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
        caja.setPadding(pad, pad / 2, pad, 0);
        EditText n = new EditText(ctx);
        n.setHint("Nombre (p. ej. Dolar digital)");
        n.setText(nombre);
        n.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText u = new EditText(ctx);
        u.setHint("Unidad (opcional; p. ej. acciones)");
        u.setText(unidad);
        u.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        caja.addView(n);
        caja.addView(u);
        new AlertDialog.Builder(ctx).setTitle(titulo).setView(caja)
                .setPositiveButton("Guardar", (d, w) -> {
                    String nn = n.getText().toString().trim();
                    if (nn.isEmpty()) {
                        A47_Aviso.makeText(ctx, "Falta el nombre", Toast.LENGTH_SHORT).show();
                        mostrarAsistente(ctx);
                        return;
                    }
                    al.listo(nn, u.getText().toString().trim());
                })
                .setNegativeButton("Cancelar", (d, w) -> mostrarAsistente(ctx))
                .show();
    }
}
